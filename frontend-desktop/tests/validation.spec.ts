import { describe, expect, it } from 'vitest'
import {
  hasErrors,
  utf8ByteLength,
  validateLogin,
  validateRegister
} from '../renderer/src/validation'

describe('desktop credential validation', () => {
  it('accepts valid registration input and rejects short or malformed fields', () => {
    const valid = { username: 'student01', email: 'student01@oceanmooc.local', password: 'Student@12345' }
    expect(validateRegister(valid)).toEqual({})
    expect(hasErrors(validateRegister(valid))).toBe(false)

    expect(validateRegister({ ...valid, username: 'ab' }).username).toContain('3-64')
    expect(validateRegister({ ...valid, email: 'not-an-email' }).email).toBeTruthy()
    expect(validateRegister({ ...valid, email: `${'a'.repeat(125)}@example.com` }).email).toContain('128')
    expect(validateRegister({ ...valid, password: 'short' }).password).toContain('8-72')
    expect(validateRegister({ ...valid, password: ' '.repeat(12) }).password).toBeTruthy()
  })

  it('enforces the 72 UTF-8 byte limit rather than character count', () => {
    const bytes90 = '密'.repeat(30)
    expect(utf8ByteLength(bytes90)).toBe(90)
    expect(validateRegister({ username: 'student01', email: 'a@b.co', password: bytes90 }).password).toContain('72 字节')
    expect(validateRegister({ username: 'student01', email: 'a@b.co', password: '密'.repeat(24) })).toEqual({})

    expect(hasErrors(validateLogin({ username: 'student', password: bytes90 }))).toBe(true)
  })

  it('does not trim password and requires nonblank login fields', () => {
    expect(validateLogin({ username: ' ', password: 'x' }).username).toBeTruthy()
    expect(validateLogin({ username: 'student', password: '   ' }).password).toBeTruthy()
    expect(validateLogin({ username: 'student', password: ' Pass@12345 ' })).toEqual({})
  })
})
