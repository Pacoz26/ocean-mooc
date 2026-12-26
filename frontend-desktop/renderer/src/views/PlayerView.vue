<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { playerConfig } from '../api'
import type { PlayerConfig } from '../api'
import { desktopState } from '../store'

interface SeekLog {
  before: number
  target: number
  actual: number
  errorSeconds: number
  ok: boolean
  createdAt: string
}

const videoEl = ref<HTMLVideoElement | null>(null)
const config = ref<PlayerConfig | null>(null)
const configError = ref('')
const mediaError = ref('')
const metadataReady = ref(false)
const duration = ref(0)
const currentTime = ref(0)
const playbackRate = ref(1)
const paused = ref(true)
const readyState = ref(0)
const networkState = ref(0)
const seekTarget = ref(20)
const seeking = ref(false)
const seekMessage = ref('')
const logs = ref<SeekLog[]>([])

const versionLabel = computed(() => {
  const info = desktopState.info
  return info ? `v${info.version} / Electron ${info.electron} / Chromium ${info.chrome}` : '-'
})

onMounted(async () => {
  const result = await playerConfig()
  if (!result.ok) {
    configError.value = result.error.message
    return
  }
  config.value = result.data
  if (!result.data.url) {
    configError.value = '未配置授权视频源（OCEAN_AUTHORIZED_VIDEO_URL）'
    return
  }
  await nextTick()
  const video = videoEl.value
  if (video) {
    video.src = result.data.url
    video.load()
  }
})

function syncMetadata(video: HTMLVideoElement): void {
  if (Number.isFinite(video.duration)) {
    duration.value = video.duration
  }
  currentTime.value = video.currentTime
  playbackRate.value = video.playbackRate
  paused.value = video.paused
  readyState.value = video.readyState
  networkState.value = video.networkState
}

function onLoadedMetadata(): void {
  const video = videoEl.value
  if (!video) {
    return
  }
  syncMetadata(video)
  metadataReady.value = true
  mediaError.value = ''
}

function onTimeUpdate(): void {
  if (videoEl.value) {
    syncMetadata(videoEl.value)
  }
}

function onMediaError(): void {
  const video = videoEl.value
  mediaError.value = video?.error
    ? `视频加载失败（错误码 ${video.error.code}），资源可能失效或网络中断，请重试或联系教师。`
    : '视频加载失败，资源可能失效或网络中断。'
  metadataReady.value = false
}

function onRetryMedia(): void {
  const video = videoEl.value
  if (!video || !config.value?.url) {
    return
  }
  mediaError.value = ''
  metadataReady.value = false
  logs.value = []
  video.src = config.value.url
  video.load()
}

async function seekTo(targetSeconds: number): Promise<void> {
  const video = videoEl.value
  if (!video || !metadataReady.value || mediaError.value) {
    seekMessage.value = '元数据尚未就绪或资源失败，暂不能定位'
    return
  }
  if (!Number.isFinite(targetSeconds)) {
    seekMessage.value = '请输入有效的时间点'
    return
  }
  const max = duration.value > 0 ? duration.value : targetSeconds
  const target = Math.min(Math.max(targetSeconds, 0), max)
  const media: HTMLVideoElement = video
  const before = media.currentTime
  seeking.value = true
  seekMessage.value = ''

  const seeked = await new Promise<boolean>((resolve) => {
    let settled = false
    const timer = window.setTimeout(() => {
      if (!settled) {
        settled = true
        media.removeEventListener('seeked', handle)
        resolve(false)
      }
    }, 5000)
    function handle(): void {
      if (!settled) {
        settled = true
        window.clearTimeout(timer)
        media.removeEventListener('seeked', handle)
        resolve(true)
      }
    }
    media.addEventListener('seeked', handle)
    media.currentTime = target
  })

  const actual = media.currentTime
  const errorSeconds = Math.abs(actual - target)
  logs.value = [
    {
      before,
      target,
      actual,
      errorSeconds,
      ok: seeked && errorSeconds <= 1,
      createdAt: new Date().toLocaleTimeString('zh-CN', { hour12: false })
    },
    ...logs.value
  ].slice(0, 12)
  if (!seeked) {
    seekMessage.value = '等待 seeked 事件超时'
  }
  seeking.value = false
  syncMetadata(media)
}

function relativeSeek(deltaSeconds: number): void {
  const video = videoEl.value
  if (!video || !metadataReady.value) {
    seekMessage.value = '元数据尚未就绪，暂不能定位'
    return
  }
  seekTo(video.currentTime + deltaSeconds)
}

function seekToInput(): void {
  seekTo(Number(seekTarget.value))
}

function format(value: number): string {
  return Number.isFinite(value) ? value.toFixed(3) : '-'
}
</script>

<template>
  <div class="player-page">
    <header class="page-header">
      <div>
        <h1>视频播放器（诊断）</h1>
        <p>{{ config?.title ?? '授权视频' }} · 正式学习请从课程详情进入</p>
      </div>
      <RouterLink to="/home" class="back">返回我的学习</RouterLink>
    </header>

    <div v-if="configError" class="banner error" role="alert" data-testid="player-config-error">
      {{ configError }}
    </div>
    <div v-if="mediaError" class="banner error" role="alert" data-testid="player-media-error">
      {{ mediaError }}
      <button type="button" class="retry" data-testid="player-retry" @click="onRetryMedia">重试加载</button>
    </div>

    <section class="card video-card">
      <video
        ref="videoEl"
        data-testid="video-element"
        controls
        preload="metadata"
        @loadedmetadata="onLoadedMetadata"
        @timeupdate="onTimeUpdate"
        @play="onTimeUpdate"
        @pause="onTimeUpdate"
        @ratechange="onTimeUpdate"
        @error="onMediaError"
      />
      <p v-if="!config?.url && !configError" class="hint">正在读取授权视频源…</p>
      <p v-else-if="config?.url && !metadataReady && !mediaError" class="hint">正在加载视频元数据…</p>
    </section>

    <div class="grid">
      <section class="card">
        <h2>播放读数</h2>
        <dl>
          <div>
            <dt>应用版本</dt>
            <dd data-testid="player-version">{{ versionLabel }}</dd>
          </div>
          <div>
            <dt>授权来源</dt>
            <dd data-testid="player-source">{{ config?.sourceLabel ?? '-' }}</dd>
          </div>
          <div>
            <dt>duration</dt>
            <dd data-testid="player-duration">{{ format(duration) }} s</dd>
          </div>
          <div>
            <dt>currentTime</dt>
            <dd data-testid="player-current-time">{{ format(currentTime) }} s</dd>
          </div>
          <div>
            <dt>播放状态</dt>
            <dd data-testid="player-state">
              {{ paused ? '已暂停' : '播放中' }} · 倍速 {{ playbackRate }} · readyState {{ readyState }} · networkState {{ networkState }}
            </dd>
          </div>
        </dl>
      </section>

      <section class="card">
        <h2>定位测试</h2>
        <div class="seek-controls">
          <button type="button" :disabled="!metadataReady || seeking" data-testid="seek-back-10" @click="relativeSeek(-10)">
            向后 10 秒
          </button>
          <button type="button" :disabled="!metadataReady || seeking" data-testid="seek-forward-10" @click="relativeSeek(10)">
            向前 10 秒
          </button>
        </div>
        <div class="custom-seek">
          <label for="seek-target">定位到（秒）</label>
          <input
            id="seek-target"
            v-model.number="seekTarget"
            data-testid="seek-target-input"
            type="number"
            min="0"
            step="0.25"
          />
          <button type="button" :disabled="!metadataReady || seeking" data-testid="seek-custom" @click="seekToInput">
            定位
          </button>
        </div>
        <p v-if="seekMessage" class="hint" role="status">{{ seekMessage }}</p>
        <p class="hint">定位后等待 seeked 事件，暂停状态读取实际位置；误差要求 ≤1 秒。</p>
      </section>
    </div>

    <section class="card log-card">
      <h2>seek 记录</h2>
      <p v-if="logs.length === 0" class="hint" data-testid="seek-empty">尚无定位记录</p>
      <table v-else data-testid="seek-logs">
        <thead>
          <tr>
            <th>时间</th>
            <th>定位前</th>
            <th>目标</th>
            <th>实际</th>
            <th>误差(s)</th>
            <th>结果</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(log, index) in logs" :key="index">
            <td>{{ log.createdAt }}</td>
            <td>{{ format(log.before) }}</td>
            <td>{{ format(log.target) }}</td>
            <td>{{ format(log.actual) }}</td>
            <td>{{ format(log.errorSeconds) }}</td>
            <td :class="log.ok ? 'ok' : 'bad'">{{ log.ok ? '通过' : '偏差/超时' }}</td>
          </tr>
        </tbody>
      </table>
    </section>
  </div>
</template>

<style scoped>
.player-page {
  min-width: 0;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  margin-bottom: 1rem;
}

.page-header h1 {
  margin: 0;
  font-size: 1.35rem;
}

.page-header p {
  margin: 0.15rem 0 0;
  color: var(--muted);
  font-size: 0.86rem;
}

.back {
  font-size: 0.84rem;
}

.banner.error {
  padding: 0.65rem 0.8rem;
  border-radius: 8px;
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: var(--danger);
  font-size: 0.85rem;
  margin-bottom: 1rem;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.retry {
  padding: 0.3rem 0.6rem;
  border: 1px solid #efc8c2;
  border-radius: 5px;
  background: #fff;
  color: var(--danger);
  cursor: pointer;
}

.card {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.15rem;
  margin-bottom: 1rem;
}

.video-card video {
  width: 100%;
  max-height: 420px;
  background: #0f2634;
  border-radius: 8px;
  display: block;
}

.hint {
  color: var(--muted);
  font-size: 0.8rem;
  margin: 0.4rem 0 0;
}

.grid {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr);
  gap: 1rem;
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}

h2 {
  margin: 0 0 0.65rem;
  font-size: 0.95rem;
}

dl {
  margin: 0;
  display: grid;
  gap: 0.4rem;
}

dl div {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
  border-bottom: 1px dashed var(--border);
  padding-bottom: 0.3rem;
  font-size: 0.82rem;
}

dt {
  color: var(--muted);
}

dd {
  margin: 0;
  text-align: right;
  word-break: break-all;
}

.seek-controls {
  display: flex;
  gap: 0.5rem;
  margin-bottom: 0.65rem;
}

button {
  padding: 0.4rem 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 0.84rem;
}

button:disabled {
  color: #8ea3b0;
  cursor: not-allowed;
  background: var(--info-soft);
}

.custom-seek {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
  font-size: 0.83rem;
}

.custom-seek input {
  width: 110px;
  padding: 0.35rem 0.45rem;
  border: 1px solid var(--border-strong);
  border-radius: 5px;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 0.82rem;
}

th,
td {
  text-align: left;
  padding: 0.4rem 0.5rem;
  border-bottom: 1px solid var(--border);
}

th {
  color: var(--muted);
  font-weight: 600;
}

.ok {
  color: var(--success);
  font-weight: 600;
}

.bad {
  color: var(--danger);
  font-weight: 600;
}
</style>
