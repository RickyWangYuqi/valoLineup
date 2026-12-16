<script setup>
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { getMaps, getAgents, getAbilities, listLineups, getHotSearches, storageUrl } from '@/api/live'
import FilterRail from '@/components/FilterRail.vue'
import LineupCard from '@/components/LineupCard.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiIcon from '@/components/UiIcon.vue'

import { loadMessage } from '@/composables/useCatalog'

const route = useRoute()
const router = useRouter()
const fromMap = ref(false)

const maps = ref([])
const agents = ref([])
const abilities = ref([])
const list = ref([])
const total = ref(0)
const hots = ref([])

// Remember the loaded page count for the current history entry only.
const page = ref(1)
let restorePages = Number(history.state?.lineupPages) || 1
onBeforeRouteLeave((to) => {
  if (to.name === 'lineup') history.replaceState({ ...history.state, lineupPages: page.value }, '')
})
const loading = ref(true)
const replacing = ref(true)
const revision = ref(0)
const resultMap = ref('')
const results = ref(null)
const body = ref(null)

// While the old cards are out, align the new first row with the pinned controls.
// Leave the header and the mobile filter panel alone if the user can still see them.
function alignResults() {
  const container = body.value
  if (!container || !revision.value || !matchMedia('(min-width: 901px)').matches) return
  const rail = container.querySelector('aside.rail')
  const offset = container.getBoundingClientRect().top - rail.getBoundingClientRect().top
  // Round toward the pinned side of the boundary, including fractional line heights.
  if (offset < -1) window.scrollBy({ top: Math.ceil(offset), behavior: 'instant' })
}

// Keep the same card in the same slot still. Never animate a card across the grid.
function changedCards(other) {
  const grid = results.value
  if (
    !grid ||
    !grid.animate ||
    grid.closest('.landing') ||
    document.hidden ||
    matchMedia('(prefers-reduced-motion: reduce)').matches
  )
    return []
  return Array.from(grid.children).filter((card, i) => {
    if (list.value[i].id === other[i]?.id) return false
    const box = card.getBoundingClientRect()
    return box.bottom > 0 && box.top < window.innerHeight
  })
}

let departures = []
const handoff = { opacity: 0.46, scale: 0.982 }
async function retireCards(next) {
  // A second filter can arrive mid-entrance. Pick up at the current visual position.
  const frames = changedCards(next).map((card) => {
    const { opacity, translate, scale } = getComputedStyle(card)
    return { card, from: { opacity, translate, scale } }
  })
  departures = frames.map(({ card, from }) =>
    card.animate([from, { ...handoff, translate: '0 -5px' }], {
      duration: 100,
      easing: 'cubic-bezier(.4,0,.8,.5)',
      fill: 'forwards'
    })
  )
  await Promise.allSettled(departures.map((a) => a.finished))
}

function revealCards(previous) {
  const easing = 'cubic-bezier(.2,.8,.25,1)'
  const first = !previous.length
  changedCards(previous).forEach((card, i) => {
    const delay = first ? Math.min(i * 22, 110) : Math.min(i * 14, 56)
    const timing = { easing, delay, fill: 'backwards' }
    card.animate(
      [
        { ...handoff, opacity: first ? 0 : handoff.opacity, translate: '0 12px' },
        { opacity: 1, translate: 'none', scale: 'none' }
      ],
      { ...timing, duration: first ? 390 : 320 }
    )
    // Individual scale leaves the cover's hover transform independent.
    card.querySelector('.card__img')?.animate([{ scale: 1.065 }, { scale: 1 }], { ...timing, duration: 420 })
    card.querySelector('.summary')?.animate(
      [
        { opacity: 0.4, translate: '0 6px' },
        { opacity: 1, translate: 'none' }
      ],
      { ...timing, duration: 280, delay: delay + 32 }
    )
  })
}

// Retain the decoded images through the exit, until the real img elements take over.
let preparedCovers = []
async function prepareCovers(rows) {
  preparedCovers = rows
    .slice(0, 6)
    .filter((row) => row.coverKey)
    .map((row) => {
      const image = new Image()
      image.src = storageUrl(row.coverKey)
      return image
    })
  let timeout
  await Promise.race([
    Promise.allSettled(preparedCovers.map((image) => image.decode?.())),
    new Promise((resolve) => {
      timeout = setTimeout(resolve, 360)
    })
  ])
  clearTimeout(timeout)
}
const error = ref('')
const moreError = ref('')
const sort = ref('collect')
const mapId = ref('')
const side = ref('')
const agentId = ref('')
const abilityId = ref('')
const q = ref('')
const sameId = (a, b) => String(a) === String(b)
const activeMap = computed(() => maps.value.find((m) => sameId(m.id, mapId.value)))
const activeAgent = computed(() => agents.value.find((a) => sameId(a.id, agentId.value)))
const activeAbility = computed(() => abilities.value.find((a) => sameId(a.id, abilityId.value)))

const chips = computed(() => {
  const out = []
  if (activeMap.value) out.push({ key: 'mapId', label: activeMap.value.nameCn })
  if (side.value) out.push({ key: 'side', label: side.value === 'attack' ? '进攻' : '防守' })
  if (activeAgent.value) out.push({ key: 'agentId', label: activeAgent.value.nameCn })
  if (activeAbility.value) out.push({ key: 'abilityId', label: activeAbility.value.nameCn })
  if (q.value) out.push({ key: 'q', label: `“${q.value}”` })
  return out
})

function clearOne(key) {
  if (key === 'q') q.value = ''
  if (key === 'mapId') {
    mapId.value = ''
    agentId.value = ''
    abilityId.value = ''
  }
  if (key === 'side') side.value = ''
  if (key === 'agentId') {
    agentId.value = ''
    abilityId.value = ''
  }
  if (key === 'abilityId') abilityId.value = ''
}

function resetAll() {
  mapId.value = ''
  side.value = ''
  agentId.value = ''
  abilityId.value = ''
  q.value = ''
}

let version = 0
let scheduled
let agentsFor, abilitiesFor
async function fetchList(reset = true) {
  const id = ++version
  const next = reset ? 1 : page.value + 1
  replacing.value = reset
  moreError.value = ''
  loading.value = true
  try {
    if (!maps.value.length) maps.value = await getMaps()
    if (id !== version) return
    if (agentsFor !== mapId.value) {
      const data = await getAgents(mapId.value || undefined)
      if (id !== version) return
      agents.value = data
      agentsFor = mapId.value
    }
    if (agentId.value && !activeAgent.value) {
      clearOne('agentId')
      return
    }
    if (abilitiesFor !== agentId.value) {
      const data = agentId.value ? await getAbilities(agentId.value) : []
      if (id !== version) return
      abilities.value = data
      abilitiesFor = agentId.value
    }
    if (abilityId.value && !activeAbility.value) {
      clearOne('abilityId')
      return
    }
    const query = {
      mapId: mapId.value || undefined,
      side: side.value || undefined,
      agentId: agentId.value || undefined,
      abilityId: abilityId.value || undefined,
      q: q.value || undefined,
      sort: sort.value === 'recent' ? 'recent' : 'hot',
      size: 24
    }
    const data = await listLineups({ ...query, page: next })
    if (id !== version) return
    const previous = list.value
    if (reset) {
      await prepareCovers(data.list)
      if (id !== version) return
      await retireCards(data.list)
      if (id !== version) return
      departures.forEach((a) => a.cancel())
      departures = []
      alignResults()
      error.value = ''
      resultMap.value = activeMap.value?.nameCn || '全部点位'
      revision.value++
    }
    list.value = reset ? data.list : list.value.concat(data.list)
    page.value = next
    total.value = data.total
    if (reset) {
      await nextTick()
      if (id !== version) return
      preparedCovers = []
      revealCards(previous)
    }
    if (reset && restorePages > 1) {
      const end = Math.min(restorePages, Math.ceil(data.total / 24))
      restorePages = 1
      for (let n = 2; n <= end; n++) {
        if (id !== version) return
        try {
          const extra = await listLineups({ ...query, page: n })
          if (id !== version) return
          list.value.push(...extra.list)
          page.value = n
        } catch (e) {
          if (id === version) moreError.value = loadMessage(e)
          break
        }
      }
    }
  } catch (e) {
    if (id !== version) return
    if (reset) {
      error.value = loadMessage(e)
      total.value = 0
      list.value = []
    } else moreError.value = loadMessage(e)
  } finally {
    if (id === version) {
      replacing.value = false
      loading.value = false
      requestAnimationFrame(() => window.dispatchEvent(new Event('lineups-ready')))
    }
  }
}

function sync(query) {
  // Read the current entry again when a search or a history traversal reuses this view.
  fromMap.value = Boolean(history.state?.fromHomeMap && history.state.back === '/')
  mapId.value = String(query.mapId || '')
  side.value = String(query.side || '')
  agentId.value = String(query.agentId || '')
  abilityId.value = String(query.abilityId || '')
  q.value = String(query.q || '')
  sort.value = query.sort === 'recent' ? 'recent' : 'collect'
}
sync(route.query)
watch(
  () => route.fullPath,
  () => {
    if (route.name === 'lineups') sync(route.query)
  }
)
watch([mapId, side, agentId, abilityId, q, sort], () => {
  if (route.name !== 'lineups') return
  const query = {
    mapId: mapId.value,
    side: side.value,
    agentId: agentId.value,
    abilityId: abilityId.value,
    q: q.value,
    sort: sort.value === 'recent' ? 'recent' : ''
  }
  for (const key in query) if (!query[key]) delete query[key]
  if (router.resolve({ path: '/lineups', query }).fullPath !== route.fullPath)
    router.replace({ path: '/lineups', query })
  restorePages = 1
  ++version
  departures.forEach((a) => a.reverse())
  departures = []
  clearTimeout(scheduled)
  loading.value = true
  replacing.value = true
  scheduled = setTimeout(() => fetchList(), 45)
})
onMounted(() => {
  getHotSearches(8)
    .then((data) => (hots.value = data))
    .catch(() => {})
  fetchList()
})
onBeforeUnmount(() => {
  ++version
  departures.forEach((a) => a.cancel())
  clearTimeout(scheduled)
})
</script>
<template>
  <div class="page list-page">
    <button v-if="fromMap" class="crumb back" type="button" @click="router.back()">
      <UiIcon name="prev" />返回选地图
    </button>
    <router-link v-else class="crumb" to="/">选择地图</router-link>
    <header class="head">
      <h1 class="head__title">
        <span class="list-map-name">{{ !revision || error ? activeMap?.nameCn || '全部点位' : resultMap }}</span>
        <small aria-live="polite">{{ error ? '' : !revision ? '加载中…' : total + ' 条' }}</small>
      </h1>
      <div class="sort" :class="{ recent: sort === 'recent' }">
        <button class="sort__b" :aria-pressed="sort === 'collect'" @click="sort = 'collect'">收藏最多</button>
        <button class="sort__b" :aria-pressed="sort === 'recent'" @click="sort = 'recent'">最新校验</button>
      </div>
    </header>
    <div class="toolbar">
      <div v-if="chips.length" class="active">
        <button
          v-for="c in chips"
          :key="c.key + c.label"
          class="active__chip"
          :aria-label="'移除' + c.label"
          @click="clearOne(c.key)"
        >
          {{ c.label }} ×
        </button>
        <button class="active__clear" @click="resetAll">清空</button>
      </div>
      <div v-if="hots.length" class="hots content-in">
        <span>热门搜索</span>
        <button v-for="h in hots" :key="h.keyword" class="hots__b" @click="q = h.keyword">{{ h.keyword }}</button>
      </div>
    </div>
    <div ref="body" class="body">
      <FilterRail
        v-model:mapId="mapId"
        v-model:side="side"
        v-model:agentId="agentId"
        v-model:abilityId="abilityId"
        :maps="maps"
        :agents="agents"
        :abilities="abilitiesFor === agentId ? abilities : []"
        :total="total"
        @reset="resetAll"
      />

      <main class="content" :class="{ replacing: replacing && revision }" :aria-busy="loading" :inert="replacing">
        <UiEmpty v-if="error" title="点位加载失败" :hint="error"
          ><UiButton @click="fetchList()">重试</UiButton></UiEmpty
        >
        <div v-else-if="!revision" class="grid wait-in"><div v-for="i in 6" :key="i" class="skel" /></div>
        <template v-else-if="list.length">
          <div ref="results" class="grid results">
            <LineupCard v-for="(l, i) in list" :key="l.id" :lineup="l" :index="i" />
          </div>
          <div v-if="list.length < total" class="more">
            <p v-if="moreError" role="alert">{{ moreError }}</p>
            <UiButton :loading="loading && !replacing" @click="fetchList(false)">{{
              moreError ? '重新加载' : '加载更多'
            }}</UiButton>
          </div>
        </template>
        <UiEmpty v-else title="没有符合条件的点位" hint="移除筛选条件，或换个关键词。">
          <UiButton v-if="chips.length" variant="primary" @click="resetAll">清空筛选</UiButton>
          <UiButton to="/submit">投稿点位</UiButton>
        </UiEmpty>
      </main>
    </div>
  </div>
</template>
<style scoped>
.crumb,
small,
.hots,
.active__clear {
  color: var(--dim);
  font-size: 14px;
  font-weight: 400;
}
.head,
.hots,
.active,
.sort {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.head {
  justify-content: space-between;
  margin: 12px 0 16px;
}
.list-map-name {
  display: inline-block;
}
small {
  margin-left: 10px;
}
.sort {
  position: relative;
  isolation: isolate;
  border: 1px solid var(--edge);
  gap: 0;
  border-radius: 4px;
}
.sort:before {
  position: absolute;
  content: '';
  inset: 0 50% 0 0;
  z-index: -1;
  background: var(--panel-hover);
  border-bottom: 2px solid var(--accent);
  transition: transform 0.25s var(--ease);
}
.sort.recent:before {
  transform: translateX(100%);
}
.sort__b,
.active__chip {
  font-size: 14px;
  padding: 8px 14px;
}
.sort__b[aria-pressed='true'] {
  color: var(--hi);
}
.toolbar,
.hots,
.active {
  display: flex;
  flex-wrap: nowrap;
  gap: 8px;
  align-items: center;
  white-space: nowrap;
}
.toolbar {
  overflow-x: auto;
  min-height: 40px;
  scrollbar-width: none;
}
.active {
  padding-right: 14px;
  border-right: 1px solid var(--line);
  margin-right: 6px;
}
.toolbar button:focus-visible {
  outline-offset: -2px;
}
.active__chip {
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
}
.hots__b {
  padding: 4px 7px;
  overflow-wrap: anywhere;
}
.hots__b:hover,
.active__clear:hover,
.crumb:hover {
  color: var(--att);
}
.back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--sub);
  transition: color 160ms var(--ease);
}
@media (prefers-reduced-motion: no-preference) {
  .back .icon {
    transition: transform 200ms var(--ease);
  }
  .back:hover .icon {
    transform: translateX(-3px);
  }
}
.active__chip {
  background: var(--panel-hover);
  color: var(--hi);
  border-radius: 4px;
  overflow-wrap: anywhere;
}
.body {
  display: grid;
  grid-template-columns: 244px minmax(0, 1fr);
  gap: 32px;
  margin-top: 22px;
}
@media (min-width: 901px) {
  .list-page {
    --filter-top: calc(var(--rail) + 16px);
    --filter-height: calc(100dvh - var(--filter-top) - 16px);
    padding-bottom: 16px;
  }
  .body {
    min-height: calc(var(--filter-height) + 1px);
    overflow-anchor: none;
  }
  .content {
    padding-bottom: 60px;
  }
}
.content {
  min-width: 0;
}
.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 28px 18px;
}
.skel {
  aspect-ratio: 1.25;
  background: var(--panel-2);
}
.more {
  text-align: center;
  margin-top: 28px;
}
.content:deep(.empty__action) {
  display: flex;
  gap: 8px;
  justify-content: center;
}
@media (prefers-reduced-motion: no-preference) {
  .active__chip {
    animation: rise 0.16s var(--ease);
  }
  .replacing::before {
    animation: pending 1.2s var(--ease) 0.4s both;
  }
  @keyframes pending {
    from {
      scale: 0 1;
    }
    to {
      scale: 0.94 1;
    }
  }
}
.content {
  position: relative;
}
.replacing::before {
  content: '';
  position: absolute;
  inset: -10px 0 auto;
  height: 2px;
  transform-origin: left;
  background: var(--accent);
}
@media (max-width: 1160px) {
  .body {
    grid-template-columns: 226px minmax(0, 1fr);
    gap: 20px;
  }
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 900px) {
  .body {
    display: block;
  }
  .head__title {
    font-size: 24px;
  }
}
@media (max-width: 550px) {
  .grid {
    grid-template-columns: minmax(0, 1fr);
  }
  .hots {
    gap: 4px;
  }
  .hots__b {
    padding: 4px;
  }
}
</style>
