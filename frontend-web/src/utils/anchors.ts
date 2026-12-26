import { nextTick } from 'vue'

export function resolveRouteTarget(hash: string, fallbackId?: string): HTMLElement | null {
  if (typeof document === 'undefined') {
    return null
  }
  let id = ''
  if (hash && hash !== '#') {
    try {
      id = decodeURIComponent(hash.slice(1))
    } catch {
      id = hash.slice(1)
    }
  }
  const target = id ? document.getElementById(id) : null
  if (target) {
    return target
  }
  return fallbackId ? document.getElementById(fallbackId) : null
}

export async function focusRouteTarget(hash: string, fallbackId?: string): Promise<boolean> {
  await nextTick()
  const target = resolveRouteTarget(hash, fallbackId)
  if (!target) {
    return false
  }
  if (typeof target.scrollIntoView === 'function') {
    target.scrollIntoView({ block: 'start' })
  }
  if (typeof target.focus === 'function') {
    target.focus({ preventScroll: true })
  }
  return true
}
