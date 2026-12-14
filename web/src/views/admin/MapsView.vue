<script setup>
import { onMounted, ref } from 'vue'
import { getAdminMaps, createMap, updateMap, uploadImage } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import { toast, toastError } from '@/composables/toast'

const maps = ref([])
const busy = ref('')
const uploading = ref(false)

const openEditor = ref(false)
const editing = ref(null) // null = 新建
const form = ref({ code: '', nameCn: '', sites: '', note: '', coverUrl: '' })
const saving = ref(false)

async function load() {
  maps.value = await getAdminMaps()
}

function sitesText(m) {
  return Array.isArray(m.sites) ? m.sites.join(' / ') : String(m.sites || '')
}

function openNew() {
  editing.value = null
  form.value = { code: '', nameCn: '', sites: '', note: '', coverUrl: '' }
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
  openEditor.value = true
}

async function onPickCover(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  uploading.value = true
  try {
    const d = await uploadImage(file, 'map')
    form.value.coverUrl = d.url
    toast('底图已上传', 'ok')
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
    toast('底图已更新，首页与落点缩略图同步生效', 'ok')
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
    toast('已移除底图，恢复内置示意图')
  } catch (err) {
    toastError(err.message)
  } finally {
    busy.value = ''
  }
}

onMounted(load)
</script>

<template>
  <div class="view">
    <header class="head">
      <div>
        <p class="label">MAP ASSETS</p>
        <h1 class="head__t">地图管理</h1>
        <p class="head__s">新增或编辑地图信息、上传底图。保存后首页卡片与落点缩略图立即生效，不需要改代码。</p>
      </div>
      <UiButton variant="primary" @click="openNew">+ 新建地图</UiButton>
    </header>

    <div class="grid">
      <article v-for="m in maps" :key="m.id" class="card panel corner">
        <div class="thumb">
          <img v-if="m.coverUrl" :src="m.coverUrl" alt="" />
          <div v-else class="thumb__empty">
            <span class="mono">{{ m.code }}</span>
            <em>未上传底图</em>
          </div>
          <span class="thumb__sites mono">{{ sitesText(m) || '—' }}</span>
        </div>

        <div class="body">
          <div class="body__row">
            <span class="code mono">{{ m.code }}</span>
            <span class="count mono">{{ m.lineupCount }} 点位</span>
          </div>
          <h3 class="name">{{ m.nameCn }}</h3>
          <p class="note">{{ m.note || '暂无备注' }}</p>

          <div class="act">
            <button class="mini" @click="openEdit(m)">编辑</button>
            <label class="mini mini--file" :class="{ busy: busy === m.id || uploading }">
              <input type="file" accept="image/png,image/jpeg" hidden @change="quickUpload(m, $event)" />
              {{ m.coverUrl ? '替换底图' : '上传底图' }}
            </label>
            <button v-if="m.coverUrl" class="mini mini--danger" @click="removeCover(m)">移除</button>
          </div>
        </div>
      </article>
    </div>

    <p class="foot mono">建议使用 16:9 的俯视图；上传后由内容服务转存到对象存储。</p>

    <UiModal v-model="openEditor" :title="editing ? '编辑地图' : '新建地图'" width="520px">
      <div class="f">
        <label class="f__l">地图代号 <b>*</b></label>
        <input v-model="form.code" class="inp" placeholder="例如 SUNSET" />
      </div>
      <div class="f">
        <label class="f__l">地图名称 <b>*</b></label>
        <input v-model="form.nameCn" class="inp" placeholder="例如 落日之城" />
      </div>
      <div class="f">
        <label class="f__l">点位区（用 / 分隔）</label>
        <input v-model="form.sites" class="inp" placeholder="A/B/MID" />
      </div>
      <div class="f">
        <label class="f__l">备注</label>
        <input v-model="form.note" class="inp" placeholder="例如 双点位，中路狭窄" />
      </div>
      <div class="f">
        <label class="f__l">底图</label>
        <label class="pick">
          <input type="file" accept="image/png,image/jpeg" hidden @change="onPickCover" />
          <img v-if="form.coverUrl" :src="form.coverUrl" alt="" />
          <span v-else class="pick__hint mono">{{ uploading ? '上传中…' : '点击选择图片（jpg / png，≤5MB）' }}</span>
        </label>
        <button v-if="form.coverUrl" class="clear mono" @click="form.coverUrl = ''">移除底图</button>
      </div>

      <template #footer>
        <UiButton @click="openEditor = false">取消</UiButton>
        <UiButton variant="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '创建地图' }}</UiButton>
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
.head__t {
  font-size: 26px;
  font-weight: 600;
  color: var(--hi);
  margin-top: 8px;
}
.head__s {
  margin-top: 7px;
  max-width: 640px;
  font-size: 13px;
  line-height: 1.65;
  color: var(--dim);
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(258px, 1fr));
  gap: 10px;
  margin-top: 16px;
}
.card {
  background: var(--panel);
  overflow: hidden;
}
.thumb {
  position: relative;
  aspect-ratio: 16 / 9;
  border-bottom: 1px solid var(--line);
  background: #0a0f11;
}
.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: saturate(0.9) brightness(0.88);
}
.thumb__empty {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  background:
    repeating-linear-gradient(135deg, transparent 0 12px, rgba(255, 255, 255, 0.015) 12px 24px);
}
.thumb__empty span {
  font-size: 14.5px;
  letter-spacing: 0.2em;
  color: var(--faint);
}
.thumb__empty em {
  font-style: normal;
  font-size: 11.5px;
  color: var(--faint);
  opacity: 0.7;
}
.thumb__sites {
  position: absolute;
  top: 8px;
  right: 9px;
  font-size: 10.5px;
  letter-spacing: 0.16em;
  color: var(--dim);
}
.body {
  padding: 11px 12px 13px;
}
.body__row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.code {
  font-size: 11px;
  letter-spacing: 0.2em;
  color: var(--faint);
}
.count {
  font-size: 11.5px;
  color: var(--dim);
}
.name {
  margin-top: 4px;
  font-size: 16px;
  font-weight: 500;
  color: var(--hi);
}
.note {
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--dim);
  min-height: 16px;
}
.act {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding-top: 11px;
  border-top: 1px solid var(--line);
}
.mini {
  display: inline-flex;
  align-items: center;
  height: 26px;
  padding: 0 10px;
  border: 1px solid var(--line-2);
  font-size: 11px;
  letter-spacing: 0.1em;
  color: var(--text);
  transition: color 0.15s, background-color 0.15s, border-color 0.15s, transform 0.15s var(--ease);
}
.mini:hover {
  border-color: var(--accent);
  color: var(--accent-hi);
}
.mini--file {
  cursor: pointer;
}
.mini--file.busy {
  opacity: 0.6;
  pointer-events: none;
}
.mini--danger:hover {
  border-color: var(--bad);
  color: var(--bad);
}

.foot {
  margin-top: 14px;
  font-size: 11px;
  letter-spacing: 0.08em;
  color: var(--faint);
}

.f {
  margin-bottom: 13px;
}
.f__l {
  display: block;
  font-size: 13px;
  color: var(--text);
  margin-bottom: 7px;
}
.f__l b {
  color: var(--accent);
  font-weight: 400;
}
.inp {
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line);
  background: var(--panel);
  color: var(--hi);
  font-size: 14px;
  outline: none;
}
.inp:focus {
  border-color: var(--line-3);
}
.pick {
  display: block;
  border: 1px dashed var(--line-2);
  background: var(--panel);
  cursor: pointer;
  aspect-ratio: 16 / 9;
  overflow: hidden;
}
.pick:hover {
  border-color: var(--line-3);
}
.pick img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.pick__hint {
  display: grid;
  place-items: center;
  height: 100%;
  font-size: 11.5px;
  letter-spacing: 0.1em;
  color: var(--faint);
}
.clear {
  margin-top: 8px;
  font-size: 11px;
  letter-spacing: 0.1em;
  color: var(--faint);
}
.clear:hover {
  color: var(--bad);
}

@media (max-width: 700px) {
  .head {
    flex-direction: column;
    align-items: flex-start;
  }
  .head__t {
    font-size: 22px;
  }
}
</style>
