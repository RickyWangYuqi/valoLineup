<script setup>
import { computed, onMounted, ref } from 'vue'
import { getLineupStats, getMaps, adminSubmissions } from '@/api/live'

const stats = ref({ total: 0, stale: 0, maps: 0, agents: 0 })
const pending = ref(0)
const maps = ref([])

const max = computed(() => Math.max(1, ...maps.value.map((m) => m.lineupCount || 0)))

onMounted(async () => {
  const [st, ms, subs] = await Promise.all([
    getLineupStats().catch(() => ({ total: 0, stale: 0, maps: 0, agents: 0 })),
    getMaps().catch(() => []),
    adminSubmissions({ status: 0, size: 1 }).catch(() => ({ total: 0 }))
  ])
  stats.value = st
  maps.value = ms
  pending.value = subs.total || 0
})
</script>

<template>
  <div class="view">
    <header class="head">
      <div>
        <p class="label">DASHBOARD</p>
        <h1 class="head__t">运营看板</h1>
      </div>
      <span class="head__r mono">实时数据</span>
    </header>

    <div class="tiles">
      <div class="tile panel corner">
        <span class="label">点位总数</span>
        <span class="tile__n mono">{{ stats.total }}</span>
        <span class="tile__d mono">已上架</span>
      </div>
      <div class="tile panel corner">
        <span class="label">待审投稿</span>
        <span class="tile__n mono warn">{{ pending }}</span>
        <span class="tile__d mono">需在 24h 内处理</span>
      </div>
      <div class="tile panel corner">
        <span class="label">待复核</span>
        <span class="tile__n mono">{{ stats.stale }}</span>
        <span class="tile__d mono">超过 90 天未校验</span>
      </div>
      <div class="tile panel corner">
        <span class="label">覆盖地图</span>
        <span class="tile__n mono">{{ stats.maps }}</span>
        <span class="tile__d mono">{{ stats.agents }} 个英雄</span>
      </div>
    </div>

    <div class="mid">
      <section class="chart panel">
        <div class="chart__head">
          <span class="label">各地图点位分布</span>
          <span class="mono chart__sum">{{ stats.total }}</span>
        </div>
        <div class="bars">
          <div v-for="m in maps" :key="m.id" class="bar">
            <span class="bar__v mono">{{ m.lineupCount || 0 }}</span>
            <span class="bar__b" :style="{ height: `${((m.lineupCount || 0) / max) * 100}%` }" />
            <span class="bar__x mono">{{ m.nameCn.slice(0, 2) }}</span>
          </div>
        </div>
      </section>

      <section class="stale panel">
        <div class="chart__head">
          <span class="label">版本复核</span>
          <router-link to="/admin/recheck" class="chart__more mono">去复核 →</router-link>
        </div>
        <p class="stale__n mono">{{ stats.stale }}</p>
        <p class="stale__d">版本更新后圈定受影响的地图与英雄，逐条确认点位是否仍然有效。</p>
        <div class="stale__bar"><span /></div>
      </section>
    </div>

    <section class="panel recent">
      <div class="chart__head">
        <span class="label">待处理投稿</span>
        <router-link to="/admin/review" class="chart__more mono">去审核 →</router-link>
      </div>
      <p class="recent__n mono">{{ pending }} 条待审</p>
      <p class="stale__d">审核通过后自动上架、署名并给作者加 50 积分；驳回需填写原因。</p>
    </section>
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
.head__t { font-size: 24px; font-weight: 600; color: var(--hi); margin-top: 8px; }
.head__r { font-size: 9.5px; letter-spacing: 0.14em; color: var(--faint); }

.tiles { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-top: 16px; }
.tile { display: flex; flex-direction: column; gap: 6px; padding: 14px; background: var(--panel); }
.tile__n { font-size: 26px; color: var(--hi); }
.tile__n.warn { color: var(--warn); }
.tile__d { font-size: 10px; color: var(--faint); }

.mid { display: grid; grid-template-columns: 1.6fr 1fr; gap: 10px; margin-top: 10px; }
.chart, .stale, .recent { padding: 14px; background: var(--panel); }
.chart__head { display: flex; align-items: center; justify-content: space-between; }
.chart__sum { font-size: 13px; color: var(--hi); }
.chart__more { font-size: 10px; color: var(--accent); }

.bars { display: flex; align-items: flex-end; gap: 10px; height: 150px; margin-top: 16px; }
.bar { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; gap: 6px; height: 100%; }
.bar__v { font-size: 10px; color: var(--dim); }
.bar__b { width: 100%; background: linear-gradient(180deg, var(--accent), rgba(255, 77, 18, 0.15)); min-height: 2px; }
.bar__x { font-size: 9.5px; color: var(--faint); }

.stale__n { font-size: 40px; color: var(--hi); margin-top: 10px; }
.stale__d { margin-top: 6px; font-size: 11.5px; line-height: 1.65; color: var(--dim); }
.stale__bar { height: 3px; margin-top: 14px; background: var(--line); }
.stale__bar span { display: block; width: 35%; height: 100%; background: var(--accent); }

.recent { margin-top: 10px; }
.recent__n { font-size: 20px; color: var(--warn); margin-top: 10px; }

@media (max-width: 900px) {
  .tiles { grid-template-columns: repeat(2, 1fr); }
  .mid { grid-template-columns: 1fr; }
}
</style>
