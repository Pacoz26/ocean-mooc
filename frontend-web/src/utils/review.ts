import type { ReviewStatus } from '../api/course'

export const reviewStatusLabels: Record<ReviewStatus, string> = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  OFFLINE: '已下架'
}

export function validateReviewComment(value: string, required: boolean): string {
  const trimmed = value.trim()
  if (required && !trimmed) {
    return '请填写原因'
  }
  if (trimmed.length > 500) {
    return '原因不能超过 500 个字符'
  }
  return ''
}
