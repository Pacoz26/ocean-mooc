<script setup lang="ts">
import AppShell from './AppShell.vue'

const navItems = [
  {
    label: '工作台',
    to: '/admin',
    available: true,
    active: (path: string) => path === '/admin'
  },
  {
    label: '分类维护',
    to: '/admin/categories',
    available: true,
    active: (path: string) => path === '/admin/categories'
  },
  {
    label: '课程审核',
    to: '/admin/courses',
    available: true,
    active: (path: string, status: string) =>
      (path === '/admin/courses' || /^\/admin\/courses\/\d+$/.test(path)) &&
      (status === 'PENDING_REVIEW' || status === 'all')
  },
  {
    label: '课程状态',
    to: '/admin/courses?status=ALL',
    available: true,
    active: (path: string, status: string) =>
      (path === '/admin/courses' || /^\/admin\/courses\/\d+$/.test(path)) &&
      ['ALL', 'PUBLISHED', 'OFFLINE'].includes(status)
  },
  {
    label: '用户与角色',
    to: '/admin/users',
    available: true,
    active: (path: string) => path === '/admin/users'
  },
  {
    label: '操作日志',
    to: '/admin/audit-logs',
    available: true,
    active: (path: string) => path === '/admin/audit-logs'
  }
]
</script>

<template>
  <AppShell workspace="admin" :nav-items="navItems" />
</template>
