import { request } from './http'
import type { AuthResponse, UserProfile } from './types'

export function loginApi(username: string, password: string): Promise<AuthResponse> {
  return request<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: { username, password }
  })
}

export function meApi(token: string): Promise<UserProfile> {
  return request<UserProfile>('/api/auth/me', { token })
}
