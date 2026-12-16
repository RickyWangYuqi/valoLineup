<script setup>
import './adminWork.css'
import { computed, ref, watch, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import UiIcon from '@/components/UiIcon.vue'
const route = useRoute()
const nav = [
  ['dashboard', '运营看板'], ['lineups', '点位管理'], ['maps', '地图管理'],
  ['review', '投稿审核'], ['recheck', '版本复核'], ['users', '用户管理'], ['goods', '商品库存']
]
const current = computed(() => nav.findIndex(([key]) => route.name === 'admin-' + key))
const rail = ref(null)
watch(current, async () => {
  await nextTick()
  const el = rail.value?.querySelector('[aria-current="page"]')
  if (el && rail.value.scrollWidth > rail.value.clientWidth)
    rail.value.scrollLeft = el.offsetLeft - (rail.value.clientWidth - el.offsetWidth) / 2
}, { immediate:true, flush:'post' })
</script>
<template>
  <div class="admin">
    <aside class="side">
      <h2>运营后台</h2>
      <nav ref="rail" aria-label="运营导航" :style="{ '--pos': current }">
        <router-link v-for="[key,label] in nav" :key="key" :to="'/admin/' + key">{{ label }}</router-link>
      </nav>
      <router-link to="/" class="back"><UiIcon name="prev" />返回用户端</router-link>
    </aside>
    <main class="workspace">
      <router-view v-slot="{Component}">
        <transition name="workspace" mode="out-in"><component :is="Component" :key="route.name" /></transition>
      </router-view>
    </main>
  </div>
</template>
<style scoped>
.admin { width:min(100%,var(--page-max)); margin:auto; display:grid; grid-template-columns:196px minmax(0,1fr); gap:clamp(28px,4vw,68px); align-items:start; padding:42px clamp(20px,4vw,64px) 90px }
.side { position:sticky; top:calc(var(--rail) + 36px); min-width:0; color:var(--dim) }
h2 { color:var(--hi); font-size:18px; margin:0 0 22px 16px }
nav { position:relative; border-block:1px solid var(--line); padding:10px 0 }
nav::before { content:''; position:absolute; inset:10px 0 auto; height:46px; background:linear-gradient(90deg,var(--accent-soft),transparent); border-left:3px solid var(--accent); transform:translateY(calc(100% * var(--pos))); transition:transform .34s var(--ease) }
nav a,.back { display:flex; align-items:center; height:46px; padding:0 16px; position:relative; transition:color .2s,transform .24s var(--ease); white-space:nowrap }
nav a[aria-current],nav a:hover,.back:hover { color:var(--hi) }
nav a[aria-current] { font-weight:600 }
.back { font-size:14px; margin-top:12px; padding-left:6px; gap:6px }
.workspace { min-width:0 }
.workspace :deep(.view .head) { padding-bottom:22px; border-bottom:1px solid var(--line); display:flex; align-items:center; justify-content:space-between; gap:14px; flex-wrap:wrap }
.workspace :deep(.view .head .label) { display:none }
.workspace :deep(.view .head__t) { font:600 clamp(26px,2.5vw,36px)/1.3 var(--sans); color:var(--hi); margin:0; letter-spacing:-.02em }
.workspace :deep(.view .head__s) { margin:8px 0 0; color:var(--dim); font-size:14px; line-height:1.65 }
.workspace :deep(.view .head__n) { font:14px var(--sans); color:var(--dim); letter-spacing:normal }
.workspace :deep(.view .row),.workspace :deep(.view .card) { border-radius:var(--r-md); transition:background .22s,border-color .22s,transform .28s var(--ease) }
.workspace :deep(.view .row:hover),.workspace :deep(.view .card:hover) { background:var(--panel-2); border-color:var(--line-3) }
.workspace :deep(.corner::before),.workspace :deep(.corner::after) { display:none }
.workspace :deep(.bar .choice) { width:172px }
.workspace :deep(.ops-error),.workspace :deep(.ops-success) { margin:20px 0; color:var(--hi) }
.workspace :deep(.ops-error) { color:var(--attack) }
@media (prefers-reduced-motion:no-preference) {
  .workspace-enter-active,.workspace-leave-active { transition:transform .28s var(--ease),opacity .22s }
  .workspace-leave-active { transition-duration:.1s }
  .workspace-enter-from { transform:translateY(10px); opacity:0 }
  .workspace-leave-to { transform:translateY(-4px); opacity:0 }
  .workspace :deep(.ops-appear),.workspace :deep(.ops-success),.workspace :deep(.list > .row),.workspace :deep(.grid > .card) { animation:ops-in .34s var(--ease) backwards }
  @keyframes ops-in { from { opacity:0; transform:translateY(7px) } }
}
@media (hover:hover) and (prefers-reduced-motion:no-preference) { nav a:hover { transform:translateX(4px) } }
@media(max-width:960px) {
  .admin { display:block; padding:12px 16px 100px }
  .side { position:static; margin-bottom:22px; display:grid; grid-template-columns:1fr auto; align-items:center }
  h2,.back { margin:0; padding:0 }
  nav { grid-row:2; grid-column:1/-1; display:flex; overflow-x:auto; padding:0; scrollbar-width:thin; scroll-behavior:smooth }
  nav::before { display:none }
  nav a { flex:none; padding:0 13px }
  nav a[aria-current] { box-shadow:inset 0 -2px var(--accent) }
  .workspace :deep(.view .head) { align-items:flex-start; padding-bottom:16px }
  .workspace :deep(.view .bar) { flex-wrap:wrap }
}
@media(max-width:700px) {
  nav { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); overflow:visible }
  nav a { font-size:14px; justify-content:center; padding:0; height:40px }
  nav a[aria-current] { background:var(--accent-soft) }
}
</style>
