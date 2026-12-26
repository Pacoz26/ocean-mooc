import { pathToFileURL } from 'node:url'
import path from 'node:path'

/**
 * Only the bundled renderer entry or the explicit Vite dev origin may load in
 * the main window. Every other navigation/window-open is refused.
 */
export function createNavigationPolicy({ devServerUrl, rendererIndexPath }) {
  const devOrigin = devServerUrl ? new URL(devServerUrl).origin : ''
  const indexUrl = rendererIndexPath ? pathToFileURL(path.resolve(rendererIndexPath)).toString() : ''
  const indexDirUrl = indexUrl ? pathToFileURL(path.dirname(path.resolve(rendererIndexPath))).toString() : ''

  function isAllowed(targetUrl) {
    if (typeof targetUrl !== 'string' || targetUrl.length === 0) {
      return false
    }
    let parsed
    try {
      parsed = new URL(targetUrl)
    } catch {
      return false
    }
    if (parsed.protocol === 'file:') {
      const normalized = parsed.toString().split('#')[0].split('?')[0]
      return normalized === indexUrl || normalized.startsWith(`${indexDirUrl}/`)
    }
    if (devOrigin && (parsed.protocol === 'http:' || parsed.protocol === 'https:')) {
      return parsed.origin === devOrigin
    }
    return false
  }

  return { isAllowed, devOrigin, indexUrl }
}
