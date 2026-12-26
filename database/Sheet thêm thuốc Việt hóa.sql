/* =================================================================================
   TỔNG HỢP SCRIPT: VIỆT HÓA DẠNG BÀO CHẾ (DOSAGE_FORM) VÀ THÊM THUỐC BỔ MẮT MỚI
   ================================================================================= */

-- BƯỚC 1: Xóa bỏ ràng buộc (CHECK constraint) cũ chỉ hỗ trợ tiếng Anh
ALTER TABLE medicines DROP CONSTRAINT CK_medicines_dosage_form;
GO

-- BƯỚC 2: Thêm lại ràng buộc mới, hỗ trợ song song cả tiếng Việt chuẩn và tiếng Anh
ALTER TABLE medicines ADD CONSTRAINT CK_medicines_dosage_form 
CHECK (dosage_form IN (
    N'Viên nén', N'Viên nang', N'Viên nang mềm', N'Viên nhai', N'Dung dịch', 
    N'Thuốc nhỏ', N'Thuốc tiêm', N'Thuốc mỡ', N'Khác', 
    'TABLET', 'CAPSULE', 'LIQUID', 'DROP', 'INJECTION', 'OINTMENT', 'OTHER'
));
GO

-- BƯỚC 3: Cập nhật (Việt hóa) toàn bộ dữ liệu thuốc đã có sẵn trong Database
UPDATE medicines SET dosage_form = N'Thuốc nhỏ' WHERE dosage_form = 'DROP';
UPDATE medicines SET dosage_form = N'Viên nén'  WHERE dosage_form = 'TABLET';
UPDATE medicines SET dosage_form = N'Viên nang' WHERE dosage_form = 'CAPSULE';
UPDATE medicines SET dosage_form = N'Dung dịch' WHERE dosage_form = 'LIQUID';
UPDATE medicines SET dosage_form = N'Thuốc tiêm' WHERE dosage_form = 'INJECTION';
UPDATE medicines SET dosage_form = N'Thuốc mỡ'  WHERE dosage_form = 'OINTMENT';
UPDATE medicines SET dosage_form = N'Khác'      WHERE dosage_form = 'OTHER';
GO

-- BƯỚC 4: Bổ sung 8 loại thực phẩm chức năng / thuốc bổ mắt mới (dựa theo thực tế)
INSERT INTO medicines (name, dosage_form, unit, unit_price, created_at, updated_at) VALUES 
(N'Viên uống hỗ trợ tăng cường thị lực, cải thiện khô mắt SkillMax', N'Viên nang mềm', N'Hộp', 704000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên Sáng Mắt Hải Thượng Vương', N'Viên nang', N'Hộp', 144000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên uống Lutein Nature''s Bounty', N'Viên nang mềm', N'Hộp', 256000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên uống hỗ trợ cải thiện thị lực Blue Berry Plus', N'Viên nén', N'Hộp', 425000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên uống tăng cường thị lực Vitatree', N'Viên nang mềm', N'Hộp', 616000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên nhai tăng cường thị lực cho bé Doppelherz Aktiv Kinder Visio', N'Viên nhai', N'Hộp', 428000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên uống Sante Lutax 15+ Vitamin & Mineral', N'Viên nang mềm', N'Hộp', 550000, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
(N'Viên uống Blackmores Omega Double High Strength Fish Oil', N'Viên nang mềm', N'Hộp', 642600, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
GO

-- BƯỚC 5: (Lưu ý cho Team Code)
-- Đã cập nhật file `ecms_schema.sql` (ràng buộc mới) và `ecms_data_seed.sql` (việt hoá seed)
-- trong source code backend để các lần deploy mới không bị lỗi mất tiếng Việt.
