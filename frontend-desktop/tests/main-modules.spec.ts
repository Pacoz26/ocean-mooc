// @vitest-environment node
import { mkdtempSync, readFileSync, rmSync, existsSync } from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { pathToFileURL } from 'node:url'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createApiClient, DesktopApiError, normalizeApiBaseUrl } from '../main/api-client.js'
import { createAuthService } from '../main/auth-service.js'
import { createNavigationPolicy } from '../main/navigation.js'
import { createSessionStore } from '../main/session-store.js'

function envelope(status: number, body: unknown, headers: Record<string, string> = {}): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: new Headers(headers),
    json: async () => body
  } as unknown as Response
}

const tempDirs: string[] = []

function tempFilePath(name = 'session.json'): string {
  const dir = mkdtempSync(path.join(os.tmpdir(), 'ocean-mooc-desktop-test-'))
  tempDirs.push(dir)
  return path.join(dir, name)
}

const fakeSafeStorage = {
  isAsyncEncryptionAvailable: async () => true,
  encryptStringAsync: async (value: string) => Buffer.from(`enc:${value}`, 'utf8'),
  decryptStringAsync: async (buffer: Buffer) => ({
    shouldReEncrypt: false,
    result: buffer.toString('utf8').replace(/^enc:/, '')
  })
}

afterEach(() => {
  for (const dir of tempDirs.splice(0)) {
    rmSync(dir, { recursive: true, force: true })
  }
})

describe('main API client', () => {
  it('validates configured base URLs and rejects credentials or non-http schemes', () => {
    expect(normalizeApiBaseUrl('http://localhost:8080/').toString()).toBe('http://localhost:8080/')
    expect(() => normalizeApiBaseUrl('file:///tmp/api')).toThrow()
    expect(() => normalizeApiBaseUrl('http://user:pass@localhost:8080')).toThrow()
  })

  it('sends bearer tokens only to the configured origin and unwraps envelope data', async () => {
    const fetchImpl = vi.fn().mockResolvedValue(
      envelope(200, {
        code: 'OK',
        message: 'success',
        data: { username: 'student' },
        timestamp: '2026-12-22T00:00:00Z'
      })
    )
    const client = createApiClient({ baseUrl: 'http://localhost:8080', fetchImpl })

    const data = await client.request('/api/auth/me', { token: 'secret-token' })
    expect(data.username).toBe('student')
    const [url, init] = fetchImpl.mock.calls[0]
    expect(url).toBe('http://localhost:8080/api/auth/me')
    expect(init.headers.Authorization).toBe('Bearer secret-token')
  })

  it('rejects protocol-relative and non-API paths before any network call', async () => {
    const fetchImpl = vi.fn()
    const client = createApiClient({ baseUrl: 'http://localhost:8080', fetchImpl })
    await expect(client.request('//evil.example/steal')).rejects.toMatchObject({ code: 'INVALID_PATH' })
    await expect(client.request('http://evil.example/steal')).rejects.toMatchObject({ code: 'INVALID_PATH' })
    expect(fetchImpl).not.toHaveBeenCalled()
  })

  it('maps error envelopes and network failures without leaking request bodies', async () => {
    const fetchImpl = vi.fn().mockResolvedValue(
      envelope(
        401,
        { code: 'AUTH_BAD_CREDENTIALS', message: 'Invalid username or password', data: null },
        { 'X-Correlation-Id': 'corr-9' }
      )
    )
    const client = createApiClient({ baseUrl: 'http://localhost:8080', fetchImpl })
    const error = await client
      .request('/api/auth/login', {
        method: 'POST',
        body: { username: 'student', password: 'LeakedPassword' }
      })
      .catch((reason: unknown) => reason)

    expect(error).toBeInstanceOf(DesktopApiError)
    expect(error).toMatchObject({
      status: 401,
      code: 'AUTH_BAD_CREDENTIALS',
      correlationId: 'corr-9'
    })
    expect(String((error as Error).message)).not.toContain('LeakedPassword')

    const offline = createApiClient({
      baseUrl: 'http://localhost:8080',
      fetchImpl: vi.fn().mockRejectedValue(new TypeError('offline'))
    })
    await expect(offline.request('/api/health')).rejects.toMatchObject({ code: 'NETWORK_ERROR' })
  })
})

describe('main session and auth service', () => {
  it('stores only encrypted tokens on disk and clears them on logout', async () => {
    const filePath = tempFilePath()
    const store = createSessionStore({ filePath, safeStorage: fakeSafeStorage })

    await store.saveToken('token-123')
    const raw = readFileSync(filePath, 'utf8')
    expect(raw).not.toContain('token-123')
    expect(await createSessionStore({ filePath, safeStorage: fakeSafeStorage }).loadToken()).toBe(
      'token-123'
    )

    store.clear()
    expect(existsSync(filePath)).toBe(false)
  })

  it('keeps the token in memory only when OS encryption is unavailable', async () => {
    const filePath = tempFilePath()
    const store = createSessionStore({
      filePath,
      safeStorage: { ...fakeSafeStorage, isAsyncEncryptionAvailable: async () => false }
    })
    await store.saveToken('memory-token')
    expect(existsSync(filePath)).toBe(false)
    expect(await store.loadToken()).toBe('memory-token')
  })

  it('re-encrypts the token when safeStorage reports a key rotation', async () => {
    const filePath = tempFilePath()
    const store = createSessionStore({ filePath, safeStorage: fakeSafeStorage })
    await store.saveToken('token-rotate')

    let encryptCalls = 0
    const rotatingStorage = {
      ...fakeSafeStorage,
      encryptStringAsync: async (value: string) => {
        encryptCalls += 1
        return Buffer.from(`enc:${value}`, 'utf8')
      },
      decryptStringAsync: async (buffer: Buffer) => ({
        shouldReEncrypt: true,
        result: buffer.toString('utf8').replace(/^enc:/, '')
      })
    }
    const reloaded = createSessionStore({ filePath, safeStorage: rotatingStorage })
    expect(await reloaded.loadToken()).toBe('token-rotate')
    expect(encryptCalls).toBe(1)
  })

  it('persists login tokens, uses them for me, and clears on 401', async () => {
    const sessionStore = {
      token: '',
      saveToken: vi.fn(async function (this: { token: string }, token: string) {
        this.token = token
      }),
      loadToken: vi.fn(async function (this: { token: string }) {
        return this.token
      }),
      clear: vi.fn(function (this: { token: string }) {
        this.token = ''
      })
    }
    const apiClient = {
      request: vi.fn(async (requestPath: string, options: { token?: string } = {}) => {
        if (requestPath === '/api/auth/login') {
          return { accessToken: 'jwt-1', profile: { id: 1, username: 'student', roles: ['STUDENT'] } }
        }
        if (options.token === 'jwt-1') {
          return { id: 1, username: 'student', roles: ['STUDENT'] }
        }
        throw new DesktopApiError(401, 'AUTH_UNAUTHORIZED', 'Authentication required')
      })
    }
    const auth = createAuthService({ apiClient, sessionStore })

    const profile = await auth.login('student', 'Student@12345')
    expect(profile.username).toBe('student')
    expect(sessionStore.saveToken).toHaveBeenCalledWith('jwt-1')
    expect(await auth.me()).toMatchObject({ username: 'student' })

    sessionStore.token = 'revoked-token'
    await expect(auth.me()).rejects.toMatchObject({ status: 401 })
    expect(sessionStore.clear).toHaveBeenCalled()
  })

  it('returns null from restore when no token or when the stored token is rejected', async () => {
    const emptyStore = { loadToken: async () => '', saveToken: vi.fn(), clear: vi.fn() }
    const authEmpty = createAuthService({
      apiClient: { request: vi.fn() },
      sessionStore: emptyStore
    })
    expect(await authEmpty.restore()).toBeNull()

    const clear = vi.fn()
    const authExpired = createAuthService({
      apiClient: {
        request: vi.fn().mockRejectedValue(new DesktopApiError(401, 'AUTH_UNAUTHORIZED', 'expired'))
      },
      sessionStore: { loadToken: async () => 'old-token', saveToken: vi.fn(), clear }
    })
    expect(await authExpired.restore()).toBeNull()
    expect(clear).toHaveBeenCalled()
  })
})

describe('desktop navigation policy', () => {
  it('allows only the dev origin or bundled renderer files', () => {
    const devPolicy = createNavigationPolicy({
      devServerUrl: 'http://127.0.0.1:5174',
      rendererIndexPath: path.join(os.tmpdir(), 'renderer', 'index.html')
    })
    expect(devPolicy.isAllowed('http://127.0.0.1:5174/#/home')).toBe(true)
    expect(devPolicy.isAllowed('https://example.com/')).toBe(false)
    expect(devPolicy.isAllowed('file:///C:/Windows/win.ini')).toBe(false)
  })

  it('allows the packaged renderer index and blocks arbitrary file URLs', () => {
    const rendererIndexPath = path.join(os.tmpdir(), 'app space', 'dist', 'renderer', 'index.html')
    const policy = createNavigationPolicy({ devServerUrl: '', rendererIndexPath })
    const indexUrl = pathToFileURL(rendererIndexPath).toString()
    expect(policy.isAllowed(`${indexUrl}#/login`)).toBe(true)
    expect(policy.isAllowed('file:///C:/Windows/win.ini')).toBe(false)
    expect(policy.isAllowed('https://example.com')).toBe(false)
  })
})
