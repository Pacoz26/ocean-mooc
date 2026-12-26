import { ApiError } from '../api/http'

export function isVersionConflict(error: unknown): boolean {
  return error instanceof ApiError && error.code === 'VERSION_CONFLICT'
}

export function isResultUnknown(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    (error.status === 0 || error.code === 'TIMEOUT' || error.status >= 500)
  )
}

export function apiErrorMessage(error: unknown, fallback = '操作失败，请重试'): string {
  if (!(error instanceof ApiError)) {
    return error instanceof Error && error.message ? error.message : fallback
  }
  switch (error.code) {
    case 'CATEGORY_IN_USE':
      return '该分类正在被课程使用或仍有子分类，不能删除；请改为停用。'
    case 'CATEGORY_NAME_TAKEN':
      return '同级下已存在同名分类，请更换名称。'
    case 'ORDER_CONFLICT':
      return '同级排序号已被占用，请刷新后重试。'
    case 'VERSION_CONFLICT':
      return '课程版本已变化，请刷新最新版本后重试。'
    case 'COURSE_STATE_CONFLICT':
      if (error.message.includes('Video URL length')) {
        return '首次发布后的视频只能替换为同长度 URL。'
      }
      return '当前课程状态不允许此操作（非草稿、首次发布后结构冻结或内容不完整）。'
    case 'VALIDATION_ERROR':
      return error.message || '输入不符合要求，请检查后重试。'
    case 'BAD_REQUEST':
      return '请求参数不合法，请检查后重试。'
    case 'AUTH_FORBIDDEN':
      return '当前账号无权执行此操作。'
    case 'NOT_FOUND':
      return '课程、分类或资源不存在，或无权访问。'
    case 'TIMEOUT':
    case 'NETWORK_ERROR':
      return error.message
    default:
      if (error.status === 401) {
        return '登录状态已失效，请重新登录。'
      }
      if (error.status === 403) {
        return '当前账号无权执行此操作。'
      }
      if (error.status === 404) {
        return '请求的资源不存在或无权访问。'
      }
      if (error.status >= 500) {
        return `服务暂时不可用，请稍后重试${error.correlationId ? `（关联号：${error.correlationId}）` : ''}`
      }
      return error.message || fallback
  }
}
