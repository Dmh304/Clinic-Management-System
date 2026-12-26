-- ============================================================================
-- Thêm unique index chống đặt trùng lịch cho database đã có dữ liệu.
-- Database tạo mới từ ecms_schema.sql đã có sẵn index này.
--
-- Chạy: sqlcmd -S localhost,1433 -U sa -P <mật khẩu> -d ecms_db -I -i migration_unique_doctor_slot.sql
-- An toàn khi chạy lại nhiều lần. Nếu dữ liệu đang có lịch trùng, script liệt kê các lịch đó
-- và dừng; hủy hoặc đổi giờ lịch trùng rồi chạy lại.
-- ============================================================================

USE ecms_db;
GO

IF EXISTS (SELECT 1 FROM sys.indexes
           WHERE name = 'UQ_appointments_doctor_slot' AND object_id = OBJECT_ID('appointments'))
    PRINT N'Index đã tồn tại — bỏ qua';
ELSE IF EXISTS (SELECT 1 FROM appointments
                WHERE doctor_id IS NOT NULL AND type = 'ONLINE' AND status <> 'CANCELLED'
                GROUP BY doctor_id, appointment_time HAVING COUNT(*) > 1)
BEGIN
    SELECT a.id, a.doctor_id, a.appointment_time, a.patient_id, a.status
    FROM appointments a
    JOIN (SELECT doctor_id, appointment_time FROM appointments
          WHERE doctor_id IS NOT NULL AND type = 'ONLINE' AND status <> 'CANCELLED'
          GROUP BY doctor_id, appointment_time HAVING COUNT(*) > 1) d
      ON d.doctor_id = a.doctor_id AND d.appointment_time = a.appointment_time
    WHERE a.type = 'ONLINE' AND a.status <> 'CANCELLED'
    ORDER BY a.doctor_id, a.appointment_time;
    RAISERROR(N'Còn lịch hẹn trùng khung giờ, chưa tạo được index.', 16, 1);
END
ELSE
BEGIN
    CREATE UNIQUE INDEX UQ_appointments_doctor_slot
        ON appointments (doctor_id, appointment_time)
        WHERE doctor_id IS NOT NULL AND type = 'ONLINE' AND status <> 'CANCELLED';
    PRINT N'Đã tạo index UQ_appointments_doctor_slot';
END
GO
