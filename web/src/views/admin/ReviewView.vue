<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adminSubmissions, getAdminSubmission, reviewSubmission, storageUrl } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import TriplePreview from '@/components/TriplePreview.vue'
import { toast, toastError } from '@/composables/toast'

const route = useRoute()
const rows = ref([])
const tab = ref('pending')
const active = ref(null)
const rejected = ref(null)
const reason = ref('')
const busy = ref(false)

const TABS = [
  { v: 'pending', label: '待审' },
  { v: 'approved', label: '已通过' },
  { v: 'rejected', label: '已驳回' },
  { v: '', label: '全部' }
]

const shown = computed(() => (tab.value ? rows.value.filter((r) => r.status === tab.value) : rows.value))

const STATUS_TEXT = { pending: '待审', approved: '已通过', rejected: '已驳回' }

async function load() {
  const d = await adminSubmissions({ size: 60 })
  rows.value = d.list
  const want = route.query.id
  if (want) {
    const hit = rows.value.find((r) => r.id === want)
    if (hit) active.value = hit
  }
}

async function open(row) {
  active.value = { ...row, images: [] }
  try {
    const detail = await getAdminSubmission(row.id)
    active.value = { ...active.value, ...detail }
  } catch (e) {
    toastError(e.message)
  }
}

async function pass(row) {
  busy.value = true
  try {
    await reviewSubmission({ id: row.id, pass: true })
    await load()
    active.value = null
    toast(`已通过 · ${row.id}，作者 +50 PT`, 'ok')
  } catch (e) {
    toastError(e.message)
  } finally {
    busy.value = false
  }
}

function openReject(row) {
  active.value = null
  rejected.value = row
  reason.value = ''
}

async function confirmReject() {
  if (!reason.value.trim()) {
    toastError('请填写驳回原因')
    return
  }
  busy.value = true
  try {
    await reviewSubmission({ id: rejected.value.id, pass: false, reason: reason.value.trim() })
    rejected.value = null
    await load()
    toast('已驳回并回传原因')
  } catch (e) {
    toastError(e.message)
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="view">
    <header class="head">
      <div>
        <p class="label">REVIEW</p>
        <h1 class="head__t">投稿审核</h1>
      </div>
      <div class="tabs">
        <button v-for="t in TABS" :key="t.v" class="tab" :class="{ on: tab === t.v }" @click="tab = t.v">
          {{ t.label }}
          <span class="mono tab__n">{{ t.v ? rows.filter((r) => r.status === t.v).length : rows.length }}</span>
        </button>
      </div>
    </header>

    <div v-if="shown.length" class="list">
      <article v-for="r in shown" :key="r.id" class="row panel" @click="open(r)">
        <div class="row__main">
          <div class="row__head">
            <span class="mono id">{{ r.id }}</span>
            <span class="st" :class="r.status">{{ STATUS_TEXT[r.status] }}</span>
            <span class="mono time">{{ r.createdAt }}</span>
          </div>
          <h3 class="row__t">{{ r.title }}</h3>
          <p class="row__m">{{ r.mapName }} · {{ r.agentName }} · {{ r.area }} · 作者 {{ r.author }}</p>
          <p v-if="r.reason" class="row__r">{{ r.reason }}</p>
        </div>
        <span class="row__go mono">查看详情 →</span>
      </article>
    </div>

    <UiEmpty v-else code="QUEUE CLEAR" title="这一栏已经清空" hint="切换上面的标签查看历史记录。" />

    <UiModal
      :model-value="Boolean(active)"
      title="投稿详情"
      width="780px"
      @update:model-value="active = null"
    >
      <template v-if="active">
        <div class="d__head">
          <span class="mono id">{{ active.id }}</span>
          <span class="st" :class="active.status">{{ STATUS_TEXT[active.status] }}</span>
          <span class="mono time">{{ active.createdAt }}</span>
        </div>
        <h3 class="d__title">{{ active.title }}</h3>

        <dl class="d__meta">
          <div><dt>地图</dt><dd>{{ active.mapName }}</dd></div>
          <div><dt>阵营</dt><dd>{{ active.side === 'attack' ? '进攻' : '防守' }}</dd></div>
          <div><dt>英雄 / 技能</dt><dd>{{ active.agentName }} · {{ active.abilityName }}</dd></div>
          <div><dt>区域</dt><dd>{{ active.area }}</dd></div>
          <div><dt>作者</dt><dd>{{ active.author }}</dd></div>
        </dl>

        <div v-if="active.images && active.images.length" class="d__imgs">
          <figure v-for="(img, i) in active.images" :key="img.imgType + i">
            <img :src="storageUrl(img.objectKey)" alt="" />
            <figcaption><span class="mono">0{{ i + 1 }}</span>{{ '第 ' + (i + 1) + ' 张' }}</figcaption>
          </figure>
        </div>
        <TriplePreview v-else :seed="active.seed" map-code="ASCENT" base-image="" />

        <p class="d__desc">{{ active.desc }}</p>
        <p v-if="active.reason" class="d__reason">
          <span class="label">驳回原因</span>{{ active.reason }}
        </p>
      </template>

      <template #footer>
        <UiButton @click="active = null">关闭</UiButton>
        <template v-if="active && active.status === 'pending'">
          <UiButton variant="danger" @click="openReject(active)">驳回</UiButton>
          <UiButton variant="primary" :loading="busy" @click="pass(active)">通过并上架</UiButton>
        </template>
      </template>
    </UiModal>

    <UiModal :model-value="Boolean(rejected)" title="驳回投稿" @update:model-value="rejected = null">
      <p class="m__t">{{ rejected?.title }}</p>
      <p class="m__h">原因会原样展示给作者，写清楚要补拍哪一张、哪一处看不清。</p>
      <textarea v-model="reason" class="m__ta" rows="4" placeholder="例如：第三张落点图遮挡了关键参照物，无法判断落点位置，请补拍。" />
      <template #footer>
        <UiButton @click="rejected = null">取消</UiButton>
        <UiButton variant="danger" :loading="busy" @click="confirmReject">确认驳回</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; padding-bottom: 16px; border-bottom: 1px solid var(--line); }
.head__t { font-size: 26px; font-weight: 600; color: var(--hi); margin-top: 8px; }
.tabs { display: flex; border: 1px solid var(--line); }
.tab { display: inline-flex; align-items: center; gap: 6px; padding: 7px 11px; font-size: 13px; color: var(--dim); transition: color 0.15s, background-color 0.15s, border-color 0.15s, transform 0.15s var(--ease); }
.tab.on { background: var(--panel-3); color: var(--hi); box-shadow: inset 0 -1px 0 var(--accent); }
.tab__n { font-size: 10.5px; color: var(--faint); }

.list { display: flex; flex-direction: column; gap: 8px; margin-top: 16px; }
.row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 15px;
  background: var(--panel);
  cursor: pointer;
  transition: border-color 0.16s, background 0.16s;
}
.row:hover { border-color: var(--line-3); background: var(--panel-2); }
.row__main { min-width: 0; }
.row__head { display: flex; align-items: center; gap: 9px; margin-bottom: 8px; }
.id { font-size: 11px; letter-spacing: 0.1em; color: var(--faint); }
.time { margin-left: auto; font-size: 11px; color: var(--faint); }
.st { font-size: 11px; padding: 2px 6px; border: 1px solid currentColor; letter-spacing: 0.08em; }
.st.pending { color: var(--warn); }
.st.approved { color: var(--ok); }
.st.rejected { color: var(--bad); }
.row__t { font-size: 15.5px; color: var(--hi); font-weight: 500; }
.row__m { margin-top: 4px; font-size: 13px; color: var(--dim); }
.row__r { margin-top: 9px; font-size: 13px; line-height: 1.6; color: var(--dim); padding-left: 9px; border-left: 2px solid var(--bad); }
.row__go { flex: none; font-size: 11px; letter-spacing: 0.1em; color: var(--faint); }
.row:hover .row__go { color: var(--accent); }

.d__head { display: flex; align-items: center; gap: 9px; }
.d__title { margin: 10px 0 14px; font-size: 19px; font-weight: 600; color: var(--hi); }
.d__meta { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 18px; margin: 0 0 14px; }
.d__meta > div { display: flex; gap: 10px; padding: 7px 0; border-bottom: 1px solid var(--line); font-size: 14px; }
.d__meta dt { width: 76px; flex: none; color: var(--dim); }
.d__meta dd { margin: 0; color: var(--hi); }
.d__imgs { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.d__imgs figure { margin: 0; border: 1px solid var(--line); background: var(--panel); }
.d__imgs img { display: block; width: 100%; aspect-ratio: 8 / 5; object-fit: cover; }
.d__imgs figcaption { display: flex; gap: 6px; align-items: center; padding: 6px 8px; font-size: 12.5px; color: var(--text); }
.d__imgs figcaption .mono { font-size: 10.5px; color: var(--accent); letter-spacing: 0.1em; }
.d__desc { margin-top: 14px; font-size: 14px; line-height: 1.7; color: var(--dim); }
.d__reason { margin-top: 12px; padding: 9px 11px; font-size: 13.5px; line-height: 1.6; color: var(--text); border-left: 2px solid var(--bad); background: var(--panel); }
.d__reason .label { display: block; margin-bottom: 4px; color: var(--bad); }

.m__t { font-size: 15.5px; color: var(--hi); }
.m__h { margin-top: 6px; font-size: 13px; line-height: 1.65; color: var(--dim); }
.m__ta {
  width: 100%; margin-top: 12px; padding: 10px; border: 1px solid var(--line);
  background: var(--panel); color: var(--hi); font-size: 14px; line-height: 1.6; outline: none; resize: vertical;
}
.m__ta:focus { border-color: var(--line-3); }

@media (max-width: 700px) {
  .head { flex-direction: column; align-items: flex-start; }
  .d__meta { grid-template-columns: 1fr; }
  .row__go { display: none; }
}
</style>


