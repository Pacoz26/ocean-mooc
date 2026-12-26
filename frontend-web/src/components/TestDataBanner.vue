<script setup lang="ts">
import { testDataEnabled } from '../config'
</script>

<template>
  <div v-if="testDataEnabled" class="test-data-banner" role="status">
    测试数据模式已开启：页面仍读取真实后端（demo profile），不会伪造响应。
  </div>
</template>

<style scoped>
.test-data-banner {
  padding: 0.45rem 1rem;
  background: var(--warn-soft);
  color: #8a4f16;
  border-bottom: 1px solid #ecd2b3;
  font-size: 0.82rem;
  text-align: center;
}
</style>
