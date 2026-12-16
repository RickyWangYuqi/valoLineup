<script setup>
import { onMounted, ref } from 'vue'
import { getAdminMaps, createMap, updateMap, uploadImage } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import AdminEditor from './AdminEditor.vue'
import { toast, toastError } from '@/composables/toast'

const maps = ref([])
const busy = ref('')
const uploading = ref(false)

const openEditor = ref(false)
const editing = ref(null) // null = 新建
const form = ref({ code: '', nameCn: '', sites: '', note: '', coverUrl: '' })
const saving = ref(false)

const loading = ref(true)
const error = ref('')
const removing = ref(null)
const picker = ref(null)
const coverInput = ref(null)
const failedPreview = ref(false)
const target = ref(null)
async function load() {
  loading.value = true
  error.value = ''
  try { maps.value = await getAdminMaps() }
  catch (e) { error.value = e.message || '读取地图失败' }
  finally { loading.value = false }
}
function chooseCover(m) {
  target.value = m
  picker.value.click()
}

function sitesText(m) {
  return Array.isArray(m.sites) ? m.sites.join(' / ') : String(m.sites || '')
}

function openNew() {
  editing.value = null
  form.value = { code: '', nameCn: '', sites: '', note: '', coverUrl: '' }
  failedPreview.value = false
  openEditor.value = true
}

function openEdit(m) {
  editing.value = m
  form.value = {
    code: m.code,
    nameCn: m.nameCn,
    sites: Array.isArray(m.sites) ? m.sites.join('/') : String(m.sites || ''),
    note: m.note || '',
    coverUrl: m.coverUrl || ''
  }
  failedPreview.value = false
  openEditor.value = true
}

async function onPickCover(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file || uploading.value) return
  const draft = form.value
  uploading.value = true
  try {
    const d = await uploadImage(file, 'map')
    if (!openEditor.value || draft !== form.value) return
    failedPreview.value = false
    form.value.coverUrl = d.url
  } catch (err) {
    toastError(err.message)
  } finally {
    uploading.value = false
  }
}

async function save() {
  if (!form.value.code.trim() || !form.value.nameCn.trim()) {
    toastError('请填写地图代号与名称')
    return
  }
  saving.value = true
  try {
    const payload = {
      code: form.value.code.trim(),
      nameCn: form.value.nameCn.trim(),
      sites: form.value.sites.trim(),
      note: form.value.note.trim(),
      coverUrl: form.value.coverUrl || ''
    }
    if (editing.value) {
      await updateMap({ id: editing.value.id, ...payload })
      toast('地图信息已更新', 'ok')
    } else {
      await createMap(payload)
      toast('地图已创建', 'ok')
    }
    openEditor.value = false
    await load()
  } catch (err) {
    toastError(err.message)
  } finally {
    saving.value = false
  }
}

async function quickUpload(m, e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  busy.value = m.id
  try {
    const d = await uploadImage(file, 'map')
    await updateMap({ id: m.id, coverUrl: d.url })
    await load()
    toast('底图已更新', 'ok')
  } catch (err) {
    toastError(err.message)
  } finally {
    busy.value = ''
  }
}

async function removeCover(m) {
  busy.value = m.id
  try {
    await updateMap({ id: m.id, coverUrl: '' })
    await load()
    removing.value = null
    toast('底图已移除')
  } catch (err) {
    toastError(err.message)
  } finally {
    busy.value = ''
  }
}

onMounted(load)
</script>

<template>
  <div class="view work">
    <header class="head">
      <div>
        <h1 class="head__t">地图管理</h1>
        <p class="head__s">维护地图名称、点位区和首页俯视底图。</p>
      </div>
      <UiButton variant="primary" @click="openNew">+ 新建地图</UiButton>
    </header>
    <input ref="picker" type="file" accept="image/png,image/jpeg" hidden @change="quickUpload(target, $event)" />
    <p v-if="error" class="ops-error" role="alert">{{ error }} <UiButton @click="load">重新加载</UiButton></p>
    <p v-else-if="loading && !maps.length" class="blank" role="status">正在读取地图…</p>
    <p v-else-if="!maps.length" class="blank">还没有地图</p>
    <template v-else>
      <div class="columns"><span>底图</span><span>地图与点位区</span><span>点位数</span><span>管理</span></div>
      <article v-for="(m,i) in maps" :key="m.id" class="record map" :style="{ '--order':Math.min(i,5) }">
        <div class="preview">
          <img v-if="m.coverUrl" loading="lazy" :src="m.coverUrl" :alt="m.nameCn + '底图'" />
          <span v-else>未上传</span>
        </div>
        <div>
          <h2 class="record-title">{{ m.nameCn }} <span class="mono">{{ m.code }}</span></h2>
          <p class="meta"><span>{{ sitesText(m) || '未设置点位区' }}</span><span v-if="m.note">{{ m.note }}</span></p>
        </div>
        <span class="amount mono">{{ m.lineupCount ?? '—' }}<small> 条点位</small></span>
        <div class="actions">
          <button class="act main" :disabled="!!busy" @click="openEdit(m)">编辑</button>
          <button class="act" :disabled="!!busy" @click="chooseCover(m)">
            {{ busy === m.id ? '处理中…' : m.coverUrl ? '替换底图' : '上传底图' }}
          </button>
          <button v-if="m.coverUrl" class="act warn" :disabled="!!busy" @click="removing = m">移除</button>
        </div>
      </article>
    </template>
    <UiModal detail :model-value="!!removing" title="移除底图" width="420px" @update:model-value="removing = null">
      <p>确认移除「{{ removing?.nameCn }}」的首页底图？地图和已有点位会保留。</p>
      <template #footer>
        <UiButton @click="removing = null">取消</UiButton>
        <UiButton variant="danger" :loading="!!busy" @click="removeCover(removing)">确认移除</UiButton>
      </template>
    </UiModal>

    <AdminEditor v-model="openEditor" :title="editing ? '编辑地图' : '新建地图'"
      media-label="地图底图" fields-label="地图信息" :saving="saving" :uploading="uploading"
      :save-label="editing ? '保存修改' : '创建地图'" @save="save">
      <template #media>
        <input ref="coverInput" type="file" accept="image/png,image/jpeg" hidden @change="onPickCover" />
        <button class="stage map-stage" :class="{ empty: !form.coverUrl }" :disabled="uploading"
          :aria-label="form.coverUrl ? '更换底图' : '选择底图'" @click="coverInput.click()">
          <img v-if="form.coverUrl && !failedPreview" :key="form.coverUrl" :src="form.coverUrl"
            :alt="form.nameCn + '底图'" @error="failedPreview = true" />
          <span v-else class="pick">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true">
              <path d="M12 16V3m-5 5 5-5 5 5M4 14v6h16v-6" />
            </svg>
            {{ uploading ? '正在上传…' : failedPreview && form.coverUrl ? '底图加载失败，点击替换' : '点击选择底图' }}
          </span>
        </button>
        <div v-if="form.coverUrl" class="controls">
          <button :disabled="uploading" @click="coverInput.click()">替换底图</button>
          <button class="remove" :disabled="uploading" @click="form.coverUrl = ''">移除底图</button>
        </div>
        <p class="hint" role="status">
          {{ form.coverUrl && form.coverUrl !== editing?.coverUrl ? '底图已上传，保存后生效。' : '支持 JPG、PNG，单张不超过 5 MB。' }}
        </p>
      </template>

      <label class="field">
        <span>地图代号 <b>*</b></span>
        <input v-model="form.code" class="inp" placeholder="例如 SUNSET" required />
      </label>
      <label class="field">
        <span>地图名称 <b>*</b></span>
        <input v-model="form.nameCn" class="inp" placeholder="例如 日落之城" required />
      </label>
      <label class="field wide">
        <span>点位区 <small>用 / 分隔</small></span>
        <input v-model="form.sites" class="inp" placeholder="A/B/MID" />
      </label>
      <label class="field wide">
        <span>备注</span>
        <textarea v-model="form.note" class="inp" rows="3" placeholder="例如 双点位，中路狭窄" />
      </label>
    </AdminEditor>
  </div>
</template>

<style scoped>
.columns, .work .map { display:grid; grid-template-columns:120px minmax(0,1fr) 88px 235px; gap:20px; }
.columns { padding:18px 12px 12px; color:var(--dim); font-size:13px; border-bottom:1px solid var(--line); }
.columns :last-child { text-align:right; padding-right:14px; }
.record-title .mono { font-weight:400; font-size:12px; color:var(--dim); }
.map .preview { height:80px; aspect-ratio:auto; }
.map .preview img { object-fit:contain; min-height:0; }
.map .actions { justify-content:flex-end; }
.amount { color:var(--hi); font-size:17px; }
.amount small { display:none; }
@media(max-width:1120px) {
  .columns { display:none; }
  .work .map { grid-template-columns:94px 1fr; gap:10px 16px; }
  .map .preview { grid-row:span 2; }
  .amount, .amount small { font:13px var(--sans); display:inline; color:var(--dim); }
  .map .actions { justify-content:flex-start; }
}
.map-stage { aspect-ratio: 16/10; border: 1px solid var(--line); transition: border-color .2s; }
.map-stage.empty { border: 1px dashed var(--line-3); }
.map-stage:enabled:hover { border-color: var(--accent); }
.map-stage:enabled:active { transform: none; }
.pick { display: grid; justify-items: center; gap: 12px; color: var(--sub); }
.pick svg { width: 28px; color: var(--accent-hi); }
.field small { margin-left: 8px; font-size: 13px; color: var(--dim); }
.field textarea { resize: vertical; line-height: 1.6; }
@media(max-width:800px) { .map-stage { max-height: 35dvh; } }
</style>
