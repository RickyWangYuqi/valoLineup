<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  adminListLineups, getAdminLineup, adminUpdateLineup,
  getMaps, getAgents, getAbilities, uploadImage, storageUrl
} from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import { toast, toastError } from '@/composables/toast'

const maps = ref([])
const rows = ref([])
const total = ref(0)
const loading = ref(false)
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

const canSave = computed(() => form.value.title?.trim() && form.value.mapId && form.value.agentId && form.value.abilityId)

async function load() {
  loading.value = true
  try {
    const d = await adminListLineups({
      mapId: filters.value.mapId || undefined,
      status: filters.value.status === '' ? undefined : filters.value.status,
      q: filters.value.q || undefined,
      size: 50
    })
    rows.value = d.list || []
    total.value = d.total || 0
  } catch (e) {
    toastError(e.message)
  } finally {
    loading.value = false
  }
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
    images.value = (d.images || []).map((i) => ({ objectKey: i.objectKey, url: storageUrl(i.objectKey) }))
    agents.value = await getAgents(d.mapId)
    abilities.value = await getAbilities(d.agentId)
    open.value = true
  } catch (e) {
    toastError(e.message)
  }
}

async function changeMap() {
  form.value.agentId = ''
  form.value.abilityId = ''
  abilities.value = []
  agents.value = form.value.mapId ? await getAgents(form.value.mapId) : []
}
async function changeAgent() {
  form.value.abilityId = ''
  abilities.value = form.value.agentId ? await getAbilities(form.value.agentId) : []
}

async function onFiles(e) {
  const picked = Array.from(e.target.files || [])
  e.target.value = ''
  for (const f of picked) {
    if (images.value.length >= 10) { toastError('最多 10 张'); break }
    uploading.value = true
    try {
      const d = await uploadImage(f, 'shot')
      images.value.push({ objectKey: d.objectKey, url: d.url })
    } catch (err) {
      toastError(err.message)
    } finally {
      uploading.value = false
    }
  }
}
function removeImage(i) { images.value.splice(i, 1) }
function move(i, dir) {
  const j = i + dir
  if (j < 0 || j >= images.value.length) return
  const arr = images.value
  ;[arr[i], arr[j]] = [arr[j], arr[i]]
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

onMounted(async () => {
  maps.value = await getMaps()
  await load()
})
</script>

<template>
  <div class="view">
    <header class="head">
      <div>
        <p class="label">LINEUP CMS</p>
        <h1 class="head__t">点位管理</h1>
        <p class="head__s">编辑已发布点位的标题、地图、阵营、英雄技能、区域、版本与截图；也可以直接下架或重新上架。</p>
      </div>
      <span class="head__n mono">{{ total }} ITEMS</span>
    </header>

    <div class="bar">
      <div class="tabs">
        <button
          v-for="t in STATUS_TABS"
          :key="String(t.value)"
          class="tab mono"
          :class="{ on: filters.status === t.value }"
          @click="filters.status = t.value; load()"
        >
          {{ t.label }}
        </button>
      </div>
      <select v-model="filters.mapId" class="sel" @change="load()">
        <option value="">全部地图</option>
        <option v-for="m in maps" :key="m.id" :value="m.id">{{ m.nameCn }}</option>
      </select>
      <input v-model="filters.q" class="inp" placeholder="搜索标题 / 区域" @keyup.enter="load()" />
      <UiButton @click="load()">筛选</UiButton>
    </div>

    <div class="list">
      <article v-for="r in rows" :key="r.id" class="row" :class="{ off: r.status === 0 }">
        <div class="row__thumb">
          <img v-if="r.coverKey" :src="storageUrl(r.coverKey)" alt="" />
        </div>
        <div class="row__main">
          <div class="row__title">
            <span class="mono row__id">#{{ r.id }}</span>
            <span class="row__t">{{ r.title }}</span>
            <span class="chip mono" :class="r.status === 1 ? 'chip--ok' : 'chip--off'">
              {{ r.status === 1 ? '已上架' : '已下架' }}
            </span>
          </div>
          <p class="row__meta">
            {{ r.mapName }} · {{ r.area }} · {{ r.side === 1 ? '进攻' : '防守' }} ·
            {{ r.agentName }} / {{ r.abilityName }}
            <span class="mono">· {{ r.gameVersion }} · 收藏 {{ r.collections || 0 }}</span>
          </p>
        </div>
        <div class="row__act">
          <router-link class="mini mono" :to="`/lineups/${r.id}`" target="_blank">查看</router-link>
          <button class="mini mono" @click="openEdit(r)">编辑</button>
          <button class="mini mono" :class="{ 'mini--danger': r.status === 1 }" @click="toggleStatus(r)">
            {{ r.status === 1 ? '下架' : '上架' }}
          </button>
        </div>
      </article>
      <p v-if="!loading && !rows.length" class="empty mono">没有符合条件的点位</p>
    </div>

    <UiModal v-model="open" title="编辑点位" width="760px">
      <div v-if="editing" class="f">
        <div class="f__row">
          <label class="fld fld--grow">
            <span>标题</span>
            <input v-model="form.title" class="inp" />
          </label>
          <label class="fld">
            <span>状态</span>
            <select v-model.number="form.status" class="inp">
              <option :value="1">已上架</option>
              <option :value="0">已下架</option>
            </select>
          </label>
        </div>

        <div class="f__row">
          <label class="fld">
            <span>地图</span>
            <select v-model.number="form.mapId" class="inp" @change="changeMap">
              <option v-for="m in maps" :key="m.id" :value="m.id">{{ m.nameCn }}</option>
            </select>
          </label>
          <label class="fld">
            <span>阵营</span>
            <select v-model="form.side" class="inp">
              <option value="attack">进攻</option>
              <option value="defense">防守</option>
            </select>
          </label>
          <label class="fld">
            <span>区域</span>
            <input v-model="form.area" class="inp" placeholder="A 大 / B 包 / 中路" />
          </label>
        </div>

        <div class="f__row">
          <label class="fld">
            <span>英雄</span>
            <select v-model.number="form.agentId" class="inp" @change="changeAgent">
              <option v-for="a in agents" :key="a.id" :value="a.id">{{ a.nameCn }}</option>
            </select>
          </label>
          <label class="fld">
            <span>技能</span>
            <select v-model.number="form.abilityId" class="inp">
              <option v-for="ab in abilities" :key="ab.id" :value="ab.id">{{ ab.keyBind }} · {{ ab.nameCn }}</option>
            </select>
          </label>
          <label class="fld">
            <span>版本</span>
            <input v-model="form.gameVersion" class="inp" />
          </label>
        </div>

        <div class="f__row">
          <label class="fld">
            <span>作者</span>
            <input v-model="form.author" class="inp" />
          </label>
          <label class="fld">
            <span>难度</span>
            <select v-model.number="form.difficulty" class="inp">
              <option :value="1">★</option>
              <option :value="2">★★</option>
              <option :value="3">★★★</option>
            </select>
          </label>
        </div>

        <div class="fld">
          <span>截图（{{ images.length }}/10，按顺序展示）</span>
          <div class="imgs">
            <div v-for="(img, i) in images" :key="img.objectKey" class="img">
              <img :src="img.url" alt="" />
              <span class="img__no mono">{{ String(i + 1).padStart(2, '0') }}</span>
              <div class="img__act">
                <button class="img__btn mono" @click="move(i, -1)">←</button>
                <button class="img__btn mono" @click="move(i, 1)">→</button>
                <button class="img__btn mono" @click="removeImage(i)">移除</button>
              </div>
            </div>
            <label v-if="images.length < 10" class="img img--add">
              <input type="file" accept="image/png,image/jpeg,image/webp" multiple hidden @change="onFiles" />
              <span class="mono">{{ uploading ? '上传中…' : '+ 添加' }}</span>
            </label>
          </div>
        </div>
      </div>

      <template #footer>
        <UiButton @click="open = false">取消</UiButton>
        <UiButton variant="primary" :loading="saving" @click="save">保存修改</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line);
}
.head__t { font-size: 26px; font-weight: 600; color: var(--hi); margin-top: 8px; }
.head__s { margin-top: 7px; max-width: 640px; font-size: 13px; line-height: 1.65; color: var(--dim); }
.head__n { font-size: 11px; letter-spacing: 0.14em; color: var(--faint); }

.bar { display: flex; align-items: center; gap: 8px; margin: 14px 0; flex-wrap: wrap; }
.tabs { display: flex; gap: 4px; }
.tab { height: 28px; padding: 0 12px; border: 1px solid var(--line); color: var(--dim); font-size: 11.5px; letter-spacing: 0.08em; }
.tab.on { border-color: var(--accent); color: var(--accent-hi); background: var(--accent-soft); }
.sel { height: 28px; padding: 0 8px; border: 1px solid var(--line); background: var(--panel-2); color: var(--text); font-size: 13.5px; }
.inp { height: 28px; padding: 0 9px; border: 1px solid var(--line); background: var(--panel-2); color: var(--hi); font-size: 13.5px; outline: none; }
.bar .inp { width: 200px; }

.list { display: flex; flex-direction: column; gap: 6px; }
.row {
  display: flex; align-items: center; gap: 12px;
  padding: 8px 10px; border: 1px solid var(--line); background: var(--panel);
  transition: border-color 0.15s;
}
.row:hover { border-color: var(--line-2); }
.row.off { opacity: 0.62; }
.row__thumb { flex: none; width: 84px; height: 48px; background: #0a0f11; border: 1px solid var(--line); overflow: hidden; }
.row__thumb img { width: 100%; height: 100%; object-fit: cover; }
.row__main { flex: 1; min-width: 0; }
.row__title { display: flex; align-items: center; gap: 8px; }
.row__id { font-size: 11px; color: var(--faint); }
.row__t { font-size: 14.5px; color: var(--hi); }
.chip { font-size: 10.5px; padding: 1px 6px; border: 1px solid currentColor; letter-spacing: 0.08em; }
.chip--ok { color: var(--ok); }
.chip--off { color: var(--faint); }
.row__meta { margin-top: 4px; font-size: 12px; color: var(--dim); }
.row__meta .mono { color: var(--faint); }
.row__act { display: flex; gap: 5px; }
.mini { height: 24px; padding: 0 9px; border: 1px solid var(--line-2); font-size: 11px; color: var(--dim); line-height: 22px; }
.mini:hover { color: var(--hi); border-color: var(--line-3); }
.mini--danger:hover { color: var(--bad); border-color: var(--bad); }
.empty { padding: 40px 0; text-align: center; font-size: 11.5px; letter-spacing: 0.1em; color: var(--faint); }

.f { display: flex; flex-direction: column; gap: 12px; }
.f__row { display: flex; gap: 10px; }
.fld { display: flex; flex-direction: column; gap: 6px; flex: 1; min-width: 0; }
.fld--grow { flex: 2; }
.fld > span { font-size: 12.5px; color: var(--dim); }

.imgs { display: grid; grid-template-columns: repeat(auto-fill, minmax(120px, 1fr)); gap: 8px; }
.img { position: relative; border: 1px solid var(--line); background: var(--panel-2); overflow: hidden; }
.img img { display: block; width: 100%; aspect-ratio: 16 / 10; object-fit: cover; }
.img__no { position: absolute; top: 5px; left: 5px; font-size: 10px; color: var(--hi); background: rgba(6, 9, 10, 0.7); padding: 0 4px; }
.img__act { display: flex; gap: 3px; padding: 5px; border-top: 1px solid var(--line); }
.img__btn { flex: 1; height: 20px; border: 1px solid var(--line-2); font-size: 10.5px; color: var(--dim); }
.img__btn:hover { color: var(--hi); border-color: var(--line-3); }
.img--add { display: grid; place-items: center; min-height: 96px; border-style: dashed; cursor: pointer; color: var(--faint); font-size: 11.5px; }
.img--add:hover { border-color: var(--accent); color: var(--accent-hi); }

@media (max-width: 760px) {
  .head { flex-direction: column; align-items: flex-start; }
  .row { flex-wrap: wrap; }
  .row__act { width: 100%; justify-content: flex-end; }
  .f__row { flex-direction: column; }
}
</style>
