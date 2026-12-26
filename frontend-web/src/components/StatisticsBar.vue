<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    label: string
    percent: number | null | undefined
    valueText?: string
    detail?: string
    tone?: 'accent' | 'success' | 'warning' | 'muted'
    testid?: string
  }>(),
  { tone: 'accent' }
)

const numeric = computed(() => {
  const value = Number(props.percent)
  return Number.isFinite(value) ? Math.min(Math.max(value, 0), 100) : 0
})

const widthStyle = computed(() => ({ width: `${numeric.value}%` }))

const accessibleValue = computed(() => {
  if (props.valueText) {
    return props.valueText
  }
  if (props.percent === null || props.percent === undefined) {
    return '暂无'
  }
  return `${numeric.value}%`
})
</script>

<template>
  <div class="stat-bar" :data-testid="props.testid">
    <div class="bar-head">
      <span class="bar-label" :title="props.label">{{ props.label }}</span>
      <span class="bar-value">{{ accessibleValue }}</span>
    </div>
    <div
      class="bar-track"
      role="img"
      :aria-label="`${props.label}：${accessibleValue}`"
    >
      <span class="bar-fill" :class="props.tone" :style="widthStyle"></span>
    </div>
    <p v-if="props.detail" class="bar-detail">{{ props.detail }}</p>
  </div>
</template>

<style scoped>
.stat-bar {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}

.bar-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 10px;
  align-items: baseline;
}

.bar-label {
  color: #334c5f;
  font-size: 0.84rem;
  line-height: 1.45;
  overflow-wrap: anywhere;
}

.bar-value {
  color: #2f4b5d;
  font-size: 0.82rem;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.bar-track {
  height: 10px;
  border-radius: 999px;
  background: #e6edf0;
  overflow: hidden;
}

.bar-fill {
  display: block;
  height: 100%;
  min-width: 0;
  border-radius: inherit;
  background: var(--accent);
  transition: width 0.2s ease;
}

.bar-fill.success {
  background: var(--success);
}

.bar-fill.warning {
  background: var(--warn);
}

.bar-fill.muted {
  background: #93a9b7;
}

.bar-detail {
  margin: 0;
  color: var(--muted);
  font-size: 0.76rem;
  line-height: 1.45;
}
</style>
