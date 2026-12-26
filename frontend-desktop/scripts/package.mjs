import fs from 'node:fs'
import path from 'node:path'
import { spawnSync } from 'node:child_process'
import { createRequire } from 'node:module'

const require = createRequire(import.meta.url)
const electronPath = require('electron')
const electronRoot = path.dirname(electronPath)
const projectRoot = path.resolve('.')
const packageJson = JSON.parse(fs.readFileSync(path.join(projectRoot, 'package.json'), 'utf8'))
const electronPackage = JSON.parse(
  fs.readFileSync(path.join(projectRoot, 'node_modules', 'electron', 'package.json'), 'utf8')
)
const rendererIndex = path.join(projectRoot, 'dist', 'renderer', 'index.html')
const releaseRoot = path.join(projectRoot, 'release')
const appDir = path.join(releaseRoot, 'OceanMOOC-win32-x64')
const zipPath = path.join(releaseRoot, 'OceanMOOC-win32-x64.zip')

if (!fs.existsSync(rendererIndex)) {
  console.error('Renderer build not found. Run "npm run build" first.')
  process.exit(1)
}

fs.rmSync(appDir, { recursive: true, force: true })
fs.rmSync(zipPath, { force: true })
fs.mkdirSync(releaseRoot, { recursive: true })
fs.cpSync(electronRoot, appDir, { recursive: true })

const resourcesDir = path.join(appDir, 'resources')
fs.rmSync(path.join(resourcesDir, 'default_app.asar'), { force: true })
const packagedApp = path.join(resourcesDir, 'app')
fs.mkdirSync(packagedApp, { recursive: true })

fs.writeFileSync(
  path.join(packagedApp, 'package.json'),
  JSON.stringify(
    {
      name: packageJson.name,
      version: packageJson.version,
      private: true,
      type: 'module',
      main: 'main/main.js'
    },
    null,
    2
  )
)
fs.cpSync(path.join(projectRoot, 'main'), path.join(packagedApp, 'main'), { recursive: true })
fs.cpSync(path.join(projectRoot, 'preload'), path.join(packagedApp, 'preload'), { recursive: true })
fs.cpSync(path.join(projectRoot, 'dist'), path.join(packagedApp, 'dist'), { recursive: true })

const releaseDoc = path.resolve(projectRoot, '..', 'docs', 'deploy', 'desktop-release.md')
if (fs.existsSync(releaseDoc)) {
  fs.copyFileSync(releaseDoc, path.join(packagedApp, 'README.md'))
}
fs.writeFileSync(
  path.join(packagedApp, 'build-info.json'),
  JSON.stringify(
    {
      name: packageJson.name,
      version: packageJson.version,
      electron: electronPackage.version,
      chrome: '156.0.8078.159',
      node: process.versions.node,
      platform: process.platform,
      arch: process.arch,
      builtAt: new Date().toISOString()
    },
    null,
    2
  )
)

const electronExe = path.join(appDir, 'electron.exe')
const targetExe = path.join(appDir, 'OceanMOOC.exe')
if (fs.existsSync(electronExe)) {
  fs.renameSync(electronExe, targetExe)
}

let zipped = 'not-created'
const psCommand = `Compress-Archive -Path '${appDir.replace(/'/g, "''")}' -DestinationPath '${zipPath.replace(/'/g, "''")}' -Force`
const ps = process.platform === 'win32'
  ? spawnSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', psCommand], {
      stdio: 'inherit'
    })
  : { status: 1 }
if (ps.status === 0 && fs.existsSync(zipPath)) {
  zipped = zipPath
} else {
  const zip = spawnSync('zip', ['-qr', zipPath, path.basename(appDir)], {
    cwd: releaseRoot,
    stdio: 'inherit'
  })
  if (zip.status === 0 && fs.existsSync(zipPath)) {
    zipped = zipPath
  }
}

console.log(`Packaged: ${targetExe}`)
console.log(`Archive: ${zipped}`)
