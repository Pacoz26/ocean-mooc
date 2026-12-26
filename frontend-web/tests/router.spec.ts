import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { createMemoryHistory } from 'vue-router'
import { createAppRouter } from '../src/router'
import { authState, clearSession } from '../src/stores/auth'
import type { Role } from '../src/api/types'

function setProfile(username: string, role: Role, roles: Role[]): void {
  authState.token = 'token'
  authState.sessionChecked = true
  authState.restoring = false
  authState.restoringError = ''
  authState.profile = {
    id: 1,
    username,
    email: `${username}@oceanmooc.local`,
    role,
    displayName: username,
    roles
  }
}

describe('web router guards', () => {
  beforeEach(() => {
    clearSession()
    sessionStorage.clear()
  })

  afterEach(() => {
    clearSession()
  })

  it('redirects anonymous users away from protected workspaces', async () => {
    authState.sessionChecked = true
    const router = createAppRouter(createMemoryHistory())
    await router.push('/teacher')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('login')
    expect(router.currentRoute.value.query.redirect).toBe('/teacher')
  })

  it('rejects a teacher who opens the admin workspace directly', async () => {
    setProfile('teacher', 'TEACHER', ['TEACHER'])
    const router = createAppRouter(createMemoryHistory())
    await router.push('/admin')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('forbidden')
  })

  it('rejects a student-only profile at web workspaces', async () => {
    setProfile('student', 'STUDENT', ['STUDENT'])
    const router = createAppRouter(createMemoryHistory())
    await router.push('/teacher')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('forbidden')
  })

  it('opens the teacher and admin workspaces only for granted roles', async () => {
    setProfile('teacher', 'TEACHER', ['TEACHER'])
    const teacherRouter = createAppRouter(createMemoryHistory())
    await teacherRouter.push('/teacher')
    await teacherRouter.isReady()
    expect(teacherRouter.currentRoute.value.name).toBe('teacher-workbench')

    await teacherRouter.push('/teacher/courses')
    expect(teacherRouter.currentRoute.value.name).toBe('teacher-courses')
    await teacherRouter.push('/teacher/courses/12')
    expect(teacherRouter.currentRoute.value.name).toBe('teacher-course-edit')
    await teacherRouter.push('/admin/categories')
    expect(teacherRouter.currentRoute.value.name).toBe('forbidden')

    clearSession()
    setProfile('admin', 'ADMIN', ['ADMIN'])
    const adminRouter = createAppRouter(createMemoryHistory())
    await adminRouter.push('/admin')
    await adminRouter.isReady()
    expect(adminRouter.currentRoute.value.name).toBe('admin-workbench')

    await adminRouter.push('/admin/categories')
    expect(adminRouter.currentRoute.value.name).toBe('admin-categories')
    await adminRouter.push('/admin/courses/501')
    expect(adminRouter.currentRoute.value.name).toBe('admin-course-review')
    expect(adminRouter.currentRoute.value.params.courseId).toBe('501')
    expect(adminRouter.currentRoute.value.matched.some((record) => record.name === 'admin-courses')).toBe(true)
    await adminRouter.push('/teacher/courses')
    expect(adminRouter.currentRoute.value.name).toBe('forbidden')

    await adminRouter.push('/teacher')
    expect(adminRouter.currentRoute.value.name).toBe('forbidden')
  })

  it('requires dual-role users to choose a workspace and redirects single-role users', async () => {
    setProfile('dual', 'STUDENT', ['STUDENT', 'TEACHER', 'ADMIN'])
    const dualRouter = createAppRouter(createMemoryHistory())
    await dualRouter.push('/select-workspace')
    await dualRouter.isReady()
    expect(dualRouter.currentRoute.value.name).toBe('select-workspace')

    await dualRouter.push('/teacher')
    expect(dualRouter.currentRoute.value.name).toBe('teacher-workbench')
    await dualRouter.push('/admin')
    expect(dualRouter.currentRoute.value.name).toBe('admin-workbench')

    clearSession()
    setProfile('teacher', 'TEACHER', ['TEACHER'])
    const singleRouter = createAppRouter(createMemoryHistory())
    await singleRouter.push('/select-workspace')
    await singleRouter.isReady()
    expect(singleRouter.currentRoute.value.path).toBe('/teacher')
  })

  it('redirects an already logged-in user away from /login', async () => {
    setProfile('teacher', 'TEACHER', ['TEACHER'])
    const router = createAppRouter(createMemoryHistory())
    await router.push('/login')
    await router.isReady()
    expect(router.currentRoute.value.path).toBe('/teacher')
  })
})
