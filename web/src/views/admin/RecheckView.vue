<script setup>
import { computed, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import {
  getMaps, getAgents, adminRecheckCandidates, adminRecheckApply, storageUrl
} from '@/api/live'
import UiModal from '@/components/ui/UiModal.vue'
import UiButton from '@/components/ui/UiButton.vue'
import { toast, toastError } from '@/composables/toast'

const maps = ref([])
const agents = ref([])
const version = ref('v12.09')
const mapIds = ref([])
const agentIds = ref([])
const rows = ref([])
const result = ref(null)
const loading = ref(false)
const submitting = ref(false)
const generated = ref(false)

const invalidSet = ref(new Set())

const validCount = computed(() => rows.value.filter((r) => !invalidSet.value.has(r.id)).length)
const invalidCount = computed(() => rows.value.filter((r) => invalidSet.value.has(r.id)).length)

const ready = ref(false)
const failure = ref('')
const confirming = ref(false)
const expanded = ref('maps')
const drawer = ref(null)
let resize

// Measure before Vue swaps the options. Only the clipping area changes size.
function toggleGroup(key) {
  const panel = drawer.value
  const from = panel.getBoundingClientRect().height
  resize?.cancel()
  expanded.value = expanded.value === key ? '' : key
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  const to = expanded.value ? panel.querySelector('#' + key).scrollHeight : 0
  resize = panel.animate([{ height: from + 'px' }, { height: to + 'px' }], {
    duration: 320, easing: 'cubic-bezier(.22,1,.36,1)'
  })
}
onBeforeUnmount(() => resize?.cancel())
const locked = computed(() => loading.value || submitting.value)
const groups = computed(() => [
  { key:'maps', label:'影响地图', options:maps.value, selected:mapIds.value },
  { key:'agents', label:'影响英雄', options:agents.value, selected:agentIds.value }
])
const publishCount = computed(() => rows.value.filter(r => r.status === 0 && !invalidSet.value.has(r.id)).length)
const removeCount = computed(() => rows.value.filter(r => r.status === 1 && invalidSet.value.has(r.id)).length)

async function loadDict() {
  failure.value = ''
  try {
    // The catalog exposes the full agent roster at /maps/0/agents.
    const [areas, heroes] = await Promise.all([getMaps(), getAgents()])
    maps.value = areas
    agents.value = heroes
    ready.value = true
  } catch (e) { failure.value = e.message || '复核范围加载失败' }
}

watch([mapIds, agentIds, version], () => {
  generated.value = false
  confirming.value = false
  result.value = null
  rows.value = []
}, { deep:true })

function toggle(list, id) {
  const i = list.indexOf(id)
  if (i >= 0) list.splice(i, 1)
  else list.push(id)
}

async function generate() {
  if (!version.value.trim()) {
    toastError('先填要复核的版本号')
    return
  }
  loading.value = true
  try {
    const list = await adminRecheckCandidates({
      mapIds: mapIds.value.length ? mapIds.value.join(',') : undefined,
      agentIds: agentIds.value.length ? agentIds.value.join(',') : undefined
    })
    rows.value = list
    invalidSet.value = new Set(list.filter(r => r.status === 0).map(r => r.id))
    expanded.value = ''
    generated.value = true
    result.value = null
    toast(`已生成 ${list.length} 条候选`, 'ok')
  } catch (e) {
    toastError(e.message)
  } finally {
    loading.value = false
  }
}

function mark(row, invalid) {
  const next = new Set(invalidSet.value)
  if (invalid) next.add(row.id)
  else next.delete(row.id)
  invalidSet.value = next
}

/** 一键把所有候选标为「仍有效」：只改本地勾选，仍需点提交才会写库 */
function markAllValid() {
  if (!rows.value.length) return
  invalidSet.value = new Set()
  toast(`已把 ${rows.value.length} 条全部标为仍有效，确认后点「提交复核」`, 'ok')
}

async function submit() {
  if (!generated.value || !rows.value.length || locked.value || !confirming.value) return
  submitting.value = true
  try {
    const validIds = rows.value.filter((r) => !invalidSet.value.has(r.id)).map((r) => r.id)
    const invalidIds = rows.value.filter((r) => invalidSet.value.has(r.id)).map((r) => r.id)
    const res = await adminRecheckApply({
      version: version.value.trim(),
      mapIds: mapIds.value.join(','),
      agentIds: agentIds.value.join(','),
      validIds,
      invalidIds
    })
    result.value = res
    toast(`复核完成：有效 ${res.valid} 条，失效 ${res.invalid} 条`, 'ok')
    confirming.value = false
    generated.value = false
    rows.value = []
  } catch (e) {
    toastError(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(loadDict)
</script>

<template>
  <div class="view work">
    <header class="head">
      <div>
        <h1 class="head__t">版本复核</h1>
        <p class="head__s">按地图和英雄筛选候选点位。提交前可逐条调整有效状态。</p>
      </div>
    </header>
    <p v-if="failure" class="ops-error" role="alert">{{ failure }} <UiButton @click="loadDict">重新加载</UiButton></p>
    <p v-else-if="!ready" class="blank" role="status">正在读取地图和英雄…</p>
    <fieldset v-else class="scope ops-appear" :disabled="locked">
      <div class="version">
        <label for="version">目标版本</label>
        <input id="version" v-model="version" placeholder="例如 v12.09" maxlength="32" />
        <span>不选则包含全部，最多生成 800 条候选。</span>
      </div>
      <div class="switches">
        <button v-for="g in groups" :key="g.key" class="fold" type="button" :id="g.key + '-toggle'"
          :aria-controls="g.key" :aria-expanded="expanded === g.key" @click="toggleGroup(g.key)">
          <span>{{ g.label }}</span>
          <span class="summary">{{ g.selected.length ? g.options.filter(o => g.selected.includes(o.id)).map(o => o.nameCn).join('、') : '全部' }}</span>
          <span class="count">{{ g.selected.length ? '已选 ' + g.selected.length : '共 ' + g.options.length }}</span>
          <svg width="16" height="16" viewBox="0 0 16 16" fill="none" aria-hidden="true"><path d="M3 6l5 5 5-5" stroke="currentColor" stroke-width="1.6"/></svg>
        </button>
      </div>
      <div class="drawer" ref="drawer">
        <div v-for="g in groups" :key="g.key" class="options" :id="g.key" role="group"
          :aria-labelledby="g.key + '-toggle'" :inert="expanded !== g.key">
          <button v-for="o in g.options" :key="o.id" :aria-pressed="g.selected.includes(o.id)"
            @click="toggle(g.selected, o.id)">
            <img v-if="o.avatarUrl" :src="o.avatarUrl" alt="" />
            <span v-else class="check" aria-hidden="true"></span>
            {{ o.nameCn }}
          </button>
        </div>
      </div>
      <div class="tools">
        <span>{{ generated ? '修改版本或范围后需要重新生成候选。' : '生成候选不会修改点位。' }}</span>
        <UiButton variant="primary" :loading="loading" :disabled="!version.trim() || locked" @click="generate">生成候选</UiButton>
      </div>
    </fieldset>
    <p v-if="result" role="status" class="ops-success ops-appear">
      {{ result.version }} 复核完成 · 有效 {{ result.valid }} 条 · 失效 {{ result.invalid }} 条 · 日志 #{{ result.logId }}
    </p>
    <p v-if="generated && !rows.length" class="blank" role="status">当前范围内没有点位，试试减少筛选条件。</p>
    <section v-else-if="generated" class="records">
      <div class="tools batch">
        <div><h2 class="record-title">候选点位 · {{ rows.length }}</h2>
          <p class="meta">默认保留原上架状态。有效 {{ validCount }} 条，失效 {{ invalidCount }} 条。</p>
        </div>
        <UiButton :disabled="!invalidCount || locked" @click="markAllValid">全部标为仍有效</UiButton>
        <UiButton variant="primary" :disabled="locked" @click="confirming = true">提交复核</UiButton>
      </div>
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
            <span :class="r.side === 1 ? 'no' : 'yes'">{{ r.side === 1 ? '进攻' : '防守' }}</span>
            <span>{{ r.agentName }} · {{ r.abilityName }}</span>
            <span>{{ r.gameVersion }}</span>
            <span v-if="r.verifiedAt">上次校验 {{ r.verifiedAt }}</span>
            <span v-if="r.status === 0" class="no">已下架</span>
          </p>
        </div>
        <div class="actions">
          <button class="act" :disabled="locked" :aria-pressed="!invalidSet.has(r.id)" @click="mark(r,false)">仍有效</button>
          <button class="act warn" :disabled="locked" :aria-pressed="invalidSet.has(r.id)" @click="mark(r,true)">已失效</button>
        </div>
      </article>
    </section>
    <UiModal :model-value="confirming" title="确认提交复核" width="460px" @update:model-value="!submitting && (confirming = false)">
      <p>将 {{ validCount }} 条有效点位更新至 {{ version.trim() }}，其中 {{ publishCount }} 条将重新上架。</p>
      <p class="risk">失效 {{ invalidCount }} 条，其中 {{ removeCount }} 条将从点位库下架。</p>
      <template #footer>
        <UiButton :disabled="submitting" @click="confirming = false">返回检查</UiButton>
        <UiButton variant="primary" :loading="submitting" @click="submit">确认提交</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.scope { min-width:0; border:none; margin:0; padding:0; }
.version,.fold { display:grid; grid-template-columns:105px 172px 1fr; align-items:center; gap:15px; color:var(--hi); font-size:15px; }
.version { margin:22px 0; }
.version input { min-width:0; height:42px; background:var(--panel); color:var(--hi); padding:0 12px; border:1px solid var(--line-3); border-radius:var(--r-md); }
.version span,.tools span,.summary,.count { color:var(--dim); font-size:14px; }
.switches { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:24px; border-block:1px solid var(--line); }
.fold { width:100%; grid-template-columns:auto minmax(0,1fr) auto auto; min-height:60px; text-align:left; transition:color .2s, box-shadow .2s; }
.fold[aria-expanded=true] { box-shadow:inset 0 -2px var(--accent); }
.scope .fold:enabled:active, .scope .options button:enabled:active { transform:none; }
.summary { white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
.fold svg { transition:transform .32s var(--ease); }
.fold[aria-expanded=true] svg { transform:rotate(180deg); }
.fold:hover,.fold[aria-expanded=true] svg { color:var(--accent-hi); }
.drawer { position:relative; overflow:clip; }
.options { display:grid; grid-template-columns:repeat(auto-fill,minmax(128px,1fr)); gap:6px; padding:18px 3px; transition:opacity .24s var(--ease); }
.options[inert] { position:absolute; inset:0 0 auto; visibility:hidden; opacity:0; }

.options button { display:flex; gap:10px; align-items:center; font-size:14px; color:var(--text); padding:0 12px; min-height:43px; border-radius:var(--r-md); background:var(--panel); transition:color .2s,background .2s; }
.options button:hover { background:var(--panel-3); color:var(--hi); }
.options [aria-pressed=true] { background:rgba(255,78,18,.12); color:var(--accent-hi); box-shadow:inset 2px 0 var(--accent); }
.check { width:12px; height:12px; border:1px solid var(--line-3); }
[aria-pressed=true] .check { background:var(--accent); border-color:var(--accent); box-shadow:inset 0 0 0 2px var(--panel); }
.options img { width:30px; height:30px; object-fit:contain; }
.tools { justify-content:space-between; }
.batch > div { margin-right:auto; }
.risk { color:var(--attack); margin-top:12px; }
@media(max-width:700px) {
  .version { grid-template-columns:82px 1fr; }
  .version span { grid-column:1/-1; }
  .switches { grid-template-columns:1fr; gap:0; }
  .fold { grid-template-columns:80px minmax(0,1fr) auto auto; gap:8px; min-height:52px; }
  .tools > div { width:100%; }
  .options { grid-template-columns:repeat(2,minmax(0,1fr)); }
}
</style>
