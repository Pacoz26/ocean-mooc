<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    totalElements: number
    totalPages: number
    pageSizes?: number[]
  }>(),
  { pageSizes: () => [10, 20, 50, 100] }
)

const emit = defineEmits<{
  (event: 'update:page', page: number): void
  (event: 'update:size', size: number): void
}>()

const safeTotalPages = computed(() => Math.max(props.totalPages, 0))
const safePage = computed(() => Math.min(Math.max(props.page, 0), Math.max(safeTotalPages.value - 1, 0)))
const rangeStart = computed(() =>
  props.totalElements === 0 ? 0 : safePage.value * props.size + 1
)
const rangeEnd = computed(() => Math.min((safePage.value + 1) * props.size, props.totalElements))

function goTo(page: number): void {
  if (page < 0 || page >= safeTotalPages.value || page === safePage.value) {
    return
  }
  emit('update:page', page)
}

function changeSize(event: Event): void {
  const nextSize = Number((event.target as HTMLSelectElement).value)
  if (!Number.isInteger(nextSize) || nextSize <= 0 || nextSize > 100) {
    return
  }
  emit('update:size', nextSize)
  if (safePage.value !== 0) {
    emit('update:page', 0)
  }
}
</script>

<template>
  <nav class="pagination" aria-label="分页">
    <span class="summary">
      {{ totalElements === 0 ? '暂无数据' : `第 ${rangeStart}-${rangeEnd} 条，共 ${totalElements} 条` }}
    </span>
    <div class="controls">
      <label class="size">
        每页
        <select :value="size" aria-label="每页条数" @change="changeSize">
          <option v-for="option in pageSizes" :key="option" :value="option">{{ option }}</option>
        </select>
        条
      </label>
      <button type="button" :disabled="safePage <= 0" @click="goTo(safePage - 1)">上一页</button>
      <span class="page-indicator">
        {{ safeTotalPages === 0 ? '0 / 0' : `${safePage + 1} / ${safeTotalPages}` }}
      </span>
      <button
        type="button"
        :disabled="safeTotalPages === 0 || safePage >= safeTotalPages - 1"
        @click="goTo(safePage + 1)"
      >
        下一页
      </button>
    </div>
  </nav>
</template>

<style scoped>
.pagination {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.75rem 0;
  color: var(--muted);
  font-size: 0.88rem;
}

.controls {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

button {
  padding: 0.35rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 5px;
  background: #fff;
  cursor: pointer;
}

button:disabled {
  color: #98a9b5;
  cursor: not-allowed;
  background: #f6f9fa;
}

select {
  padding: 0.25rem 0.4rem;
  border: 1px solid var(--border-strong);
  border-radius: 4px;
  background: #fff;
}
</style>
