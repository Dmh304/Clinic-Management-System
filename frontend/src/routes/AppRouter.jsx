// Mạnh Hùng - HE200743
// Định nghĩa toàn bộ cấu trúc định tuyến (routing) của ứng dụng.
// Phân chia route theo nhóm: công khai (trang chủ, blog), xác thực (login, register),
// và các route bảo vệ theo vai trò (PATIENT, DOCTOR, RECEPTIONIST, LAB_TECHNICIAN,
// PHARMACIST, MANAGER, ADMIN). Route không tồn tại sẽ redirect về trang chủ.
import { lazy, Suspense } from 'react'
import { Routes, Route, Navigate } from 'react-router-dom'
import { Spin } from 'antd'
import ProtectedRoute from './ProtectedRoute'
import HomePage from '../pages/HomePage'
import Header from '../components/layout/Header'
import ReceptionistLayout from '../components/layout/ReceptionistLayout'
import DoctorLayout from '../components/layout/DoctorLayout'
import ManagerLayout from '../components/layout/ManagerLayout'
import LabTechnicianLayout from '../components/layout/LabTechnicianLayout'
import AdminLayout from '../components/layout/AdminLayout'

// Mỗi trang là một gói JS riêng, chỉ tải khi người dùng mở trang đó

// Public pages
const BlogListPage = lazy(() => import('../pages/BlogListPage'))
const BlogDetailPage = lazy(() => import('../pages/BlogDetailPage'))
const DoctorDetailPage = lazy(() => import('../pages/DoctorDetailPage'))
const PromotionsListPage = lazy(() => import('../pages/PromotionsListPage'))
const PromotionsDetailPage = lazy(() => import('../pages/PromotionsDetailPage'))
const UnsubscribePage = lazy(() => import('../pages/UnsubscribePage'))
const LoginPage = lazy(() => import('../pages/auth/LoginPage'))
const RegisterPage = lazy(() => import('../pages/auth/RegisterPage'))
const ForgotPasswordPage = lazy(() => import('../pages/auth/ForgotPasswordPage'))
const ResetPasswordPage = lazy(() => import('../pages/auth/ResetPasswordPage'))
const VerifyEmailPage = lazy(() => import('../pages/auth/VerifyEmailPage'))

// Layout

// Shared pages
const ProfilePage = lazy(() => import('../pages/shared/ProfilePage'))
const ChangePasswordPage = lazy(() => import('../pages/shared/ChangePasswordPage'))

// Role-specific pages
const PatientDashboard = lazy(() => import('../pages/patient/PatientDashboard'))
const BookingPage = lazy(() => import('../pages/patient/BookingPage'))
const MedicalHistoryPage = lazy(() => import('../pages/patient/MedicalHistoryPage'))
const PrescriptionViewPage = lazy(() => import('../pages/patient/PrescriptionViewPage'))
const ServicePackagesPage = lazy(() => import('../pages/patient/ServicePackagesPage'))
const ServiceDetailPage = lazy(() => import('../pages/patient/ServiceDetailPage'))
const MySubscriptionsPage = lazy(() => import('../pages/patient/MySubscriptionsPage'))
const BookCareSessionPage = lazy(() => import('../pages/patient/BookCareSessionPage'))
const MyCareSessionsPage = lazy(() => import('../pages/patient/MyCareSessionsPage'))
const MyAppointmentsPage = lazy(() => import('../pages/patient/MyAppointmentsPage'))
const PatientLabResults = lazy(() => import('../pages/patient/PatientLabResults'))
const MyInvoicesPage = lazy(() => import('../pages/patient/MyInvoicesPage'))
const OrderGlassesPage = lazy(() => import('../pages/patient/OrderGlassesPage'))
const FeedbackPage = lazy(() => import('../pages/patient/FeedbackPage'))

const DoctorDashboard = lazy(() => import('../pages/doctor/DoctorDashboard'))
const EMRPage = lazy(() => import('../pages/doctor/EMRPage'))
const PrescriptionPage = lazy(() => import('../pages/doctor/PrescriptionPage'))
const LabOrderPage = lazy(() => import('../pages/doctor/LabOrderPage'))

const AppointmentManagementPage = lazy(() => import('../pages/receptionist/AppointmentManagementPage'))
const WalkInRegistrationPage = lazy(() => import('../pages/receptionist/WalkInRegistrationPage'))
const WalkInAppointmentPage = lazy(() => import('../pages/receptionist/WalkInAppointmentPage'))
const InvoicePage = lazy(() => import('../pages/receptionist/InvoicePage'))
const ReconciliationPage = lazy(() => import('../pages/receptionist/ReconciliationPage'))
const DailySchedulePage = lazy(() => import('../pages/receptionist/DailySchedulePage'))
const CheckoutCareSessionPage = lazy(() => import('../pages/receptionist/CheckoutCareSessionPage'))
const ServiceRegistrationsPage = lazy(() => import('../pages/receptionist/ServiceRegistrationsPage'))
const NotificationsPage = lazy(() => import('../pages/receptionist/NotificationsPage'))
const ReceptionistOrderPage = lazy(() => import('../pages/receptionist/ReceptionistOrderPage'))
const SupportDashboardPage = lazy(() => import('../pages/receptionist/SupportDashboardPage'))

const CareQueuePage = lazy(() => import('../pages/nurse/CareQueuePage'))
const DeliverCareSessionPage = lazy(() => import('../pages/nurse/DeliverCareSessionPage'))

const LabQueuePage = lazy(() => import('../pages/lab/LabQueuePage'))
const LabResultEntryPage = lazy(() => import('../pages/lab/LabResultEntryPage'))
const EyeglassOrderDetail = lazy(() => import('../pages/lab/EyeglassOrderDetail'))
const EyeglassOrderQueue = lazy(() => import('../pages/lab/EyeglassOrderQueue'))

const DispensingPage = lazy(() => import('../pages/pharmacy/DispensingPage'))
const PharmacyInvoicePage = lazy(() => import('../pages/pharmacy/PharmacyInvoicePage'))
const PharmacyNotificationsPage = lazy(() => import('../pages/pharmacy/PharmacyNotificationsPage'))

const ManagerDashboard = lazy(() => import('../pages/manager/ManagerDashboard'))
const RevenueReportPage = lazy(() => import('../pages/manager/RevenueReportPage'))
const StaffPerformancePage = lazy(() => import('../pages/manager/StaffPerformancePage'))
const PatientStatisticsPage = lazy(() => import('../pages/manager/PatientStatisticsPage'))
const FeedbackReportPage = lazy(() => import('../pages/manager/FeedbackReportPage'))
const PayrollPage = lazy(() => import('../pages/manager/PayrollPage'))
const ManageServicePackagesPage = lazy(() => import('../pages/manager/ManageServicePackagesPage'))
const ManageBlogPage = lazy(() => import('../pages/manager/ManageBlogPage'))
const ManageDoctorsPage = lazy(() => import('../pages/manager/ManageDoctorsPage'))
const ManageDiscountCampaignsPage = lazy(() => import('../pages/manager/ManageDiscountCampaignsPage'))
const AssignNursePage = lazy(() => import('../pages/manager/AssignNursePage'))
const ReassignAppointmentPage = lazy(() => import('../pages/manager/ReassignAppointmentPage'))
const ReassignAppointmentDetailPage = lazy(() => import('../pages/manager/ReassignAppointmentDetailPage'))
const RoomManagementPage = lazy(() => import('../pages/manager/RoomManagementPage'))
const RoomRosterPage = lazy(() => import('../pages/manager/RoomRosterPage'))

const AdminDashboardPage = lazy(() => import('../pages/admin/AdminDashboardPage'))
const UserManagementPage = lazy(() => import('../pages/admin/UserManagementPage'))
const PatientAccountPage = lazy(() => import('../pages/admin/PatientAccountPage'))
const SystemConfigPage = lazy(() => import('../pages/admin/SystemConfigPage'))
const AuditLogPage = lazy(() => import('../pages/admin/AuditLogPage'))

// Bọc nội dung trang với Header để các trang công khai hiển thị thanh điều hướng
function WithHeader({ children }) {
  return (
    <>
      <Header />
      {children}
    </>
  )
}

// Hiển thị trang lỗi 403 khi người dùng không có quyền truy cập vào trang đó
function UnauthorizedPage() {
  return (
    <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', background: '#f8fafc' }}>
      <div style={{ textAlign: 'center' }}>
        <h1 style={{ fontSize: 48, fontWeight: 800, color: '#dc2626', margin: '0 0 8px' }}>403</h1>
        <p style={{ color: '#6b7280', fontSize: 15 }}>Bạn không có quyền truy cập trang này.</p>
      </div>
    </div>
  )
}

export default function AppRouter() {
  return (
    <Suspense fallback={<div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center' }}><Spin size="large" /></div>}>
    <Routes>
      {/* ── Public — có Header ── */}
      <Route path="/" element={<WithHeader><HomePage /></WithHeader>} />
      <Route path="/blogs" element={<WithHeader><BlogListPage /></WithHeader>} />
      <Route path="/blogs/:id" element={<WithHeader><BlogDetailPage /></WithHeader>} />
      <Route path="/doctors/:id" element={<WithHeader><DoctorDetailPage /></WithHeader>} />
      <Route path="/promotions" element={<WithHeader><PromotionsListPage /></WithHeader>} />
      <Route path="/promotions/:id" element={<WithHeader><PromotionsDetailPage /></WithHeader>} />
      <Route path="/unsubscribe" element={<WithHeader><UnsubscribePage /></WithHeader>} />
      {/* Trang dịch vụ — mọi người đều xem được (chỉ PATIENT/RECEPTIONIST mới đăng ký được) */}
      <Route path="/services" element={<WithHeader><ServicePackagesPage /></WithHeader>} />
      <Route path="/services/:id" element={<WithHeader><ServiceDetailPage /></WithHeader>} />

      {/* ── Auth pages — không có Header ── */}
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route path="/verify-email" element={<VerifyEmailPage />} />

      {/* ── Utility ── */}
      <Route path="/unauthorized" element={<UnauthorizedPage />} />

      {/* ── Shared (all authenticated users) ── */}
      <Route element={<ProtectedRoute allowedRoles={['PATIENT', 'DOCTOR', 'RECEPTIONIST', 'LAB_TECHNICIAN', 'PHARMACIST', 'MANAGER', 'ADMIN', 'NURSE']} />}>
        <Route path="/profile" element={<WithHeader><ProfilePage /></WithHeader>} />
        <Route path="/change-password" element={<WithHeader><ChangePasswordPage /></WithHeader>} />
      </Route>

      {/* ── Patient ── */}
      <Route element={<ProtectedRoute allowedRoles={['PATIENT']} />}>
        <Route path="/patient/dashboard" element={<PatientDashboard />} />
        <Route path="/patient/booking" element={<BookingPage />} />
        <Route path="/patient/history" element={<MedicalHistoryPage />} />
        <Route path="/patient/lab-results" element={<PatientLabResults />} />
        <Route path="/patient/prescription" element={<WithHeader><PrescriptionViewPage /></WithHeader>} />
        <Route path="/patient/subscriptions" element={<WithHeader><MySubscriptionsPage /></WithHeader>} />
        <Route path="/patient/subscriptions/:subscriptionId/sessions" element={<WithHeader><MyCareSessionsPage /></WithHeader>} />
        <Route path="/patient/book-session" element={<WithHeader><BookCareSessionPage /></WithHeader>} />
        <Route path="/patient/care-sessions" element={<WithHeader><MyCareSessionsPage /></WithHeader>} />
        <Route path="/patient/appointments" element={<WithHeader><MyAppointmentsPage /></WithHeader>} />
        <Route path="/patient/invoices" element={<WithHeader><MyInvoicesPage /></WithHeader>} />
        <Route path="/patient/order-glasses/:prescriptionId" element={<WithHeader><OrderGlassesPage /></WithHeader>} />
        <Route path="/patient/feedback" element={<WithHeader><FeedbackPage /></WithHeader>} />
      </Route>

      {/* ── Doctor ── */}
      <Route element={<ProtectedRoute allowedRoles={['DOCTOR']} />}>
        <Route element={<DoctorLayout />}>
          <Route path="/doctor/dashboard" element={<DoctorDashboard />} />
          <Route path="/doctor/emr" element={<EMRPage />} />
          <Route path="/doctor/prescription" element={<PrescriptionPage />} />
          <Route path="/doctor/lab-order" element={<LabOrderPage />} />
        </Route>
      </Route>

      {/* ── Receptionist ── */}
      <Route element={<ProtectedRoute allowedRoles={['RECEPTIONIST']} />}>
        <Route element={<ReceptionistLayout />}>
          <Route path="/receptionist/appointments" element={<AppointmentManagementPage />} />
          <Route path="/receptionist/walk-in-appointment" element={<WalkInAppointmentPage />} />
          <Route path="/receptionist/walk-in" element={<WalkInRegistrationPage />} />
          <Route path="/receptionist/invoice" element={<InvoicePage />} />
          <Route path="/receptionist/reconciliation" element={<ReconciliationPage />} />
          <Route path="/receptionist/notifications" element={<NotificationsPage />} />
          <Route path="/receptionist/checkout-care-sessions" element={<CheckoutCareSessionPage />} />
          <Route path="/receptionist/service-registrations" element={<ServiceRegistrationsPage />} />
          <Route path="/receptionist/eyeglass-orders" element={<ReceptionistOrderPage />} />
          <Route path="/receptionist/order-glasses/:prescriptionId" element={<OrderGlassesPage />} />
          <Route path="/receptionist/support" element={<SupportDashboardPage />} />
        </Route>
      </Route>

      {/* ── Nurse ── */}
      <Route element={<ProtectedRoute allowedRoles={['NURSE']} />}>
        <Route path="/nurse/queue" element={<WithHeader><CareQueuePage /></WithHeader>} />
        <Route path="/nurse/deliver/:id" element={<WithHeader><DeliverCareSessionPage /></WithHeader>} />
      </Route>

      {/* ── Lab ── */}
      <Route element={<ProtectedRoute allowedRoles={['LAB_TECHNICIAN']} />}>
      <Route element={<LabTechnicianLayout />}>
        <Route path="/lab/queue" element={<LabQueuePage />} />
        <Route path="/lab/result-entry" element={<LabResultEntryPage />} />
        <Route path="/lab/eyeglass-queue" element={<EyeglassOrderQueue/>}/>
        <Route path="/lab/eyeglass-detail" element={<EyeglassOrderDetail/> }/>
        </Route>
      </Route>

      {/* ── Pharmacy ── */}
      <Route element={<ProtectedRoute allowedRoles={['PHARMACIST']} />}>
        <Route path="/pharmacy/dispensing" element={<WithHeader><DispensingPage /></WithHeader>} />
        <Route path="/pharmacy/invoice" element={<WithHeader><PharmacyInvoicePage /></WithHeader>} />
        <Route path="/pharmacy/notifications" element={<WithHeader><PharmacyNotificationsPage /></WithHeader>} />
      </Route>

      {/* ── Manager ── */}
      <Route element={<ProtectedRoute allowedRoles={['MANAGER']} />}>
        <Route element={<ManagerLayout />}>
          <Route path="/manager/dashboard" element={<ManagerDashboard />} />
          <Route path="/manager/revenue" element={<RevenueReportPage />} />
          <Route path="/manager/staff" element={<StaffPerformancePage />} />
          <Route path="/manager/patient-statistics" element={<PatientStatisticsPage />} />
          <Route path="/manager/feedback-report" element={<FeedbackReportPage />} />
          <Route path="/manager/payroll" element={<PayrollPage />} />
          <Route path="/manager/service-packages" element={<ManageServicePackagesPage />} />
          <Route path="/manager/blogs" element={<ManageBlogPage />} />
          <Route path="/manager/doctors" element={<ManageDoctorsPage />} />
          <Route path="/manager/discount-campaigns" element={<ManageDiscountCampaignsPage />} />
          <Route path="/manager/assign-nurse" element={<AssignNursePage />} />
          <Route path="/manager/reassign-appointment" element={<ReassignAppointmentPage />} />
          <Route path="/manager/reassign-appointment/:appointmentId" element={<ReassignAppointmentDetailPage />} />
          <Route path="/manager/daily-schedule" element={<DailySchedulePage />} />
          <Route path="/manager/rooms" element={<RoomManagementPage />} />
          <Route path="/manager/room-roster" element={<RoomRosterPage />} />
        </Route>
      </Route>

      {/* ── Admin ── */}
      <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
        <Route element={<AdminLayout />}>
          <Route path="/admin/dashboard" element={<AdminDashboardPage />} />
          <Route path="/admin/users" element={<UserManagementPage />} />
          <Route path="/admin/patients" element={<PatientAccountPage />} />
          <Route path="/admin/config" element={<SystemConfigPage />} />
          <Route path="/admin/audit" element={<AuditLogPage />} />
        </Route>
      </Route>

      {/* ── Fallback: về trang chủ ── */}
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
    </Suspense>
  )
}
