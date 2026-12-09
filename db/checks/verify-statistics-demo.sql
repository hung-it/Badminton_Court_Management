-- Read-only check for a demo DB immediately after loading statistics-demo.sql.
BEGIN READ ONLY;
SET LOCAL timezone = 'Asia/Ho_Chi_Minh';

DO $verify$
DECLARE
    ns constant uuid := 'bcd00000-0000-4000-8000-000000000001';
    today constant date := current_date;
    days_count integer;
    weeks_count integer;
    months_count integer;
    quarters_count integer;
BEGIN
    WITH sales AS (
        SELECT DISTINCT i.created_at::date AS sold_on
        FROM invoices i
        JOIN payment_transactions p ON p.invoice_id = i.id
        WHERE p.transaction_id LIKE 'statistics-demo-%-goods' AND p.status = 'SUCCESS'
          AND i.status = 'PAID' AND i.deleted_at IS NULL
    )
    SELECT count(*) FILTER (WHERE sold_on BETWEEN today - 13 AND today),
           count(DISTINCT date_trunc('week', sold_on)) FILTER (WHERE sold_on >= date_trunc('week', today) - interval '7 weeks'),
           count(DISTINCT date_trunc('month', sold_on)) FILTER (WHERE sold_on >= date_trunc('month', today) - interval '11 months'),
           count(DISTINCT date_trunc('quarter', sold_on)) FILTER (WHERE sold_on >= date_trunc('quarter', today) - interval '9 months')
    INTO days_count, weeks_count, months_count, quarters_count
    FROM sales
    WHERE sold_on <= today;

    IF (days_count, weeks_count, months_count, quarters_count) IS DISTINCT FROM (14, 8, 12, 4) THEN
        RAISE EXCEPTION 'Statistics seed coverage: % days, % weeks, % months, % recent quarters',
            days_count, weeks_count, months_count, quarters_count;
    END IF;

    IF EXISTS (
        SELECT 1 FROM payment_transactions p
        JOIN invoices i ON i.id = p.invoice_id
        LEFT JOIN invoice_details d ON d.invoice_id = i.id
        LEFT JOIN import_orders o ON o.id = uuid_generate_v5(ns, replace(p.transaction_id, '-goods', '-import'))
        LEFT JOIN import_order_details l ON l.import_order_id = o.id
        WHERE p.transaction_id LIKE 'statistics-demo-%-goods' AND (
            i.status <> 'PAID' OR i.deleted_at IS NOT NULL OR d.stock_deducted IS DISTINCT FROM true
            OR o.status IS DISTINCT FROM 'RECEIVED' OR o.import_date IS DISTINCT FROM i.created_at::date
            OR l.product_id IS DISTINCT FROM d.product_id OR l.quantity IS DISTINCT FROM d.quantity
            OR l.created_at >= d.created_at OR o.total_amount IS DISTINCT FROM l.quantity * l.import_price
            OR i.product_fee IS DISTINCT FROM d.quantity * d.unit_price
            OR p.amount IS DISTINCT FROM i.product_fee OR p.source IS DISTINCT FROM 'MANUAL'
            OR p.status IS DISTINCT FROM 'SUCCESS' OR p.confirmed_by IS DISTINCT FROM i.created_by
            OR p.confirmed_by_user IS DISTINCT FROM i.created_by_user OR p.confirmed_by_user IS NULL
            OR i.total_amount IS DISTINCT FROM (
                SELECT coalesce(sum(receipt.amount), 0) FROM payment_transactions receipt
                WHERE receipt.status = 'SUCCESS' AND (receipt.invoice_id = i.id OR receipt.booking_id = i.booking_id)
            )
        )
    ) THEN
        RAISE EXCEPTION 'Statistics seed invoices, payments or import quantities do not reconcile';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM payment_transactions p JOIN bookings b ON b.id = p.booking_id
        JOIN booking_details d ON d.booking_id = b.id
        WHERE p.transaction_id LIKE 'statistics-demo-%-court' AND b.status = 'COMPLETED'
          AND p.amount = d.price AND d.price = b.court_fee
    ) THEN
        RAISE EXCEPTION 'Missing completed court bookings in statistics seed';
    END IF;

    RAISE NOTICE 'Verified statistics demo: 14 days, 8 weeks, 12 months, 4 recent quarters and reconciled transactions';
END $verify$;

ROLLBACK;
