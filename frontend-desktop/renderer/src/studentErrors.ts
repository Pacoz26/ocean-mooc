import type { BridgeError } from './api'

export function mapStudentError(error: BridgeError): string {
  if (error.status === 401) {
    return '登录状态已失效，请重新登录'
  }
  if (error.status === 403 && error.code === 'ENROLLMENT_REQUIRED') {
    return '请先加入课程后再查看学习资源'
  }
  if (error.status === 403) {
    return '当前账号无权访问该内容'
  }
  if (error.status === 404) {
    return '课程未发布、已下架或不存在'
  }
  if (error.status === 409 && error.code === 'ENROLLMENT_CONFLICT') {
    return '已加入课程，请刷新查看'
  }
  if (error.status === 400) {
    return error.message || '请求参数格式不正确'
  }
  if (error.status === 0) {
    return error.message || '无法连接服务器，请检查网络后重试'
  }
  if (error.status >= 500) {
    return error.correlationId
      ? `${error.message || '服务暂时不可用，请稍后重试'}（关联号：${error.correlationId}）`
      : error.message || '服务暂时不可用，请稍后重试'
  }
  return error.message || '操作失败，请重试'
}

export function isSessionExpired(error: BridgeError): boolean {
  return error.status === 401
}

export function mapNoteError(error: BridgeError): string {
  if (error.status === 404) {
    return '笔记不存在或不可访问'
  }
  if (error.status === 409 && error.code === 'VERSION_CONFLICT') {
    return '笔记已被其他窗口修改，当前草稿已保留，请刷新最新笔记后再确认保存。'
  }
  if (error.status === 409 && error.code === 'COURSE_STATE_CONFLICT') {
    return '课程未发布或已下架，不能新建笔记。'
  }
  return mapStudentError(error)
}
