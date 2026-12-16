<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { toast } from '@/composables/toast'

const route = useRoute()
const router = useRouter()
const user = useUserStore()
const q = ref('')
watch(
  () => route.fullPath,
  () => {
    q.value = String(route.query.q || '')
  },
  { immediate: true }
)
const searchInput = ref(null)
function shortcut(e) {
  if (e.key === 'Escape') menu.value = false
  if (
    e.key !== '/' ||
    e.ctrlKey ||
    e.altKey ||
    e.metaKey ||
    e.target.isContentEditable ||
    /INPUT|TEXTAREA|SELECT/.test(e.target.tagName) ||
    document.querySelector('[role="dialog"],dialog[open]')
  )
    return
  e.preventDefault()
  searchInput.value?.focus()
}
onMounted(() => window.addEventListener('keydown', shortcut))
onBeforeUnmount(() => window.removeEventListener('keydown', shortcut))
const menu = ref(false)
const userBox = ref(null)

// G1 阶段直接读内存态，保证签到/兑换后顶部积分同步；接后端后改为读 user store
const points = computed(() => user.points)
const avatarText = computed(() => (user.logged ? user.nickname.slice(0, 1) : '登'))

const nav = [
  { to: '/', label: '选地图', match: (p) => p === '/' },
  { to: '/lineups', label: '点位库', match: (p) => p.startsWith('/lineups') },
  { to: '/collections', label: '点位夹', match: (p) => p.startsWith('/collections') },
  { to: '/submit', label: '投稿', match: (p) => p.startsWith('/submit') },
  { to: '/mall', label: '积分商城', match: (p) => p.startsWith('/mall') || p.startsWith('/points') }
]

const active = computed(() => route.name === 'login' ? String(route.query.redirect || '/login') : route.path)
function isOn(item) {
  return item.match(active.value)
}

function submitSearch() {
  if (!q.value.trim() && !route.query.q) return searchInput.value?.focus()
  router.push({ path: '/lineups', query: { q: q.value.trim() || undefined } })
}

function signOut() {
  user.signOut()
  menu.value = false
  router.push('/')
  toast('已退出登录')
}

function go(path) {
  menu.value = false
  router.push(path)
}

function onDocClick(e) {
  if (userBox.value && !userBox.value.contains(e.target)) menu.value = false
}
onMounted(() => document.addEventListener('click', onDocClick))
onBeforeUnmount(() => document.removeEventListener('click', onDocClick))
</script>

<template>
  <header class="rail">
    <router-link to="/" class="brand" aria-label="无畏点位库首页">
      <svg class="brand__mark" viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 2.5 21.5 12 12 21.5 2.5 12Z" fill="none" stroke="currentColor" stroke-width="1.2" />
        <path d="M12 7.5v9M7.5 12h9" stroke="currentColor" stroke-width="1" opacity=".55" />
        <circle cx="12" cy="12" r="1.6" fill="currentColor" />
      </svg>
      <span class="brand__text">
        <b>VALOLINEUP</b>
        <i>无畏点位库</i>
      </span>
    </router-link>

    <nav class="nav" aria-label="主导航">
      <router-link
        v-for="item in nav"
        :key="item.to"
        :to="item.to"
        class="nav__item"
        :class="{ 'is-on': isOn(item) }"
      >
        {{ item.label }}
      </router-link>
    </nav>

    <div class="search" role="search" :class="{ 'has-query': q.trim() }">
      <label for="lineup-search" class="search-label" aria-label="搜索点位">
        <svg viewBox="0 0 24 24" class="search__icon" aria-hidden="true">
          <circle cx="10" cy="10" r="7" />
          <path d="m15 15 6 6" />
          <path class="search__target" d="M7.5 10h5M10 7.5v5" />
        </svg>
      </label>
      <input
        v-model="q"
        class="search__input"
        ref="searchInput"
        type="search"
        placeholder="搜索地图、英雄或点位"
        enterkeyhint="search"
        id="lineup-search"
        aria-label="搜索点位"
        aria-keyshortcuts="/"
        @keydown.esc="!$event.isComposing && !q && searchInput.blur()"
        @keyup.enter="!$event.isComposing && submitSearch()"
        @search="!q && route.query.q && submitSearch()"
      />
      <button aria-label="搜索" title="搜索，按 / 聚焦输入框" class="search__kbd" @click="submitSearch">
        <span aria-hidden="true">/</span>
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M19 5v10H5m5-5-5 5 5 5" /></svg>
      </button>
    </div>

    <div class="right">
      <router-link v-if="user.logged" to="/points" class="pts mono" :title="`积分余额 ${points}`">
        <span class="pts__n">{{ points }}</span>
        <span class="pts__u">PT</span>
      </router-link>

      <div ref="userBox" class="user">
        <button
          v-if="user.logged"
          class="avatar"
          :aria-expanded="menu"
          :class="{ 'is-open': menu }"
          :title="user.nickname"
          :aria-label="'账号信息 · ' + user.nickname"
          @click="menu = !menu"
        >
          {{ avatarText }}
        </button>
        <router-link v-else to="/login" class="login-btn mono">登录</router-link>

        <transition name="menu">
          <div v-if="menu" class="menu panel">
            <div class="menu__head">
              <p class="menu__name">{{ user.nickname }}</p>
              <p class="menu__role">{{ user.isAdmin ? '运营账号' : '创作者' }}</p>
              <dl class="identity">
                <dt>账号</dt><dd>{{ user.profile?.username || '暂未获取' }}</dd>
                <dt>用户编号</dt><dd>{{ user.profile?.id ?? '暂未获取' }}</dd>
              </dl>
            </div>
            <button class="menu__item" @click="go('/collections')">我的点位夹</button>
            <button class="menu__item" @click="go('/submissions')">我的投稿</button>
            <button class="menu__item" @click="go('/points')">积分中心</button>
            <button v-if="user.isAdmin" class="menu__item" @click="go('/admin/dashboard')">运营后台</button>
            <div class="menu__sep" />
            <button class="menu__item menu__item--out" @click="signOut">退出登录</button>
          </div>
        </transition>
      </div>
    </div>
  </header>
</template>

<style scoped>
.rail {
  position: fixed;
  inset: 0 0 auto;
  height: var(--rail);
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 0 18px;
  background: rgba(7, 9, 10, 0.86);
  backdrop-filter: blur(14px) saturate(120%);
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--hi);
  flex: none;
}
.brand__mark {
  width: 22px;
  height: 22px;
  color: var(--accent);
}
.brand__text {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}
.brand__text b {
  font-family: var(--mono);
  font-size: 14px;
  letter-spacing: 0.16em;
  font-weight: 600;
}
.brand__text i {
  font-style: normal;
  font-size: 11.5px;
  color: var(--dim);
  letter-spacing: 0.3em;
}

.nav {
  display: flex;
  align-items: center;
  gap: 2px;
  height: 100%;
}
.nav__item {
  position: relative;
  display: flex;
  align-items: center;
  height: 100%;
  padding: 0 12px;
  font-size: 14.5px;
  letter-spacing: 0.01em;
  color: var(--dim);
  transition: color var(--dur-2) var(--ease);
}
.nav__item:hover {
  color: var(--text);
}
.nav__item.is-on {
  color: var(--hi);
}
.nav__item::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: -1px;
  height: 1px;
  background: var(--accent);
  transform: scaleX(0);
  transform-origin: left;
  transition: transform var(--dur-2) var(--ease);
}
.nav__item:hover::after {
  transform: scaleX(0.45);
}
.nav__item.is-on::after {
  transform: scaleX(1);
}

.search {
  position: relative;
  display: flex;
  align-items: center;
  flex: 1;
  min-width: 0;
  max-width: 352px;
  height: 40px;
  border: 1px solid var(--line-3);
  border-radius: var(--r-lg);
  background: var(--panel);
  transition:
    max-width 320ms var(--ease),
    background-color var(--dur-2),
    border-color var(--dur-2);
}
.search::after {
  content: '';
  position: absolute;
  inset: auto 3px -1px;
  height: 2px;
  background: var(--accent-hi);
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 320ms var(--ease);
  pointer-events: none;
}
.search:hover {
  border-color: var(--edge);
}
.search:focus-within {
  background: var(--panel-2);
  border-color: var(--edge);
}
.search:focus-within::after {
  transform: scaleX(1);
}
.search-label,
.search__kbd {
  display: grid;
  place-items: center;
  width: 42px;
  height: 100%;
  flex: none;
  color: var(--sub);
  cursor: text;
}
.search svg {
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
  width: 19px;
  height: 19px;
}
.search__icon {
  transition:
    color var(--dur-1),
    transform var(--dur-2) var(--ease);
}
.search__target {
  transform-origin: 10px 10px;
  transform: scale(0) rotate(-45deg);
  transition: transform 280ms var(--ease);
}
.search:focus-within .search__icon {
  color: var(--att);
  transform: scale(1.1);
}
.search:focus-within .search__target {
  transform: none;
}
.search__input {
  flex: 1;
  min-width: 0;
  height: 100%;
  padding: 0;
  border: 0;
  background: none;
  caret-color: var(--att);
  font-size: 14px;
  color: var(--hi);
}
.search__input:focus {
  outline: none;
}
.search__input::placeholder {
  color: var(--dim);
  transition: opacity var(--dur-2);
}
.search__input:focus::placeholder {
  opacity: 0.85;
}
.search__kbd {
  cursor: pointer;
  overflow: hidden;
}
.search__kbd > * {
  grid-area: 1 / 1;
  transition:
    opacity 150ms,
    transform var(--dur-2) var(--ease),
    color var(--dur-1);
}
.search__kbd span {
  font: 14px/20px var(--mono);
  width: 22px;
  border-radius: var(--r-md);
  border: 1px solid var(--line-3);
  background: var(--panel-2);
}
.search__kbd svg {
  opacity: 0;
  transform: translateY(9px);
}
.search:is(:focus-within, .has-query) .search__kbd span {
  opacity: 0;
  transform: translateY(-9px);
}
.search:is(:focus-within, .has-query) .search__kbd svg {
  opacity: 1;
  transform: none;
}
.search.has-query .search__kbd,
.search__kbd:hover {
  color: var(--att);
}
.search .search__kbd:focus-visible {
  outline: none;
  color: var(--ink);
  background: var(--att);
}
@media (hover: none) and (pointer: coarse) {
  .search__kbd span {
    display: none;
  }
}
@media (forced-colors: active) {
  .search:focus-within,
  .search .search__kbd:focus-visible {
    outline: 2px solid Highlight;
  }
}
@media (min-width: 1181px) {
  .search:is(:focus-within, .has-query) {
    max-width: 396px;
  }
}

.right {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}

.pts {
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  padding: 4px 9px;
  border: 1px solid var(--line);
  color: var(--hi);
  transition:
    border-color 0.18s,
    background 0.18s;
}
.pts:hover {
  border-color: var(--accent);
  background: var(--accent-soft);
}
.pts__n {
  font-size: 14.5px;
  letter-spacing: 0.02em;
}
.pts__u {
  font-size: 10.5px;
  color: var(--dim);
}

.user {
  position: relative;
}
.avatar {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border: 1px solid var(--line-2);
  background: var(--panel-3);
  font-size: 13.5px;
  color: var(--text);
  transition:
    border-color 0.18s,
    color 0.18s;
}
.avatar:hover,
.avatar.is-open {
  border-color: var(--accent);
  color: var(--hi);
}
.login-btn {
  display: inline-flex;
  align-items: center;
  height: 36px;
  padding: 0 14px;
  border: 1px solid var(--line-2);
  font-size: 14px;
  letter-spacing: normal;
  color: var(--text);
  transition:
    color 0.16s,
    background-color 0.16s,
    border-color 0.16s,
    transform 0.16s var(--ease);
}
.login-btn:hover {
  border-color: var(--accent);
  color: var(--accent-hi);
}

.menu {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  width: min(300px, calc(100vw - 32px));
  max-height: calc(100dvh - var(--rail) - 24px);
  overflow-x: hidden;
  overflow-y: auto;
  scrollbar-width: none;
  overscroll-behavior: contain;
  padding: 6px;
  background: var(--panel-2);
  box-shadow: var(--shadow-2);
  z-index: 60;
}
.menu::-webkit-scrollbar {
  display: none;
}
.menu__head {
  padding: 8px 8px 10px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 6px;
}
.menu__name { font-size:16px; color:var(--hi); overflow-wrap:anywhere }
.menu__role { font-size:13px; color:var(--dim); margin-top:2px }
.identity { display:grid; grid-template-columns:auto minmax(0,1fr); gap:6px 14px; margin-top:14px; font-size:13px; color:var(--dim) }
.identity dd { margin:0; color:var(--hi); font:14px/1.5 var(--mono); user-select:text; overflow-wrap:anywhere; text-align:right }
.menu__item {
  display: block;
  width: 100%;
  text-align: left;
  padding: 8px;
  font-size: 13.5px;
  color: var(--text);
  transition:
    background 0.14s,
    color 0.14s;
}
.menu__item:hover {
  background: var(--panel-3);
  color: var(--hi);
}
.menu__sep {
  height: 1px;
  background: var(--line);
  margin: 6px 0;
}
.menu__item--out {
  color: var(--bad);
}
.menu__item--out:hover {
  color: var(--bad);
  background: rgba(216, 87, 63, 0.08);
}

.menu-enter-active,
.menu-leave-active {
  transition:
    opacity 0.16s var(--ease),
    transform 0.16s var(--ease);
}
.menu-enter-from,
.menu-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@media (max-width: 1180px) {
  .search {
    max-width: 240px;
  }
}
@media (max-width: 900px) {
  .nav {
    display: none;
  }
  .brand__text i {
    display: none;
  }
  .menu {
    right: -4px;
  }
  .rail {
    flex-wrap: wrap;
    gap: 0 12px;
    align-content: center;
    padding: 0 14px 8px;
  }
  .right {
    margin-left: auto;
    height: 54px;
  }
  .search {
    order: 3;
    flex: 0 0 100%;
    max-width: none;
    margin: 0;
  }
  .search__input {
    font-size: 16px;
  }
}

@media (min-width: 901px) {
  .rail {
    padding-inline: max(32px, calc((100% - var(--page-max)) / 2 + 32px));
    gap: clamp(10px, 2vw, 28px);
  }
  .brand__mark {
    height: 32px;
    width: 32px;
  }
  .brand__text b {
    font: 800 18px var(--sans);
    letter-spacing: 0.04em;
  }
  .brand__text i {
    display: none;
  }
  .search {
    margin-left: auto;
  }
  .right {
    margin-left: 0;
  }
}
@media (min-width: 901px) and (max-width: 1050px) {
  .nav__item {
    padding: 0 7px;
  }
  .rail {
    gap: 12px;
    padding: 0 14px;
  }
}
</style>
