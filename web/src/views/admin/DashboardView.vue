<script setup>
import { computed, onMounted, ref } from 'vue'
import { getLineupStats, getMaps, adminSubmissions } from '@/api/live'
import UiIcon from '@/components/UiIcon.vue'
import UiButton from '@/components/ui/UiButton.vue'
const stats = ref(null), pending = ref(null), maps = ref(null), loading = ref(false)
const max = computed(() => Math.max(1, ...(maps.value || []).map(m => m.lineupCount || 0)))
async function refresh() {
  loading.value = true
  const [counts, catalog, inbox] = await Promise.allSettled([
    getLineupStats(), getMaps(), adminSubmissions({ status:0, size:1 })
  ])
  stats.value = counts.value ?? null
  maps.value = catalog.value?.slice().sort((a,b) => b.lineupCount - a.lineupCount) ?? null
  pending.value = inbox.value?.total ?? null
  loading.value = false
}
onMounted(refresh)
</script>
<template>
  <div class="view">
    <header class="head"><h1 class="head__t">运营看板</h1><UiButton :loading="loading" @click="refresh">刷新数据</UiButton></header>
    <p v-if="!loading && (!stats || !maps || pending == null)" role="alert" class="ops-error">部分数据未能读取，请刷新重试。</p>
    <section class="tasks">
      <router-link to="/admin/review"><span>待审投稿</span><strong>{{ pending ?? '—' }}</strong><UiIcon name="arrow" /></router-link>
      <router-link to="/admin/recheck"><span>待复核点位</span><strong>{{ stats?.stale ?? '—' }}</strong><UiIcon name="arrow" /></router-link>
      <router-link to="/admin/lineups"><span>已上架点位</span><strong>{{ stats?.total ?? '—' }}</strong><UiIcon name="arrow" /></router-link>
    </section>
    <section class="distribution">
      <div class="caption"><h2>地图点位分布</h2><span v-if="stats">{{ stats.maps }} 张地图 · {{ stats.agents }} 位英雄</span></div>
      <p v-if="loading && !maps" role="status">正在读取点位…</p>
      <p v-else-if="maps && !maps.length">暂无地图</p>
      <div v-for="(map,i) in maps" :key="map.id" class="map">
        <span>{{ map.nameCn }}</span>
        <div class="track"><i :style="{width: (map.lineupCount || 0) * 100 / max + '%', animationDelay: Math.min(i,10)*22+'ms'}" /></div>
        <b class="mono">{{ map.lineupCount ?? '—' }}</b>
      </div>
    </section>
  </div>
</template>
<style scoped>
.tasks { display:flex; border-bottom:1px solid var(--line); padding:23px 0 }
.tasks a { flex:1; display:grid; grid-template-columns:1fr auto; align-items:center; padding:0 clamp(12px,2vw,30px); gap:6px; color:var(--dim) }
.tasks a + a { border-left:1px solid var(--line) }
.tasks a:first-child { padding-left:0 }
.tasks strong { grid-row:2; color:var(--hi); font:600 clamp(26px,3vw,42px)/1.25 var(--mono) }
.icon { grid-row:2; transition:transform .3s var(--ease) }
.tasks a:hover,.tasks a:hover strong { color:var(--accent-hi) }
.tasks a:hover .icon { transform:translateX(5px) }
.distribution { margin-top:30px; color:var(--dim) }
.caption { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:16px; font-size:14px }
h2 { font-size:19px; color:var(--hi) }
.map { display:grid; align-items:center; grid-template-columns:92px 1fr 48px; gap:12px; padding:9px 0; color:var(--text) }
.map b { text-align:right; color:var(--hi) }
.track { height:7px; background:var(--panel-3) }
.track i { display:block; height:100%; background:var(--accent); transform-origin:left; transition:width .4s var(--ease),background .2s }
.map:hover i { background:var(--attack) }
.map:hover { color:var(--hi) }
@media(prefers-reduced-motion:no-preference){ .track i { animation:fill .6s var(--ease) backwards } @keyframes fill { from { transform:scaleX(0) } } }
@media(max-width:580px){.tasks a { padding:0 8px; font-size:13px; display:block } .tasks strong { display:block; margin-top:8px } .tasks .icon { display:none } .map { grid-template-columns:78px 1fr 32px } }
</style>
