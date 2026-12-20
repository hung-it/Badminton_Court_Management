-- Migration xóa cột payment_transactions.reference an toàn và có thể chạy lại.
ALTER TABLE payment_transactions DROP COLUMN IF EXISTS reference;
