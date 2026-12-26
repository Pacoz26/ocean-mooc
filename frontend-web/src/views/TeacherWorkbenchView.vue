<script setup lang="ts">
import WorkspaceSummary from '../components/WorkspaceSummary.vue'

const modules = [
  {
    label: '课程管理',
    to: '/teacher/courses',
    description: '查看本人课程、创建草稿并进入编辑。'
  },
  {
    label: '章节与资源',
    to: '/teacher/courses?select=chapters',
    description: '先选择课程，再维护章节、视频和课件。'
  },
  {
    label: '练习配置',
    to: '/teacher/courses?select=quiz',
    description: '选择课程章节配置单选题或判断题。'
  },
  {
    label: '学生名单',
    to: '/teacher/courses?select=roster',
    description: '选择课程查看选课名单与个人学习详情。'
  },
  {
    label: '学情统计',
    to: '/teacher/courses?select=statistics',
    description: '选择课程查看完成度、时长、测验与 CSV 导出。'
  }
]
</script>

<template>
  <WorkspaceSummary
    workspace="teacher"
    heading="教师工作台"
    description="仅展示当前教师账号可用的课程建设、审核修订与学情入口；管理员不会自动继承教师权限。"
    :modules="modules"
  />
</template>
