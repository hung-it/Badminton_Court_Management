-- Tách trạng thái chi nhánh và sân, có thể chạy lại.
BEGIN;
-- Bảo đảm bảng branches có cột active kiểu boolean.
ALTER TABLE branches ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true;

-- Đổi sân cũ CLOSED sang MAINTENANCE vì CLOSED hiện chỉ dùng ở cấp chi nhánh.
UPDATE courts SET status = 'MAINTENANCE' WHERE status = 'CLOSED';

-- Kiểm tra quy tắc trạng thái khi vận hành.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM courts WHERE status NOT IN ('AVAILABLE', 'MAINTENANCE')) THEN
        RAISE EXCEPTION 'Courts must only be AVAILABLE or MAINTENANCE';
    END IF;
END
$$;
COMMIT;
