<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import TestDataBanner from '../components/TestDataBanner.vue'
import { appVersion } from '../config'
import { authState, logout } from '../stores/auth'

interface ShellNavItem {
  label: string
  to?: string
  available: boolean
  matchPaths?: string[]
  prefix?: boolean
  exact?: boolean
  hash?: string
  queryStatus?: string[]
  active?: (path: string, queryStatus: string, hash: string) => boolean
}

const props = defineProps<{
  workspace: 'teacher' | 'admin'
  navItems: ShellNavItem[]
}>()

const route = useRoute()
const router = useRouter()
const loggingOut = ref(false)
const navOpen = ref(false)

const profile = computed(() => authState.profile)
const hasDualWorkspace = computed(() => {
  const roles = profile.value?.roles ?? []
  return roles.includes('ADMIN') && roles.includes('TEACHER')
})
const workspaceLabel = computed(() =>
  props.workspace === 'admin' ? '管理员 Web 端' : '教师 Web 端'
)

function matchesPath(item: ShellNavItem): boolean {
  const paths = item.matchPaths ?? (item.to ? [item.to.split('?')[0]] : [])
  const current = route.path
  return paths.some((path) => {
    if (item.exact) {
      return current === path
    }
    if (item.prefix) {
      return current === path || current.startsWith(`${path}/`)
    }
    return current === path
  })
}

function isActive(item: ShellNavItem): boolean {
  if (item.active) {
    return item.active(route.path, String(route.query.status ?? 'PENDING_REVIEW'), route.hash)
  }
  if (!matchesPath(item)) {
    return false
  }
  if (item.hash !== undefined && route.hash !== item.hash) {
    return false
  }
  if (item.queryStatus) {
    const status = String(route.query.status ?? 'PENDING_REVIEW')
    if (!item.queryStatus.includes(status)) {
      return false
    }
  }
  return true
}

async function onLogout(): Promise<void> {
  loggingOut.value = true
  logout()
  await router.replace({ name: 'login' })
  loggingOut.value = false
}

watch(
  () => route.fullPath,
  () => {
    navOpen.value = false
  }
)
</script>

<template>
  <div class="shell" :class="props.workspace">
    <header class="topbar">
      <div class="topbar-left">
        <button
          type="button"
          class="nav-toggle"
          :aria-expanded="navOpen"
          aria-controls="workspace-navigation"
          @click="navOpen = !navOpen"
        >
          <span class="nav-toggle-lines" aria-hidden="true"></span>
          <span>{{ navOpen ? '收起导航' : '导航' }}</span>
        </button>
        <RouterLink to="/" class="brand" aria-label="返回工作台首页">
          <span class="brand-mark" aria-hidden="true">海</span>
          <span class="brand-name">海大 MOOC</span>
        </RouterLink>
        <span class="workspace-name">{{ workspaceLabel }}</span>
        <span class="web-version" data-testid="web-version">v{{ appVersion }}</span>
      </div>

      <div class="account">
        <div class="identity">
          <strong data-testid="shell-display-name">{{ profile?.displayName ?? profile?.username }}</strong>
          <span class="roles" data-testid="shell-roles">{{ profile?.roles.join(' / ') }}</span>
        </div>
        <RouterLink v-if="hasDualWorkspace" to="/select-workspace" class="switch">切换工作台</RouterLink>
        <button type="button" class="logout" data-testid="logout-button" :disabled="loggingOut" @click="onLogout">
          退出登录
        </button>
      </div>
    </header>

    <TestDataBanner />

    <div class="body">
      <div v-if="navOpen" class="nav-backdrop" aria-hidden="true" @click="navOpen = false"></div>
      <aside id="workspace-navigation" class="sidebar" :class="{ open: navOpen }">
        <nav aria-label="工作台导航">
          <ul>
            <li v-for="item in props.navItems" :key="item.label">
              <RouterLink
                v-if="item.available && item.to"
                :to="item.to"
                class="nav-link"
                :class="{ active: isActive(item) }"
                :aria-current="isActive(item) ? 'page' : undefined"
              >
                {{ item.label }}
              </RouterLink>
              <span v-else class="nav-link unavailable" aria-disabled="true" :title="`${item.label}（当前版本不可用）`">
                {{ item.label }}
              </span>
            </li>
          </ul>
        </nav>
        <p class="sidebar-foot">当前仅展示账号已授权入口；角色权限以服务端实时校验为准。</p>
      </aside>

      <main class="main">
        <div class="content">
          <RouterView />
        </div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}

.topbar {
  min-height: 72px;
  background: var(--topbar);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.65rem 24px;
  position: sticky;
  top: 0;
  z-index: 40;
  box-shadow: 0 2px 10px rgba(8, 29, 44, 0.18);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  text-decoration: none;
  white-space: nowrap;
}

.brand:hover {
  color: #fff;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.24);
  font-weight: 700;
  font-size: 1.05rem;
}

.brand-name {
  font-size: 1.35rem;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.workspace-name {
  color: #c9dae4;
  font-size: 1rem;
  padding-left: 16px;
  border-left: 1px solid rgba(255, 255, 255, 0.2);
  white-space: nowrap;
}

.web-version {
  color: #9fb8c8;
  font-size: 0.78rem;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 999px;
  padding: 0.1rem 0.5rem;
  white-space: nowrap;
}

.account {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  min-width: 0;
}

.identity {
  text-align: right;
  display: flex;
  flex-direction: column;
  line-height: 1.3;
  min-width: 0;
}

.identity strong {
  font-size: 0.9rem;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 180px;
}

.roles {
  color: #b7cdd9;
  font-size: 0.72rem;
  white-space: nowrap;
}

.switch {
  color: #d5e8ee;
  font-size: 0.82rem;
  text-decoration: none;
  padding: 0.35rem 0.65rem;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: var(--radius-sm);
  white-space: nowrap;
}

.switch:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.logout {
  padding: 0.42rem 0.85rem;
  min-height: 36px;
  border: 1px solid rgba(255, 255, 255, 0.38);
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
  cursor: pointer;
  white-space: nowrap;
}

.logout:hover:not(:disabled) {
  background: rgba(255, 255, 255, 0.18);
}

.logout:disabled {
  opacity: 0.6;
}

.nav-toggle {
  display: none;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  padding: 0.35rem 0.65rem;
  border: 1px solid rgba(255, 255, 255, 0.35);
  border-radius: var(--radius-sm);
  background: transparent;
  color: #fff;
}

.nav-toggle-lines,
.nav-toggle-lines::before,
.nav-toggle-lines::after {
  display: block;
  width: 16px;
  height: 2px;
  background: currentColor;
  border-radius: 2px;
  position: relative;
}

.nav-toggle-lines::before,
.nav-toggle-lines::after {
  content: '';
  position: absolute;
  left: 0;
}

.nav-toggle-lines::before {
  top: -5px;
}

.nav-toggle-lines::after {
  top: 5px;
}

.body {
  flex: 1;
  display: flex;
  min-height: 0;
  position: relative;
}

.sidebar {
  width: 232px;
  flex-shrink: 0;
  background: var(--surface);
  border-right: 1px solid var(--border);
  padding: 20px 12px 16px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  position: sticky;
  top: 72px;
  align-self: flex-start;
  min-height: calc(100vh - 72px);
  max-height: calc(100vh - 72px);
  overflow-y: auto;
  z-index: 25;
}

nav ul {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nav-link {
  display: flex;
  align-items: center;
  min-height: 42px;
  padding: 0.55rem 0.85rem 0.55rem 1rem;
  border-left: 3px solid transparent;
  border-radius: 0 8px 8px 0;
  color: #425466;
  text-decoration: none;
  font-size: 0.96rem;
}

.nav-link:hover {
  background: #f4f8f9;
  color: var(--accent-strong);
}

.nav-link.active {
  background: var(--accent-soft);
  border-left-color: var(--accent);
  color: var(--accent-strong);
  font-weight: 700;
}

.nav-link.unavailable {
  color: #93a4b1;
  cursor: not-allowed;
}

.sidebar-foot {
  margin: auto 0 0;
  padding: 0.75rem 0.85rem 0;
  border-top: 1px solid #e8eef1;
  color: #8396a4;
  font-size: 0.74rem;
  line-height: 1.5;
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.content {
  width: 100%;
  padding: 24px;
  min-width: 0;
}

.nav-backdrop {
  display: none;
}

@media (max-width: 960px) {
  .topbar {
    padding: 0.6rem 16px;
  }

  .nav-toggle {
    display: inline-flex;
  }

  .workspace-name,
  .web-version {
    display: none;
  }

  .brand-name {
    font-size: 1.15rem;
  }

  .sidebar {
    position: fixed;
    top: 72px;
    left: 0;
    bottom: 0;
    min-height: 0;
    max-height: none;
    transform: translateX(-100%);
    transition: transform 0.18s ease;
    box-shadow: 10px 0 30px rgba(18, 51, 74, 0.18);
  }

  .sidebar.open {
    transform: translateX(0);
  }

  .nav-backdrop {
    display: block;
    position: fixed;
    inset: 72px 0 0;
    background: rgba(18, 51, 74, 0.32);
    z-index: 20;
  }

  .content {
    padding: 18px 16px 28px;
  }
}

@media (max-width: 640px) {
  .brand-name {
    display: none;
  }

  .account {
    gap: 8px;
  }

  .identity strong {
    max-width: 110px;
  }

  .switch {
    padding: 0.3rem 0.45rem;
    font-size: 0.76rem;
  }

  .logout {
    padding: 0.35rem 0.6rem;
    font-size: 0.8rem;
  }
}
</style>
