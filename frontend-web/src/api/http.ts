import { apiBaseUrl } from '../config'
import type { ApiEnvelope } from './types'

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  token?: string
  signal?: AbortSignal
  timeoutMs?: number
}

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly correlationId?: string

  constructor(status: number, code: string, message: string, correlationId?: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.correlationId = correlationId
  }
}

const DEFAULT_TIMEOUT_MS = 15_000

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const controller = new AbortController()
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  const timer = window.setTimeout(() => controller.abort(), timeoutMs)
  const abortListener = () => controller.abort()
  options.signal?.addEventListener('abort', abortListener)

  const headers: Record<string, string> = { Accept: 'application/json' }
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  if (options.token) {
    headers.Authorization = `Bearer ${options.token}`
  }

  let response: Response
  try {
    response = await fetch(`${apiBaseUrl}${path}`, {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: controller.signal
    })
  } catch (error) {
    if (controller.signal.aborted) {
      throw new ApiError(0, 'TIMEOUT', '请求超时，请重试')
    }
    throw new ApiError(0, 'NETWORK_ERROR', '网络不可用，请检查连接后重试')
  } finally {
    window.clearTimeout(timer)
    options.signal?.removeEventListener('abort', abortListener)
  }

  const correlationId = response.headers.get('X-Correlation-Id') ?? undefined
  let envelope: ApiEnvelope<T> | null = null
  try {
    envelope = (await response.json()) as ApiEnvelope<T>
  } catch {
    envelope = null
  }

  if (!response.ok || !envelope || envelope.code !== 'OK') {
    const fallback =
      response.status === 401
        ? '需要重新登录'
        : response.status === 403
          ? '没有权限执行此操作'
          : response.status === 404
            ? '请求的资源不存在'
            : response.status >= 500
              ? '服务暂时不可用，请稍后重试'
              : '请求失败，请重试'
    throw new ApiError(
      response.status,
      envelope?.code ?? 'HTTP_ERROR',
      envelope?.message ?? fallback,
      correlationId
    )
  }

  return envelope.data
}
