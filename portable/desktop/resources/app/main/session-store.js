import fs from 'node:fs'
import path from 'node:path'

/**
 * Persists the desktop token only through Electron safeStorage (OS-protected).
 * If encryption is unavailable, the token stays in memory and the user must
 * authenticate again after restart. Plaintext tokens are never written.
 */
export function createSessionStore({ filePath, safeStorage }) {
  let memoryToken = ''

  async function isAvailable() {
    try {
      return Boolean(await safeStorage?.isAsyncEncryptionAvailable?.())
    } catch {
      return false
    }
  }

  function writeEncrypted(encrypted) {
    fs.mkdirSync(path.dirname(filePath), { recursive: true })
    fs.writeFileSync(
      filePath,
      JSON.stringify({ version: 1, token: encrypted.toString('base64') }),
      { encoding: 'utf8', mode: 0o600 }
    )
  }

  return {
    async saveToken(token) {
      memoryToken = token
      if (!(await isAvailable())) {
        return false
      }
      writeEncrypted(await safeStorage.encryptStringAsync(token))
      return true
    },

    async loadToken() {
      if (memoryToken) {
        return memoryToken
      }
      if (!(await isAvailable())) {
        return ''
      }
      try {
        const raw = fs.readFileSync(filePath, 'utf8')
        const parsed = JSON.parse(raw)
        if (!parsed || typeof parsed.token !== 'string') {
          return ''
        }
        const decrypted = await safeStorage.decryptStringAsync(
          Buffer.from(parsed.token, 'base64')
        )
        if (typeof decrypted?.result !== 'string') {
          return ''
        }
        if (decrypted.shouldReEncrypt) {
          try {
            writeEncrypted(await safeStorage.encryptStringAsync(decrypted.result))
          } catch {
            // Key rotation re-encryption is best effort; the token stays usable.
          }
        }
        return decrypted.result
      } catch {
        return ''
      }
    },

    clear() {
      memoryToken = ''
      try {
        fs.rmSync(filePath, { force: true })
      } catch {
        // Nothing to remove.
      }
    }
  }
}
