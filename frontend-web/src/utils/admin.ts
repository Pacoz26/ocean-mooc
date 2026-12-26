import { ApiError } from '../api/http'
import type { AuditAction, AuditResult } from '../api/admin'
import type { Role } from '../api/types'
import { fromLocalInput, toLocalInput } from './quiz'

export const auditActionLabels: Record<AuditAction, string> = {
  SUBMIT: '提交审核',
  REVISE: '开始修订',
  APPROVE: '审核通过',
  REJECT: '驳回',
  OFFLINE: '下架',
  USER_FREEZE: '冻结用户',
  USER_UNFREEZE: '解冻用户',
  TEACHER_GRANT: '授予教师',
  TEACHER_REVOKE: '撤销教师',
  EXPORT_CSV: '导出学情 CSV'
}

export const auditResultLabels: Record<AuditResult, string> = {
  SUCCESS: '成功',
  FAILURE: '失败'
}

export const roleLabels: Record<Role, string> = {
  STUDENT: '学生',
  TEACHER: '教师',
  ADMIN: '管理员'
}

export function userAdminErrorMessage(error: unknown, fallback = '用户管理操作失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  if (error.code === 'USER_STATE_CONFLICT') {
    if (error.message.includes('own account')) {
      return '不能修改当前登录管理员自身账号。'
    }
    if (error.message.includes('ADMIN accounts')) {
      return '管理员账号受保护，不能冻结或修改角色。'
    }
    if (error.message.includes('still owns courses')) {
      return '该教师名下仍有课程，不能撤销教师角色；请先转移或处理其课程。'
    }
    if (error.message.includes('does not have the TEACHER role')) {
      return '该用户当前没有教师角色，无需重复撤销。'
    }
    return error.message || '用户当前状态不允许此操作。'
  }
  if (error.code === 'VALIDATION_ERROR') {
    return error.message || '输入不符合要求，请检查后重试。'
  }
  if (error.code === 'NOT_FOUND') {
    return '用户不存在或不可访问，请刷新列表。'
  }
  if (error.code === 'TIMEOUT' || error.code === 'NETWORK_ERROR') {
    return error.message
  }
  if (error.status === 401) {
    return '登录状态已失效，请重新登录。'
  }
  if (error.status === 403) {
    return '仅管理员可管理用户与角色。'
  }
  if (error.status >= 500) {
    return `服务暂时不可用，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
  }
  return error.message || fallback
}

export function auditLogErrorMessage(error: unknown, fallback = '操作日志加载失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  if (error.code === 'VALIDATION_ERROR') {
    return error.message || '筛选条件不合法，请检查后重试。'
  }
  if (error.status === 401) {
    return '登录状态已失效，请重新登录。'
  }
  if (error.status === 403) {
    return '仅管理员可查看操作日志。'
  }
  if (error.code === 'TIMEOUT' || error.code === 'NETWORK_ERROR') {
    return error.message
  }
  if (error.status >= 500) {
    return `服务暂时不可用，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
  }
  return error.message || fallback
}

export function statisticsErrorMessage(error: unknown, fallback = '学情统计加载失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  if (error.code === 'VALIDATION_ERROR') {
    return error.message || '筛选条件不合法，请检查后重试。'
  }
  if (error.code === 'NOT_FOUND') {
    return '课程不存在或无权查看。'
  }
  if (error.code === 'TIMEOUT' || error.code === 'NETWORK_ERROR') {
    return error.message
  }
  if (error.status === 401) {
    return '登录状态已失效，请重新登录。'
  }
  if (error.status === 403) {
    return '仅课程所有者教师可查看学情。'
  }
  if (error.status >= 500) {
    return `服务暂时不可用，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
  }
  return error.message || fallback
}

export function formatDurationSeconds(rawSeconds: number | null | undefined): string {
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

export function formatPercent(value: number | null | undefined, fallback = '暂无'): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return fallback
  }
  return `${Number(value).toFixed(2).replace(/\.?0+$/, '')}%`
}

export function formatScoreValue(value: number | null | undefined, fallback = '暂无'): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) {
    return fallback
  }
  return Number(value).toFixed(2).replace(/\.?0+$/, '')
}

export interface RangeValidation {
  error: string
  from: string | null
  to: string | null
}

export function validateAndConvertRange(fromLocal: string, toLocal: string): RangeValidation {
  let from: string | null = null
  let to: string | null = null
  if (fromLocal.trim()) {
    from = fromLocalInput(fromLocal)
    if (!from) {
      return { error: '开始时间格式无效', from: null, to: null }
    }
  }
  if (toLocal.trim()) {
    to = fromLocalInput(toLocal)
    if (!to) {
      return { error: '结束时间格式无效', from: null, to: null }
    }
  }
  if (from && to && new Date(from).getTime() >= new Date(to).getTime()) {
    return {
      error: '结束时间必须晚于开始时间（按本地时区换算为 UTC 后比较）',
      from: null,
      to: null
    }
  }
  return { error: '', from, to }
}

export function exportErrorMessage(error: unknown, fallback = '导出失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  if (error.status === 401) {
    return '登录状态已失效，请重新登录后再导出'
  }
  if (error.status === 403) {
    return '当前账号无权导出该课程学情'
  }
  if (error.status === 404) {
    return '课程不存在或无权导出'
  }
  if (error.code === 'INVALID_EXPORT_RESPONSE') {
    return '服务器返回的不是 CSV 文件，已取消下载'
  }
  if (error.code === 'VALIDATION_ERROR') {
    return error.message || '导出参数不符合要求，请调整筛选范围后重试'
  }
  if (error.status === 0) {
    return error.message || '网络不可用，请检查连接后重试'
  }
  if (error.status >= 500) {
    return `导出失败，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
  }
  return error.message || fallback
}

export function triggerFileDownload(blob: Blob, filename: string): void {
  const objectUrl = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = objectUrl
  anchor.download = filename
  anchor.rel = 'noopener'
  anchor.style.display = 'none'
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  // Give Chromium/Edge/Firefox time to start the download before revoking the object URL.
  window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000)
}

export { toLocalInput }
