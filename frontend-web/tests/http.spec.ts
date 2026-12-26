import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, request } from '../src/api/http'
import { apiBaseUrl } from '../src/config'

function envelopeResponse(
  status: number,
  body: unknown,
  headers: Record<string, string> = {}
): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: new Headers(headers),
    json: async () => body
  } as unknown as Response
}

describe('http request layer', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.useRealTimers()
  })

  it('unwraps a successful envelope and sends bearer only when provided', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      envelopeResponse(200, {
        code: 'OK',
        message: 'success',
        data: { username: 'teacher' },
        timestamp: '2026-12-22T00:00:00Z'
      })
    )
    vi.stubGlobal('fetch', fetchMock)

    const data = await request<{ username: string }>('/api/auth/me', { token: 'token-value' })

    expect(data.username).toBe('teacher')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [url, init] = fetchMock.mock.calls[0]
    expect(url).toBe(`${apiBaseUrl}/api/auth/me`)
    expect((init.headers as Record<string, string>).Authorization).toBe('Bearer token-value')
    expect((init.headers as Record<string, string>)['Content-Type']).toBeUndefined()
  })

  it('maps an error envelope to ApiError with code, message, status and correlation id', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        envelopeResponse(
          409,
          {
            code: 'AUTH_EMAIL_TAKEN',
            message: 'Email is already registered',
            data: null,
            timestamp: '2026-12-22T00:00:00Z'
          },
          { 'X-Correlation-Id': 'corr-1' }
        )
      )
    )

    await expect(request('/api/auth/register', { method: 'POST', body: {} })).rejects.toMatchObject({
      status: 409,
      code: 'AUTH_EMAIL_TAKEN',
      message: 'Email is already registered',
      correlationId: 'corr-1'
    })
  })

  it('maps a non-JSON 500 to a stable fallback error', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 500,
        headers: new Headers(),
        json: async () => {
          throw new SyntaxError('not json')
        }
      } as unknown as Response)
    )

    const error = await request('/api/health').catch((reason: unknown) => reason)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(500)
    expect((error as ApiError).code).toBe('HTTP_ERROR')
    expect((error as ApiError).message).toBe('服务暂时不可用，请稍后重试')
  })

  it('maps a network failure to NETWORK_ERROR', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
    await expect(request('/api/auth/login', { method: 'POST', body: {} })).rejects.toMatchObject({
      status: 0,
      code: 'NETWORK_ERROR'
    })
  })

  it('aborts and reports TIMEOUT when the deadline expires', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation((_url: string, init: RequestInit) => {
        const { promise, reject } = Promise.withResolvers<Response>()
        init.signal?.addEventListener('abort', () => reject(new DOMException('aborted', 'AbortError')))
        return promise
      })
    )

    await expect(request('/api/health', { timeoutMs: 5 })).rejects.toMatchObject({
      status: 0,
      code: 'TIMEOUT'
    })
  })
})
