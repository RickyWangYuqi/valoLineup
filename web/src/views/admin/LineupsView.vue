<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import {
  adminListLineups, getAdminLineup, adminUpdateLineup,
  getMaps, getAgents, getAbilities, uploadImage, storageUrl
} from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiChoice from '@/components/ui/UiChoice.vue'
import AdminEditor from './AdminEditor.vue'
import { toast, toastError } from '@/composables/toast'

import WorkTabs from './WorkTabs.vue'
import WorkList from './WorkList.vue'
import { useWorkList } from './useWorkList'

const maps = ref([])
const { rows, total, page, pages, loading, error, load } = useWorkList(paging => adminListLineups({
  ...paging, mapId: filters.value.mapId || undefined, q: filters.value.q || undefined,
  status: filters.value.status === '' ? undefined : filters.value.status
}))
const filters = ref({ mapId: '', status: '', q: '' })
const STATUS_TABS = [
  { value: '', label: '全部' },
  { value: 1, label: '已上架' },
  { value: 0, label: '已下架' }
]

const open = ref(false)
const saving = ref(false)
const uploading = ref(false)
const editing = ref(null)
const form = ref({})
const agents = ref([])
const abilities = ref([])
const images = ref([])
const fileInput = ref(null)
const strip = ref(null)
const selected = ref(0)
const current = computed(() => images.value[selected.value])

async function selectShot(i) {
  selected.value = Math.max(0, i)
  await nextTick()
  const row = strip.value
  const button = row?.children[selected.value]
  if (!button) return
  const left = button.getBoundingClientRect().left - row.getBoundingClientRect().left
  if (left < 0 || left + button.offsetWidth > row.clientWidth) {
    row.scrollLeft += left - (row.clientWidth - button.offsetWidth) / 2
  }
}

const canSave = computed(() => form.value.title?.trim() && form.value.mapId && form.value.agentId && form.value.abilityId)

async function initialize() {
  try { maps.value = await getMaps() } catch (e) { toastError(e.message) }
  await load(1)
}

async function openEdit(row) {
  try {
    const d = await getAdminLineup(row.id)
    editing.value = d
    form.value = {
      title: d.title,
      mapId: d.mapId,
      side: d.side,
      agentId: d.agentId,
      abilityId: d.abilityId,
      area: d.area || '',
      gameVersion: d.gameVersion || 'v12.09',
      author: d.author || '',
      difficulty: d.difficulty || 1,
      status: d.status ?? 1
    }
    selected.value = 0
    images.value = (d.images || []).map((i) => ({ objectKey: i.objectKey, url: storageUrl(i.objectKey) }))
    agents.value = await getAgents(d.mapId)
    abilities.value = await getAbilities(d.agentId)
    open.value = true
  } catch (e) {
    toastError(e.message)
  }
}

async function changeMap() {
  const id = form.value.mapId
  form.value.agentId = form.value.abilityId = ''
  agents.value = abilities.value = []
  try {
    const list = await getAgents(id)
    if (form.value.mapId === id) agents.value = list
  } catch (e) { toastError(e.message) }
}
async function changeAgent() {
  const id = form.value.agentId
  form.value.abilityId = ''
  abilities.value = []
  try {
    const list = await getAbilities(id)
    if (form.value.agentId === id) abilities.value = list
  } catch (e) { toastError(e.message) }
}

async function onFiles(e) {
  const picked = Array.from(e.target.files || [])
  e.target.value = ''
  if (uploading.value || !picked.length) return
  const draft = images.value
  uploading.value = true
  try {
    for (const f of picked) {
      if (!open.value || images.value !== draft) break
      if (draft.length >= 10) { toastError('最多 10 张'); break }
      try {
        const d = await uploadImage(f, 'shot')
        if (!open.value || images.value !== draft) break
        draft.push({ objectKey: d.objectKey, url: d.url || storageUrl(d.objectKey) })
        selectShot(draft.length - 1)
      } catch (err) {
        toastError(err.message)
      }
    }
  } finally {
    uploading.value = false
  }
}
function removeImage() {
  images.value.splice(selected.value, 1)
  selectShot(Math.min(selected.value, images.value.length - 1))
}
function move(dir) {
  const i = selected.value
  const j = i + dir
  const arr = images.value
  if (j < 0 || j >= arr.length) return
  ;[arr[i], arr[j]] = [arr[j], arr[i]]
  selectShot(j)
}

async function save() {
  if (!canSave.value) { toastError('标题、地图、英雄、技能都要填'); return }
  saving.value = true
  try {
    await adminUpdateLineup({
      id: editing.value.id,
      title: form.value.title.trim(),
      mapId: form.value.mapId,
      side: form.value.side === 'attack' ? 1 : 2,
      agentId: form.value.agentId,
      abilityId: form.value.abilityId,
      area: form.value.area,
      gameVersion: form.value.gameVersion,
      author: form.value.author,
      difficulty: Number(form.value.difficulty) || 1,
      status: Number(form.value.status),
      images: images.value.map((i) => ({ objectKey: i.objectKey }))
    })
    toast('已保存', 'ok')
    open.value = false
    await load()
  } catch (e) {
    toastError(e.message)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row) {
  try {
    await adminUpdateLineup({ id: row.id, status: row.status === 1 ? 0 : 1 })
    toast(row.status === 1 ? '已下架' : '已上架', 'ok')
    await load()
  } catch (e) {
    toastError(e.message)
  }
}

onMounted(initialize)
</script>

<template>
  <div class="view work">
    <header class="head">
      <div>
        <h1 class="head__t">点位管理</h1>
        <p class="head__s">按地图或标题查找点位，编辑截图和上架状态。</p>
      </div>
      <span v-if="!error && !loading" class="totals"><b>{{ total }}</b>条点位</span>
    </header>
    <form class="tools" @submit.prevent="load(1)">
      <WorkTabs :tabs="STATUS_TABS" :current="filters.status" label="上下架状态"
        @select="filters.status = $event; load(1)" />
      <UiChoice id="ops-map" list-id="ops-map-list" label="筛选地图" :model-value="filters.mapId"
        :choices="[{ label: '全部地图', value: '' }, ...maps.map(m => ({ label: m.nameCn, value: String(m.id) }))]"
        @update:model-value="filters.mapId = $event; load(1)" />
      <input v-model.trim="filters.q" type="search" aria-label="搜索标题或区域" class="inp" placeholder="搜索标题或区域" />
      <UiButton type="submit" variant="primary">筛选</UiButton>
    </form>
    <WorkList :page="page" :pages="pages" :count="rows.length" :loading="loading" :error="error" @load="load">
      <template #empty><strong>没有符合条件的点位</strong>试试其他地图或清空搜索词。</template>
      <article v-for="(r,i) in rows" :key="r.id" class="record" :style="{ '--order': Math.min(i,5) }">
        <div class="preview">
          <img v-if="r.coverKey" loading="lazy" :src="storageUrl(r.coverKey)" alt="" />
          <span v-else>暂无封面</span>
        </div>
        <div>
          <h2 class="record-title">{{ r.title }}</h2>
          <p class="meta">
            <span class="mono">#{{ r.id }}</span>
            <span>{{ r.mapName }} {{ r.area }}</span>
            <span :class="r.side === 'attack' ? 'no' : 'yes'">{{ r.side === 'attack' ? '进攻' : '防守' }}</span>
            <span>{{ r.agentName }} · {{ r.abilityName }}</span>
            <span>{{ r.gameVersion }}</span>
            <span>收藏 {{ r.collections ?? 0 }}</span>
          </p>
        </div>
        <div class="actions">
          <span class="state" :class="{ yes:r.status === 1 }">{{ r.status === 1 ? '已上架' : '已下架' }}</span>
          <router-link class="act" :to="'/lineups/' + r.id" target="_blank">查看</router-link>
          <button class="act main" @click="openEdit(r)">编辑</button>
          <button class="act" :class="{ warn:r.status === 1 }" @click="toggleStatus(r)">
            {{ r.status === 1 ? '下架' : '上架' }}
          </button>
        </div>
      </article>
    </WorkList>

    <AdminEditor v-model="open" title="编辑点位" fields-label="点位信息" media-label="点位截图"
      :saving="saving" :uploading="uploading" :invalid="!canSave" @save="save">
      <template #counter>
        <span class="mono">{{ images.length }} / 10</span>
      </template>
      <template #media>
        <input ref="fileInput" type="file" accept="image/png,image/jpeg,image/webp" multiple hidden @change="onFiles" />
        <div class="stage shot">
          <img v-if="current" :key="current.objectKey" :src="current.url" :alt="'第 ' + (selected + 1) + ' 张截图'" />
          <span v-else>暂无截图</span>
        </div>
        <div v-if="images.length" class="strip" ref="strip">
          <TransitionGroup name="shots">
            <button v-for="(img,i) in images" :key="img.objectKey" :aria-pressed="selected === i"
              :aria-label="i === 0 ? '封面' : '第 ' + (i + 1) + ' 张'" @click="selectShot(i)">
              <img :src="img.url" alt="" />
              <span>{{ i === 0 ? '封面' : i + 1 }}</span>
            </button>
          </TransitionGroup>
        </div>
        <div class="controls">
          <button :disabled="uploading || images.length >= 10" @click="fileInput.click()">添加截图</button>
          <template v-if="current">
            <button :disabled="uploading || !selected" @click="move(-1)">前移</button>
            <button :disabled="uploading || selected === images.length - 1" @click="move(1)">后移</button>
            <button class="remove" :disabled="uploading" @click="removeImage">移除</button>
          </template>
        </div>
        <p class="hint">首图为封面。选中缩略图可调整顺序。</p>
      </template>
      <label class="field" for="edit-title">
        <span>标题 <b>*</b></span>
        <input id="edit-title" v-model="form.title" class="inp" required />
      </label>
      <div class="field">
        <label for="edit-status">状态</label>
        <UiChoice id="edit-status" list-id="edit-status-list" label="状态"
          :model-value="String(form.status ?? '')"
          :choices="[{ value:'1', label:'已上架' }, { value:'0', label:'已下架' }]"
          @update:model-value="form.status = Number($event)" />
      </div>
      <div class="field">
        <label for="edit-mapId">地图 <b>*</b></label>
        <UiChoice id="edit-mapId" list-id="edit-mapId-list" label="地图"
          :model-value="String(form.mapId ?? '')"
          :choices="maps.map(m => ({ value:String(m.id), label:m.nameCn }))"
          @update:model-value="form.mapId = Number($event); changeMap()" />
      </div>
      <label class="field" for="edit-area">
        <span>区域</span>
        <input id="edit-area" v-model="form.area" class="inp" placeholder="A 大 / B 包 / 中路" />
      </label>
      <div class="field">
        <label for="edit-agentId">英雄 <b>*</b></label>
        <UiChoice id="edit-agentId" list-id="edit-agentId-list" label="英雄"
          :model-value="String(form.agentId ?? '')"
          placeholder="请选择英雄" :choices="agents.map(a => ({ value:String(a.id), label:a.nameCn }))"
          @update:model-value="form.agentId = Number($event); changeAgent()" />
      </div>
      <div class="field">
        <label for="edit-abilityId">技能 <b>*</b></label>
        <UiChoice id="edit-abilityId" list-id="edit-abilityId-list" label="技能"
          :model-value="String(form.abilityId ?? '')"
          placeholder="请选择技能" :choices="abilities.map(a => ({ value:String(a.id), label:a.keyBind + ' · ' + a.nameCn }))"
          @update:model-value="form.abilityId = Number($event)" />
      </div>
      <div class="field">
        <label for="edit-side">阵营</label>
        <UiChoice id="edit-side" list-id="edit-side-list" label="阵营"
          :model-value="String(form.side ?? '')"
          :choices="[{ value:'attack', label:'进攻' }, { value:'defense', label:'防守' }]"
          @update:model-value="form.side = $event" />
      </div>
      <div class="field">
        <label for="edit-difficulty">难度</label>
        <UiChoice id="edit-difficulty" list-id="edit-difficulty-list" label="难度"
          :model-value="String(form.difficulty ?? '')"
          :choices="[1,2,3].map(i => ({ value:String(i), label:'★'.repeat(i) }))"
          @update:model-value="form.difficulty = Number($event)" />
      </div>
      <label class="field" for="edit-author">
        <span>作者</span>
        <input id="edit-author" v-model="form.author" class="inp" />
      </label>
      <label class="field" for="edit-gameVersion">
        <span>版本</span>
        <input id="edit-gameVersion" v-model="form.gameVersion" class="inp" />
      </label>
    </AdminEditor>
  </div>
</template>

<style scoped>
.tools .choice { flex:1 1 156px; }
.tools .inp { flex:2 1 178px; }
.tools .btn { min-height:44px; }
.inp { background:var(--panel); color:var(--hi); min-height:44px; padding:0 12px; border:1px solid var(--line-3); min-width:0; border-radius:var(--r-md); }
.inp:focus { border-color:var(--accent); outline:none; }
.state { margin-right:12px; }
.shot { aspect-ratio:16/9; color:var(--dim); }
.strip { display:flex; gap:8px; overflow-x:auto; overscroll-behavior-x:contain; margin:10px 0 0; padding:3px; }
.strip button {
  flex:0 0 clamp(76px, 21%, 116px);
  aspect-ratio:16/9;
  position:relative;
  overflow:hidden;
  border-radius:var(--r-md);
  opacity:.7;
  transition:opacity .18s;
}
.strip button:is(:hover,[aria-pressed=true]) { opacity:1; }
.strip button[aria-pressed=true] { box-shadow:0 0 0 2px var(--accent); }
.strip img { position:absolute; inset:0; width:100%; height:100%; object-fit:cover; }
.strip span { position:absolute; bottom:0; left:0; padding:2px 6px; background:var(--glass); color:var(--hi); font-size:12px; }
@media(prefers-reduced-motion:no-preference) {
  .strip .shots-move { transition:transform .28s var(--ease); }
  .strip .shots-enter-from { opacity:0; }
}
@media(max-width:760px) {
  .tools .choice { flex-basis:100%; }
}
</style>
