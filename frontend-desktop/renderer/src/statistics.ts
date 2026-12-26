import type { CourseStatus } from './api'

export function formatActiveDuration(rawSeconds: number | null | undefined): string {
  const seconds = Number(rawSeconds)
  if (!Number.isFinite(seconds) || seconds <= 0) {
    return '0 秒'
  }
  const rounded = Math.round(seconds)
  const hours = Math.floor(rounded / 3600)
  const minutes = Math.floor((rounded % 3600) / 60)
  const secs = rounded % 60
  const parts: string[] = []
  if (hours > 0) {
    parts.push(`${hours} 小时`)
  }
  if (minutes > 0) {
    parts.push(`${minutes} 分`)
  }
  if (secs > 0 || parts.length === 0) {
    parts.push(`${secs} 秒`)
  }
  return parts.join(' ')
}

export function formatStatPercent(value: number | null | undefined, fallback = '暂无'): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return fallback
  }
  return `${Number(value).toFixed(2).replace(/\.?0+$/, '')}%`
}

export function formatStatScore(value: number | null | undefined, fallback = '暂无'): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return fallback
  }
  return Number(value).toFixed(2).replace(/\.?0+$/, '')
}

export function formatPositionClock(rawSeconds: number): string {
  const seconds = Math.max(0, Math.floor(Number(rawSeconds) || 0))
  const mins = Math.floor(seconds / 60)
  const secs = seconds % 60
  return `${mins < 10 ? '0' : ''}${mins}:${secs < 10 ? '0' : ''}${secs}`
}

export function courseStatusText(status: CourseStatus): string {
  switch (status) {
    case 'DRAFT':
      return '草稿'
    case 'PENDING_REVIEW':
      return '待审核'
    case 'REJECTED':
      return '已驳回'
    case 'PUBLISHED':
      return '已发布'
    case 'OFFLINE':
      return '已下架'
    default:
      return status
  }
}
