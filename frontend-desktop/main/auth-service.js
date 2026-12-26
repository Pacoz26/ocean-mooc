import { DesktopApiError } from './api-client.js'

export function createAuthService({ apiClient, sessionStore }) {
  async function login(username, password) {
    const data = await apiClient.request('/api/auth/login', {
      method: 'POST',
      body: { username, password }
    })
    await sessionStore.saveToken(data.accessToken)
    return data.profile
  }

  async function register(username, email, password) {
    const data = await apiClient.request('/api/auth/register', {
      method: 'POST',
      body: { username, email, password }
    })
    await sessionStore.saveToken(data.accessToken)
    return data.profile
  }

  async function me() {
    const token = await sessionStore.loadToken()
    if (!token) {
      throw new DesktopApiError(401, 'AUTH_UNAUTHORIZED', '请先登录')
    }
    try {
      return await apiClient.request('/api/auth/me', { token })
    } catch (error) {
      if (error instanceof DesktopApiError && error.status === 401) {
        sessionStore.clear()
      }
      throw error
    }
  }

  async function restore() {
    const token = await sessionStore.loadToken()
    if (!token) {
      return null
    }
    try {
      return await apiClient.request('/api/auth/me', { token })
    } catch (error) {
      if (error instanceof DesktopApiError && error.status === 401) {
        sessionStore.clear()
        return null
      }
      throw error
    }
  }

  function logout() {
    sessionStore.clear()
  }

  return { login, register, me, restore, logout }
}
