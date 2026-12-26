<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppErrorBanner from '../components/AppErrorBanner.vue'
import AppPagination from '../components/AppPagination.vue'
import { ApiError } from '../api/http'
import {
  createCategory,
  deleteCategory,
  listAdminCategories,
  reorderCategories,
  updateCategory,
  type Category
} from '../api/course'
import { authState, clearSession } from '../stores/auth'
import { apiErrorMessage } from '../utils/errors'
import { reorderIds } from '../utils/course'

const router = useRouter()

const categories = ref<Category[]>([])
const page = ref(0)
const size = ref(100)
const totalElements = ref(0)
const totalPages = ref(0)
const loading = ref(false)
const busy = ref(false)
const loadError = ref('')
const actionError = ref('')
const notice = ref('')

const newRootName = ref('')
const childParentId = ref<number | null>(null)
const newChildName = ref('')
const editingId = ref<number | null>(null)
const editName = ref('')
const deleteId = ref<number | null>(null)

const sorted = computed(() =>
  [...categories.value].sort(
    (a, b) => a.sortOrder - b.sortOrder || a.id - b.id
  )
)
const roots = computed(() => sorted.value.filter((category) => category.parentId === null))

function childrenOf(parentId: number): Category[] {
  return sorted.value.filter((category) => category.parentId === parentId)
}

function handleAuthError(error: unknown): boolean {
  if (error instanceof ApiError && error.status === 401) {
    clearSession()
    void router.replace({ name: 'login', query: { reason: 'expired' } })
    return true
  }
  return false
}

async function load(): Promise<void> {
  if (!authState.token) {
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    const result = await listAdminCategories(authState.token, page.value, size.value)
    categories.value = result.items
    totalElements.value = result.totalElements
    totalPages.value = result.totalPages
  } catch (error) {
    if (!handleAuthError(error)) {
      loadError.value = apiErrorMessage(error, '分类加载失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

async function runAction(action: () => Promise<void>, successMessage: string): Promise<void> {
  if (busy.value) {
    return
  }
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    await action()
    await load()
    notice.value = successMessage
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error)
    }
  } finally {
    busy.value = false
  }
}

async function onCreateRoot(): Promise<void> {
  const name = newRootName.value.trim()
  if (!name || !authState.token) {
    actionError.value = '请输入分类名称'
    return
  }
  await runAction(async () => {
    await createCategory(authState.token, { name })
    newRootName.value = ''
  }, `已新增根分类“${name}”`)
}

async function onCreateChild(parentId: number): Promise<void> {
  const name = newChildName.value.trim()
  if (!name || !authState.token) {
    actionError.value = '请输入子分类名称'
    return
  }
  await runAction(async () => {
    await createCategory(authState.token, { name, parentId })
    newChildName.value = ''
    childParentId.value = null
  }, `已新增子分类“${name}”`)
}

function startRename(category: Category): void {
  editingId.value = category.id
  editName.value = category.name
  actionError.value = ''
  notice.value = ''
}

async function saveRename(category: Category): Promise<void> {
  const name = editName.value.trim()
  if (!name || !authState.token) {
    actionError.value = '请输入分类名称'
    return
  }
  await runAction(async () => {
    await updateCategory(authState.token, category.id, { name })
    editingId.value = null
    editName.value = ''
  }, `已重命名为“${name}”`)
}

async function toggleEnabled(category: Category): Promise<void> {
  if (!authState.token) {
    return
  }
  await runAction(
    async () => {
      await updateCategory(authState.token, category.id, { enabled: !category.enabled })
    },
    category.enabled ? `已停用“${category.name}”` : `已启用“${category.name}”`
  )
}

async function move(
  category: Category,
  siblings: Category[],
  index: number,
  delta: -1 | 1
): Promise<void> {
  if (!authState.token || busy.value) {
    return
  }
  const ids = reorderIds(siblings, index, delta)
  if (!ids) {
    return
  }
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    const updated = await reorderCategories(authState.token, category.parentId, ids)
    const updatedById = new Map(updated.map((item) => [item.id, item]))
    categories.value = categories.value.map((item) => updatedById.get(item.id) ?? item)
    notice.value = '同级排序已保存'
  } catch (error) {
    if (!handleAuthError(error)) {
      actionError.value = apiErrorMessage(error, '排序保存失败，已保持原顺序')
    }
  } finally {
    busy.value = false
  }
}

async function confirmDelete(category: Category): Promise<void> {
  if (!authState.token) {
    return
  }
  await runAction(async () => {
    await deleteCategory(authState.token, category.id)
    deleteId.value = null
  }, `已删除分类“${category.name}”`)
}

function onPage(pageValue: number): void {
  page.value = pageValue
  void load()
}

function onSize(sizeValue: number): void {
  size.value = sizeValue
  page.value = 0
  void load()
}

onMounted(() => {
  void load()
})
</script>

<template>
  <section class="categories-page">
    <header class="page-head">
      <div>
        <h2>分类维护</h2>
        <p>管理员维护两级分类树；同级顺序、启停状态持久化到服务端，正在被课程引用的分类只能停用不能删除。</p>
      </div>
      <button type="button" :disabled="loading || busy" data-testid="refresh-categories" @click="load">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </header>

    <AppErrorBanner
      v-if="loadError"
      :message="loadError"
      retry-label="重试加载"
      @retry="load"
    />
    <AppErrorBanner
      v-if="actionError"
      :message="actionError"
      retry-label="刷新列表"
      @retry="load"
    />
    <p v-if="notice" class="notice" role="status" data-testid="category-notice">{{ notice }}</p>

    <form class="create-root" @submit.prevent="onCreateRoot">
      <label for="new-root-name">新增根分类</label>
      <input
        id="new-root-name"
        v-model="newRootName"
        data-testid="new-root-name"
        maxlength="64"
        placeholder="例如：海洋科学"
        :disabled="busy"
      />
      <button type="submit" :disabled="busy" data-testid="create-root-button">添加根分类</button>
    </form>

    <p v-if="loading && roots.length === 0" class="state">正在加载分类…</p>
    <p v-else-if="!loading && roots.length === 0" class="state" data-testid="categories-empty">
      暂无分类，请先新增根分类。
    </p>

    <ul v-else class="tree" aria-label="分类树">
      <li v-for="(root, rootIndex) in roots" :key="root.id" class="node root">
        <div class="row">
          <template v-if="editingId === root.id">
            <input
              v-model="editName"
              class="inline-input"
              maxlength="64"
              :aria-label="`重命名 ${root.name}`"
              data-testid="rename-input"
            />
            <div class="actions">
              <button type="button" :disabled="busy" @click="saveRename(root)">保存名称</button>
              <button type="button" :disabled="busy" @click="editingId = null">取消</button>
            </div>
          </template>
          <template v-else>
            <div class="name">
              <strong>{{ root.name }}</strong>
              <span v-if="!root.enabled" class="badge disabled" data-testid="disabled-badge">已停用</span>
              <span class="meta">序号 {{ root.sortOrder }}</span>
            </div>
            <div class="actions">
              <button
                type="button"
                :disabled="busy || rootIndex === 0"
                @click="move(root, roots, rootIndex, -1)"
              >上移</button>
              <button
                type="button"
                :disabled="busy || rootIndex === roots.length - 1"
                @click="move(root, roots, rootIndex, 1)"
              >下移</button>
              <button type="button" :disabled="busy" @click="startRename(root)">重命名</button>
              <button type="button" :disabled="busy" @click="toggleEnabled(root)">
                {{ root.enabled ? '停用' : '启用' }}
              </button>
              <button type="button" :disabled="busy" @click="deleteId = root.id">删除</button>
              <button
                type="button"
                :disabled="busy"
                @click="childParentId = childParentId === root.id ? null : root.id"
              >添加子分类</button>
            </div>
          </template>
        </div>

        <div v-if="deleteId === root.id" class="confirm" role="alertdialog" aria-label="确认删除分类">
          <span>确认删除“{{ root.name }}”？如有子分类或被课程引用，服务端会拒绝。</span>
          <button type="button" class="danger" :disabled="busy" @click="confirmDelete(root)">确认删除</button>
          <button type="button" :disabled="busy" @click="deleteId = null">取消</button>
        </div>

        <form
          v-if="childParentId === root.id"
          class="create-child"
          @submit.prevent="onCreateChild(root.id)"
        >
          <label :for="`child-name-${root.id}`">在“{{ root.name }}”下新增子分类</label>
          <input
            :id="`child-name-${root.id}`"
            v-model="newChildName"
            maxlength="64"
            data-testid="new-child-name"
            placeholder="子分类名称"
            :disabled="busy"
          />
          <button type="submit" :disabled="busy" data-testid="create-child-button">添加子分类</button>
        </form>

        <ul v-if="childrenOf(root.id).length" class="children" aria-label="子分类">
          <li v-for="(child, childIndex) in childrenOf(root.id)" :key="child.id" class="node child">
            <div class="row">
              <template v-if="editingId === child.id">
                <input
                  v-model="editName"
                  class="inline-input"
                  maxlength="64"
                  :aria-label="`重命名 ${child.name}`"
                  data-testid="rename-input"
                />
                <div class="actions">
                  <button type="button" :disabled="busy" @click="saveRename(child)">保存名称</button>
                  <button type="button" :disabled="busy" @click="editingId = null">取消</button>
                </div>
              </template>
              <template v-else>
                <div class="name">
                  <strong>{{ child.name }}</strong>
                  <span v-if="!child.enabled" class="badge disabled" data-testid="disabled-badge">已停用</span>
                  <span class="meta">序号 {{ child.sortOrder }}</span>
                </div>
                <div class="actions">
                  <button
                    type="button"
                    :disabled="busy || childIndex === 0"
                    @click="move(child, childrenOf(root.id), childIndex, -1)"
                  >上移</button>
                  <button
                    type="button"
                    :disabled="busy || childIndex === childrenOf(root.id).length - 1"
                    @click="move(child, childrenOf(root.id), childIndex, 1)"
                  >下移</button>
                  <button type="button" :disabled="busy" @click="startRename(child)">重命名</button>
                  <button type="button" :disabled="busy" @click="toggleEnabled(child)">
                    {{ child.enabled ? '停用' : '启用' }}
                  </button>
                  <button type="button" :disabled="busy" @click="deleteId = child.id">删除</button>
                </div>
              </template>
            </div>
            <div v-if="deleteId === child.id" class="confirm" role="alertdialog" aria-label="确认删除子分类">
              <span>确认删除“{{ child.name }}”？如有课程引用，服务端会拒绝。</span>
              <button type="button" class="danger" :disabled="busy" @click="confirmDelete(child)">确认删除</button>
              <button type="button" :disabled="busy" @click="deleteId = null">取消</button>
            </div>
          </li>
        </ul>
      </li>
    </ul>

    <AppPagination
      :page="page"
      :size="size"
      :total-elements="totalElements"
      :total-pages="totalPages"
      @update:page="onPage"
      @update:size="onSize"
    />
  </section>
</template>

<style scoped>
.categories-page {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 1rem;
}

.page-head h2 {
  margin: 0 0 0.25rem;
  font-size: 1.1rem;
}

.page-head p {
  margin: 0;
  color: var(--muted);
  font-size: 0.86rem;
}

.notice {
  margin: 0;
  padding: 0.6rem 0.8rem;
  border-radius: 8px;
  background: var(--success-soft);
  border: 1px solid #b9dfd2;
  color: var(--success);
  font-size: 0.86rem;
}

.state {
  color: var(--muted);
  font-size: 0.9rem;
}

.create-root,
.create-child {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.6rem;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.75rem 0.9rem;
}

.create-root label,
.create-child label {
  font-size: 0.86rem;
  font-weight: 600;
}

.create-root input,
.create-child input,
.inline-input {
  padding: 0.42rem 0.55rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  min-width: 180px;
}

button {
  padding: 0.38rem 0.62rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 0.82rem;
}

button:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

button.danger {
  border-color: #efc8c2;
  color: var(--danger);
}

.tree,
.children {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 0.65rem;
}

.children {
  margin: 0.55rem 0 0 1.2rem;
  padding-left: 0.85rem;
  border-left: 2px solid var(--border);
}

.node {
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.65rem 0.8rem;
}

.node.child {
  background: var(--info-soft);
}

.row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 0.75rem;
  flex-wrap: wrap;
}

.name {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.badge {
  border-radius: 999px;
  padding: 0.05rem 0.5rem;
  font-size: 0.74rem;
}

.badge.disabled {
  background: var(--danger-soft);
  color: var(--danger);
}

.meta {
  color: var(--muted);
  font-size: 0.76rem;
}

.actions {
  display: flex;
  gap: 0.35rem;
  flex-wrap: wrap;
}

.confirm {
  margin-top: 0.55rem;
  padding: 0.55rem 0.65rem;
  border-radius: 7px;
  background: var(--danger-soft);
  border: 1px solid #efc8c2;
  color: var(--danger);
  font-size: 0.84rem;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}
</style>
