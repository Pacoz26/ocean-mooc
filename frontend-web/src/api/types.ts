export type Role = 'STUDENT' | 'TEACHER' | 'ADMIN'

export interface ApiEnvelope<T> {
  code: string
  message: string
  data: T
  timestamp: string
}

export interface UserProfile {
  id: number
  username: string
  email: string
  role: Role
  displayName: string
  roles: Role[]
}

export interface AuthResponse {
  accessToken: string
  profile: UserProfile
}
