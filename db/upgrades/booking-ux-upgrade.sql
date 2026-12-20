-- Tệp nâng cấp bổ sung chuẩn. Chạy sau migration.sql và trước khi khởi động backend.
-- Bổ sung quận, liên hệ đặt sân, thuộc tính sân, chi nhánh và khuyến mãi khi kết toán.
-- Giữ các bản ghi hiện có và mọi ranh giới transaction từ các lần nâng cấp trước.

-- BEGIN SECTION: court-numbers
-- Giữ mã nghiệp vụ duy nhất toàn hệ thống và dùng lại số sân trong chi nhánh đã được lưu.
BEGIN;
SET LOCAL lock_timeout = '5s';
DO $court_numbers$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_attribute
        WHERE attrelid = 'courts'::regclass AND attname = 'court_code' AND NOT attisdropped) THEN
        ALTER TABLE courts RENAME COLUMN court_number TO court_code;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_attribute
        WHERE attrelid = 'courts'::regclass AND attname = 'branch_court_number' AND NOT attisdropped) THEN
        IF EXISTS (SELECT 1 FROM pg_attribute
            WHERE attrelid = 'courts'::regclass AND attname = 'court_number' AND NOT attisdropped) THEN
            RAISE EXCEPTION 'BLOCKED: both local court-number columns exist; inspect mapping before migration';
        END IF;
        ALTER TABLE courts RENAME COLUMN branch_court_number TO court_number;
    ELSE
        ALTER TABLE courts ADD COLUMN IF NOT EXISTS court_number integer;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'courts'::regclass AND conname = 'courts_court_number_key')
        AND NOT EXISTS (SELECT 1 FROM pg_constraint
            WHERE conrelid = 'courts'::regclass AND conname = 'courts_court_code_key') THEN
        ALTER TABLE courts RENAME CONSTRAINT courts_court_number_key TO courts_court_code_key;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_attribute
        WHERE attrelid = 'courts'::regclass AND attname = 'branch_id' AND NOT attisdropped) THEN
        IF (SELECT count(*) FROM courts) = 210 THEN
            IF (SELECT count(DISTINCT branch_id) FROM courts) <> 35 OR EXISTS (
                SELECT branch_id FROM courts GROUP BY branch_id
                HAVING branch_id IS NULL
                    OR array_agg(court_number ORDER BY court_number) <> ARRAY[1, 2, 3, 4, 5, 6]) THEN
                RAISE EXCEPTION 'BLOCKED: expected the verified 210-court mapping, six local numbers per branch';
            END IF;
            IF NOT EXISTS (SELECT 1 FROM pg_constraint
                WHERE conrelid = 'courts'::regclass AND conname = 'chk_court_number_range') THEN
                ALTER TABLE courts ADD CONSTRAINT chk_court_number_range CHECK (court_number BETWEEN 1 AND 6);
            END IF;
        END IF;
    END IF;
END
$court_numbers$;
COMMENT ON COLUMN courts.court_code IS 'Stable globally unique business code; never use as the local court label.';
DO $$
BEGIN
    IF (SELECT count(*) FROM courts) <> 210 THEN
        ALTER TABLE courts DROP CONSTRAINT IF EXISTS chk_court_number_range;
        ALTER TABLE courts ADD CONSTRAINT chk_court_number_range CHECK (court_number > 0);
    END IF;
END
$$;
COMMENT ON COLUMN courts.court_number IS 'Positive court number within its branch; no fixed branch capacity.';
COMMIT;
-- END SECTION: court-numbers

-- BEGIN SECTION: district
-- Nâng cấp bổ sung cho luồng đặt sân. Áp dụng sau migration.sql, kể cả trên DB hiện có.
-- Không suy ra quận từ tên sân để điền dữ liệu cũ. Tên quận lấy từ danh mục đã xác minh,
-- nên có thể thay đổi mà không phụ thuộc vào danh sách đơn vị hành chính cố định trong mã.
BEGIN;
ALTER TABLE courts ADD COLUMN IF NOT EXISTS district VARCHAR(150);
COMMIT;
-- END SECTION: district

-- BEGIN SECTION: contact
-- Thông tin liên hệ kết toán gắn với lượt đặt sân riêng, độc lập với hồ sơ tài khoản.
-- Áp dụng sau migration.sql, trước khi backend chạy với các ánh xạ cột này.
-- Lượt đặt cũ có thể để trống. Khi đọc, dùng hồ sơ khách hàng hiện có làm giá trị dự phòng.
-- Không thêm cột email hay customer_note, không điền dữ liệu cũ hay sửa lịch sử đặt sân và thanh toán.
BEGIN;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS contact_full_name VARCHAR(255);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(20);
COMMIT;
-- END SECTION: contact

-- BEGIN SECTION: court-metadata
-- Nâng cấp bổ sung, dùng lại courts.type để lưu vật liệu mặt sân và giữ dữ liệu cũ.
-- Nếu gặp loại sân cũ chưa biết, dừng xác minh để người vận hành kiểm tra, giữ nguyên giá trị.
BEGIN;
ALTER TABLE courts ADD COLUMN IF NOT EXISTS address varchar(500);
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'courts'::regclass
        AND conname = 'courts_surface_type_check') THEN
        ALTER TABLE courts ADD CONSTRAINT courts_surface_type_check
        CHECK (type IN ('STANDARD_MAT', 'WOODEN_FLOOR')) NOT VALID;
    END IF;
END
$$;
ALTER TABLE courts VALIDATE CONSTRAINT courts_surface_type_check;
COMMIT;
-- END SECTION: court-metadata

-- BEGIN SECTION: branches
-- Bổ sung hỗ trợ chi nhánh. Áp dụng sau các nâng cấp thuộc tính sân hiện có.
BEGIN;
CREATE TABLE IF NOT EXISTS branches(
    id uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    code varchar(50) NOT NULL UNIQUE,
    name varchar(255) NOT NULL,
    district varchar(150) NOT NULL,
    address varchar(500) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    fixture_source varchar(150),
    created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at timestamp
);
ALTER TABLE courts ADD COLUMN IF NOT EXISTS branch_id uuid;
ALTER TABLE courts ADD COLUMN IF NOT EXISTS court_number integer;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'courts'::regclass AND conname = 'fk_courts_branch') THEN
        ALTER TABLE courts ADD CONSTRAINT fk_courts_branch FOREIGN KEY (branch_id) REFERENCES branches(id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'courts'::regclass AND conname = 'chk_court_branch_number') THEN
        ALTER TABLE courts ADD CONSTRAINT chk_court_branch_number CHECK (
            (branch_id IS NULL AND court_number IS NULL)
                OR (branch_id IS NOT NULL AND court_number IS NOT NULL AND court_number > 0));
    END IF;
END
$$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_court_branch_number_active ON courts(branch_id, court_number)
    WHERE deleted_at IS NULL;
DROP INDEX IF EXISTS uq_court_branch_number;
COMMENT ON COLUMN courts.court_number IS 'Display number within a branch; court_code and all existing UUIDs remain unchanged.';
COMMIT;
-- END SECTION: branches

-- BEGIN SECTION: promotions
-- Bổ sung dữ liệu chốt khuyến mãi khi kết toán, có thể chạy lại. Lượt đặt cũ giữ mức giảm bằng 0.
BEGIN;
ALTER TABLE promotions ALTER COLUMN valid_to DROP NOT NULL;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(10,
    2) NOT NULL DEFAULT 0 CHECK (discount_amount >= 0 AND discount_amount <= court_fee);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS promotion_code VARCHAR(50);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS requested_voucher VARCHAR(50);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS final_amount NUMERIC(10,
    2) GENERATED ALWAYS AS (court_fee - discount_amount) STORED;
INSERT INTO promotions (code, name, valid_from, valid_to, is_active)
VALUES
    ('NEWMEMBER', 'Khách hàng mới · 5%', DATE '2020-01-01', NULL, true),
    ('KMKH10', 'Khách hàng thân thiết · 10%', DATE '2020-01-01', NULL, true)
ON CONFLICT (code) DO NOTHING;
INSERT INTO discount_rules (promotion_id, rule_type, voucher_code, max_usage_per_customer, discount_type,
    discount_value)
SELECT p.id, 'VOUCHER', p.code, CASE WHEN p.code = 'NEWMEMBER' THEN 1 ELSE NULL END, 'PERCENT',
CASE WHEN p.code = 'NEWMEMBER' THEN 5 ELSE 10 END
FROM promotions p WHERE p.code IN ('NEWMEMBER', 'KMKH10')
    AND NOT EXISTS (SELECT 1 FROM discount_rules d
        WHERE d.promotion_id = p.id AND d.rule_type = 'VOUCHER' AND d.voucher_code = p.code);
CREATE INDEX IF NOT EXISTS idx_booking_newmember ON bookings(customer_id) WHERE promotion_code = 'NEWMEMBER';
COMMIT;
-- END SECTION: promotions

-- BEGIN SECTION: checkout-release
BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS checkout_release_at TIMESTAMP;
COMMIT;
-- END SECTION: checkout-release

-- BEGIN SECTION: catalog-integrity
-- Thành viên 2: nâng cấp bổ sung, chạy sau migration.sql, kể cả trên DB hiện có.
BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE products ADD COLUMN IF NOT EXISTS unit VARCHAR(50) NOT NULL DEFAULT 'cái';
ALTER TABLE products ADD COLUMN IF NOT EXISTS image_url VARCHAR(2048);
ALTER TABLE time_slots ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
CREATE UNIQUE INDEX IF NOT EXISTS uq_categories_active_name ON categories(lower(btrim(category_name)))
    WHERE deleted_at IS NULL;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint c JOIN pg_attribute a
        ON a.attrelid = c.conrelid AND a.attnum = ANY(c.conkey)
        WHERE c.conrelid = 'courts'::regclass AND c.conname = 'master_court_values'
        AND a.attname = 'court_number') THEN
        IF EXISTS (SELECT 1 FROM courts WHERE btrim(name) = '' OR base_price < 0 OR court_code <= 0) THEN
            RAISE EXCEPTION 'Invalid court data; global code constraint repair refused';
        END IF;
        ALTER TABLE courts DROP CONSTRAINT master_court_values;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'courts'::regclass AND conname = 'master_court_values') THEN
        ALTER TABLE courts ADD CONSTRAINT master_court_values CHECK (btrim(name) <> '' AND base_price >= 0
            AND court_code > 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'categories'::regclass AND conname = 'master_category_name') THEN
        ALTER TABLE categories ADD CONSTRAINT master_category_name CHECK (btrim(category_name) <> '');
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'products'::regclass AND conname = 'master_product_values') THEN
        ALTER TABLE products ADD CONSTRAINT master_product_values CHECK (btrim(name) <> '' AND btrim(unit) <> ''
            AND price >= 0 AND stock_quantity >= 0 AND (type <> 'SERVICE' OR stock_quantity = 0));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'time_slots'::regclass AND conname = 'master_slot_multiplier') THEN
        ALTER TABLE time_slots ADD CONSTRAINT master_slot_multiplier CHECK (price_multiplier > 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'time_slots'::regclass AND conname = 'master_slot_no_overlap') THEN
        ALTER TABLE time_slots ADD CONSTRAINT master_slot_no_overlap EXCLUDE USING gist
        (int4range(extract(epoch from start_time)::integer, extract(epoch from end_time)::integer,
            '[)') WITH &&) WHERE (deleted_at IS NULL);
    END IF;
END
$$;
COMMIT;

-- END SECTION: catalog-integrity

-- BEGIN SECTION: payment-method-compatibility
BEGIN;
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM invoices WHERE payment_method NOT IN ('CASH', 'VNPAY'))
        OR EXISTS (SELECT 1 FROM payment_transactions WHERE payment_method NOT IN ('CASH', 'VNPAY')) THEN
        RAISE EXCEPTION 'Unsupported payment history: stop and review; no automatic conversion permitted';
    END IF;
END
$$;
COMMIT;
-- END SECTION: payment-method-compatibility

-- BEGIN SECTION: invoice-receipts
-- Không nạp dữ liệu mẫu hoặc sửa lịch sử tài chính. Dừng và báo các bản ghi không tương thích.
BEGIN;
SET LOCAL lock_timeout = '5s';
LOCK TABLE invoices, payment_transactions IN SHARE ROW EXCLUSIVE MODE;
DO $$
DECLARE
    blocked text;
BEGIN
    SELECT string_agg(id::text, ', ') INTO blocked FROM (
        SELECT id FROM invoices
            WHERE payment_method NOT IN ('CASH', 'VNPAY', 'MIXED')
            OR (status = 'DRAFT' AND payment_method IS NOT NULL)
        UNION ALL SELECT id FROM payment_transactions WHERE payment_method NOT IN ('CASH', 'VNPAY')) x;
    IF blocked IS NOT NULL THEN
        RAISE EXCEPTION 'Payment migration blocked by historical records requiring review: %', blocked;
    END IF;
END
$$;
ALTER TABLE invoices ALTER COLUMN payment_method DROP NOT NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS pos_request_key UUID;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS request_fingerprint VARCHAR(64);
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS created_by_user UUID REFERENCES users(id);
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS parent_invoice_id UUID REFERENCES invoices(id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_pos_request_key ON invoices(pos_request_key)
    WHERE pos_request_key IS NOT NULL;
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS product_name VARCHAR(255);
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS added_by UUID REFERENCES staffs(id);
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS added_by_user UUID REFERENCES users(id);
-- NULL trên bản ghi cũ nghĩa là cần kiểm tra nguồn gốc biến động tồn kho trước khi hủy.
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS stock_deducted BOOLEAN;
DO $$
DECLARE
    blocked text;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
        WHERE table_name = 'payment_transactions' AND column_name = 'source') THEN
        SELECT string_agg(id::text, ', ') INTO blocked FROM payment_transactions
            WHERE payment_method = 'CASH' OR note LIKE 'STAFF_RECEIVED;%';
        IF blocked IS NOT NULL THEN
            RAISE EXCEPTION 'Legacy CASH receipt actors must be reviewed: %', blocked;
        END IF;
    END IF;
END
$$;
ALTER TABLE payment_transactions ADD COLUMN IF NOT EXISTS source VARCHAR(20) NOT NULL DEFAULT 'GATEWAY';
ALTER TABLE payment_transactions ADD COLUMN IF NOT EXISTS confirmed_by UUID REFERENCES staffs(id);
ALTER TABLE payment_transactions ADD COLUMN IF NOT EXISTS confirmed_by_user UUID REFERENCES users(id);
-- ALTER TABLE payment_transactions ADD COLUMN IF NOT EXISTS reference VARCHAR(255);
-- Chỉ chuyển đổi tóm tắt nhiều phương thức đã đối soát. Giữ nguyên các phiếu thu gốc.
DO $$
DECLARE
    blocked text;
BEGIN
    SELECT string_agg(i.id::text, ', ') INTO blocked FROM invoices i WHERE i.payment_method = 'MIXED' AND
    (SELECT count(DISTINCT p.payment_method) < 2 OR coalesce(sum(p.amount), 0) <> i.total_amount
        FROM payment_transactions p
        WHERE p.status = 'SUCCESS' AND (p.invoice_id = i.id OR p.booking_id = i.booking_id));
    IF blocked IS NOT NULL THEN
        RAISE EXCEPTION 'Unreconciled multi-method invoices: %', blocked;
    END IF;
END
$$;
ALTER TABLE invoices DROP CONSTRAINT IF EXISTS invoices_payment_method_check;
UPDATE invoices SET payment_method = NULL WHERE payment_method = 'MIXED';
DO $$
DECLARE
    allowed text;
BEGIN
    allowed := '''CASH'',''VNPAY''';
    EXECUTE 'ALTER TABLE invoices ADD CONSTRAINT invoices_payment_method_check CHECK ((status=''DRAFT'' AND payment_method IS NULL) OR (status IN (''PAID'',''CANCELLED'',''REFUNDED'') AND (payment_method IS NULL OR payment_method IN (' || allowed || '))))';
    ALTER TABLE payment_transactions DROP CONSTRAINT IF EXISTS payment_transactions_payment_method_check;
    EXECUTE 'ALTER TABLE payment_transactions ADD CONSTRAINT payment_transactions_payment_method_check CHECK(payment_method IN (' || allowed || '))';
END
$$;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'payment_transactions'::regclass AND conname = 'chk_receipt_source') THEN
        ALTER TABLE payment_transactions ADD CONSTRAINT chk_receipt_source CHECK (
            (source = 'GATEWAY' AND payment_method = 'VNPAY' AND confirmed_by IS NULL
                AND confirmed_by_user IS NULL) OR
            (source = 'MANUAL' AND confirmed_by_user IS NOT NULL AND transaction_date IS NOT NULL
                AND status = 'SUCCESS' AND amount > 0));
    END IF;
END
$$;
CREATE INDEX IF NOT EXISTS idx_receipt_staff ON payment_transactions(confirmed_by) WHERE status = 'SUCCESS';
COMMENT ON COLUMN invoices.payment_method IS 'Receipt summary only. NULL for DRAFT, multiple methods or no receipts. payment_transactions is the evidence.';
COMMENT ON COLUMN invoice_details.stock_deducted IS 'Stock removed at POS append; retained at checkout; restored once when an unmerged DRAFT is cancelled. NULL means unknown legacy provenance.';
COMMIT;
-- END SECTION: invoice-receipts

-- BEGIN SECTION: import-actors
-- Thêm tham chiếu kiểm toán đến người dùng thật, cho phép NULL. Không tạo Staff giả hay điền lại lịch sử.
BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE import_orders ADD COLUMN IF NOT EXISTS created_by_user UUID REFERENCES users(id);
ALTER TABLE import_orders ADD COLUMN IF NOT EXISTS updated_by_user UUID REFERENCES users(id);
COMMIT;
-- END SECTION: import-actors

-- BEGIN SECTION: booking-statuses
-- Dừng khi gặp trạng thái cũ không hỗ trợ để tránh diễn giải sai. Giữ nguyên các bản ghi lịch sử.
BEGIN;
SET LOCAL lock_timeout = '5s';
LOCK TABLE bookings IN SHARE ROW EXCLUSIVE MODE;
DO $$
DECLARE
    blocked text;
BEGIN
    SELECT string_agg(id::text, ', ') INTO blocked FROM bookings
        WHERE status NOT IN ('PENDING', 'PAID', 'COMPLETED', 'EXPIRED');
    IF blocked IS NOT NULL THEN
        RAISE EXCEPTION 'Legacy booking statuses require review; keep compatibility enum: %', blocked;
    END IF;
END
$$;
ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_status_check;
ALTER TABLE bookings ADD CONSTRAINT bookings_status_check CHECK (status IN ('PENDING', 'PAID', 'COMPLETED',
    'EXPIRED'));
COMMIT;
-- END SECTION: booking-statuses

-- BEGIN SECTION: account-token-version
-- Chỉ chạy riêng phần này trên DB đang có dữ liệu, sau khi xác minh bản sao lưu đầy đủ.
-- Giá trị mặc định cố định giữ các giá trị người dùng, hồ sơ và giao dịch hiện có.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
ALTER TABLE public.users ADD COLUMN IF NOT EXISTS token_version BIGINT NOT NULL DEFAULT 0;
DO $account_token_version$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_attribute a JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
        WHERE a.attrelid = 'public.users'::regclass AND a.attname = 'token_version'
        AND NOT a.attisdropped AND a.atttypid = 'bigint'::regtype AND a.attnotnull
        AND pg_get_expr(d.adbin, d.adrelid) = '0'
    ) THEN
        RAISE EXCEPTION 'BLOCKED: unexpected users.token_version definition; inspect before upgrading';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.users'::regclass AND conname = 'chk_users_token_version') THEN
        ALTER TABLE public.users ADD CONSTRAINT chk_users_token_version CHECK (token_version >= 0);
    END IF;
END
$account_token_version$;
COMMIT;
-- END SECTION: account-token-version

-- Tách định danh người mua khỏi xác thực. Giữ nguyên liên kết người dùng và khách hàng hiện có.
BEGIN;
ALTER TABLE customers ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS buyer_phone VARCHAR(20);
CREATE UNIQUE INDEX IF NOT EXISTS uq_walkin_phone ON customers(phone)
    WHERE user_id IS NULL AND deleted_at IS NULL;
COMMIT;

-- INVOICE_TYPE_SNAPSHOT_UPGRADE: cho phép lịch sử để trống, chỉ điền khi có căn cứ.
BEGIN;
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS product_type VARCHAR(20);
DO $type_check$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_invoice_detail_product_type' AND conrelid = 'invoice_details'::regclass) THEN
        ALTER TABLE invoice_details ADD CONSTRAINT chk_invoice_detail_product_type CHECK (product_type IN ('GOODS', 'SERVICE'));
    END IF;
END
$type_check$;
UPDATE invoice_details SET product_type = 'GOODS' WHERE product_type IS NULL AND stock_deducted IS TRUE;
-- Dùng đồng thời ID mẫu gốc cố định và tên đã lưu để nhận diện SERVICE, độc lập với products.type hiện tại.
UPDATE invoice_details d SET product_type = 'SERVICE'
FROM generate_series(1, 150) AS seed(n)
WHERE d.product_type IS NULL AND seed.n % 3 = 0
    AND d.id = uuid_generate_v5('bcd00000-0000-4000-8000-000000000001'::uuid, 'service-line-' || seed.n)
    AND d.invoice_id = uuid_generate_v5('bcd00000-0000-4000-8000-000000000001'::uuid, 'invoice-' || seed.n)
    AND d.product_name = CASE WHEN seed.n % 2 = 0 THEN 'Thuê vợt theo lượt' ELSE 'Căng cước vợt' END;
UPDATE invoice_details d SET product_type = 'SERVICE'
FROM generate_series(1, 12) AS seed(n)
WHERE d.product_type IS NULL
    AND d.id = uuid_generate_v5('bcd00000-0000-4000-8000-000000000001'::uuid, 'vnpay-line-' || seed.n)
    AND d.invoice_id = uuid_generate_v5('bcd00000-0000-4000-8000-000000000001'::uuid,
        'vnpay-invoice-' || seed.n)
    AND d.product_name = 'Thuê vợt theo lượt';
COMMIT;

-- BEGIN SECTION: promotion-program-management
BEGIN;
ALTER TABLE promotions ADD COLUMN IF NOT EXISTS description VARCHAR(2000);
ALTER TABLE discount_rules ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE discount_rules ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS applied_discount_rule_id UUID REFERENCES discount_rules(id)
    ON DELETE RESTRICT;
CREATE UNIQUE INDEX IF NOT EXISTS uq_discount_rules_voucher_code ON discount_rules(upper(voucher_code))
    WHERE rule_type = 'VOUCHER';
COMMIT;
-- END SECTION: promotion-program-management
