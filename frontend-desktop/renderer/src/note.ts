export const MAX_NOTE_TEXT_LENGTH = 5000

export function newRequestId(): string {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }
  return `req-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

export function validateNoteText(value: string): string {
  if (!value || value.trim().length === 0) {
    return '笔记正文不能为空'
  }
  if (value.length > MAX_NOTE_TEXT_LENGTH) {
    return `笔记正文不能超过 ${MAX_NOTE_TEXT_LENGTH} 个字符`
  }
  return ''
}

export function formatNoteTime(seconds: number): string {
  if (!Number.isFinite(seconds) || seconds < 0) {
    return '00:00'
  }
  const whole = Math.floor(seconds)
  const minutes = Math.floor(whole / 60)
  const remaining = whole % 60
  return `${String(minutes).padStart(2, '0')}:${String(remaining).padStart(2, '0')}`
}
