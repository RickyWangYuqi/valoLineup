<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { adminSubmissions, getAdminSubmission, reviewSubmission } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import SubmissionDetail from '@/components/SubmissionDetail.vue'
import WorkTabs from './WorkTabs.vue'
import WorkList from './WorkList.vue'
import { useWorkList } from './useWorkList'
import { toast, toastError } from '@/composables/toast'

const route = useRoute()
const { rows, page, pages, total, error, loading, load } = useWorkList(paging => adminSubmissions({
  ...paging, status: { pending:0, approved:1, rejected:2 }[tab.value]
}))
const tab = ref('pending')
const active = ref(null)
const rejected = ref(null)
const reason = ref('')
const busy = ref(false)

const TABS = [
  { value: 'pending', label: '待审' },
  { value: 'approved', label: '已通过' },
  { value: 'rejected', label: '已驳回' },
  { value: '', label: '全部' }
]

const STATUS_TEXT = { pending: '待审', approved: '已通过', rejected: '已驳回' }

const opening = ref(null)
async function open(row) {
  if (opening.value === row.id || busy.value) return
  const id = row.id
  opening.value = id
  try {
    const detail = await getAdminSubmission(id)
    if (opening.value === id) active.value = detail
  } catch (e) {
    toastError(e.message)
  } finally {
    if (opening.value === id) opening.value = null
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

onMounted(() => {
  load()
  if (route.query.id) open({ id:route.query.id })
})
</script>

<template>
  <div class="view work">
    <header class="head">
      <div>
        <h1 class="head__t">投稿审核</h1>
        <p class="head__s">核对点位信息和截图。通过后点位上架，驳回时请说明需要修改的地方。</p>
      </div>
      <span v-if="!loading && !error" class="totals"><b>{{ total }}</b>条投稿</span>
    </header>
    <div class="tools review-bar">
      <WorkTabs :tabs="TABS" :current="tab" label="审核状态" @select="opening = null; tab = $event; load(1)" />
      <UiButton :loading="loading" @click="load()">刷新</UiButton>
    </div>
    <WorkList :page="page" :pages="pages" :count="rows.length" :loading="loading" :error="error" @load="load">
      <template #empty>
        <strong>{{ tab === 'pending' ? '暂时没有待审投稿' : '暂无符合条件的投稿' }}</strong>
        {{ tab === 'pending' ? '有新投稿时，点击刷新即可查看。' : '可以切换审核状态查看其他投稿。' }}
      </template>
      <button v-for="(r,i) in rows" :key="r.id" class="record review"
        :style="{ '--order':Math.min(i,5) }" :aria-busy="opening === r.id" @click="open(r)">
        <span class="state" :class="r.status">{{ STATUS_TEXT[r.status] }}</span>
        <span>
          <span class="record-title">{{ r.title }}</span>
          <span class="meta">
            <span>#{{ r.id }}</span><span>{{ r.mapName }} {{ r.area }}</span>
            <span>{{ r.agentName }} · {{ r.abilityName }}</span>
            <span>作者 {{ r.author }}</span><time>{{ r.createdAt }}</time>
          </span>
          <span v-if="r.reason" class="meta no">驳回原因 · {{ r.reason }}</span>
        </span>
        <span class="go">{{ opening === r.id ? '读取中…' : '查看详情 →' }}</span>
      </button>
    </WorkList>

    <SubmissionDetail :item="active" :busy="busy" @close="active = null">
      <template #actions v-if="active?.status === 'pending'">
        <UiButton variant="danger" :disabled="busy" @click="openReject(active)">驳回</UiButton>
        <UiButton variant="primary" :loading="busy" @click="pass(active)">通过并上架</UiButton>
      </template>
    </SubmissionDetail>

    <UiModal detail :model-value="Boolean(rejected)" title="驳回投稿" @update:model-value="!busy && (rejected = null)">
      <p class="m__t">{{ rejected?.title }}</p>
      <p class="m__h">原因会原样展示给作者，写清楚要补拍哪一张、哪一处看不清。</p>
      <textarea v-model="reason" aria-label="驳回原因" class="m__ta" rows="4" placeholder="例如：第三张落点图遮挡了关键参照物，无法判断落点位置，请补拍。" />
      <template #footer>
        <UiButton :disabled="busy" @click="rejected = null">取消</UiButton>
        <UiButton variant="danger" :loading="busy" @click="confirmReject">确认驳回</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.work .review { grid-template-columns:88px minmax(0,1fr) auto; padding-block:22px; }
.work .review:enabled:active { transform:none; }
.work .review { transition:background .2s var(--ease),box-shadow .2s var(--ease); }
.work .review:is(:active,[aria-busy=true]) { background:var(--panel-3); box-shadow:inset 2px 0 var(--accent); }
.go { color:var(--dim); font-size:14px; min-width:84px; text-align:right; transition:color .2s; }
.review:is(:hover,:focus-visible,[aria-busy=true]) .go { color:var(--accent-hi); }
.pending { color:var(--warn); }
.approved { color:var(--ok); }
.rejected { color:var(--bad); }
.m__t { font-size: 17px; color: var(--hi); overflow-wrap:anywhere; }
.m__h { margin-top: 6px; font-size: 13px; line-height: 1.65; color: var(--dim); }
.m__ta {
  width: 100%; margin-top: 12px; padding: 10px; border: 1px solid var(--line);
  background: var(--panel); color: var(--hi); font-size: 14px; line-height: 1.6; outline: none; resize: vertical;
}
.m__ta:focus { border-color: var(--accent); }

@media (max-width: 700px) {
  .go { text-align:left; }
  .review-bar :deep(.modes) { flex:1; min-width:0; }
  .review-bar :deep(.modes button) { padding:0; font-size:13px; }
  .review-bar .btn { padding:0 10px; }
  .work .review { grid-template-columns:1fr; gap:10px; padding:18px 4px; }
}
</style>


