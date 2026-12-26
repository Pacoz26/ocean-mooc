import {sendVideo} from './video.mjs'
import fs from 'node:fs'
import http from 'node:http'
import https from 'node:https'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const projectRoot = path.resolve(__dirname, '..')
const distRoot = path.resolve(projectRoot, process.env.OCEAN_WEB_DIST ?? 'dist')
const host = process.env.HOST ?? '127.0.0.1'
const port = Number(process.env.PORT ?? 4173)
const apiTarget = process.env.OCEAN_API_TARGET ?? ''
const httpsCert = process.env.HTTPS_CERT ?? ''
const httpsKey = process.env.HTTPS_KEY ?? ''
const useHttps = Boolean(httpsCert && httpsKey)

if (!fs.existsSync(path.join(distRoot, 'index.html'))) {
  console.error(`Production build not found at ${distRoot}. Run "npm run build" first.`)
  process.exit(1)
}

const mimeTypes = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.woff2': 'font/woff2',
  '.map': 'application/json; charset=utf-8',
  '.txt': 'text/plain; charset=utf-8'
}

function securityHeaders(res, isHtml) {
  res.setHeader('X-Content-Type-Options', 'nosniff')
  res.setHeader('X-Frame-Options', 'DENY')
  res.setHeader('Referrer-Policy', 'no-referrer')
  if (useHttps) {
    res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains')
  }
  const imgSrc = useHttps ? "'self' data: https:" : "'self' data: http: https:"
  const mediaSrc = useHttps ? "'self' https:" : "'self' http: https:"
  const connectSrc = useHttps ? "'self' https:" : "'self' http: https:"
  res.setHeader(
    'Content-Security-Policy',
    `default-src 'self'; img-src ${imgSrc}; media-src ${mediaSrc}; connect-src ${connectSrc}; style-src 'self' 'unsafe-inline'; script-src 'self'`
  )
  res.setHeader('Cache-Control', 'no-cache')
}

function sendFile(res, filePath, method) {
  const ext = path.extname(filePath).toLowerCase()
  const isHtml = ext === '.html'
  securityHeaders(res, isHtml)
  res.setHeader('Content-Type', mimeTypes[ext] ?? 'application/octet-stream')
  if (method === 'HEAD') {
    res.writeHead(200)
    res.end()
    return
  }
  const stream = fs.createReadStream(filePath)
  stream.on('error', () => {
    if (!res.headersSent) {
      res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' })
    }
    res.end('Internal server error')
  })
  res.writeHead(200)
  stream.pipe(res)
}

function proxyApi(req, res) {
  if (!apiTarget) {
    res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(
      JSON.stringify({
        code: 'BAD_GATEWAY',
        message: 'OCEAN_API_TARGET is not configured for /api proxy',
        data: null
      })
    )
    return
  }
  let target
  try {
    target = new URL(apiTarget)
  } catch {
    res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(JSON.stringify({ code: 'BAD_GATEWAY', message: 'Invalid OCEAN_API_TARGET', data: null }))
    return
  }
  const client = target.protocol === 'https:' ? https : http
  const headers = { ...req.headers }
  headers.host = target.host
  headers['x-forwarded-host'] = req.headers.host ?? ''
  headers['x-forwarded-proto'] = httpsCert && httpsKey ? 'https' : 'http'
  const upstream = client.request(
    {
      protocol: target.protocol,
      hostname: target.hostname,
      port: target.port || (target.protocol === 'https:' ? 443 : 80),
      method: req.method,
      path: `${target.pathname.replace(/\/$/, '')}${req.url ?? '/api'}`,
      headers,
      rejectUnauthorized: process.env.OCEAN_API_TLS_INSECURE !== 'true'
    },
    (upstreamRes) => {
      if (useHttps) {
        res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains')
      }
      res.writeHead(upstreamRes.statusCode ?? 502, upstreamRes.headers)
      upstreamRes.pipe(res)
    }
  )
  upstream.on('error', () => {
    if (!res.headersSent) {
      res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    }
    res.end(
      JSON.stringify({
        code: 'BAD_GATEWAY',
        message: 'API upstream is unavailable',
        data: null
      })
    )
  })
  req.pipe(upstream)
}

function resolveStaticPath(pathname) {
  let decoded
  try {
    decoded = decodeURIComponent(pathname)
  } catch {
    return null
  }
  const normalized = path.posix.normalize(decoded).replace(/^(\.\.[/\\])+/, '')
  const candidate = path.resolve(distRoot, `.${normalized}`)
  if (candidate !== distRoot && !candidate.startsWith(distRoot+path.sep)) {
    return null
  }
  return candidate
}

function handler(req, res) {
  if (req.headers.host !== host+':'+port) return res.writeHead(400).end('Invalid Host')
  const method = req.method ?? 'GET'
  let pathname
  try {
    pathname = new URL(req.url ?? '/', 'http://localhost').pathname
  } catch {
    res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Bad Request')
    return
  }
  if (pathname === '/api' || pathname.startsWith('/api/')) {
    proxyApi(req, res)
    return
  }
  if (method !== 'GET' && method !== 'HEAD') {
    res.writeHead(405, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Method Not Allowed')
    return
  }
  const video=/^\/media\/([0-7]\.webm)$/.exec(pathname)
  if (video) return sendVideo(req,res,video[1])
  const staticPath = resolveStaticPath(pathname)
  if (!staticPath) {
    res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Bad Request')
    return
  }
  if (fs.existsSync(staticPath) && fs.statSync(staticPath).isFile()) {
    sendFile(res, staticPath, method)
    return
  }
  if (pathname.startsWith('/assets/') || path.extname(pathname)) {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Not Found')
    return
  }
  // SPA history fallback: any non-file route serves index.html so refresh/deep links work.
  sendFile(res, path.join(distRoot, 'index.html'), method)
}

if (useHttps && (!fs.existsSync(httpsCert) || !fs.existsSync(httpsKey))) {
  console.error('HTTPS_CERT or HTTPS_KEY file not found.')
  process.exit(1)
}

const server = useHttps
  ? https.createServer(
      {
        cert: fs.readFileSync(httpsCert),
        key: fs.readFileSync(httpsKey),
        minVersion: 'TLSv1.2'
      },
      handler
    )
  : http.createServer(handler)

server.on('error', (error) => {
  console.error(`Production server error: ${error.message}`)
  process.exit(1)
})

server.listen(port, host, () => {
  const protocol = useHttps ? 'https' : 'http'
  console.log(`${protocol}://${host}:${port}`)
  console.log(`Static root: ${distRoot}`)
  console.log(`API proxy: ${apiTarget || '(disabled; set OCEAN_API_TARGET)'}`)
})
