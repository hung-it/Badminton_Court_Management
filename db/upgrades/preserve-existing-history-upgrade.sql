-- Nâng cấp bổ sung tùy chọn cho DB đặt sân và POS đã được nâng cấp trước đó.
-- Sao lưu và thử khôi phục vào một DB riêng trước khi áp dụng.
-- Không nạp mẫu, điền lại dữ liệu, chuyển đổi thanh toán, xóa hoặc cập nhật mốc kiểm toán.
-- Giữ nguyên ràng buộc BANK_TRANSFER và trigger chỉ đọc đang có.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
LOCK TABLE users, customers, promotions, discount_rules, invoices, invoice_details,
payment_transactions IN SHARE ROW EXCLUSIVE MODE;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM payment_transactions
        WHERE payment_method NOT IN ('CASH', 'VNPAY', 'BANK_TRANSFER'))
        OR EXISTS (SELECT 1 FROM invoices WHERE payment_method NOT IN ('CASH', 'VNPAY', 'BANK_TRANSFER')) THEN
        RAISE EXCEPTION 'Unknown payment history; review before upgrading';
    END IF;
    IF EXISTS (SELECT 1 FROM payment_transactions WHERE payment_method = 'BANK_TRANSFER')
        OR EXISTS (SELECT 1 FROM invoices WHERE payment_method = 'BANK_TRANSFER') THEN
        IF to_regprocedure('bcm_guard_legacy_bank_transfer()') IS NULL
            OR (SELECT count(*) FROM pg_trigger WHERE NOT tgisinternal AND tgenabled = 'O'
            AND tgname = 'guard_legacy_bank_transfer'
            AND tgrelid IN ('invoices'::regclass, 'payment_transactions'::regclass)) <> 2 THEN
            RAISE EXCEPTION 'Legacy history requires existing read-only protection; no upgrade applied';
        END IF;
    END IF;
END
$$;

-- Giữ ràng buộc CHECK cũ hợp lệ khi pg_restore xóa search_path.
DO $$
DECLARE
    definition text;
BEGIN
    SELECT pg_get_constraintdef(oid) INTO definition FROM pg_constraint
    WHERE conrelid = 'payment_transactions'::regclass AND conname = 'chk_receipt_source';
    IF position('''bcm_guard_legacy_bank_transfer()''' IN definition) > 0 THEN
        ALTER TABLE payment_transactions DROP CONSTRAINT chk_receipt_source;
        EXECUTE 'ALTER TABLE payment_transactions ADD CONSTRAINT chk_receipt_source '
        || replace(definition, '''bcm_guard_legacy_bank_transfer()''',
            '''public.bcm_guard_legacy_bank_transfer()''');
    END IF;
END
$$;

ALTER TABLE users ADD COLUMN IF NOT EXISTS token_version BIGINT NOT NULL DEFAULT 0;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'users'::regclass AND conname = 'chk_users_token_version') THEN
        ALTER TABLE users ADD CONSTRAINT chk_users_token_version CHECK (token_version >= 0);
    END IF;
END
$$;
ALTER TABLE customers ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS buyer_phone VARCHAR(20);
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS applied_discount_rule_id UUID REFERENCES discount_rules(id)
    ON DELETE RESTRICT;
ALTER TABLE invoice_details ADD COLUMN IF NOT EXISTS product_type VARCHAR(20);
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'invoice_details'::regclass AND conname = 'chk_invoice_detail_product_type') THEN
        ALTER TABLE invoice_details ADD CONSTRAINT chk_invoice_detail_product_type CHECK (product_type IN ('GOODS', 'SERVICE'));
    END IF;
END
$$;
ALTER TABLE promotions ADD COLUMN IF NOT EXISTS description VARCHAR(2000);
ALTER TABLE discount_rules ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT true;
ALTER TABLE discount_rules ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;
CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_lower ON users(lower(email));
CREATE UNIQUE INDEX IF NOT EXISTS uq_walkin_phone ON customers(phone)
    WHERE user_id IS NULL AND deleted_at IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_discount_rules_voucher_code ON discount_rules(upper(voucher_code))
    WHERE rule_type = 'VOUCHER';
COMMIT;
