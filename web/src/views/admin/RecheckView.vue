<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  getMaps, getAgents, adminRecheckCandidates, adminRecheckApply, storageUrl
} from '@/api/live'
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

async function loadDict() {
  maps.value = await getMaps()
  const all = []
  for (const m of maps.value) {
    try {
      const list = await getAgents(m.id)
      for (const a of list) {
        if (!all.find((x) => x.id === a.id)) all.push(a)
      }
    } catch (e) {
      /* 单张地图没英雄时忽略 */
    }
  }
  agents.value = all
}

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
    invalidSet.value = new Set()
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
  if (!rows.value.length) return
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
    rows.value = rows.value.map((r) => ({
      ...r,
      status: invalidSet.value.has(r.id) ? 0 : 1,
      gameVersion: invalidSet.value.has(r.id) ? r.gameVersion : version.value.trim(),
      verifiedAt: new Date().toISOString().slice(0, 10)
    }))
  } catch (e) {
    toastError(e.message)
  } finally {
    submitting.value = false
  }
}

onMounted(loadDict)
</script>

<template>
  <div class="view">
    <header class="head">
      <div>
        <p class="label">VERSION RECHECK</p>
        <h1 class="head__t">版本复核</h1>
        <p class="head__s">
          选版本与影响范围，系统圈出候选点位；逐条判定仍有效或已失效。确认有效的刷新版本与校验时间，
          失效的立即下架，结果写入复核日志。
        </p>
      </div>
      <span class="head__n mono">{{ rows.length }} CANDIDATES</span>
    </header>

    <section class="panel cfg">
      <div class="cfg__row">
        <label class="fld">
          <span>目标版本</span>
          <input v-model="version" class="inp" placeholder="例如 v12.09" />
        </label>
        <div class="cfg__hint mono">更新后点位会按新手感重新校验，失效的直接下架</div>
      </div>

      <div class="cfg__row cfg__row--chips">
        <span class="lbl">影响地图</span>
        <div class="chips">
          <button
            v-for="m in maps"
            :key="m.id"
            class="chip"
            :class="{ on: mapIds.includes(m.id) }"
            @click="toggle(mapIds, m.id)"
          >
            {{ m.nameCn }}
          </button>
        </div>
      </div>

      <div class="cfg__row cfg__row--chips">
        <span class="lbl">影响英雄</span>
        <div class="chips">
          <button
            v-for="a in agents"
            :key="a.id"
            class="chip"
            :class="{ on: agentIds.includes(a.id) }"
            @click="toggle(agentIds, a.id)"
          >
            <img v-if="a.avatarUrl" class="chip__av" :src="a.avatarUrl" alt="" />
            {{ a.nameCn }}
          </button>
        </div>
      </div>

      <div class="cfg__foot">
        <span class="mono hint">不选地图 / 英雄 = 全量圈定（最多 800 条）</span>
        <UiButton variant="primary" :loading="loading" @click="generate">生成候选</UiButton>
      </div>
    </section>

    <div v-if="result" class="panel summary">
      <div class="summary__i"><span class="mono">有效</span><b>{{ result.valid }}</b></div>
      <div class="summary__i"><span class="mono">失效</span><b class="bad">{{ result.invalid }}</b></div>
      <div class="summary__i"><span class="mono">版本</span><b>{{ result.version }}</b></div>
      <div class="summary__i"><span class="mono">日志</span><b>#{{ result.logId }}</b></div>
    </div>

    <section v-if="generated" class="panel list">
      <div class="list__head">
        <div class="list__info">
          <span class="mono">候选点位 · 有效 {{ validCount }} · 失效 {{ invalidCount }}</span>
          <span class="mono hint">失效点位会立即下架；「全部标为仍有效」只改勾选，点提交才写库</span>
        </div>
        <div class="list__acts">
          <UiButton :disabled="!rows.length || !invalidCount" @click="markAllValid">
            全部标为仍有效
          </UiButton>
          <UiButton variant="primary" :loading="submitting" :disabled="!rows.length" @click="submit">
            提交复核（有效 {{ validCount }} / 失效 {{ invalidCount }}）
          </UiButton>
        </div>
      </div>

      <article v-for="r in rows" :key="r.id" class="row" :class="{ off: invalidSet.has(r.id) }">
        <div class="row__thumb">
          <img v-if="r.coverKey" :src="storageUrl(r.coverKey)" alt="" />
        </div>
        <div class="row__main">
          <div class="row__title">
            <span class="mono row__id">#{{ r.id }}</span>
            <span>{{ r.title }}</span>
          </div>
          <p class="row__meta">
            {{ r.mapName }} · {{ r.area }} · {{ r.side === 1 ? '进攻' : '防守' }} · {{ r.agentName }} / {{ r.abilityName }}
            <span class="mono">· {{ r.gameVersion }} · 校验 {{ r.verifiedAt || '—' }}</span>
          </p>
        </div>
        <div class="row__seg">
          <button class="seg" :class="{ on: !invalidSet.has(r.id) }" @click="mark(r, false)">仍有效</button>
          <button class="seg seg--bad" :class="{ on: invalidSet.has(r.id) }" @click="mark(r, true)">已失效</button>
        </div>
      </article>

      <p v-if="!rows.length" class="empty mono">这个范围里没有点位</p>
    </section>

    <div v-else-if="!generated" class="empty-panel panel">
      <p class="mono">选好版本与范围后点「生成候选」</p>
    </div>
  </div>
</template>

<style scoped>
.head {
  display: flex; align-items: flex-end; justify-content: space-between; gap: 18px;
  padding-bottom: 16px; border-bottom: 1px solid var(--line);
}
.head__t { font-size: 26px; font-weight: 600; color: var(--hi); margin-top: 8px; }
.head__s { margin-top: 7px; max-width: 660px; font-size: 13px; line-height: 1.7; color: var(--dim); }
.head__n { font-size: 11px; letter-spacing: 0.14em; color: var(--faint); }

.cfg { margin-top: 16px; padding: 14px; background: var(--panel); }
.cfg__row { display: flex; align-items: flex-start; gap: 14px; padding: 8px 0; }
.cfg__row--chips { border-top: 1px solid var(--line); padding-top: 12px; }
.cfg__hint { font-size: 11px; color: var(--faint); letter-spacing: 0.06em; }
.fld { display: flex; flex-direction: column; gap: 6px; }
.fld > span { font-size: 12.5px; color: var(--dim); }
.inp { height: 30px; width: 180px; padding: 0 9px; border: 1px solid var(--line); background: var(--panel-2); color: var(--hi); font-size: 14px; outline: none; }
.lbl { flex: none; width: 64px; padding-top: 6px; font-size: 12.5px; color: var(--dim); }
.chips { display: flex; flex-wrap: wrap; gap: 5px; }
.chip {
  display: inline-flex; align-items: center; gap: 5px; height: 28px; padding: 0 10px;
  border: 1px solid var(--line); color: var(--dim); font-size: 13px;
}
.chip:hover { color: var(--text); border-color: var(--line-2); }
.chip.on { border-color: var(--accent); background: var(--accent-soft); color: var(--accent-hi); }
.chip__av { width: 16px; height: 16px; object-fit: cover; border: 1px solid var(--line-2); }
.cfg__foot { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding-top: 12px; border-top: 1px solid var(--line); }

.summary { display: flex; gap: 26px; margin-top: 12px; padding: 12px 14px; background: var(--panel); }
.summary__i { display: flex; align-items: baseline; gap: 8px; }
.summary__i span { font-size: 11px; letter-spacing: 0.14em; color: var(--faint); }
.summary__i b { font-size: 19px; font-weight: 500; color: var(--hi); }
.summary__i b.bad { color: var(--bad); }

.list { margin-top: 12px; background: var(--panel); }
.list__head { position: sticky; top: var(--rail); z-index: 30; display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; padding: 10px 14px; border-bottom: 1px solid var(--line); background: var(--panel); font-size: 11px; letter-spacing: 0.14em; color: var(--faint); }
.list__info { display: flex; flex-direction: column; gap: 3px; }
.row { display: flex; align-items: center; gap: 12px; padding: 9px 14px; border-bottom: 1px solid var(--line); }
.row.off { opacity: 0.55; }
.row__thumb { flex: none; width: 76px; height: 44px; background: #0a0f11; border: 1px solid var(--line); overflow: hidden; }
.row__thumb img { width: 100%; height: 100%; object-fit: cover; }
.row__main { flex: 1; min-width: 0; }
.row__title { display: flex; align-items: center; gap: 8px; font-size: 14.5px; color: var(--hi); }
.row__id { font-size: 10.5px; color: var(--faint); }
.row__meta { margin-top: 3px; font-size: 12px; color: var(--dim); }
.row__meta .mono { color: var(--faint); }
.row__seg { display: flex; gap: 4px; }
.seg { height: 26px; padding: 0 10px; border: 1px solid var(--line-2); font-size: 11.5px; color: var(--dim); }
.seg.on { border-color: var(--ok); color: var(--ok); background: rgba(63, 163, 106, 0.08); }
.seg--bad.on { border-color: var(--bad); color: var(--bad); background: rgba(214, 78, 62, 0.08); }
.list__foot { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 14px; border-top: 1px solid var(--line); }
.list__acts { display: flex; align-items: center; gap: 10px; }
.hint { font-size: 11px; color: var(--faint); }
.empty { padding: 30px 0; text-align: center; font-size: 11.5px; letter-spacing: 0.1em; color: var(--faint); }
.empty-panel { margin-top: 12px; padding: 50px; text-align: center; color: var(--faint); font-size: 11.5px; letter-spacing: 0.12em; }

@media (max-width: 760px) {
  .head { flex-direction: column; align-items: flex-start; }
  .cfg__row { flex-direction: column; }
  .row { flex-wrap: wrap; }
}
</style>
