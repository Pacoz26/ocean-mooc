<script setup lang="ts">
defineProps<{
  fieldId: string
  label: string
  error?: string
  hint?: string
  required?: boolean
}>()
</script>

<template>
  <div class="field">
    <label :for="fieldId">
      {{ label }}
      <span v-if="required" class="required" aria-hidden="true">*</span>
    </label>
    <slot />
    <p v-if="hint && !error" :id="`${fieldId}-hint`" class="hint">{{ hint }}</p>
    <p v-if="error" :id="`${fieldId}-error`" class="error" role="alert">{{ error }}</p>
  </div>
</template>

<style scoped>
.field {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  margin-bottom: 1rem;
}

label {
  font-weight: 600;
  font-size: 0.9rem;
}

.required {
  color: var(--danger);
  margin-left: 0.15rem;
}

.hint {
  margin: 0;
  color: var(--muted);
  font-size: 0.82rem;
}

.error {
  margin: 0;
  color: var(--danger);
  font-size: 0.82rem;
}

:deep(input),
:deep(select) {
  width: 100%;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
}

:deep(input:focus),
:deep(select:focus) {
  outline: 2px solid rgba(20, 124, 137, 0.35);
  outline-offset: 1px;
  border-color: var(--accent);
}
</style>
