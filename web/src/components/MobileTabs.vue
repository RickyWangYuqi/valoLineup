<script setup>
import { useRoute } from 'vue-router'
const route = useRoute()

const tabs = [
  {
    to: '/', label: '查点位', match: (p) => p === '/' || p.startsWith('/lineups'),
    path: 'M3 9.5 10 3l7 6.5V17H3Z'
  },
  {
    to: '/collections', label: '点位夹', match: (p) => p.startsWith('/collections'),
    path: 'M3 4h5l1.4 2H17v10H3Z'
  },
  {
    to: '/submit', label: '投稿', match: (p) => p.startsWith('/submit'),
    path: 'M10 3v9M6.5 6.5 10 3l3.5 3.5M4 13v4h12v-4'
  },
  {
    to: '/points', label: '我的', match: (p) => p.startsWith('/points') || p.startsWith('/mall') || p.startsWith('/submissions'),
    path: 'M10 3.5a3 3 0 1 1 0 6 3 3 0 0 1 0-6ZM4 17c0-3 2.7-5 6-5s6 2 6 5'
  }
]
</script>

<template>
  <nav class="tabs" aria-label="移动端导航">
    <router-link
      v-for="t in tabs"
      :key="t.to"
      :to="t.to"
      class="tabs__item"
      :class="{ 'is-on': t.match(route.name === 'login' ? String(route.query.redirect || '/login') : route.path) }"
    >
      <svg viewBox="0 0 20 20" aria-hidden="true">
        <path :d="t.path" fill="none" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round" />
      </svg>
      <span>{{ t.label }}</span>
    </router-link>
  </nav>
</template>

<style scoped>
.tabs {
  display: none;
}
@media (max-width: 900px) {
  .tabs {
    position: fixed;
    inset: auto 0 0;
    z-index: 50;
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    height: 56px;
    padding-bottom: env(safe-area-inset-bottom);
    background: rgba(9, 12, 13, 0.94);
    backdrop-filter: blur(14px);
    border-top: 1px solid var(--line);
  }
  .tabs__item {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 3px;
    font-size: 11.5px;
    letter-spacing: 0.08em;
    color: var(--faint);
    transition: color 0.16s;
  }
  .tabs__item svg {
    width: 19px;
    height: 19px;
  }
  .tabs__item.is-on {
    color: var(--accent);
  }
}
</style>
