export const ZOOM_FACTORS = [0.8, 0.9, 1, 1.1, 1.25, 1.5]

export function zoomDirectionForKey(input) {
  if (!input || (!input.control && !input.meta) || input.alt) {
    return null
  }
  const key = String(input.key ?? '')
  if (key === '0') {
    return 'reset'
  }
  if (key === '+' || key === '=' || key === 'Add') {
    return 'in'
  }
  if (key === '-' || key === '_' || key === 'Subtract') {
    return 'out'
  }
  return null
}

export function nextZoomFactor(current, direction) {
  const normalized = Number.isFinite(current) && current > 0 ? current : 1
  if (direction === 'reset') {
    return 1
  }
  if (direction === 'in') {
    return ZOOM_FACTORS.find((factor) => factor > normalized + 0.001) ?? ZOOM_FACTORS.at(-1)
  }
  if (direction === 'out') {
    return [...ZOOM_FACTORS].reverse().find((factor) => factor < normalized - 0.001) ?? ZOOM_FACTORS[0]
  }
  return normalized
}

export function applyZoomInput(window, input) {
  const direction = zoomDirectionForKey(input)
  if (!direction) {
    return null
  }
  const contents = window?.webContents
  if (!contents || typeof contents.getZoomFactor !== 'function') {
    return null
  }
  const next = nextZoomFactor(contents.getZoomFactor(), direction)
  contents.setZoomFactor(next)
  return next
}
