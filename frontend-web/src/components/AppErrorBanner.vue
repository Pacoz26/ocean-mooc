<script setup lang="ts">
withDefaults(
  defineProps<{
    message: string
    correlationId?: string
    retryLabel?: string
  }>(),
  { retryLabel: '重试' }
)

const emit = defineEmits<{
  (event: 'retry'): void
}>()
</script>

<template>
  <div class="error-banner" role="alert">
    <div class="text">
      <strong>{{ message }}</strong>
      <p v-if="correlationId" class="correlation">关联号：{{ correlationId }}</p>
    </div>
    <button type="button" @click="emit('retry')">{{ retryLabel }}</button>
  </div>
</template>

<style scoped>
.error-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.75rem 0.9rem;
  border: 1px solid #efc8c2;
  border-radius: 8px;
  background: var(--danger-soft);
  color: var(--danger);
  margin-bottom: 1rem;
}

.text strong {
  font-weight: 600;
}

.correlation {
  margin: 0.25rem 0 0;
  font-size: 0.8rem;
  color: var(--danger);
}

button {
  padding: 0.35rem 0.75rem;
  border: 1px solid #e3aaa4;
  border-radius: 5px;
  background: #fff;
  color: var(--danger);
  cursor: pointer;
}
</style>
