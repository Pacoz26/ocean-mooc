import { createRouter, createWebHistory, type RouteRecordRaw, type Router, type RouterHistory } from 'vue-router'
import {
  authState,
  canAccessWorkspace,
  hasWebAccess,
  resolveLandingPath,
  restoreSession
} from '../stores/auth'
import type { Role } from '../api/types'

declare module 'vue-router' {
  interface RouteMeta {
    public?: boolean
    requiresAuth?: boolean
    role?: Role
    anyWebRole?: boolean
    title?: string
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    redirect: () => {
      if (!authState.profile) {
        return '/login'
      }
      return resolveLandingPath(authState.profile.roles)
    }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/select-workspace',
    name: 'select-workspace',
    component: () => import('../views/SelectWorkspaceView.vue'),
    meta: { requiresAuth: true, anyWebRole: true, title: '选择工作台' }
  },
  {
    path: '/teacher',
    component: () => import('../layouts/TeacherLayout.vue'),
    meta: { requiresAuth: true, role: 'TEACHER' },
    children: [
      {
        path: '',
        name: 'teacher-workbench',
        component: () => import('../views/TeacherWorkbenchView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '教师工作台' }
      },
      {
        path: 'courses',
        name: 'teacher-courses',
        component: () => import('../views/TeacherCoursesView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '课程与章节' }
      },
      {
        path: 'courses/:courseId',
        name: 'teacher-course-edit',
        component: () => import('../views/TeacherCourseEditView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '编辑课程草稿' }
      },
      {
        path: 'courses/:courseId/chapters/:chapterId/quiz',
        name: 'teacher-quiz-edit',
        component: () => import('../views/TeacherQuizEditView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '章节测验配置' }
      },
      {
        path: 'courses/:courseId/submissions',
        name: 'teacher-submissions',
        component: () => import('../views/TeacherSubmissionsView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '测验提交与得分' }
      },
      {
        path: 'courses/:courseId/statistics',
        name: 'teacher-statistics',
        component: () => import('../views/TeacherStatisticsView.vue'),
        meta: { requiresAuth: true, role: 'TEACHER', title: '课程学情' }
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('../layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, role: 'ADMIN' },
    children: [
      {
        path: '',
        name: 'admin-workbench',
        component: () => import('../views/AdminWorkbenchView.vue'),
        meta: { requiresAuth: true, role: 'ADMIN', title: '管理员工作台' }
      },
      {
        path: 'categories',
        name: 'admin-categories',
        component: () => import('../views/AdminCategoriesView.vue'),
        meta: { requiresAuth: true, role: 'ADMIN', title: '分类维护' }
      },
      {
        path: 'courses',
        name: 'admin-courses',
        component: () => import('../views/AdminReviewsView.vue'),
        meta: { requiresAuth: true, role: 'ADMIN', title: '课程审核' },
        children: [
          {
            path: ':courseId',
            name: 'admin-course-review',
            component: () => import('../views/AdminCourseReviewView.vue'),
            props: { embedded: true },
            meta: { requiresAuth: true, role: 'ADMIN', title: '审核课程详情' }
          }
        ]
      },
      {
        path: 'users',
        name: 'admin-users',
        component: () => import('../views/AdminUsersView.vue'),
        meta: { requiresAuth: true, role: 'ADMIN', title: '用户与角色' }
      },
      {
        path: 'audit-logs',
        name: 'admin-audit-logs',
        component: () => import('../views/AdminAuditLogsView.vue'),
        meta: { requiresAuth: true, role: 'ADMIN', title: '操作日志' }
      }
    ]
  },
  {
    path: '/forbidden',
    name: 'forbidden',
    component: () => import('../views/ForbiddenView.vue'),
    meta: { title: '无权访问' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFoundView.vue'),
    meta: { public: true, title: '页面不存在' }
  }
]

export function createAppRouter(history: RouterHistory = createWebHistory()): Router {
  const router = createRouter({
    history,
    routes,
    scrollBehavior: (to, _from, savedPosition) => {
      if (savedPosition) {
        return savedPosition
      }
      if (to.hash) {
        return { el: to.hash, top: 16 }
      }
      return { top: 0 }
    }
  })

  router.beforeEach(async (to) => {
    if (!authState.sessionChecked) {
      await restoreSession()
    }

    const loggedIn = Boolean(authState.profile)

    if (to.meta.public && to.name === 'login' && loggedIn && authState.profile) {
      return resolveLandingPath(authState.profile.roles)
    }

    if (to.meta.requiresAuth && !loggedIn) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }

    if (to.meta.role && !canAccessWorkspace(to.meta.role)) {
      return { name: 'forbidden', query: { from: to.fullPath } }
    }

    if (to.meta.anyWebRole && (!authState.profile || !hasWebAccess(authState.profile.roles))) {
      return { name: 'login' }
    }

    if (to.name === 'select-workspace' && authState.profile) {
      const roles = authState.profile.roles
      if (!(roles.includes('ADMIN') && roles.includes('TEACHER'))) {
        return resolveLandingPath(roles)
      }
    }

    return true
  })

  router.afterEach((to) => {
    document.title = to.meta.title ? `${to.meta.title} · 海大 MOOC` : '海大 MOOC · 教师与管理端'
  })

  return router
}
