export class DesktopApiError extends Error {
  constructor(status, code, message, correlationId = undefined) {
    super(message)
    this.name = 'DesktopApiError'
    this.status = status
    this.code = code
    this.correlationId = correlationId
  }
}

export function normalizeApiBaseUrl(raw) {
  const candidate = (raw ?? 'http://localhost:8080').trim()
  const parsed = new URL(candidate)
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('OCEAN_API_BASE_URL must use http or https')
  }
  if (parsed.username || parsed.password) {
    throw new Error('OCEAN_API_BASE_URL must not contain credentials')
  }
  return parsed
}

/**
 * Builds the only network adapter used by the desktop main process. Bearer tokens
 * are attached only after verifying the resolved URL keeps the configured origin.
 */
export function createApiClient({ baseUrl, fetchImpl = fetch, timeoutMs = 15_000 }) {
  const base = normalizeApiBaseUrl(baseUrl)

  async function request(path, options = {}) {
    if (typeof path !== 'string' || !path.startsWith('/') || path.startsWith('//')) {
      throw new DesktopApiError(0, 'INVALID_PATH', 'Invalid API path')
    }
    const target = new URL(path, base)
    if (target.origin !== base.origin) {
      throw new DesktopApiError(0, 'INVALID_ORIGIN', 'Cross-origin API request blocked')
    }

    const headers = { Accept: 'application/json' }
    if (options.body !== undefined) {
      headers['Content-Type'] = 'application/json'
    }
    if (options.token) {
      headers.Authorization = `Bearer ${options.token}`
    }

    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), timeoutMs)
    let response
    try {
      response = await fetchImpl(target.toString(), {
        method: options.method ?? 'GET',
        headers,
        body: options.body === undefined ? undefined : JSON.stringify(options.body),
        signal: controller.signal
      })
    } catch {
      if (controller.signal.aborted) {
        throw new DesktopApiError(0, 'TIMEOUT', '请求超时，请重试')
      }
      throw new DesktopApiError(0, 'NETWORK_ERROR', '无法连接服务器，请检查网络后重试')
    } finally {
      clearTimeout(timer)
    }

    const correlationId = response.headers?.get?.('X-Correlation-Id') ?? undefined
    let envelope = null
    try {
      envelope = await response.json()
    } catch {
      envelope = null
    }

    if (!response.ok || !envelope || envelope.code !== 'OK') {
      const fallback =
        response.status === 401
          ? '登录状态已失效，请重新登录'
          : response.status === 403
            ? '当前账号没有权限执行此操作'
            : response.status === 409
              ? '请求与现有数据冲突'
              : response.status >= 500
                ? '服务暂时不可用，请稍后重试'
                : '请求失败，请重试'
      throw new DesktopApiError(
        response.status,
        envelope?.code ?? 'HTTP_ERROR',
        envelope?.message ?? fallback,
        correlationId
      )
    }
    return envelope.data
  }

  return { baseUrl: base, request }
}
