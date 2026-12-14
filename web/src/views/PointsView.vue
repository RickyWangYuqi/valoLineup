<script setup>
import { computed, onMounted, ref } from 'vue'
import { useCountUp } from '@/composables/useCountUp'
import { useUserStore } from '@/stores/user'
import { getPointsAccount, getPointsRecords, checkin } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import { toast, toastError } from '@/composables/toast'

const user = useUserStore()
const acc = ref({ balance: 0, totalEarned: 0, checkedToday: false })
const shownBalance = useCountUp(computed(() => acc.value.balance))
const rows = ref(null)
const filter = ref('')
const busy = ref(false)
const filters = ['', '签到', '投稿', '兑换']

async function load() {
  acc.value = await getPointsAccount()
  const r = await getPointsRecords({ size: 20, source: filter.value })
  rows.value = r.list
}

async function doCheckin() {
  busy.value = true
  try {
    const before = acc.value.balance
    const r = await checkin()
    acc.value = r
    await load()
    await user.refresh()
    toast(`签到成功 +${r.balance - before} PT`, 'ok')
  } catch (e) {
    toastError(e.message)
  } finally {
    busy.value = false
  }
}

onMounted(load)
function setFilter(f) {
  filter.value = f
  load()
}
</script>

<template>
  <div class="page points">
    <div class="crumb mono"><router-link to="/">首页</router-link><span>/</span><span class="on">积分</span></div>

    <header class="head">
      <div>
        <h1 class="head__title">积分中心</h1>
        <p class="head__sub">签到和投稿被采纳可获得积分。</p>
      </div>
      <router-link to="/mall" class="head__link mono">进入商城</router-link>
    </header>

    <div class="top content-in" style="--order: 2">
      <section class="bal panel corner">
        <div class="bal__l">
          <p class="label">可用积分</p>
          <p class="bal__n mono">{{ shownBalance }}<i>PT</i></p>
          <p class="bal__sub">
            累计获得 <span class="mono">{{ acc.totalEarned }}</span> PT
          </p>
        </div>
        <div class="bal__r">
          <UiButton variant="primary" :disabled="acc.checkedToday" :loading="busy" @click="doCheckin">
            {{ acc.checkedToday ? '今日已签到' : '每日签到 +10' }}
          </UiButton>
          <p class="bal__hint mono">每日 00:00 重置</p>
        </div>
      </section>

      <section class="how panel">
        <p class="label">如何获得</p>
        <ul class="how__list">
          <li><span class="mono">+10</span> 每日签到</li>
          <li><span class="mono">+50</span> 投稿被采纳</li>
          <li><span class="mono">+?</span> 活动奖励（后续）</li>
        </ul>
      </section>
    </div>

    <section class="rec content-in" style="--order: 4">
      <div class="rec__head">
        <h2 class="rec__t">积分流水</h2>
        <div class="rec__f">
          <button v-for="f in filters" :key="f" class="rec__b" :class="{ on: filter === f }" @click="setFilter(f)">
            {{ f || '全部' }}
          </button>
        </div>
      </div>

      <table class="tbl">
        <thead>
          <tr>
            <th class="mono">时间</th>
            <th class="mono">来源</th>
            <th class="mono num">变动</th>
            <th class="mono num">余额</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(r, i) in rows" :key="r.id" class="content-in" :style="{ '--order': i }">
            <td class="mono dim">{{ r.time }}</td>
            <td>{{ r.source }}</td>
            <td class="mono num" :class="r.change > 0 ? 'up' : 'down'">
              {{ r.change > 0 ? '+' : '' }}{{ r.change }}
            </td>
            <td class="mono num">{{ r.balance }}</td>
          </tr>
        </tbody>
      </table>
      <p v-if="rows?.length === 0" class="tbl__empty mono content-in">暂无积分记录</p>
    </section>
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
.head__link {
  font-size: 11.5px;
  letter-spacing: 0.14em;
  color: var(--dim);
}
.head__link:hover {
  color: var(--accent);
}

.top {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px;
  gap: 12px;
  margin-top: 18px;
}

.bal {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 20px;
  background: var(--panel);
}
.bal__n {
  font-size: 48px;
  line-height: 1;
  color: var(--hi);
  margin: 10px 0 6px;
  letter-spacing: -0.02em;
}
.bal__n i {
  font-style: normal;
  font-size: 14.5px;
  color: var(--dim);
  margin-left: 6px;
  letter-spacing: 0.1em;
}
.bal__sub {
  font-size: 13px;
  color: var(--dim);
}
.bal__sub .mono {
  color: var(--text);
}
.bal__r {
  text-align: right;
}
.bal__hint {
  margin-top: 10px;
  font-size: 10.5px;
  letter-spacing: 0.1em;
  color: var(--faint);
}

.how {
  padding: 16px 18px;
  background: var(--panel);
}
.how__list {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.how__list li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13.5px;
  color: var(--dim);
}
.how__list .mono {
  min-width: 26px;
  color: var(--accent);
}

.rec {
  margin-top: 26px;
}
.rec__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 12px;
}
.rec__t {
  font-size: 17px;
  font-weight: 600;
  color: var(--hi);
}
.rec__f {
  display: flex;
  border: 1px solid var(--line);
}
.rec__b {
  padding: 6px 11px;
  font-size: 13px;
  color: var(--dim);
  transition:
    color 0.15s,
    background-color 0.15s,
    border-color 0.15s,
    transform 0.15s var(--ease);
}
.rec__b.on {
  background: var(--panel-3);
  color: var(--hi);
  box-shadow: inset 0 -1px 0 var(--accent);
}

.tbl {
  width: 100%;
  border-collapse: collapse;
  border: 1px solid var(--line);
  background: var(--panel);
}
.tbl th {
  text-align: left;
  padding: 9px 12px;
  font-size: 11px;
  letter-spacing: 0.14em;
  font-weight: 400;
  color: var(--faint);
  border-bottom: 1px solid var(--line);
  background: var(--panel-2);
}
.tbl td {
  padding: 10px 12px;
  font-size: 14px;
  color: var(--text);
  border-bottom: 1px solid var(--line);
}
.tbl tr:last-child td {
  border-bottom: 0;
}
.tbl .num {
  text-align: right;
}
.tbl .dim {
  color: var(--dim);
  font-size: 12.5px;
}
.up {
  color: var(--ok);
}
.down {
  color: var(--bad);
}
.tbl__empty {
  padding: 30px;
  text-align: center;
  font-size: 11.5px;
  letter-spacing: 0.2em;
  color: var(--faint);
  border: 1px solid var(--line);
  border-top: 0;
}

@media (max-width: 900px) {
  .top {
    grid-template-columns: 1fr;
  }
  .bal {
    flex-direction: column;
    align-items: flex-start;
  }
  .bal__r {
    text-align: left;
  }
  .head {
    flex-direction: column;
    align-items: flex-start;
  }
  .head__title {
    font-size: 24px;
  }
  .tbl th:nth-child(1),
  .tbl td:nth-child(1) {
    display: none;
  }
}
</style>
