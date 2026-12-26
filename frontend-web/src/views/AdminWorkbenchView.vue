<script setup lang="ts">
import WorkspaceSummary from '../components/WorkspaceSummary.vue'

const modules = [
  {
    label: '分类维护',
    to: '/admin/categories',
    description: '维护两级分类树、同级排序与启停。'
  },
  {
    label: '课程审核',
    to: '/admin/courses',
    description: '查看待审队列并进入双栏审核详情。'
  },
  {
    label: '课程状态',
    to: '/admin/courses?status=ALL',
    description: '按状态筛选全部课程，查看已发布与已下架记录。'
  },
  {
    label: '用户与角色',
    to: '/admin/users',
    description: '搜索用户、冻结/解冻、授予或撤销教师角色。'
  },
  {
    label: '操作日志',
    to: '/admin/audit-logs',
    description: '查询审核、用户管理与 CSV 导出的成功/失败审计。'
  }
]
</script>

<template>
  <WorkspaceSummary
    workspace="admin"
    heading="管理员工作台"
    description="管理员工作台仅限 ADMIN 角色访问；管理员不会自动继承教师或学生权限。"
    :modules="modules"
  />
</template>
