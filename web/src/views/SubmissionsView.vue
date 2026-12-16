<script setup>
import { onMounted, ref } from 'vue'
import { mySubmissions, getSubmission } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import SubmissionDetail from '@/components/SubmissionDetail.vue'
import { toastError } from '@/composables/toast'

const active = ref(null)
const opening = ref(null)
async function open(row) {
  opening.value = row.id
  try {
    const result = await getSubmission(row.id)
    if (opening.value === row.id) active.value = result
  } catch (error) {
    toastError(error.message)
  } finally {
    if (opening.value === row.id) opening.value = null
  }
}

const rows = ref([])
const loading = ref(true)

const STATUS = {
  pending: { label: '审核中', cls: 'pend' },
  approved: { label: '已通过', cls: 'ok' },
  rejected: { label: '已驳回', cls: 'bad' }
}

onMounted(async () => {
  try {
    const d = await mySubmissions({ size: 20 })
    rows.value = d.list
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="page">
    <div class="crumb mono">
      <router-link to="/">首页</router-link><span>/</span><span class="on">我的投稿</span>
    </div>

    <header class="head">
      <div>
        <h1 class="head__title">我的投稿</h1>
        <p class="head__sub">通过审核后会署名上架并发放积分；驳回会保留原因，可改后重投。</p>
      </div>
      <UiButton variant="primary" to="/submit">+ 新建投稿</UiButton>
    </header>

    <div v-if="loading" class="loading mono wait-in" role="status">正在加载投稿…</div>

    <div v-else-if="rows.length" class="list">
      <article v-for="(s, i) in rows" :key="s.id" class="row panel content-in" :style="{ '--order': i }">
        <div class="row__l">
          <div class="row__tags">
            <span class="mono id">{{ s.id }}</span>
            <span class="st" :class="STATUS[s.status].cls">{{ STATUS[s.status].label }}</span>
          </div>
          <h3 class="row__t">{{ s.title }}</h3>
          <p class="row__m">{{ s.mapName }} · {{ s.agentName }} · {{ s.createdAt }}</p>
          <p v-if="s.reason" class="row__r"><span class="label">驳回原因</span>{{ s.reason }}</p>
        </div>
        <div class="actions">
          <UiButton size="sm" :loading="opening === s.id" @click="open(s)">查看详情</UiButton>
          <UiButton v-if="s.status === 'rejected'" size="sm" to="/submit">按原因重投</UiButton>
        </div>
      </article>
    </div>

    <UiEmpty v-else code="NO SUBMISSION" title="暂无投稿" hint="填写点位信息，上传 1–10 张截图后提交审核。">
      <UiButton variant="primary" to="/submit">去投稿</UiButton>
    </UiEmpty>
    <SubmissionDetail :item="active" @close="active = null" />
  </div>
</template>

<style scoped>
.crumb {
  display: flex;
  gap: 8px;
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: var(--faint);
  padding-bottom: 14px;
}
.crumb .on {
  color: var(--text);
}

.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
}
.head__title {
  font-size: 28px;
  font-weight: 600;
  color: var(--hi);
}
.head__sub {
  margin-top: 6px;
  font-size: 13.5px;
  color: var(--dim);
}

.loading {
  padding: 60px;
  text-align: center;
  font-size: 11.5px;
  letter-spacing: 0.2em;
  color: var(--faint);
}

.list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 18px;
}
.row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 16px;
  background: var(--panel);
}
.row__l { min-width:0; overflow-wrap:anywhere; }
.actions { display:flex; flex-wrap:wrap; gap:10px; flex:none; }
.row__tags {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.id {
  font-size: 11px;
  letter-spacing: 0.12em;
  color: var(--faint);
}
.st {
  font-size: 11.5px;
  padding: 2px 7px;
  border: 1px solid currentColor;
  letter-spacing: 0.08em;
}
.pend {
  color: var(--warn);
}
.ok {
  color: var(--ok);
}
.bad {
  color: var(--bad);
}
.row__t {
  font-size: 15.5px;
  color: var(--hi);
  font-weight: 500;
}
.row__m {
  margin-top: 4px;
  font-size: 13px;
  color: var(--dim);
}
.row__r {
  margin-top: 10px;
  padding: 9px 11px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text);
  border-left: 2px solid var(--bad);
  background: var(--panel-2);
}
.row__r .label {
  display: block;
  margin-bottom: 4px;
  color: var(--bad);
}

@media (max-width: 700px) {
  .head {
    flex-direction: column;
    align-items: flex-start;
  }
  .head__title {
    font-size: 24px;
  }
  .row {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
