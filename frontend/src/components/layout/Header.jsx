//Author: DucTKH - HE204463
//Created: 2026-06-01
//Last Update: 2026-07-21
// Component Layout Header chứa thanh điều hướng chính (Navbar) của ứng dụng.
// Đã cấu hình hiển thị theo vai trò người dùng (Bệnh nhân, Lễ tân, Bác sĩ...).
import { useState, useRef, useEffect } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useSelector, useDispatch } from 'react-redux'
import { logout } from '../../store/slices/authSlice'
import { clinicServiceService } from '../../services/clinicServiceService'
import { discountService } from '../../services/discountService'
import NotificationBell from './NotificationBell'
import HotlineZaloWidget from '../HotlineZaloWidget'
import logoImg from '../../assets/ECMS_Logo.webp'

// Danh mục dịch vụ trong mega-dropdown được nhóm theo service_type (CLINICAL/CARE)
// để đồng bộ với dữ liệu thật trong DB — tránh lệch với trang /services và trang chủ.
const SERVICE_GROUPS = [
  { type: 'CLINICAL', name: 'Dịch vụ khám lâm sàng', to: '/services' },
  { type: 'CARE', name: 'Dịch vụ chăm sóc mắt', to: '/services' },
]

const PROTECTED_GUEST_ROUTES = {
  'Đặt lịch': '/patient/booking',
}

// Các trang quản lý của Manager — gom vào dropdown tài khoản vì hiện chưa có
// dashboard tổng hợp, để Manager không phải gõ URL từng trang. (Icon dùng chung
// kiểu "ô quản lý" cho gọn.)
const MGR_ICON = (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <rect x="3" y="3" width="7" height="7" /><rect x="14" y="3" width="7" height="7" />
    <rect x="14" y="14" width="7" height="7" /><rect x="3" y="14" width="7" height="7" />
  </svg>
)
const MANAGER_LINKS = [
  { label: 'Dashboard vận hành', to: '/manager/dashboard' },
  { label: 'Báo cáo doanh thu', to: '/manager/revenue' },
  { label: 'Thống kê bệnh nhân', to: '/manager/patient-statistics' },
  { label: 'Hiệu suất nhân viên', to: '/manager/staff' },
  { label: 'Báo cáo đánh giá', to: '/manager/feedback-report' },
  { label: 'Bảng lương', to: '/manager/payroll' },
  { label: 'Lịch khám', to: '/manager/daily-schedule' },
  { label: 'Quản lý gói dịch vụ', to: '/manager/service-packages' },
  { label: 'Quản lý bác sĩ', to: '/manager/doctors' },
  { label: 'Chương trình giảm giá', to: '/manager/discount-campaigns' },
  { label: 'Phân công điều dưỡng', to: '/manager/assign-nurse' },
  { label: 'Chuyển lịch hẹn', to: '/manager/reassign-appointment' },
  { label: 'Quản lý phòng', to: '/manager/rooms' },
  { label: 'Phân công trực phòng', to: '/manager/room-roster' }
].map(x => ({ ...x, icon: MGR_ICON }))

const PUBLIC_LINKS = [
  { label: 'Trang chủ', to: '/' },
  { label: 'Khuyến mãi', to: '/promotions' },
  { label: 'Blog', to: '/blogs' },
  { label: 'Hỗ trợ', to: '/support' },
]

const PROMO_DISMISS_KEY = 'ecms_dismissed_promo_id'

// Banner mỏng phía trên header hiện chương trình khuyến mãi hàng đầu đang hoạt động
// (phần tử đầu tiên trả về từ /active, API đã sắp theo createdAt DESC). Bấm ✕ lưu id
// chương trình đã đóng vào localStorage — không hiện lại chương trình ĐÓ nữa (kể cả sau khi
// tải lại trang), nhưng vẫn hiện khi có chương trình MỚI khác lên hoạt động.
function PromoBanner() {
  const [campaign, setCampaign] = useState(null)
  const [dismissed, setDismissed] = useState(false)

  useEffect(() => {
    discountService.getActive()
      .then(res => {
        const top = (res.data || [])[0] || null
        setCampaign(top)
        setDismissed(top ? localStorage.getItem(PROMO_DISMISS_KEY) === String(top.id) : false)
      })
      .catch(() => {})
  }, [])

  const handleDismiss = () => {
    if (campaign) localStorage.setItem(PROMO_DISMISS_KEY, String(campaign.id))
    setDismissed(true)
  }

  if (!campaign || dismissed) return null

  const discountText = campaign.type === 'PERCENTAGE'
    ? `${Number(campaign.value)}%`
    : `${Number(campaign.value).toLocaleString('vi-VN')}₫`

  return (
    <div style={{
      backgroundColor: '#1d4ed8', color: '#fff', fontSize: 13, fontWeight: 600,
      display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 10,
      padding: '8px 16px', textAlign: 'center', position: 'relative',
    }}>
      <Link to={`/promotions/${campaign.id}`} style={{ color: '#fff', textDecoration: 'none' }}>
        🎉 {campaign.name} — Giảm {discountText} — Xem ngay →
      </Link>
      <button
        onClick={handleDismiss}
        aria-label="Đóng"
        style={{
          position: 'absolute', right: 12, top: '50%', transform: 'translateY(-50%)',
          background: 'none', border: 'none', color: '#dbeafe', fontSize: 14, cursor: 'pointer',
          padding: 4, lineHeight: 1,
        }}
      >
        ✕
      </button>
    </div>
  )
}

export default function Header() {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const dispatch = useDispatch()
  const { isAuthenticated, user } = useSelector((s) => s.auth)

  const [dropdownOpen, setDropdownOpen] = useState(false)
  const [servicesOpen, setServicesOpen] = useState(false)
  const [servicesByType, setServicesByType] = useState({ CLINICAL: [], CARE: [] })

  const dropdownRef = useRef(null)
  const servicesRef = useRef(null)
  const servicesTimerRef = useRef(null)

  // Close user dropdown when clicking outside
  useEffect(() => {
    const handleClickOutside = (e) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target)) {
        setDropdownOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  // Lấy danh sách dịch vụ thật từ DB cho mega-dropdown, đồng bộ với /services và trang chủ
  useEffect(() => {
    Promise.all([
      clinicServiceService.getServicesByType('CLINICAL'),
      clinicServiceService.getServicesByType('CARE'),
    ])
      .then(([clinicalRes, careRes]) => {
        setServicesByType({
          CLINICAL: clinicalRes.data ?? [],
          CARE: careRes.data ?? [],
        })
      })
      .catch(() => { })
  }, [])

  const handleProtectedLink = (targetPath) => {
    if (!isAuthenticated) {
      navigate('/login', { state: { from: targetPath } })
    } else {
      navigate(targetPath)
    }
  }

  const handleLogout = () => {
    dispatch(logout())
    navigate('/', { replace: true })
  }

  // Hover with small delay to avoid flickering
  const handleServicesEnter = () => {
    clearTimeout(servicesTimerRef.current)
    setServicesOpen(true)
  }
  const handleServicesLeave = () => {
    servicesTimerRef.current = setTimeout(() => setServicesOpen(false), 150)
  }

  const isServicesActive = pathname.startsWith('/services') || pathname.startsWith('/patient/services')

  // Widget hotline/Zalo chỉ dành cho khách hàng (chưa đăng nhập hoặc bệnh nhân),
  // không hiện trên các màn hình nội bộ của nhân viên/quản lý.
  const showContactWidget = !isAuthenticated || user?.role === 'PATIENT'

  return (
    <>
    <PromoBanner />
    <header style={{
      position: 'sticky', top: 0, zIndex: 50,
      backgroundColor: 'rgba(255,255,255,0.97)',
      backdropFilter: 'blur(8px)',
      borderBottom: '1px solid #f1f5f9',
      boxShadow: '0 1px 3px rgba(0,0,0,0.06)',
    }}>
      <div style={{
        maxWidth: 1280, margin: '0 auto',
        padding: '0 24px',
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        height: 64,
      }}>
        {/* Logo */}
        <Link to="/" style={{
          display: 'flex', alignItems: 'center', gap: 8,
          fontWeight: 700, fontSize: 17, color: '#1d4ed8',
          textDecoration: 'none',
        }}>
          <img src={logoImg} alt="Anh Sao Eye Clinic" style={{ height: 44, width: 'auto' }} />
          NHÃN KHOA ÁNH SAO
        </Link>

        {/* Nav */}
        <nav style={{ display: 'flex', alignItems: 'center', gap: 28 }}>
          {PUBLIC_LINKS.map(({ label, to }) => {
            const active = pathname === to
            return (
              <Link key={to} to={to} style={{
                fontSize: 14, textDecoration: 'none',
                color: active ? '#1d4ed8' : '#64748b',
                fontWeight: active ? 600 : 400,
                borderBottom: active ? '2px solid #1d4ed8' : '2px solid transparent',
                paddingBottom: 2,
                transition: 'color 0.15s',
              }}>
                {label}
              </Link>
            )
          })}

          {/* ── Dịch vụ (mega dropdown) ── */}
          <div
            ref={servicesRef}
            style={{ position: 'relative' }}
            onMouseEnter={handleServicesEnter}
            onMouseLeave={handleServicesLeave}
          >
            <Link
              to="/services"
              style={{
                fontSize: 14, textDecoration: 'none',
                color: isServicesActive ? '#1d4ed8' : '#64748b',
                fontWeight: isServicesActive ? 600 : 400,
                borderBottom: isServicesActive ? '2px solid #1d4ed8' : '2px solid transparent',
                paddingBottom: 2,
                transition: 'color 0.15s',
                display: 'flex', alignItems: 'center', gap: 4,
              }}
            >
              Dịch vụ
              <svg
                width="12" height="12"
                viewBox="0 0 24 24" fill="none" stroke="currentColor"
                strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"
                style={{
                  transform: servicesOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                  transition: 'transform 0.2s',
                  flexShrink: 0,
                }}
              >
                <polyline points="6 9 12 15 18 9" />
              </svg>
            </Link>

            {/* ── Mega dropdown ── */}
            {servicesOpen && (
              <div
                onMouseEnter={handleServicesEnter}
                onMouseLeave={handleServicesLeave}
                style={{
                  position: 'fixed',
                  top: 64,
                  left: 0,
                  right: 0,
                  background: '#fff',
                  borderTop: '2px solid #1d4ed8',
                  borderBottom: '1px solid #e2e8f0',
                  boxShadow: '0 8px 32px rgba(0,0,0,0.10)',
                  zIndex: 200,
                  padding: '32px 0 28px',
                }}
              >
                <div style={{
                  maxWidth: 1280,
                  margin: '0 auto',
                  padding: '0 24px',
                  display: 'grid',
                  gridTemplateColumns: `repeat(${SERVICE_GROUPS.length}, 1fr)`,
                  gap: '28px 48px',
                }}>
                  {SERVICE_GROUPS.map((group) => (
                    <div key={group.type}>
                      <div style={{
                        fontSize: 13,
                        fontWeight: 700,
                        color: '#111827',
                        marginBottom: 10,
                        paddingBottom: 8,
                        borderBottom: '1px solid #e2e8f0',
                      }}>
                        {group.name}
                      </div>
                      <ul style={{ listStyle: 'none', margin: 0, padding: 0, display: 'flex', flexDirection: 'column', gap: 6 }}>
                        {servicesByType[group.type].length === 0 ? (
                          <li style={{ fontSize: 13, color: '#94a3b8' }}>Đang cập nhật...</li>
                        ) : (
                          servicesByType[group.type].map((svc) => (
                            <li key={svc.id}>
                              <Link
                                to={`/services/${svc.id}`}
                                onClick={() => setServicesOpen(false)}
                                style={{
                                  fontSize: 13,
                                  color: '#475569',
                                  textDecoration: 'none',
                                  display: 'block',
                                  padding: '2px 0',
                                  transition: 'color 0.15s',
                                }}
                                onMouseEnter={(e) => (e.currentTarget.style.color = '#1d4ed8')}
                                onMouseLeave={(e) => (e.currentTarget.style.color = '#475569')}
                              >
                                {svc.serviceName}
                              </Link>
                            </li>
                          ))
                        )}
                      </ul>
                    </div>
                  ))}
                </div>

                {/* Footer bar inside dropdown */}
                <div style={{
                  maxWidth: 1280,
                  margin: '24px auto 0',
                  padding: '16px 24px 0',
                  borderTop: '1px solid #f1f5f9',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                }}>
                  <span style={{ fontSize: 13, color: '#64748b' }}>
                    Xem toàn bộ danh mục dịch vụ
                  </span>
                  <Link
                    to="/services"
                    onClick={() => setServicesOpen(false)}
                    style={{
                      display: 'inline-flex', alignItems: 'center', gap: 6,
                      backgroundColor: '#1d4ed8', color: '#fff',
                      padding: '8px 20px', borderRadius: 8,
                      fontSize: 13, fontWeight: 600, textDecoration: 'none',
                      transition: 'background-color 0.15s',
                    }}
                    onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#1e40af')}
                    onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#1d4ed8')}
                  >
                    Xem tất cả dịch vụ →
                  </Link>
                </div>
              </div>
            )}
          </div>

          {(!isAuthenticated || user?.role === 'PATIENT') && Object.entries(PROTECTED_GUEST_ROUTES).map(([label, path]) => {
            const active = pathname.startsWith(path)
            // Nhân viên (mọi role khác PATIENT) không được dùng các tính năng dành cho bệnh nhân này
            const isLockedForStaff = isAuthenticated && user?.role !== 'PATIENT'
            return (
              <button
                key={label}
                disabled={isLockedForStaff}
                onClick={isLockedForStaff ? undefined : () => handleProtectedLink(path)}
                style={{
                  background: 'none', border: 'none',
                  cursor: isLockedForStaff ? 'not-allowed' : 'pointer', padding: 0,
                  fontSize: 14,
                  color: isLockedForStaff ? '#cbd5e1' : (active ? '#1d4ed8' : '#64748b'),
                  fontWeight: active ? 600 : 400,
                  borderBottom: active ? '2px solid #1d4ed8' : '2px solid transparent',
                  paddingBottom: 2,
                  transition: 'color 0.15s',
                  display: 'flex', alignItems: 'center', gap: 4,
                }}
              >
                {label}
                {(!isAuthenticated || isLockedForStaff) && (
                  <span style={{ fontSize: 10, color: '#94a3b8' }}>🔒</span>
                )}
              </button>
            )
          })}
        </nav>

        {/* Actions */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          {isAuthenticated ? (
            <>
              {user?.role === 'RECEPTIONIST' && (
                <button
                  onClick={() => navigate('/receptionist/appointments')}
                  style={{
                    backgroundColor: '#0f766e', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                    transition: 'background-color 0.15s',
                  }}
                  onMouseEnter={e => { e.currentTarget.style.backgroundColor = '#0d6460' }}
                  onMouseLeave={e => { e.currentTarget.style.backgroundColor = '#0f766e' }}
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <rect x="2" y="3" width="20" height="14" rx="2" ry="2" />
                    <line x1="8" y1="21" x2="16" y2="21" />
                    <line x1="12" y1="17" x2="12" y2="21" />
                  </svg>
                  Quầy lễ tân
                </button>
              )}

              {user?.role === 'DOCTOR' && (
                <button
                  onClick={() => navigate('/doctor/dashboard')}
                  style={{
                    backgroundColor: '#0d9488', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                    transition: 'background-color 0.15s',
                  }}
                  onMouseEnter={e => { e.currentTarget.style.backgroundColor = '#0f766e' }}
                  onMouseLeave={e => { e.currentTarget.style.backgroundColor = '#0d9488' }}
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M4.8 2.3A.3.3 0 1 0 5 2H4a2 2 0 0 0-2 2v5a6 6 0 0 0 6 6 6 6 0 0 0 6-6V4a2 2 0 0 0-2-2h-1a.2.2 0 1 0 .3.3" />
                    <path d="M8 15v1a6 6 0 0 0 6 6v0a6 6 0 0 0 6-6v-4" />
                    <circle cx="20" cy="10" r="2" />
                  </svg>
                  Phòng khám
                </button>
              )}

              {user?.role === 'LAB_TECHNICIAN' && (
                <button
                  onClick={() => navigate('/lab/queue')}
                  style={{
                    backgroundColor: '#0d9488',
                    color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                  }}
                >
                  Hàng đợi xét nghiệm
                </button>
              )}

              {user?.role === 'NURSE' && (
                <button
                  onClick={() => navigate('/nurse/queue')}
                  style={{
                    backgroundColor: '#7c3aed', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                  }}
                >
                  Hàng đợi
                </button>
              )}

              {user?.role === 'MANAGER' && (
                <button
                  onClick={() => navigate('/manager/daily-schedule')}
                  style={{
                    backgroundColor: '#1d4ed8', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                  }}
                >
                  Quản lý
                </button>
              )}

              {user?.role === 'PHARMACIST' && (
                <button
                  onClick={() => navigate('/pharmacy/dispensing')}
                  style={{
                    backgroundColor: '#10b981', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                    transition: 'background-color 0.15s',
                  }}
                  onMouseEnter={e => { e.currentTarget.style.backgroundColor = '#059669' }}
                  onMouseLeave={e => { e.currentTarget.style.backgroundColor = '#10b981' }}
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                    <path d="M8 11h8" />
                    <path d="M12 7v8" />
                  </svg>
                  Phát thuốc
                </button>
              )}
              {/* UC-13: chuông thông báo (badge số chưa đọc) */}
              <NotificationBell viewAllPath={user?.role === 'RECEPTIONIST' ? '/receptionist/notifications' : (user?.role === 'PHARMACIST' ? '/pharmacy/notifications' : undefined)} />
              {user?.role === 'ADMIN' && (
                <button
                  onClick={() => navigate('/admin/dashboard')}
                  style={{
                    backgroundColor: '#2563eb', color: '#fff',
                    border: 'none', cursor: 'pointer',
                    padding: '6px 14px', borderRadius: 8, fontSize: 13, fontWeight: 500,
                    display: 'flex', alignItems: 'center', gap: 6,
                    transition: 'background-color 0.15s',
                  }}
                  onMouseEnter={e => { e.currentTarget.style.backgroundColor = '#1d4ed8' }}
                  onMouseLeave={e => { e.currentTarget.style.backgroundColor = '#2563eb' }}
                >
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                    <circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h0a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v0a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
                  </svg>
                  Quản Lý Hệ Thống
                </button>
              )}

              {/* User avatar dropdown */}
              <div ref={dropdownRef} style={{ position: 'relative' }}>
                <button
                  onClick={() => setDropdownOpen(o => !o)}
                  style={{
                    display: 'flex', alignItems: 'center', gap: 8,
                    background: 'none', border: '1px solid #e2e8f0', cursor: 'pointer',
                    padding: '5px 10px 5px 5px', borderRadius: 10,
                    transition: 'border-color 0.15s',
                  }}
                  onMouseEnter={e => e.currentTarget.style.borderColor = '#cbd5e1'}
                  onMouseLeave={e => e.currentTarget.style.borderColor = '#e2e8f0'}
                >
                  <div style={{
                    width: 30, height: 30, borderRadius: '50%',
                    backgroundColor: '#1d4ed8', color: '#fff',
                    display: 'flex', alignItems: 'center', justifyContent: 'center',
                    fontSize: 12, fontWeight: 700, flexShrink: 0,
                  }}>
                    {user?.fullName?.[0]?.toUpperCase() ?? 'U'}
                  </div>
                  <span style={{ fontSize: 13, color: '#374151', maxWidth: 120, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {user?.fullName ?? user?.email}
                  </span>
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#94a3b8" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round"
                    style={{ transform: dropdownOpen ? 'rotate(180deg)' : 'rotate(0deg)', transition: 'transform 0.2s', flexShrink: 0 }}>
                    <polyline points="6 9 12 15 18 9" />
                  </svg>
                </button>

                {dropdownOpen && (
                  <div style={{
                    position: 'absolute', top: 'calc(100% + 8px)', right: 0,
                    backgroundColor: '#fff', border: '1px solid #e2e8f0',
                    borderRadius: 12, boxShadow: '0 8px 24px rgba(0,0,0,0.10)',
                    minWidth: 220, zIndex: 100, overflowX: 'hidden', overflowY: 'auto',
                    maxHeight: '80vh',
                  }}>
                    <div style={{ padding: '12px 16px', borderBottom: '1px solid #f1f5f9' }}>
                      <p style={{ fontSize: 13, fontWeight: 600, color: '#111827', margin: 0 }}>{user?.fullName}</p>
                      <p style={{ fontSize: 12, color: '#64748b', margin: '2px 0 0' }}>{user?.email}</p>
                    </div>
                    {[
                      { label: 'Hồ sơ cá nhân', to: '/profile', icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" /><circle cx="12" cy="7" r="4" /></svg> },
                      ...(user?.role === 'PATIENT' ? [
                        {
                          label: 'Lịch hẹn của tôi', to: '/patient/appointments',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><rect x="3" y="4" width="18" height="18" rx="2" ry="2" /><line x1="16" y1="2" x2="16" y2="6" /><line x1="8" y1="2" x2="8" y2="6" /><line x1="3" y1="10" x2="21" y2="10" /></svg>
                        },
                        {
                          label: 'Dịch vụ của tôi', to: '/patient/subscriptions',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M20.59 13.41 13.42 20.58a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82Z" /><circle cx="7" cy="7" r="1" /></svg>,
                        },
                        {
                          label: 'Lịch sử khám bệnh', to: '/patient/history',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" /><polyline points="14 2 14 8 20 8" /><line x1="16" y1="13" x2="8" y2="13" /><line x1="16" y1="17" x2="8" y2="17" /><polyline points="10 9 9 9 8 9" /></svg>
                        },
                        {
                          label: 'Kết quả xét nghiệm', to: '/patient/lab-results',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M6 18h8" /><path d="M3 22h18" /><path d="M14 22a7 7 0 1 0 0-14h-1" /><path d="M9 14h2" /><path d="M9 12a2 2 0 0 1-2-2V6h6v4a2 2 0 0 1-2 2Z" /><path d="M12 6V3a1 1 0 0 0-1-1H9a1 1 0 0 0-1 1v3" /></svg>
                        },
                        {
                          label: 'Hóa đơn của tôi', to: '/patient/invoices',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><rect x="2" y="3" width="20" height="14" rx="2" /><path d="M8 21h8M12 17v4" /><path d="M7 8h10M7 12h6" /></svg>
                        },
                        {
                          label: 'Đánh giá buổi khám', to: '/patient/feedback',
                          icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><polygon points="12 2 15 9 22 9 17 14 19 21 12 17 5 21 7 14 2 9 9 9" /></svg>
                        }
                      ] : []),
                      // Manager: liệt kê thẳng các trang quản lý (chưa có dashboard tổng hợp)
                      ...(user?.role === 'MANAGER' ? MANAGER_LINKS : []),
                      { label: 'Đổi mật khẩu', to: '/change-password', icon: <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><rect x="3" y="11" width="18" height="11" rx="2" ry="2" /><path d="M7 11V7a5 5 0 0 1 10 0v4" /></svg> },
                    ].map(item => (
                      <Link key={item.to} to={item.to}
                        onClick={() => setDropdownOpen(false)}
                        style={{
                          display: 'flex', alignItems: 'center', gap: 10,
                          padding: '10px 16px', fontSize: 13, color: '#374151',
                          textDecoration: 'none', transition: 'background-color 0.1s',
                        }}
                        onMouseEnter={e => e.currentTarget.style.backgroundColor = '#f8fafc'}
                        onMouseLeave={e => e.currentTarget.style.backgroundColor = 'transparent'}>
                        <span style={{ color: '#64748b' }}>{item.icon}</span>
                        {item.label}
                      </Link>
                    ))}
                    <div style={{ borderTop: '1px solid #f1f5f9' }}>
                      <button onClick={() => { setDropdownOpen(false); handleLogout() }}
                        style={{
                          display: 'flex', alignItems: 'center', gap: 10,
                          width: '100%', padding: '10px 16px', fontSize: 13, color: '#dc2626',
                          background: 'none', border: 'none', cursor: 'pointer', textAlign: 'left',
                          transition: 'background-color 0.1s',
                        }}
                        onMouseEnter={e => e.currentTarget.style.backgroundColor = '#fef2f2'}
                        onMouseLeave={e => e.currentTarget.style.backgroundColor = 'transparent'}>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><polyline points="16 17 21 12 16 7" /><line x1="21" y1="12" x2="9" y2="12" />
                        </svg>
                        Đăng xuất
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </>
          ) : (
            <>
              <Link
                to="/login"
                state={{ from: pathname }}
                style={{
                  color: '#1d4ed8', border: '1px solid #dbeafe',
                  backgroundColor: '#eff6ff',
                  padding: '7px 18px', borderRadius: 8,
                  fontSize: 14, fontWeight: 500, textDecoration: 'none',
                  transition: 'background-color 0.15s',
                }}
              >
                Đăng nhập
              </Link>
              <Link
                to="/register"
                style={{
                  backgroundColor: '#1d4ed8', color: '#fff',
                  padding: '8px 18px', borderRadius: 8,
                  fontSize: 14, fontWeight: 500, textDecoration: 'none',
                  transition: 'background-color 0.15s',
                }}
                onMouseEnter={e => e.currentTarget.style.backgroundColor = '#1e40af'}
                onMouseLeave={e => e.currentTarget.style.backgroundColor = '#1d4ed8'}
              >
                Đăng ký
              </Link>
            </>
          )}
        </div>
      </div>
    </header>
    {showContactWidget && <HotlineZaloWidget />}
    </>
  )
}
