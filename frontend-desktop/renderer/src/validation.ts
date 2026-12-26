export interface RegisterInput {
  username: string
  email: string
  password: string
}

export interface LoginInput {
  username: string
  password: string
}

export interface FieldErrors {
  username?: string
  email?: string
  password?: string
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function utf8ByteLength(value: string): number {
  return new TextEncoder().encode(value).length
}

export function validateRegister(input: RegisterInput): FieldErrors {
  const errors: FieldErrors = {}
  if (input.username.trim().length === 0) {
    errors.username = '请输入用户名'
  } else if (input.username.length < 3 || input.username.length > 64) {
    errors.username = '用户名长度需为 3-64 个字符'
  }
  if (input.email.trim().length === 0) {
    errors.email = '请输入邮箱'
  } else if (!EMAIL_PATTERN.test(input.email)) {
    errors.email = '邮箱格式不正确'
  } else if (input.email.length > 128) {
    errors.email = '邮箱不能超过 128 个字符'
  }
  if (input.password.trim().length === 0) {
    errors.password = '请输入密码'
  } else if (input.password.length < 8 || input.password.length > 72) {
    errors.password = '密码长度需为 8-72 个字符'
  } else if (utf8ByteLength(input.password) > 72) {
    errors.password = '密码 UTF-8 编码不能超过 72 字节'
  }
  return errors
}

export function validateLogin(input: LoginInput): FieldErrors {
  const errors: FieldErrors = {}
  if (input.username.trim().length === 0) {
    errors.username = '请输入用户名'
  }
  if (input.password.trim().length === 0) {
    errors.password = '请输入密码'
  } else if (utf8ByteLength(input.password) > 72) {
    errors.password = '密码 UTF-8 编码不能超过 72 字节'
  }
  return errors
}

export function hasErrors(errors: FieldErrors): boolean {
  return Object.values(errors).some(Boolean)
}
