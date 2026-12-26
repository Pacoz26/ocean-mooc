import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import { desktopState } from './store'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: () => (desktopState.profile ? '/home' : '/login')
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('./views/LoginView.vue'),
    meta: { public: true }
  },
  {
    path: '/home',
    name: 'home',
    component: () => import('./views/HomeView.vue'),
    meta: { requiresAuth: true, title: '我的学习' }
  },
  {
    path: '/courses',
    name: 'courses',
    component: () => import('./views/CourseCenterView.vue'),
    meta: { requiresAuth: true, title: '课程中心' }
  },
  {
    path: '/records',
    name: 'records',
    component: () => import('./views/LearningRecordsView.vue'),
    meta: { requiresAuth: true, title: '学习记录' }
  },
  {
    path: '/courses/:courseId',
    name: 'course-detail',
    component: () => import('./views/CourseDetailView.vue'),
    meta: { requiresAuth: true, title: '课程详情' }
  },
  {
    path: '/courses/:courseId/learn',
    name: 'learn',
    component: () => import('./views/CourseLearnView.vue'),
    meta: { requiresAuth: true, title: '课程学习' }
  },
  {
    path: '/courses/:courseId/quiz/:quizId',
    name: 'quiz',
    component: () => import('./views/QuizView.vue'),
    meta: { requiresAuth: true, title: '章节测验' }
  },
  {
    path: '/submissions',
    name: 'submissions',
    component: () => import('./views/QuizHistoryView.vue'),
    meta: { requiresAuth: true, title: '练习记录' }
  },
  {
    path: '/submissions/:submissionId',
    name: 'submission-detail',
    component: () => import('./views/QuizHistoryView.vue'),
    meta: { requiresAuth: true, title: '答卷详情' }
  },
  {
    path: '/player',
    name: 'player',
    component: () => import('./views/PlayerView.vue'),
    meta: { requiresAuth: true, title: '视频播放器' }
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

export function createDesktopRouter() {
  const router = createRouter({
    history: createWebHashHistory(),
    routes
  })

  router.beforeEach((to) => {
    if (to.meta.requiresAuth && !desktopState.profile) {
      return { name: 'login' }
    }
    if (to.name === 'login' && desktopState.profile) {
      return { name: 'home' }
    }
    return true
  })

  return router
}
