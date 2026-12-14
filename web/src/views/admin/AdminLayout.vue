<script setup>
import { useRoute } from 'vue-router'
const route = useRoute()

const nav = [
  { to: '/admin/dashboard', label: '运营看板' },
  { to: '/admin/lineups', label: '点位管理' },
  { to: '/admin/maps', label: '地图底图' },
  { to: '/admin/review', label: '投稿审核' },
  { to: '/admin/recheck', label: '版本复核' }
]
const isOn = (to) => route.path === to || route.path.startsWith(to + '/')
</script>

<template>
  <div class="admin">
    <aside class="side panel">
      <div class="side__head">
        <span class="side__t mono">运营后台</span>
      </div>
      <nav class="side__nav">
        <router-link v-for="n in nav" :key="n.to" :to="n.to" class="item" :class="{ on: isOn(n.to) }">
          {{ n.label }}
        </router-link>
      </nav>
      <div class="side__foot">
        <router-link to="/" class="back mono">返回用户端</router-link>
      </div>
    </aside>

    <main class="main">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.admin {
  display: grid;
  grid-template-columns: 208px minmax(0, 1fr);
  gap: 18px;
  max-width: var(--page-max);
  margin: 0 auto;
  padding: 18px 24px 48px;
}
.side {
  position: sticky;
  top: calc(var(--rail) + 18px);
  align-self: start;
  background: var(--panel);
  display: flex;
  flex-direction: column;
}
.side__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 12px;
  border-bottom: 1px solid var(--line);
}
.side__t {
  font-size: 11px;
  letter-spacing: 0.14em;
  color: var(--faint);
}
.side__nav {
  display: flex;
  flex-direction: column;
}
.item {
  padding: 10px 12px;
  border-bottom: 1px solid var(--line);
  font-size: 14px;
  color: var(--dim);
  transition:
    color 0.15s,
    background-color 0.15s;
}
.item:hover {
  color: var(--text);
  background: var(--panel-2);
}
.item.on {
  color: var(--hi);
  background: var(--panel-2);
  box-shadow: inset 2px 0 0 var(--accent);
}
.side__foot {
  padding: 12px;
  margin-top: auto;
  border-top: 1px solid var(--line);
}
.back {
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: var(--faint);
}
.back:hover {
  color: var(--accent);
}
.main {
  min-width: 0;
}

@media (max-width: 900px) {
  .admin {
    grid-template-columns: 1fr;
    padding: 12px;
  }
  .side {
    position: static;
  }
  .side__nav {
    flex-direction: row;
  }
  .item {
    flex: 1;
    text-align: center;
    border-bottom: 0;
    border-right: 1px solid var(--line);
  }
  .side__foot {
    display: none;
  }
}

.side__t {
  font: 600 16px var(--sans);
}
.item {
  min-height: 42px;
}
.main :deep(.label) {
  font-size: 13px;
  letter-spacing: normal;
}
.main :deep(th) {
  letter-spacing: normal;
}
@media (max-width: 700px) {
  .side__nav {
    overflow: auto;
  }
  .item {
    white-space: nowrap;
    flex: none;
  }
  .main {
    min-width: 0;
    overflow: auto;
  }
}
</style>
