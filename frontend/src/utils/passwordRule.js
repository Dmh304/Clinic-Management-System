// BR-01: quy tắc mật khẩu, phải khớp với @Pattern ở backend (RegisterRequest, ResetPasswordRequest, ChangePasswordRequest)
export const PASSWORD_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/
export const PASSWORD_MESSAGE = 'Mật khẩu phải có ít nhất 8 ký tự, gồm chữ hoa, chữ thường và số'
