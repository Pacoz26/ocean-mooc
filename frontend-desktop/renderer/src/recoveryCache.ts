export interface PendingNote {
  kind: 'note'
  accountId: number
  requestId: string
  courseId: number
  videoId: number
  timestampSeconds: number
  text: string
  createdAt: string
}

export interface PendingProgressEvent {
  kind: 'progress'
  accountId: number
  sessionId: number
  sequence: number
  courseId: number
  videoId: number
  fromSeconds: number
  toSeconds: number
  positionSeconds: number
  activeSeconds: number
  playbackRate: number
  createdAt: string
}

export type RecoveryEntry = PendingNote | PendingProgressEvent

const STORAGE_PREFIX = 'ocean:recovery:v1:'

function storageKey(accountId: number) {
  return `${STORAGE_PREFIX}${accountId}`
}

function storageAvailable() {
  return typeof globalThis.localStorage !== 'undefined'
}

function isFiniteNonNegative(value: unknown) {
  return typeof value === 'number' && Number.isFinite(value) && value >= 0
}

function isPositiveInt(value: unknown) {
  return Number.isInteger(value) && (value as number) > 0
}

function isPendingNote(value: unknown): value is PendingNote {
  if (!value || typeof value !== 'object') {
    return false
  }
  const item = value as Record<string, unknown>
  return (
    item.kind === 'note' &&
    isPositiveInt(item.accountId) &&
    typeof item.requestId === 'string' &&
    item.requestId.length > 0 &&
    isPositiveInt(item.courseId) &&
    isPositiveInt(item.videoId) &&
    isFiniteNonNegative(item.timestampSeconds) &&
    typeof item.text === 'string' &&
    typeof item.createdAt === 'string'
  )
}

function isPendingProgress(value: unknown): value is PendingProgressEvent {
  if (!value || typeof value !== 'object') {
    return false
  }
  const item = value as Record<string, unknown>
  return (
    item.kind === 'progress' &&
    isPositiveInt(item.accountId) &&
    isPositiveInt(item.sessionId) &&
    isPositiveInt(item.sequence) &&
    isPositiveInt(item.courseId) &&
    isPositiveInt(item.videoId) &&
    isFiniteNonNegative(item.fromSeconds) &&
    isFiniteNonNegative(item.toSeconds) &&
    isFiniteNonNegative(item.positionSeconds) &&
    isFiniteNonNegative(item.activeSeconds) &&
    typeof item.playbackRate === 'number' &&
    Number.isFinite(item.playbackRate) &&
    item.playbackRate >= 0.5 &&
    item.playbackRate <= 2 &&
    typeof item.createdAt === 'string'
  )
}

function isRecoveryEntry(value: unknown): value is RecoveryEntry {
  return isPendingNote(value) || isPendingProgress(value)
}

export function loadAccountRecovery(accountId: number): RecoveryEntry[] {
  if (!storageAvailable() || !Number.isInteger(accountId) || accountId <= 0) {
    return []
  }
  try {
    const raw = globalThis.localStorage.getItem(storageKey(accountId))
    if (!raw) {
      return []
    }
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed
      .filter(isRecoveryEntry)
      .filter((entry) => entry.accountId === accountId)
      .sort((left, right) => left.createdAt.localeCompare(right.createdAt))
  } catch {
    return []
  }
}

function saveAccountRecovery(accountId: number, entries: RecoveryEntry[]) {
  if (!storageAvailable()) {
    return
  }
  try {
    if (entries.length === 0) {
      globalThis.localStorage.removeItem(storageKey(accountId))
      return
    }
    globalThis.localStorage.setItem(storageKey(accountId), JSON.stringify(entries))
  } catch {
    // Storage failures are non-fatal; the network save result remains authoritative.
  }
}

export function upsertPendingNote(pending: PendingNote) {
  const entries = loadAccountRecovery(pending.accountId).filter(
    (entry) => !(entry.kind === 'note' && entry.requestId === pending.requestId)
  )
  entries.push(pending)
  saveAccountRecovery(pending.accountId, entries)
}

export function removePendingNote(accountId: number, requestId: string) {
  const entries = loadAccountRecovery(accountId).filter(
    (entry) => !(entry.kind === 'note' && entry.requestId === requestId)
  )
  saveAccountRecovery(accountId, entries)
}

export function upsertPendingEvent(pending: PendingProgressEvent) {
  const entries = loadAccountRecovery(pending.accountId).filter(
    (entry) =>
      !(
        entry.kind === 'progress' &&
        entry.sessionId === pending.sessionId &&
        entry.sequence === pending.sequence
      )
  )
  entries.push(pending)
  saveAccountRecovery(pending.accountId, entries)
}

export function removePendingEvent(
  accountId: number,
  sessionId: number,
  sequence: number
) {
  const entries = loadAccountRecovery(accountId).filter(
    (entry) =>
      !(
        entry.kind === 'progress' &&
        entry.sessionId === sessionId &&
        entry.sequence === sequence
      )
  )
  saveAccountRecovery(accountId, entries)
}

export function clearAccountRecovery(accountId: number) {
  if (!storageAvailable() || !Number.isInteger(accountId) || accountId <= 0) {
    return
  }
  try {
    globalThis.localStorage.removeItem(storageKey(accountId))
  } catch {
    // Nothing to clear.
  }
}
