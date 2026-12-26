import type { BridgeError, ProgressEventPayload } from './api'

export interface LearningSessionRef {
  videoId: number
  sessionId: number | null
  nextSequence: number
  promise: Promise<number | null>
}

export class SerialQueue {
  private chain: Promise<unknown> = Promise.resolve()

  enqueue<T>(task: () => Promise<T>): Promise<T> {
    const result = this.chain.then(task, task)
    this.chain = result.catch(() => undefined)
    return result
  }

  async idle(): Promise<void> {
    await this.chain
  }
}

let flushHandler: (() => Promise<void>) | null = null

export function registerLearningFlushHandler(handler: (() => Promise<void>) | null) {
  flushHandler = handler
}

export async function flushLearningProgress(): Promise<void> {
  if (flushHandler) {
    await flushHandler()
  }
}

export function buildEventPayload(
  sessionId: number,
  sequence: number,
  fromSeconds: number,
  toSeconds: number,
  positionSeconds: number,
  activeSeconds: number,
  playbackRate: number
): ProgressEventPayload {
  return {
    sessionId,
    sequence,
    fromSeconds,
    toSeconds,
    positionSeconds,
    activeSeconds,
    playbackRate
  }
}

export function isUnconfirmedError(error: BridgeError): boolean {
  return error.status === 0 || error.status >= 500
}

export function mapProgressError(error: BridgeError): string {
  if (error.status === 401) {
    return '登录状态已失效，请重新登录'
  }
  if (error.status === 403 && error.code === 'ENROLLMENT_REQUIRED') {
    return '请先加入课程后再记录学习进度'
  }
  if (error.code === 'SESSION_INVALID') {
    return '学习会话已过期或失效，未补记时长'
  }
  if (error.code === 'SEQUENCE_CONFLICT' || error.code === 'REQUEST_CONFLICT') {
    return '进度事件序号冲突，已停止记录，请刷新后重新开始'
  }
  if (error.status === 409 && error.code === 'COURSE_STATE_CONFLICT') {
    return '课程未发布或已下架，无法继续记录学习进度'
  }
  if (error.status === 0) {
    return error.message || '进度未同步，请检查网络后重试'
  }
  if (error.status >= 500) {
    return error.message || '服务暂时不可用，进度未同步'
  }
  return error.message || '进度记录失败'
}
