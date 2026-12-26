import { spawn } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'
import { createRequire } from 'node:module'
import { createServer } from 'vite'

const require = createRequire(import.meta.url)
const electronBinary = require('electron')

function loadLocalEnv() {
  const file = path.resolve('.env.local')
  if (!fs.existsSync(file)) {
    return
  }
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const trimmed = line.trim()
    if (!trimmed || trimmed.startsWith('#') || !trimmed.includes('=')) {
      continue
    }
    const index = trimmed.indexOf('=')
    const key = trimmed.slice(0, index).trim()
    const value = trimmed.slice(index + 1).trim()
    if (key && process.env[key] === undefined) {
      process.env[key] = value
    }
  }
}

loadLocalEnv()

const server = await createServer({
  configFile: path.resolve('vite.config.ts')
})
await server.listen()
const address = server.httpServer?.address()
const port = typeof address === 'object' && address ? address.port : 5174
const devServerUrl = `http://127.0.0.1:${port}`
console.log(`Dev renderer: ${devServerUrl}`)

const child = spawn(electronBinary, ['.'], {
  stdio: 'inherit',
  env: { ...process.env, OCEAN_DEV_SERVER_URL: devServerUrl }
})

child.on('exit', async (code) => {
  await server.close()
  process.exit(code ?? 0)
})
