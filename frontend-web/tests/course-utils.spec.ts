import { describe, expect, it } from 'vitest'
import { ApiError } from '../src/api/http'
import {
  completenessLabel,
  isHttpUrl,
  reorderIds,
  validateAttachmentInput,
  validateBasicInfo,
  validateVideoInput
} from '../src/utils/course'
import { apiErrorMessage, isResultUnknown, isVersionConflict } from '../src/utils/errors'

describe('course validation and helpers', () => {
  it('accepts only credential-free http/https URLs without whitespace', () => {
    expect(isHttpUrl('https://example.com/a.mp4')).toBe(true)
    expect(isHttpUrl('http://localhost:38443/media/sample.mp4?v=1')).toBe(true)
    expect(isHttpUrl('javascript:alert(1)')).toBe(false)
    expect(isHttpUrl('file:///C:/secret.txt')).toBe(false)
    expect(isHttpUrl('ftp://example.com/a.mp4')).toBe(false)
    expect(isHttpUrl('https://user:pass@example.com/a.mp4')).toBe(false)
    expect(isHttpUrl('https://example.com/has space.mp4')).toBe(false)
    expect(isHttpUrl(`https://example.com/${'a'.repeat(520)}`)).toBe(false)
  })

  it('validates course basic fields, video duration and attachment fields', () => {
    expect(validateBasicInfo({ courseName: '', coverUrl: '', description: '' }).courseName).toBeTruthy()
    expect(
      validateBasicInfo({ courseName: 'a'.repeat(121), coverUrl: 'bad', description: 'x'.repeat(2001) })
    ).toEqual({
      courseName: expect.stringContaining('120'),
      coverUrl: expect.stringContaining('http/https'),
      description: expect.stringContaining('2000')
    })
    expect(validateVideoInput({ title: '视频', url: 'https://example.com/v.mp4', durationSeconds: 0 })).toContain(
      '正整数'
    )
    expect(validateVideoInput({ title: '', url: 'https://example.com/v.mp4', durationSeconds: 1 })).toContain(
      '标题'
    )
    expect(validateAttachmentInput({ name: '课件', url: 'javascript:alert(1)' })).toContain('http/https')
  })

  it('reorders ids and labels completeness errors', () => {
    const items = [{ id: 1 }, { id: 2 }, { id: 3 }]
    expect(reorderIds(items, 0, 1)).toEqual([2, 1, 3])
    expect(reorderIds(items, 2, -1)).toEqual([1, 3, 2])
    expect(reorderIds(items, 0, -1)).toBeNull()
    expect(reorderIds(items, 2, 1)).toBeNull()
    expect(
      completenessLabel({ code: 'VIDEO_NOT_VALID', message: 'Video 1 has not been confirmed valid' })
    ).toContain('未确认有效')
    expect(completenessLabel({ code: 'UNKNOWN', message: 'raw' })).toBe('raw')
  })

  it('maps API errors without exposing stack traces', () => {
    expect(apiErrorMessage(new ApiError(409, 'CATEGORY_IN_USE', 'in use'))).toContain('不能删除')
    expect(apiErrorMessage(new ApiError(409, 'CATEGORY_NAME_TAKEN', 'duplicate'))).toContain('同名')
    expect(apiErrorMessage(new ApiError(409, 'VERSION_CONFLICT', 'conflict'))).toContain('刷新最新版本')
    expect(apiErrorMessage(new ApiError(409, 'COURSE_STATE_CONFLICT', 'frozen'))).toContain('结构冻结')
    expect(
      apiErrorMessage(
        new ApiError(409, 'COURSE_STATE_CONFLICT', 'Video URL length is frozen after first publication')
      )
    ).toContain('同长度')
    expect(apiErrorMessage(new ApiError(500, 'INTERNAL_ERROR', 'Internal error', 'corr-9'))).toContain(
      'corr-9'
    )
    expect(apiErrorMessage(new ApiError(0, 'NETWORK_ERROR', '网络不可用'))).toContain('网络不可用')
    expect(isVersionConflict(new ApiError(409, 'VERSION_CONFLICT', 'x'))).toBe(true)
    expect(isResultUnknown(new ApiError(0, 'TIMEOUT', 'x'))).toBe(true)
    expect(isResultUnknown(new ApiError(400, 'VALIDATION_ERROR', 'x'))).toBe(false)
  })
})
