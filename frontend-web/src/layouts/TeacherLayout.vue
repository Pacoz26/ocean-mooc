<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppShell from './AppShell.vue'

const route = useRoute()

const courseId = computed(() => {
  const raw = Number(route.params.courseId)
  return Number.isInteger(raw) && raw > 0 ? raw : null
})
const chapterId = computed(() => {
  const raw = Number(route.params.chapterId)
  return Number.isInteger(raw) && raw > 0 ? raw : null
})

const courseContext = computed(() =>
  courseId.value ? `/teacher/courses/${courseId.value}` : '/teacher/courses'
)

const navItems = computed(() => [
  {
    label: '工作台',
    to: '/teacher',
    available: true,
    active: (path: string) => path === '/teacher'
  },
  {
    label: '课程管理',
    to: '/teacher/courses',
    available: true,
    active: (path: string, _status: string, hash: string) =>
      path === '/teacher/courses' ||
      (/^\/teacher\/courses\/\d+$/.test(path) && hash !== '#chapters' && hash !== '#quiz-config')
  },
  {
    label: '章节与资源',
    to: courseId.value ? `${courseContext.value}#chapters` : '/teacher/courses?select=chapters',
    available: true,
    active: (path: string, _status: string, hash: string) =>
      courseId.value !== null &&
      path === `/teacher/courses/${courseId.value}` &&
      hash === '#chapters'
  },
  {
    label: '练习配置',
    to: chapterId.value
      ? `/teacher/courses/${courseId.value}/chapters/${chapterId.value}/quiz`
      : courseId.value
        ? `${courseContext.value}#quiz-config`
        : '/teacher/courses?select=quiz',
    available: true,
    active: (path: string, _status: string, hash: string) =>
      (courseId.value !== null &&
        chapterId.value !== null &&
        path === `/teacher/courses/${courseId.value}/chapters/${chapterId.value}/quiz`) ||
      (courseId.value !== null &&
        path === `/teacher/courses/${courseId.value}` &&
        hash === '#quiz-config')
  },
  {
    label: '学生名单',
    to: courseId.value ? `${courseContext.value}/statistics#roster` : '/teacher/courses?select=roster',
    available: true,
    active: (path: string, _status: string, hash: string) =>
      courseId.value !== null &&
      path === `/teacher/courses/${courseId.value}/statistics` &&
      hash === '#roster'
  },
  {
    label: '学情统计',
    to: courseId.value ? `${courseContext.value}/statistics` : '/teacher/courses?select=statistics',
    available: true,
    active: (path: string, _status: string, hash: string) =>
      courseId.value !== null &&
      path === `/teacher/courses/${courseId.value}/statistics` &&
      hash !== '#roster'
  }
])
</script>

<template>
  <AppShell workspace="teacher" :nav-items="navItems" />
</template>
