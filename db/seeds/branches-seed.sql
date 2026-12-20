-- Dữ liệu mẫu chuẩn của đồ án. Chạy sau migration.sql và booking-ux-upgrade.sql.
-- Giữ các bước bổ sung quận và thuộc tính sân từ bản cũ trước khi nạp danh mục cơ sở hiện tại.
-- Mỗi phần giữ các điều kiện bảo vệ, bản ghi mẫu và ranh giới transaction ban đầu.

-- BEGIN SECTION: districts
-- Bước nạp dữ liệu cũ trước khi có chi nhánh, được giữ để kiểm thử migration bằng JDBC và tra cứu.
-- Compose dùng branches-seed.sql để nạp danh mục 35 sân cùng quận, địa chỉ và chi nhánh.
-- Bước cũ này không tạo lại bộ dữ liệu 50 sân đã thay thế.
-- Dữ liệu chính thức của đồ án. Địa chỉ và cơ sở là dữ liệu mô phỏng, chưa xác minh ngoài thực tế.
-- Thứ tự chạy: migration.sql, booking-ux-upgrade.sql, rồi tệp này (psql -v ON_ERROR_STOP=1 -f ...).
-- Giữ các UUID, giá, trạng thái, loại sân, mốc thời gian, lịch sử và khóa ngoại đã có.
-- Chỉ thay name, district và updated_at ở các hàng được chỉ rõ bên dưới. Không suy đoán địa bàn.
-- Ở giai đoạn này bảng courts chưa có cột address hoặc origin_flag. Quận là trường địa điểm mô phỏng duy nhất.
BEGIN;
-- Tuần tự hóa các lần nạp dữ liệu và tránh xung đột với thao tác chỉnh danh mục của quản trị viên.
LOCK TABLE courts IN SHARE ROW EXCLUSIVE MODE;

CREATE TEMP TABLE project_court_fixture (
    legacy_id uuid PRIMARY KEY, court_code integer UNIQUE, name text,
    type text, base_price numeric, district text, actual_id uuid
) ON COMMIT DROP;
INSERT INTO project_court_fixture (legacy_id, court_code, name, type, base_price, district) VALUES
('d83b877d-f7ca-4f9a-ab70-1c60f280a9e0', 1, 'Sân cầu lông Star City', 'WOODEN_FLOOR', 180000, 'Quận 1'),
('cab07c5c-2a83-4c92-8c2b-69b484b125a5', 2, 'Green Court Arena', 'STANDARD_MAT', 220000, 'Quận 3'),
('80a0280f-d646-481c-a710-e9f2bc82a840', 3, 'Sky Sports Center', 'WOODEN_FLOOR', 150000, 'Quận 5'),
('200517f6-c5cb-433f-bfd1-1401d62a9fce', 4, 'Sân cầu lông Quận 7', 'STANDARD_MAT', 200000, 'Quận 7'),
('b6ef93d0-1d22-4eb4-a186-21e0d740ed47', 5, 'Sân cầu lông Bình Thạnh', 'WOODEN_FLOOR', 160000, 'Bình Thạnh'),
('c5a1bcf1-f974-45ce-942d-e2eda801abed', 6, 'Sân cầu lông Tân Bình', 'STANDARD_MAT', 190000, 'Tân Bình'),
('16d1dff0-611c-447c-a8ce-3ec425dcc8c4', 7, 'Sân cầu lông Thủ Đức', 'WOODEN_FLOOR', 175000, 'Quận 1'),
('4dc9aed8-401e-4891-a643-9a243ac56604', 8, 'Sân cầu lông Gò Vấp', 'STANDARD_MAT', 165000, 'Gò Vấp');
-- Các UUID ở trên được lấy từ cơ sở dữ liệu hiện có. Khi chạy mới, migration.sql sinh UUID
-- ngẫu nhiên. Xác định bản ghi bằng court_code duy nhất và bộ tên, loại, giá mẫu đã biết,
-- rồi cập nhật theo UUID tìm được.
-- Giữ "Thủ Đức" làm tên sân mẫu. Quận 1 được gán rõ ràng cho bộ dữ liệu mô phỏng
-- và không được suy ra từ tên sân.
UPDATE project_court_fixture f SET actual_id = c.id FROM courts c
WHERE c.court_code = f.court_code AND c.name = f.name
    AND (c.id = f.legacy_id OR (c.type = f.type AND c.base_price = f.base_price)
    OR NULLIF(btrim(c.district), '') IS NOT NULL);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM project_court_fixture WHERE actual_id IS NULL) THEN
        RAISE EXCEPTION 'Original project fixtures are missing or changed; verify their UUID/address provenance before assigning districts.';
    END IF;
END
$$;

CREATE TEMP TABLE project_additional_court (
    id uuid PRIMARY KEY, court_code integer UNIQUE, name text,
    type text, base_price numeric, district text
) ON COMMIT DROP;
INSERT INTO project_additional_court VALUES
('bcdd0000-0000-4000-8000-000000000001', 10001, 'Cơ sở Quận 1 - Sân 01', 'STANDARD_MAT', 100000, 'Quận 1'),
('bcdd0000-0000-4000-8000-000000000002', 10002, 'Cơ sở Quận 3 - Sân 01', 'WOODEN_FLOOR', 120000, 'Quận 3'),
('bcdd0000-0000-4000-8000-000000000003', 10003, 'Cơ sở Quận 5 - Sân 01', 'STANDARD_MAT', 130000, 'Quận 5'),
('bcdd0000-0000-4000-8000-000000000004', 10004, 'Cơ sở Quận 7 - Sân 01', 'WOODEN_FLOOR', 150000, 'Quận 7'),
('bcdd0000-0000-4000-8000-000000000005', 10005, 'Cơ sở Bình Thạnh - Sân 01', 'STANDARD_MAT', 140000,
    'Bình Thạnh'),
('bcdd0000-0000-4000-8000-000000000006', 10006, 'Cơ sở Tân Bình - Sân 01', 'WOODEN_FLOOR', 160000, 'Tân Bình'),
('bcdd0000-0000-4000-8000-000000000007', 10007, 'Cơ sở Gò Vấp - Sân 01', 'STANDARD_MAT', 110000, 'Gò Vấp');
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM project_additional_court f JOIN courts c
        ON c.id = f.id OR c.court_code = f.court_code
        WHERE c.id <> f.id OR c.court_code <> f.court_code
        OR (c.name NOT IN (f.name, '' || f.name) AND to_jsonb(c) ->> 'branch_id' IS NULL)
    ) THEN
        RAISE EXCEPTION 'Reserved project court identifiers conflict with existing records; transaction aborted.';
    END IF;
END
$$;

-- Cập nhật theo UUID chính xác và chỉ điền quận còn thiếu hoặc chỉ chứa khoảng trắng.
UPDATE courts c SET district = f.district, updated_at = CURRENT_TIMESTAMP
FROM project_court_fixture f
WHERE c.id = f.actual_id AND NULLIF(btrim(c.district), '') IS NULL;

-- Cập nhật tại chỗ bảy bản ghi xác định được, hoặc tạo chúng trên cơ sở dữ liệu mới.
-- Không dùng LIKE hoặc replace đại trà, không xóa rồi chèn lại. Giữ thay đổi của người vận hành.
INSERT INTO courts (id, court_code, name, type, status, base_price, district)
SELECT id, court_code, name, type, 'AVAILABLE', base_price, district FROM project_additional_court
ON CONFLICT (id) DO UPDATE SET
name = CASE WHEN courts.name IN (EXCLUDED.name, '[DEMO] ' || EXCLUDED.name) THEN EXCLUDED.name
    ELSE courts.name END,
district = CASE WHEN NULLIF(btrim(courts.district), '') IS NULL THEN EXCLUDED.district ELSE courts.district END,
updated_at = CURRENT_TIMESTAMP
WHERE courts.name = '[DEMO] ' || EXCLUDED.name OR NULLIF(btrim(courts.district), '') IS NULL;
COMMIT;
-- END SECTION: districts

-- BEGIN SECTION: court-metadata
-- Giữ bước bổ sung thuộc tính sân từ bản cũ để kiểm thử migration bằng JDBC và tra cứu.
-- Compose lấy dữ liệu quận, địa chỉ và chi nhánh từ branches-seed.sql.
-- Dữ liệu mẫu đồ án. Các khu vực được mô phỏng, chưa xác minh cơ sở và địa chỉ thực tế.
-- Chạy sau courts-districts-seed.sql và courts-metadata-upgrade.sql.
-- Dùng UUID cố định của dữ liệu vận hành. Trên DB mới, tra UUID theo đúng bộ giá trị mẫu gốc.
-- Chỉ cập nhật. Không thêm sân hoặc ghi đè mặt sân, địa chỉ hợp lệ và quận người vận hành đã nhập.
BEGIN;
LOCK TABLE courts IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE court_metadata_fixture (
    id uuid, court_code integer, name text, district text, type text, price numeric
) ON COMMIT DROP;
INSERT INTO court_metadata_fixture VALUES
('d83b877d-f7ca-4f9a-ab70-1c60f280a9e0', 1, 'Sân cầu lông Star City', 'Quận 1', 'WOODEN_FLOOR', 180000),
('cab07c5c-2a83-4c92-8c2b-69b484b125a5', 2, 'Green Court Arena', 'Quận 3', 'STANDARD_MAT', 220000),
('80a0280f-d646-481c-a710-e9f2bc82a840', 3, 'Sky Sports Center', 'Quận 5', 'WOODEN_FLOOR', 150000),
('200517f6-c5cb-433f-bfd1-1401d62a9fce', 4, 'Sân cầu lông Quận 7', 'Quận 7', 'STANDARD_MAT', 200000),
('b6ef93d0-1d22-4eb4-a186-21e0d740ed47', 5, 'Sân cầu lông Bình Thạnh', 'Bình Thạnh', 'WOODEN_FLOOR', 160000),
('c5a1bcf1-f974-45ce-942d-e2eda801abed', 6, 'Sân cầu lông Tân Bình', 'Tân Bình', 'STANDARD_MAT', 190000),
('16d1dff0-611c-447c-a8ce-3ec425dcc8c4', 7, 'Sân cầu lông Thủ Đức', 'Quận 1', 'WOODEN_FLOOR', 175000),
('4dc9aed8-401e-4891-a643-9a243ac56604', 8, 'Sân cầu lông Gò Vấp', 'Gò Vấp', 'STANDARD_MAT', 165000),
('bcdd0000-0000-4000-8000-000000000001', 10001, 'Cơ sở Quận 1 - Sân 01', 'Quận 1', 'STANDARD_MAT', 100000),
('bcdd0000-0000-4000-8000-000000000002', 10002, 'Cơ sở Quận 3 - Sân 01', 'Quận 3', 'WOODEN_FLOOR', 120000),
('bcdd0000-0000-4000-8000-000000000003', 10003, 'Cơ sở Quận 5 - Sân 01', 'Quận 5', 'STANDARD_MAT', 130000),
('bcdd0000-0000-4000-8000-000000000004', 10004, 'Cơ sở Quận 7 - Sân 01', 'Quận 7', 'WOODEN_FLOOR', 150000),
('bcdd0000-0000-4000-8000-000000000005', 10005, 'Cơ sở Bình Thạnh - Sân 01', 'Bình Thạnh', 'STANDARD_MAT',
    140000),
('bcdd0000-0000-4000-8000-000000000006', 10006, 'Cơ sở Tân Bình - Sân 01', 'Tân Bình', 'WOODEN_FLOOR', 160000),
('bcdd0000-0000-4000-8000-000000000007', 10007, 'Cơ sở Gò Vấp - Sân 01', 'Gò Vấp', 'STANDARD_MAT', 110000);

-- Chỉ điền dữ liệu cho bản ghi mẫu xác định được, có quận giữ nguyên. Các hàng không xác định được do đổi tên
-- hoặc chuyển địa điểm cần được kiểm tra thủ công. Ưu tiên địa chỉ đã có và loại sân được hỗ trợ.
UPDATE courts c SET
type = CASE WHEN NULLIF(btrim(c.type), '') IS NULL THEN f.type ELSE c.type END,
address = CASE WHEN NULLIF(btrim(c.address), '') IS NULL
THEN 'Khu thể thao mô phỏng ' || f.court_code || ', ' || f.district || ', TP. Hồ Chí Minh'
    ELSE c.address END,
updated_at = CURRENT_TIMESTAMP
FROM court_metadata_fixture f
WHERE c.court_code = f.court_code AND c.name = f.name AND c.district = f.district
    AND (c.id = f.id OR (f.court_code BETWEEN 1 AND 8 AND c.type = f.type AND c.base_price = f.price))
    AND (NULLIF(btrim(c.address), '') IS NULL OR NULLIF(btrim(c.type), '') IS NULL);
COMMIT;
-- END SECTION: court-metadata

-- BEGIN SECTION: branches
-- Bộ dữ liệu chuẩn của đồ án gồm 35 cơ sở độc lập, mỗi cơ sở có sáu sân, gồm cả tám sân từ migration gốc.
-- Địa chỉ khu vực được gán cho dữ liệu mẫu, chưa xác minh địa điểm thực tế.
-- Thay các bước nạp quận và thuộc tính cũ trong luồng khởi tạo. Giữ các migration lịch sử.
-- Đối soát danh mục 50 hàng cũ bằng cách chỉ bỏ các hàng tự sinh, chưa sửa và không được tham chiếu.
BEGIN;
LOCK TABLE branches, courts IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE catalog35_branches (seq int, code text, district text, type text, price numeric, id uuid)
    ON COMMIT DROP;
ALTER TABLE catalog35_branches ADD COLUMN brand text;
ALTER TABLE catalog35_branches ADD COLUMN court_names text[];
INSERT INTO catalog35_branches (seq, code, district, type, price) VALUES
(1, 'Q1', 'Quận 1', 'STANDARD_MAT', 100000), (2, 'Q3', 'Quận 3', 'WOODEN_FLOOR', 120000),
(3, 'Q5', 'Quận 5', 'STANDARD_MAT', 130000), (4, 'Q7', 'Quận 7', 'WOODEN_FLOOR', 150000),
(5, 'BT', 'Bình Thạnh', 'STANDARD_MAT', 140000), (6, 'TB', 'Tân Bình', 'WOODEN_FLOOR', 160000),
(7, 'GV', 'Gò Vấp', 'STANDARD_MAT', 110000);
UPDATE catalog35_branches SET id = ('bcbb0000-0000-4000-8000-' || lpad(seq::text, 12, '0'))::uuid;
UPDATE catalog35_branches SET brand = CASE code WHEN 'Q1' THEN 'Phố Xanh' WHEN 'Q3' THEN 'Ánh Dương'
    WHEN 'Q5' THEN 'Thành Công' WHEN 'Q7' THEN 'Hoàng Gia' WHEN 'BT' THEN 'Hòa Bình'
    WHEN 'TB' THEN 'Thanh Xuân' WHEN 'GV' THEN 'Sao Việt' END;
UPDATE catalog35_branches SET court_names = CASE code
    WHEN 'Q1' THEN ARRAY['Phố Xanh', 'Bình Minh', 'Ngọc Lan', 'Quang Minh', 'Vườn Trúc', 'Thanh Phong']
    WHEN 'Q3' THEN ARRAY['Ánh Dương', 'Thiên Thanh', 'Ban Mai', 'Trúc Xanh', 'Thiên Hương', 'Đông Phương']
    WHEN 'Q5' THEN ARRAY['Thành Công', 'Vạn Phúc', 'Kim Long', 'An Phú', 'Bạch Dương', 'Ngân Hà']
    WHEN 'Q7' THEN ARRAY['Hoàng Gia', 'Nam Phong', 'Đại Dương', 'Minh Tâm', 'Mộc Lan', 'Bình An']
    WHEN 'BT' THEN ARRAY['Hòa Bình', 'Hưng Thịnh', 'Bảo An', 'Gia Phát', 'Hướng Dương', 'Thảo Nguyên']
    WHEN 'TB' THEN ARRAY['Thanh Xuân', 'Tân Tiến', 'Khải Hoàn', 'Lam Sơn', 'Vĩnh Phát', 'Tâm An']
    WHEN 'GV' THEN ARRAY['Sao Việt', 'Thiên Phúc', 'Hải Đăng', 'An Nhiên', 'Xuân Mai', 'Việt Thắng'] END;
CREATE TEMP TABLE catalog35_original (number int, legacy_id uuid, name text, type text, price numeric, seq int,
    id uuid) ON COMMIT DROP;
INSERT INTO catalog35_original (number, legacy_id, name, type, price, seq) VALUES
(1, 'd83b877d-f7ca-4f9a-ab70-1c60f280a9e0', 'Sân cầu lông Star City', 'WOODEN_FLOOR', 180000, 1),
(2, 'cab07c5c-2a83-4c92-8c2b-69b484b125a5', 'Green Court Arena', 'STANDARD_MAT', 220000, 2),
(3, '80a0280f-d646-481c-a710-e9f2bc82a840', 'Sky Sports Center', 'WOODEN_FLOOR', 150000, 3),
(4, '200517f6-c5cb-433f-bfd1-1401d62a9fce', 'Sân cầu lông Quận 7', 'STANDARD_MAT', 200000, 4),
(5, 'b6ef93d0-1d22-4eb4-a186-21e0d740ed47', 'Sân cầu lông Bình Thạnh', 'WOODEN_FLOOR', 160000, 5),
(6, 'c5a1bcf1-f974-45ce-942d-e2eda801abed', 'Sân cầu lông Tân Bình', 'STANDARD_MAT', 190000, 6),
(7, '16d1dff0-611c-447c-a8ce-3ec425dcc8c4', 'Sân cầu lông Thủ Đức', 'WOODEN_FLOOR', 175000, 1),
(8, '4dc9aed8-401e-4891-a643-9a243ac56604', 'Sân cầu lông Gò Vấp', 'STANDARD_MAT', 165000, 7);
-- Trên DB mới, tra UUID được migration sinh bằng toàn bộ giá trị nhận diện bản ghi mẫu gốc.
UPDATE catalog35_original f SET id = c.id FROM courts c WHERE c.court_code = f.number AND c.name = f.name
    AND (c.id = f.legacy_id OR (c.type = f.type AND c.base_price = f.price));
CREATE TEMP TABLE catalog35_protected (id uuid PRIMARY KEY) ON COMMIT DROP;
CREATE TEMP TABLE catalog35_known (id uuid PRIMARY KEY, seq int, kind int, removable boolean) ON COMMIT DROP;
CREATE TEMP TABLE catalog35_plan (id uuid PRIMARY KEY, branch_id uuid, local_number int) ON COMMIT DROP;
DO $$
DECLARE
    f record;
    original record;
    fk record;
    c courts % ROWTYPE;
    anchor courts % ROWTYPE;
    candidate uuid;
    n int;
    needed int;
    next_number int;
    reference_column name;
BEGIN
    IF EXISTS (SELECT 1 FROM catalog35_original WHERE id IS NULL) THEN
        RAISE EXCEPTION 'BLOCKED: original fixture identity changed; manual review required';
    END IF;
    -- Danh mục đã nâng cấp giữ ID chi nhánh và thông tin do quản trị viên nhập.
    IF (SELECT count(*) FROM courts) IN (35, 210) AND (SELECT count(*) FROM branches) = 35
        AND (SELECT count(DISTINCT branch_id) FROM courts) = 35 THEN
        INSERT INTO catalog35_known SELECT id, 0, 0, false FROM courts;
        INSERT INTO catalog35_plan SELECT id, branch_id, court_number FROM courts;
        RETURN;
    END IF;
    -- Kiểm tra và khóa mọi bảng tham chiếu để lệnh chèn đồng thời không phá vỡ phương án xử lý.
    FOR fk IN SELECT conrelid, conkey, confkey FROM pg_constraint
        WHERE confrelid = 'courts'::regclass AND contype = 'f' LOOP
        IF cardinality(fk.conkey) <> 1 OR cardinality(fk.confkey) <> 1 OR
            (SELECT attname FROM pg_attribute
                WHERE attrelid = 'courts'::regclass AND attnum = fk.confkey[1]) <> 'id' THEN
            RAISE EXCEPTION 'BLOCKED: unsupported court FK requires manual dependency review';
        END IF;
        EXECUTE format('LOCK TABLE %s IN SHARE ROW EXCLUSIVE MODE', fk.conrelid::regclass);
        SELECT attname INTO reference_column FROM pg_attribute
            WHERE attrelid = fk.conrelid AND attnum = fk.conkey[1];
        EXECUTE format('INSERT INTO catalog35_protected SELECT DISTINCT %I FROM %s WHERE %I IS NOT NULL ON CONFLICT DO NOTHING', reference_column, fk.conrelid::regclass, reference_column);
    END LOOP;
    FOR f IN SELECT * FROM catalog35_branches ORDER BY seq LOOP
        IF EXISTS (SELECT 1 FROM branches WHERE (id = f.id OR code = f.code) AND
            (id <> f.id OR code <> f.code OR district <> f.district
                OR address <> f.district || ', TP. Hồ Chí Minh')) THEN
            RAISE EXCEPTION 'BLOCKED: branch identifier/address conflict: %', f.code;
        END IF;
        INSERT INTO branches (id, code, name, district, address, fixture_source)
        VALUES
            (f.id, f.code, 'Chi nhánh ' || f.district, f.district, f.district || ', TP. Hồ Chí Minh',
                'coursework:35-courts-fixed-mapping')
        ON CONFLICT (id) DO NOTHING;
        next_number := 1;
        FOR original IN SELECT o.*, ct.branch_id, ct.district, ct.address FROM catalog35_original o
            JOIN courts ct ON ct.id = o.id WHERE o.seq = f.seq ORDER BY o.number LOOP
            IF (original.branch_id IS NOT NULL AND original.branch_id <> f.id)
                OR (NULLIF(btrim(original.district), '') IS NOT NULL AND original.district <> f.district)
                OR (NULLIF(btrim(original.address), '') IS NOT NULL AND original.address NOT IN
                (f.district || ', TP. Hồ Chí Minh',
                    'Khu thể thao mô phỏng ' || original.number || ', ' || f.district || ', TP. Hồ Chí Minh')) THEN
                RAISE EXCEPTION 'BLOCKED: original facility changed; manual review required: %',
                    original.number;
            END IF;
            INSERT INTO catalog35_known VALUES (original.id, f.seq, 0, false);
            INSERT INTO catalog35_plan VALUES (original.id, f.id, next_number);
            next_number := next_number + 1;
        END LOOP;
        candidate := ('bcdd0000-0000-4000-8000-' || lpad(f.seq::text, 12, '0'))::uuid;
        IF EXISTS (SELECT 1 FROM courts WHERE court_code = 10000 + f.seq AND id <> candidate) THEN
            RAISE EXCEPTION 'BLOCKED: reserved anchor court number conflict';
        END IF;
        INSERT INTO courts (id, court_code, name, type, status, base_price, district, address, branch_id,
            court_number)
        VALUES
            (candidate, 10000 + f.seq, 'Cơ sở ' || f.district || ' - Sân 01', f.type, 'AVAILABLE', f.price,
                f.district,
            f.district || ', TP. Hồ Chí Minh', f.id, 100000000 + 10000 + f.seq) ON CONFLICT (id) DO NOTHING;
        SELECT * INTO anchor FROM courts WHERE id = candidate;
        IF anchor.court_code <> 10000 + f.seq
            OR (anchor.branch_id IS NOT NULL AND anchor.branch_id <> f.id)
                OR anchor.district IS DISTINCT FROM f.district
            OR (NULLIF(btrim(anchor.address), '') IS NOT NULL AND anchor.address NOT IN
            (f.district || ', TP. Hồ Chí Minh',
                'Khu thể thao mô phỏng ' || anchor.court_code || ', ' || f.district || ', TP. Hồ Chí Minh')) THEN
            RAISE EXCEPTION 'BLOCKED: anchor facility changed; manual review required';
        END IF;
        INSERT INTO catalog35_known VALUES (candidate, f.seq, 1, false);
        INSERT INTO catalog35_plan VALUES (candidate, f.id, next_number);
        next_number := next_number + 1;
        FOR n IN 2..6 LOOP
            candidate := md5('bcm:branch:' || f.code || ':court:' || n)::uuid;
            SELECT * INTO c FROM courts WHERE id = candidate;
            IF FOUND THEN
                IF c.court_code <> 20000 + f.seq * 100 + n OR c.branch_id IS DISTINCT FROM f.id THEN
                    RAISE EXCEPTION 'BLOCKED: generated fixture identity changed';
                END IF;
                INSERT INTO catalog35_known VALUES (candidate, f.seq, 2,
                    (c.name = 'Cơ sở ' || f.district || ' - Sân ' || lpad(n::text, 2, '0')
                        OR c.name ~ ('^Sân cầu lông ' || f.brand || ' - Sân 0[1-5]$')
                        OR c.name = 'Sân cầu lông ' || f.court_names[n]) AND c.type = anchor.type
                        AND c.base_price = anchor.base_price
                    AND c.district = f.district AND c.address = f.district || ', TP. Hồ Chí Minh'
                        AND c.status = 'AVAILABLE' AND c.deleted_at IS NULL);
            END IF;
        END LOOP;
        needed := 6 - next_number;
        IF (SELECT count(*) FROM catalog35_known k WHERE k.seq = f.seq AND k.kind = 2 AND
            (NOT k.removable OR EXISTS (SELECT 1 FROM catalog35_protected p WHERE p.id = k.id))) > needed THEN
            RAISE EXCEPTION 'BLOCKED: too many protected courts in branch %; no history will be deleted',
                f.code;
        END IF;
        FOR c IN SELECT ct.* FROM courts ct JOIN catalog35_known k ON k.id = ct.id
            WHERE k.seq = f.seq AND k.kind = 2
            ORDER BY (NOT k.removable OR EXISTS (SELECT 1 FROM catalog35_protected p WHERE p.id = k.id)) DESC,
                ct.court_code LIMIT needed LOOP
            INSERT INTO catalog35_plan VALUES (c.id, f.id, next_number);
            next_number := next_number + 1;
        END LOOP;
        -- Cơ sở dữ liệu mới chỉ thêm hàng còn thiếu và không tạo lại danh mục 50 sân đã thay thế.
        FOR n IN 2..6 LOOP
            EXIT WHEN next_number > 5;
            candidate := md5('bcm:branch:' || f.code || ':court:' || n)::uuid;
            IF EXISTS (SELECT 1 FROM courts WHERE id = candidate) THEN
                CONTINUE;
            END IF;
            IF EXISTS (SELECT 1 FROM courts WHERE court_code = 20000 + f.seq * 100 + n) THEN
                RAISE EXCEPTION 'BLOCKED: reserved generated court number conflict';
            END IF;
            INSERT INTO courts (id, court_code, name, type, status, base_price, district, address, branch_id,
                court_number)
            VALUES
                (candidate, 20000 + f.seq * 100 + n,
                    'Cơ sở ' || f.district || ' - Sân ' || lpad(n::text, 2, '0'), anchor.type,
                'AVAILABLE', anchor.base_price, f.district, f.district || ', TP. Hồ Chí Minh', f.id,
                    100000000 + 20000 + f.seq * 100 + n);
            INSERT INTO catalog35_known VALUES (candidate, f.seq, 2, true);
            INSERT INTO catalog35_plan VALUES (candidate, f.id, next_number);
            next_number := next_number + 1;
        END LOOP;
    END LOOP;
    IF EXISTS (SELECT 1 FROM courts ct
        WHERE NOT EXISTS (SELECT 1 FROM catalog35_known k WHERE k.id = ct.id)) THEN
        RAISE EXCEPTION 'BLOCKED: unknown courts outside the authorized fixture catalog';
    END IF;
    IF EXISTS (SELECT 1 FROM catalog35_known k
        WHERE NOT EXISTS (SELECT 1 FROM catalog35_plan p WHERE p.id = k.id)
        AND (k.kind <> 2 OR NOT k.removable
            OR EXISTS (SELECT 1 FROM catalog35_protected d WHERE d.id = k.id))) THEN
        RAISE EXCEPTION 'BLOCKED: removal would affect protected or nonfixture courts';
    END IF;
END
$$;
-- Chốt danh sách giữ, xóa và kiểm tra mọi phụ thuộc trước khi xóa bất kỳ sân nào.
SELECT ct.id AS removed_fixture_id, ct.court_code, ct.name FROM courts ct JOIN catalog35_known k ON k.id = ct.id
WHERE NOT EXISTS (SELECT 1 FROM catalog35_plan p WHERE p.id = ct.id) ORDER BY ct.court_code;
DELETE FROM courts ct USING catalog35_known k WHERE ct.id = k.id AND k.kind = 2 AND k.removable
    AND NOT EXISTS (SELECT 1 FROM catalog35_plan p WHERE p.id = ct.id)
    AND NOT EXISTS (SELECT 1 FROM catalog35_protected d WHERE d.id = ct.id);
-- Dùng số dương tạm thời để tránh trùng trong chỉ mục duy nhất của chi nhánh khi đang cập nhật.
UPDATE courts ct SET branch_id = p.branch_id, court_number = 100000000 + ct.court_code
FROM catalog35_plan p WHERE p.id = ct.id
    AND (ct.branch_id IS DISTINCT FROM p.branch_id OR ct.court_number IS DISTINCT FROM p.local_number);
UPDATE courts ct SET court_number = p.local_number, district = b.district,
    address = b.district || ', TP. Hồ Chí Minh', updated_at = CURRENT_TIMESTAMP
FROM catalog35_plan p JOIN catalog35_branches b ON b.id = p.branch_id
WHERE ct.id = p.id AND (ct.court_number IS DISTINCT FROM p.local_number
    OR ct.district IS DISTINCT FROM b.district
    OR ct.address IS DISTINCT FROM b.district || ', TP. Hồ Chí Minh');
DO $$
BEGIN
    IF (SELECT count(*) FROM courts) NOT IN (35, 210) OR (SELECT count(*) FROM branches) NOT IN (7, 35)
        OR EXISTS (SELECT 1 FROM courts WHERE branch_id IS NULL)
        OR EXISTS (SELECT branch_id FROM courts GROUP BY branch_id HAVING count(*) <> CASE
            WHEN (SELECT count(*) FROM courts) = 210 THEN 6 WHEN (SELECT count(*) FROM branches) = 35 THEN 1
            ELSE 5 END)
        OR EXISTS (SELECT 1 FROM courts WHERE status <> 'AVAILABLE' OR deleted_at IS NOT NULL) THEN
        RAISE EXCEPTION 'BLOCKED: expected the known 35-court catalog before independent branch migration';
    END IF;
END
$$;
-- Chuẩn hóa tên hiển thị của dữ liệu mẫu. Có thể chạy riêng khối DO này
-- trên danh mục hiện có. Khối này chỉ đổi tên, không đối soát, chuyển hoặc xóa sân.
-- Tên cơ sở chỉ là nhãn cho đồ án, không xác nhận cơ sở có thật.
DO $fixture_names$
DECLARE
    f record;
    n integer;
    fixture_id uuid;
    renamed integer;
    total_renamed integer := 0;
BEGIN
    FOR f IN SELECT * FROM (VALUES
        (1, 'Q1', 'Quận 1', 'Phố Xanh',
            ARRAY['Phố Xanh', 'Bình Minh', 'Ngọc Lan', 'Quang Minh', 'Vườn Trúc', 'Thanh Phong']),
        (2, 'Q3', 'Quận 3', 'Ánh Dương',
            ARRAY['Ánh Dương', 'Thiên Thanh', 'Ban Mai', 'Trúc Xanh', 'Thiên Hương', 'Đông Phương']),
        (3, 'Q5', 'Quận 5', 'Thành Công',
            ARRAY['Thành Công', 'Vạn Phúc', 'Kim Long', 'An Phú', 'Bạch Dương', 'Ngân Hà']),
        (4, 'Q7', 'Quận 7', 'Hoàng Gia',
            ARRAY['Hoàng Gia', 'Nam Phong', 'Đại Dương', 'Minh Tâm', 'Mộc Lan', 'Bình An']),
        (5, 'BT', 'Bình Thạnh', 'Hòa Bình',
            ARRAY['Hòa Bình', 'Hưng Thịnh', 'Bảo An', 'Gia Phát', 'Hướng Dương', 'Thảo Nguyên']),
        (6, 'TB', 'Tân Bình', 'Thanh Xuân',
            ARRAY['Thanh Xuân', 'Tân Tiến', 'Khải Hoàn', 'Lam Sơn', 'Vĩnh Phát', 'Tâm An']),
        (7, 'GV', 'Gò Vấp', 'Sao Việt',
            ARRAY['Sao Việt', 'Thiên Phúc', 'Hải Đăng', 'An Nhiên', 'Xuân Mai', 'Việt Thắng'])
    ) AS fixture(seq, code, district, brand, court_names) LOOP
        FOR n IN 1..6 LOOP
            fixture_id := CASE
                WHEN n = 1 THEN ('bcdd0000-0000-4000-8000-' || lpad(f.seq::text, 12, '0'))::uuid
                ELSE md5('bcm:branch:' || f.code || ':court:' || n)::uuid
            END;
            UPDATE courts SET name = 'Sân cầu lông ' || f.court_names[n]
            WHERE id = fixture_id AND court_code = CASE WHEN n = 1 THEN 10000 + f.seq
                ELSE 20000 + f.seq * 100 + n END
                AND (name IN ('Cơ sở ' || f.district || ' - Sân ' || lpad(n::text, 2, '0'),
                    'Cơ sở ' || f.district || ' - Sân ' || lpad(n::text, 2, '0'))
                OR name ~ ('^Sân cầu lông ' || f.brand || ' - Sân 0[1-5]$'));
            GET DIAGNOSTICS renamed = ROW_COUNT;
            total_renamed := total_renamed + renamed;
        END LOOP;
    END LOOP;
    RAISE NOTICE 'Normalized % known fixture court names; all other fields and admin names preserved',
        total_renamed;
END
$fixture_names$;
-- Independent branch migration: Tách các chi nhánh độc lập, giữ mọi sân và lịch sử đặt sân, thanh toán.
-- Dùng lại bảy ID chi nhánh cũ cho sân đầu tiên của mỗi chi nhánh, thêm đúng 28 chi nhánh.
DO $independent_branches$
DECLARE
    item record;
BEGIN
    LOCK TABLE branches, courts IN SHARE ROW EXCLUSIVE MODE;
    IF (SELECT count(*) FROM courts) = 210 AND (SELECT count(*) FROM branches) = 35
        AND NOT EXISTS (SELECT branch_id FROM courts GROUP BY branch_id HAVING count(*) <> 6) THEN
        RETURN;
    END IF;
    IF (SELECT count(*) FROM courts) <> 35 OR EXISTS (SELECT 1 FROM courts WHERE branch_id IS NULL) THEN
        RAISE EXCEPTION 'BLOCKED: independent branches require the verified 35-court catalog';
    END IF;
    CREATE TEMP TABLE independent_branch_plan (court_id uuid PRIMARY KEY, branch_id uuid UNIQUE) ON COMMIT DROP;
    INSERT INTO independent_branch_plan
    SELECT id, CASE WHEN id = first_value(id) OVER (PARTITION BY branch_id
        ORDER BY court_code, id) THEN branch_id
        ELSE md5('bcm:independent-branch:' || id)::uuid END FROM courts;
    FOR item IN SELECT c.*, p.branch_id target_branch FROM courts c JOIN independent_branch_plan p
        ON p.court_id = c.id LOOP
        IF EXISTS (SELECT 1 FROM branches
            WHERE code = 'COURT-' || item.court_code AND id <> item.target_branch) THEN
            RAISE EXCEPTION 'BLOCKED: independent branch code conflict for court %', item.court_code;
        END IF;
        INSERT INTO branches (id, code, name, district, address, fixture_source)
        VALUES
            (item.target_branch, 'COURT-' || item.court_code, item.name, item.district, item.address,
            'coursework:independent:' || item.id) ON CONFLICT (id) DO NOTHING;
        UPDATE branches SET name = item.name, fixture_source = 'coursework:independent:' || item.id
        WHERE id = item.target_branch AND fixture_source LIKE 'coursework:%'
            AND fixture_source NOT LIKE 'coursework:independent:%';
    END LOOP;
    UPDATE courts c SET branch_id = p.branch_id, court_number = 100000000 + c.court_code
    FROM independent_branch_plan p
        WHERE p.court_id = c.id AND (c.branch_id <> p.branch_id OR c.court_number <> 1);
    UPDATE courts SET court_number = 1 WHERE court_number <> 1;
    IF (SELECT count(*) FROM branches) <> 35 OR (SELECT count(DISTINCT branch_id) FROM courts) <> 35
        OR EXISTS (SELECT branch_id FROM courts GROUP BY branch_id HAVING count(*) <> 1) THEN
        RAISE EXCEPTION 'BLOCKED: expected exactly 35 independent branches with one court each';
    END IF;
END
$independent_branches$;
-- Dữ liệu mặt sân của đồ án gồm sáu sân có thể đặt riêng tại mỗi cơ sở.
-- Giữ ID sân cũ cho sân số 01 và kế thừa giá, địa chỉ.
DO $venue_surfaces$
DECLARE
    venue record;
    n integer;
    surface_id uuid;
    surface_number integer;
BEGIN
    LOCK TABLE branches, courts IN SHARE ROW EXCLUSIVE MODE;
    IF (SELECT count(*) FROM branches) <> 35 OR (SELECT count(*) FROM courts) NOT IN (35, 210) THEN
        RAISE EXCEPTION 'BLOCKED: expected the verified 35-venue catalog';
    END IF;
    FOR venue IN SELECT c.* FROM courts c WHERE court_number = 1 ORDER BY court_code LOOP
        FOR n IN 2..6 LOOP
            surface_id := md5('bcm:venue-surface:' || venue.id || ':' || n)::uuid;
            surface_number := 1000000 + venue.court_code * 10 + n;
            IF EXISTS (SELECT 1 FROM courts WHERE (id = surface_id OR court_code = surface_number OR
                (branch_id = venue.branch_id AND court_number = n)) AND
                (id <> surface_id OR court_code <> surface_number OR branch_id <> venue.branch_id
                    OR court_number <> n)) THEN
                RAISE EXCEPTION 'BLOCKED: playing surface identity conflict';
            END IF;
            INSERT INTO courts (id, court_code, name, type, status, base_price, district, address, branch_id,
                court_number)
            VALUES
                (surface_id, surface_number, venue.name || ' · Sân ' || lpad(n::text, 2, '0'), venue.type,
                    'AVAILABLE',
                venue.base_price, venue.district, venue.address, venue.branch_id, n)
                    ON CONFLICT (id) DO NOTHING;
        END LOOP;
    END LOOP;
    IF (SELECT count(*) FROM courts) <> 210
        OR EXISTS (SELECT branch_id FROM courts GROUP BY branch_id HAVING count(*) <> 6) THEN
        RAISE EXCEPTION 'BLOCKED: expected 35 venues with six playing surfaces each';
    END IF;
END
$venue_surfaces$;
DO $local_number_range$
BEGIN
    IF EXISTS (SELECT branch_id FROM courts GROUP BY branch_id
        HAVING array_agg(court_number ORDER BY court_number) <> ARRAY[1, 2, 3, 4, 5, 6]) THEN
        RAISE EXCEPTION 'BLOCKED: each branch must have persisted court numbers 1..6';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
        WHERE conrelid = 'courts'::regclass AND conname = 'chk_court_number_range') THEN
        ALTER TABLE courts ADD CONSTRAINT chk_court_number_range CHECK (court_number > 0);
    END IF;
END
$local_number_range$;
COMMIT;
-- END SECTION: branches
