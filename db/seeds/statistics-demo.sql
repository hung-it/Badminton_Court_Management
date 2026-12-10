-- Compose installs this on a fresh database and refreshes an existing demo DB.
-- One snapshot per report date. Reuse demo profiles and pair received goods with
-- the same quantity sold, so installing the history does not change live stock.
BEGIN;
SET LOCAL timezone = 'Asia/Ho_Chi_Minh';
SELECT pg_advisory_xact_lock(734281905);

DO $statistics_demo$
DECLARE
    ns constant uuid := 'bcd00000-0000-4000-8000-000000000001';
    today constant date := current_date;
    staff_ids uuid[];
    customer_ids uuid[];
    supplier_ids uuid[];
    product_ids uuid[];
    report_day date;
    seed_key text;
    day_number integer;
    invoice_id uuid;
    import_id uuid;
    booking_id uuid;
    staff_id uuid;
    staff_user_id uuid;
    customer_id uuid;
    customer_name text;
    customer_phone text;
    supplier_id uuid;
    product_id uuid;
    product_name text;
    unit_price numeric;
    import_price numeric;
    quantity integer;
    goods_total numeric;
    court_fee numeric;
    sold_at timestamp;
    received_at timestamp;
    booked_at timestamp;
    played_slot record;
    created_count integer := 0;
    court_count integer := 0;
BEGIN
    -- This ID becomes visible when the base demo transaction commits.
    IF NOT EXISTS (
        SELECT 1 FROM users WHERE id = uuid_generate_v5(ns, 'user-1') AND deleted_at IS NULL
    ) THEN
        RAISE NOTICE 'BCM statistics demo skipped: base demo is absent or inactive';
        RETURN;
    END IF;

    FOR report_day IN
        SELECT today - n FROM generate_series(0, 13) n
        UNION
        SELECT date_trunc('week', today)::date - 7 * n + 2 FROM generate_series(1, 7) n
        UNION
        SELECT (date_trunc('month', today) - n * interval '1 month')::date + 14
        FROM generate_series(1, 11) n
        ORDER BY 1
    LOOP
        seed_key := 'statistics-demo-' || to_char(report_day, 'YYYY-MM-DD');
        invoice_id := uuid_generate_v5(ns, seed_key || '-invoice');
        -- Preserve even soft-deleted seed invoices and later changes to their lines.
        IF EXISTS (SELECT 1 FROM invoices i WHERE i.id = invoice_id) THEN
            CONTINUE;
        END IF;

        IF staff_ids IS NULL THEN
            SELECT array_agg(s.id ORDER BY n) INTO staff_ids
            FROM generate_series(2, 5) n
            JOIN staffs s ON s.id = uuid_generate_v5(ns, 'staff-' || n)
            JOIN users u ON u.id = s.user_id
            WHERE s.deleted_at IS NULL AND u.deleted_at IS NULL;

            SELECT array_agg(c.id ORDER BY n) INTO customer_ids
            FROM generate_series(6, 14) n
            JOIN customers c ON c.id = uuid_generate_v5(ns, 'customer-' || n)
            JOIN users u ON u.id = c.user_id
            WHERE c.deleted_at IS NULL AND u.deleted_at IS NULL;

            SELECT array_agg(s.id ORDER BY n) INTO supplier_ids
            FROM generate_series(1, 3) n
            JOIN suppliers s ON s.id = uuid_generate_v5(ns, 'supplier-' || n)
            WHERE s.deleted_at IS NULL;

            SELECT array_agg(p.id ORDER BY p.name, p.id) INTO product_ids
            FROM products p
            WHERE p.name IN ('Nước suối 500ml', 'Nước điện giải 500ml', 'Cầu lông tiêu chuẩn')
              AND p.type = 'GOODS' AND p.deleted_at IS NULL AND p.price >= 1;

            IF staff_ids IS NULL OR customer_ids IS NULL OR supplier_ids IS NULL OR product_ids IS NULL THEN
                RAISE NOTICE 'BCM statistics demo skipped: active demo cashier, customer, supplier or catalog product is missing';
                RETURN;
            END IF;
        END IF;

        day_number := report_day - date '2000-01-01';
        staff_id := staff_ids[1 + mod(day_number, cardinality(staff_ids))];
        customer_id := customer_ids[1 + mod(day_number, cardinality(customer_ids))];
        supplier_id := supplier_ids[1 + mod(day_number, cardinality(supplier_ids))];
        product_id := product_ids[1 + mod(day_number, cardinality(product_ids))];
        SELECT s.user_id INTO STRICT staff_user_id FROM staffs s WHERE s.id = staff_id;
        SELECT c.full_name, c.phone INTO STRICT customer_name, customer_phone
        FROM customers c WHERE c.id = customer_id;
        SELECT p.name, p.price INTO STRICT product_name, unit_price FROM products p WHERE p.id = product_id;
        quantity := 2 + mod(day_number, 4);
        import_price := round(unit_price * 0.65, 2);
        goods_total := quantity * unit_price;
        sold_at := least(localtimestamp, report_day + time '17:30');
        received_at := least(sold_at - interval '1 microsecond', report_day + time '07:00');

        -- Use completed slots on the report day. Before opening hours, use a
        -- completed slot from the previous day and settle it on the report day.
        SELECT c.id AS court_id, t.id AS slot_id, d.played_on, t.start_time, t.end_time,
               round(c.base_price * t.price_multiplier, 2) AS fee
        INTO played_slot
        FROM courts c
        JOIN branches b ON b.id = c.branch_id AND b.active AND b.deleted_at IS NULL
        CROSS JOIN time_slots t
        CROSS JOIN (VALUES (report_day), (report_day - 1)) AS d(played_on)
        WHERE c.status = 'AVAILABLE' AND c.deleted_at IS NULL AND c.base_price > 0
          AND t.deleted_at IS NULL AND t.price_multiplier > 0
          AND d.played_on + t.end_time <= sold_at
          AND NOT EXISTS (
              SELECT 1 FROM booking_details bd
              WHERE bd.court_id = c.id AND bd.time_slot_id = t.id AND bd.booking_date = d.played_on
          )
        ORDER BY d.played_on DESC, md5(seed_key || ':' || c.court_code), t.start_time, t.id
        LIMIT 1 FOR UPDATE OF c SKIP LOCKED;

        booking_id := NULL;
        court_fee := 0;
        IF FOUND THEN
            booking_id := uuid_generate_v5(ns, seed_key || '-booking');
            court_fee := played_slot.fee;
            booked_at := played_slot.played_on + played_slot.start_time - interval '30 minutes';
            INSERT INTO bookings(id, customer_id, status, court_fee, expires_at, created_by, updated_by,
                created_at, updated_at, contact_full_name, contact_phone, checkout_release_at)
            VALUES (booking_id, customer_id, 'COMPLETED', court_fee, booked_at + interval '15 minutes',
                staff_id, staff_id, booked_at, sold_at, customer_name, customer_phone, played_slot.played_on + played_slot.end_time);
            INSERT INTO booking_details(id, booking_id, court_id, time_slot_id, booking_date, price, created_at)
            VALUES (uuid_generate_v5(ns, seed_key || '-slot'), booking_id, played_slot.court_id,
                played_slot.slot_id, played_slot.played_on, court_fee, booked_at);
            INSERT INTO payment_transactions(id, booking_id, payment_method, transaction_id, status, amount,
                transaction_date, created_at, note, source, confirmed_by, confirmed_by_user)
            VALUES (uuid_generate_v5(ns, seed_key || '-court-receipt'), booking_id, 'CASH', seed_key || '-court',
                'SUCCESS', court_fee, booked_at + interval '5 minutes', booked_at + interval '5 minutes',
                '[DEMO] Tiền sân mẫu cho thống kê', 'MANUAL', staff_id, staff_user_id);
            court_count := court_count + 1;
        END IF;

        import_id := uuid_generate_v5(ns, seed_key || '-import');
        INSERT INTO import_orders(id, supplier_id, status, total_amount, import_date, created_by, updated_by,
            created_by_user, updated_by_user, created_at, updated_at)
        VALUES (import_id, supplier_id, 'RECEIVED', quantity * import_price, report_day,
            staff_id, staff_id, staff_user_id, staff_user_id, received_at, received_at);
        INSERT INTO import_order_details(id, import_order_id, product_id, quantity, import_price, created_at)
        VALUES (uuid_generate_v5(ns, seed_key || '-import-line'), import_id, product_id, quantity, import_price, received_at);

        INSERT INTO invoices(id, booking_id, customer_id, buyer_phone, payment_method, status, court_fee,
            product_fee, discount_amount, total_amount, created_by, updated_by, created_by_user, created_at, updated_at)
        VALUES (invoice_id, booking_id, customer_id, customer_phone, 'CASH', 'PAID', court_fee,
            goods_total, 0, court_fee + goods_total, staff_id, staff_id, staff_user_id, sold_at, sold_at);
        INSERT INTO invoice_details(id, invoice_id, product_id, product_name, quantity, unit_price, note,
            added_by, added_by_user, stock_deducted, created_at, product_type)
        VALUES (uuid_generate_v5(ns, seed_key || '-goods-line'), invoice_id, product_id, product_name,
            quantity, unit_price, '[DEMO] Hàng hóa mẫu cho thống kê', staff_id, staff_user_id, true, sold_at, 'GOODS');
        INSERT INTO payment_transactions(id, invoice_id, payment_method, transaction_id, status, amount,
            transaction_date, created_at, note, source, confirmed_by, confirmed_by_user)
        VALUES (uuid_generate_v5(ns, seed_key || '-goods-receipt'), invoice_id, 'CASH', seed_key || '-goods',
            'SUCCESS', goods_total, sold_at, sold_at, '[DEMO] Tiền hàng mẫu cho thống kê', 'MANUAL', staff_id, staff_user_id);
        created_count := created_count + 1;
    END LOOP;

    RAISE NOTICE 'BCM statistics demo: % paid invoices, % received imports, % completed bookings added',
        created_count, created_count, court_count;
END $statistics_demo$;

COMMIT;
