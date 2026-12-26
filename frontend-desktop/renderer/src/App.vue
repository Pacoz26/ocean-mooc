<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { desktopState, logoutAccount } from './store'

const route = useRoute()
const router = useRouter()
const profile = computed(() => desktopState.profile)
const info = computed(() => desktopState.info)
const navOpen = ref(false)

function activeHome(path: string, hash: string): boolean {
  return (
    (path === '/home' && hash !== '#account') ||
    /^\/courses\/\d+\/learn$/.test(path)
  )
}

function activeCourses(path: string): boolean {
  return path === '/courses' || /^\/courses\/\d+$/.test(path)
}

function activeSubmissions(path: string): boolean {
  return path === '/submissions' || /^\/courses\/\d+\/quiz\//.test(path)
}

function activeAccount(path: string, hash: string): boolean {
  return path === '/home' && hash === '#account'
}

async function onLogout(): Promise<void> {
  await logoutAccount()
  await router.replace({ name: 'login' })
}

watch(
  () => route.fullPath,
  () => {
    navOpen.value = false
  }
)
</script>

<template>
  <div class="app-shell" :class="{ 'is-auth': !profile }">
    <header class="topbar">
      <div class="topbar-left">
        <button
          v-if="profile"
          type="button"
          class="nav-toggle"
          :aria-expanded="navOpen"
          aria-controls="student-navigation"
          @click="navOpen = !navOpen"
        >
          <span class="nav-toggle-lines" aria-hidden="true"></span>
          <span>{{ navOpen ? '收起导航' : '导航' }}</span>
        </button>
        <RouterLink to="/" class="brand" aria-label="海大 MOOC 学生桌面端">
          <span class="brand-mark" aria-hidden="true">海</span>
          <span class="brand-name">海大 MOOC</span>
        </RouterLink>
        <span class="workspace-name">学生桌面端</span>
        <span class="app-version" data-testid="app-version">
          v{{ info?.version ?? '0.0.0' }} · Electron {{ info?.electron ?? '-' }}
        </span>
      </div>

      <div v-if="profile" class="account">
        <div class="identity">
          <strong>{{ profile.displayName || profile.username }}</strong>
          <span>{{ profile.username }} · {{ profile.roles.join(' / ') }}</span>
        </div>
        <button type="button" class="logout" data-testid="sidebar-logout" @click="onLogout">退出登录</button>
      </div>
    </header>

    <div class="shell-body" :class="{ 'auth-body': !profile }">
      <div v-if="profile && navOpen" class="nav-backdrop" aria-hidden="true" @click="navOpen = false"></div>
      <aside v-if="profile" id="student-navigation" class="sidebar" :class="{ open: navOpen }">
        <nav aria-label="学生端导航">
          <p class="nav-section-label">学习</p>
          <RouterLink
            to="/home"
            class="nav-link"
            :class="{ active: activeHome(route.path, route.hash) }"
            :aria-current="activeHome(route.path, route.hash) ? 'page' : undefined"
            data-testid="nav-home"
          >我的学习</RouterLink>
          <RouterLink
            to="/courses"
            class="nav-link"
            :class="{ active: activeCourses(route.path) }"
            :aria-current="activeCourses(route.path) ? 'page' : undefined"
            data-testid="nav-courses"
          >课程中心</RouterLink>
          <RouterLink
            to="/records"
            class="nav-link"
            :class="{ active: route.path === '/records' }"
            :aria-current="route.path === '/records' ? 'page' : undefined"
            data-testid="nav-records"
          >学习记录</RouterLink>
          <button
            type="button"
            class="nav-link"
            title="查找已加入课程的时间戳笔记"
            data-testid="nav-notes"
          >我的笔记</button>
          <RouterLink
            to="/submissions"
            class="nav-link"
            :class="{ active: activeSubmissions(route.path) }"
            :aria-current="activeSubmissions(route.path) ? 'page' : undefined"
            data-testid="nav-submissions"
          >章节练习 <small>练习记录</small></RouterLink>
          <RouterLink
            :to="{ path: '/home', hash: '#account' }"
            class="nav-link"
            :class="{ active: activeAccount(route.path, route.hash) }"
            :aria-current="activeAccount(route.path, route.hash) ? 'page' : undefined"
            data-testid="nav-account"
          >账户信息</RouterLink>

          <div class="nav-divider" role="separator"></div>
          <p class="nav-section-label">诊断</p>
          <RouterLink
            to="/player"
            class="nav-link diagnostic"
            :class="{ active: route.path === '/player' }"
            :aria-current="route.path === '/player' ? 'page' : undefined"
            data-testid="nav-player"
          >视频播放器（诊断）</RouterLink>
        </nav>
        <p class="sidebar-foot">仅播放已授权资源；学习进度与笔记按账号隔离。</p>
      </aside>

      <main class="content" :class="{ 'auth-content': !profile }">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}

.topbar {
  min-height: 68px;
  background: var(--topbar);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.55rem 22px;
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

.app-version {
  color: #9fb8c8;
  font-size: 0.72rem;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 999px;
  padding: 0.1rem 0.5rem;
  white-space: nowrap;
}

.account {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.identity {
  display: flex;
  flex-direction: column;
  text-align: right;
  line-height: 1.3;
  min-width: 0;
}

.identity strong {
  font-size: 0.9rem;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 180px;
}

.identity span {
  color: #b7cdd9;
  font-size: 0.72rem;
  white-space: nowrap;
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

.logout:hover {
  background: rgba(255, 255, 255, 0.18);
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

.shell-body {
  flex: 1;
  display: flex;
  min-height: 0;
  position: relative;
}

.shell-body.auth-body {
  display: block;
}

.sidebar {
  width: 232px;
  flex-shrink: 0;
  background: var(--surface);
  border-right: 1px solid var(--border);
  padding: 18px 12px 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  position: sticky;
  top: 68px;
  align-self: flex-start;
  min-height: calc(100vh - 68px);
  max-height: calc(100vh - 68px);
  overflow-y: auto;
  z-index: 25;
}

nav {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.nav-section-label {
  margin: 0 0 4px;
  padding: 0 0.9rem;
  color: #8ca0ad;
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.nav-divider {
  height: 1px;
  background: #e8eef1;
  margin: 10px 0 8px;
}

.nav-link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 42px;
  padding: 0.55rem 0.85rem 0.55rem 1rem;
  border-left: 3px solid transparent;
  border-radius: 0 8px 8px 0;
  color: #425466;
  text-decoration: none;
  font-size: 0.94rem;
}

.nav-link small {
  color: #8ca0ad;
  font-size: 0.68rem;
  white-space: nowrap;
}

.nav-link:hover {
  background: #f4f8f9;
  color: var(--accent-strong);
  text-decoration: none;
}

.nav-link.active {
  background: var(--accent-soft);
  border-left-color: var(--accent);
  color: var(--accent-strong);
  font-weight: 700;
}

.nav-link.active small {
  color: var(--accent-strong);
}

.nav-link.unavailable {
  color: #93a4b1;
  cursor: not-allowed;
}

.nav-link.diagnostic {
  font-size: 0.86rem;
}

.sidebar-foot {
  margin: auto 0 0;
  padding: 0.75rem 0.85rem 0;
  border-top: 1px solid #e8eef1;
  color: #8396a4;
  font-size: 0.72rem;
  line-height: 1.5;
}

.content {
  flex: 1;
  min-width: 0;
  padding: 24px;
  overflow-y: auto;
}

.content.auth-content {
  min-height: calc(100vh - 68px);
  display: grid;
  place-items: center;
  padding: 28px 16px;
}

.nav-backdrop {
  display: none;
}

@media (max-width: 960px) {
  .topbar {
    padding: 0.55rem 14px;
  }

  .nav-toggle {
    display: inline-flex;
  }

  .workspace-name,
  .app-version {
    display: none;
  }

  .brand-name {
    font-size: 1.15rem;
  }

  .sidebar {
    position: fixed;
    top: 68px;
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
    inset: 68px 0 0;
    background: rgba(18, 51, 74, 0.32);
    z-index: 20;
  }

  .content {
    padding: 18px 16px 28px;
  }
}

@media (max-width: 620px) {
  .brand-name {
    display: none;
  }

  .identity span {
    display: none;
  }

  .identity strong {
    max-width: 100px;
  }

  .logout {
    padding: 0.35rem 0.6rem;
    font-size: 0.8rem;
  }
}
</style>
