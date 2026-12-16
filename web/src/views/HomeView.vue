<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { RouterLink } from 'vue-router'
import { getMaps, listLineups, getLineupStats } from '@/api/live'
import { loadMessage } from '@/composables/useCatalog'
import LineupCard from '@/components/LineupCard.vue'
import UiIcon from '@/components/UiIcon.vue'
import UiButton from '@/components/ui/UiButton.vue'

const scenes = import.meta.glob('../assets/scenes/*.webp', { eager: true, import: 'default' })
const scene = (map) => scenes['../assets/scenes/' + map.nameCn + '.webp']
// Match Salt's lighter floors (#b5b4b5) and sites (#d6d5b2) to the other
// maps after compositing. The 119 plateau accounts for rounding in the filter chain.
const saltTones = [0, 0, 0, 0, 6, 23, 40, 57, 74, 91, 119, 119, 146, 159, 194, 255]
  .map((value) => value / 255)
  .join(' ')
const maps = ref([])
const active = ref(0)
const direction = ref(1)
const selection = computed(() => maps.value[active.value])
const stats = ref(null)
const latest = ref([])
const error = ref('')
const missing = ref({})
const counts = ref({})
const mobile = window.matchMedia('(max-width: 700px)')
const compact = ref(mobile.matches)
function syncLayout() {
  compact.value = mobile.matches
}
let timer
function choose(i) {
  const next = (i + maps.value.length) % maps.value.length
  if (next === active.value) return
  direction.value = Math.sign(i - active.value)
  active.value = next
  history.replaceState({ ...history.state, homeMap: maps.value[next].id }, '')
}

// Keep one complete map on screen while both incoming images decode.
const area = ref(null)
watch(selection, async (map, previous, onCleanup) => {
  if (!map || !previous || map === area.value) {
    area.value = map
    return
  }
  let cancelled = false
  onCleanup(() => (cancelled = true))
  const images = [scene(map), map.image].filter(Boolean).map((src) => {
    const img = new Image()
    img.src = src
    return img.decode?.()
  })
  await Promise.allSettled(images)
  if (!cancelled) area.value = map
})
function tilt(e) {
  if (e.pointerType !== 'mouse' || matchMedia('(prefers-reduced-motion:reduce)').matches) return
  const el = e.currentTarget
  const rect = el.getBoundingClientRect()
  const x = (e.clientX - rect.left) / rect.width - 0.5
  const y = (e.clientY - rect.top) / rect.height - 0.5
  el.style.setProperty('--yaw', x * 14 + 'deg')
  el.style.setProperty('--pitch', -y * 16 + 'deg')
  el.style.setProperty('--pan', -x * 24 + 'px')
}
function settle(e) {
  for (const k of ['--yaw', '--pitch', '--pan']) e.currentTarget.style.removeProperty(k)
}
// Only a map drill-down has a parent. Top navigation and shared URLs stay independent.
const link = (m, side) => ({
  path: '/lineups',
  query: { mapId: m.id, side },
  state: { fromHomeMap: m.id }
})
async function load() {
  error.value = ''
  try {
    maps.value = await getMaps()
    active.value = Math.max(
      0,
      maps.value.findIndex((m) => m.id === history.state?.homeMap)
    )
    if (!maps.value.length) error.value = '暂无可选地图'
  } catch (e) {
    error.value = loadMessage(e)
  }
  const statsRequest = getLineupStats().catch(() => null)
  const latestRequest = listLineups({ size: 50 })
    .then(({ list }) => {
      latest.value = list
        .slice()
        .sort((a, b) => String(b.verifiedAt).localeCompare(String(a.verifiedAt)) || a.id - b.id)
        .slice(0, 4)
    })
    .catch(() => {})
  // The footer follows the cards even when statistics resolve first.
  const [summary] = await Promise.all([statsRequest, latestRequest])
  stats.value = summary
  requestAnimationFrame(() => window.dispatchEvent(new Event('home-ready')))
}
watch([selection, compact], ([m]) => {
  clearTimeout(timer)
  if (!m || counts.value[m.id] != null || compact.value) return
  timer = setTimeout(async () => {
    try {
      const result = await listLineups({ mapId: m.id, side: 'attack', size: 1 })
      if (result.total <= m.lineupCount) counts.value[m.id] = result.total
    } catch {
      /* 阵营计数不可用时保留两个筛选入口 */
    }
  }, 80)
})
onMounted(() => {
  mobile.addEventListener('change', syncLayout)
  load()
})
onBeforeUnmount(() => {
  mobile.removeEventListener('change', syncLayout)
  clearTimeout(timer)
})
</script>
<template>
  <main class="page home">
    <svg width="0" height="0" style="position: absolute" aria-hidden="true">
      <defs>
        <filter id="salt-tones" color-interpolation-filters="sRGB">
          <feComponentTransfer>
            <feFuncR type="table" :tableValues="saltTones" />
            <feFuncG type="table" :tableValues="saltTones" />
            <feFuncB type="table" :tableValues="saltTones" />
          </feComponentTransfer>
        </filter>
      </defs>
    </svg>
    <div class="topline">
      <h1>选择地图</h1>
      <router-link to="/lineups"
        >全部{{ stats ? ' ' + stats.total + ' 条' : '' }}点位 <UiIcon name="arrow"
      /></router-link>
    </div>
    <section v-if="area" class="atlas content-in">
      <div class="index" aria-label="地图">
        <div
          class="cursor"
          :style="{ transform: 'translateY(' + active * 100 + '%)', '--rows': maps.length }"
        ></div>
        <component
          :is="compact ? RouterLink : 'button'"
          v-for="(m, i) in maps"
          :key="m.id"
          class="map"
          v-bind="compact ? { to: link(m) } : { type: 'button', 'aria-pressed': active === i }"
          @click.capture="choose(i)"
          :class="{ current: active === i, salt: m.key === 'salt' }"
        >
          <img v-if="scene(m)" class="tile-scene" :src="scene(m)" alt="" />
          <img v-if="m.image && !missing[m.id]" :src="m.image" alt="" @error="missing[m.id] = true" />
          <strong>{{ m.nameCn }}</strong
          ><span>{{ m.lineupCount }}</span>
        </component>
      </div>
      <div
        class="stage"
        :style="{ '--direction': direction }"
        :aria-busy="selection !== area"
        @pointermove="tilt"
        @pointerleave="settle"
      >
        <img
          v-if="scene(area)"
          v-soft-load
          :key="area.id"
          class="scenery"
          :class="{ vista: area.nameCn === '隐世修所' }"
          :src="scene(area)"
          decoding="sync"
          alt=""
        />
        <div class="plot" aria-hidden="true">
          <div class="mesh"></div>
          <div
            v-if="area.image && !missing[area.id]"
            :key="area.id"
            class="terrain"
            :class="{ salt: area.key === 'salt' }"
          >
            <img
              v-for="i in 3"
              v-soft-load
              :key="i"
              :src="area.image"
              decoding="sync"
              alt=""
              @error="missing[area.id] = true"
            />
          </div>
        </div>
        <div class="caption">
          <h2 aria-live="polite" aria-atomic="true" :aria-label="area.nameCn">
            <span
              v-for="(letter, i) in area.nameCn"
              :key="area.id + '-' + i"
              aria-hidden="true"
              :style="{ '--letter': i }"
              >{{ letter }}</span
            >
          </h2>
          <div class="counts" :key="area.id">
            <router-link :to="link(area, 'attack')"
              >进攻 <b>{{ counts[area.id] }}</b></router-link
            >
            <router-link :to="link(area, 'defense')"
              >防守 <b>{{ counts[area.id] != null ? area.lineupCount - counts[area.id] : '' }}</b></router-link
            >
          </div>
          <router-link class="primary" :to="link(area)"
            ><span :key="area.id">查看 {{ area.lineupCount }} 条点位</span> <UiIcon name="arrow"
          /></router-link>
        </div>
        <div class="steppers">
          <button @click="choose(active - 1)" aria-label="上一张地图"><UiIcon name="prev" /></button
          ><button @click="choose(active + 1)" aria-label="下一张地图"><UiIcon name="prev" class="flip" /></button>
        </div>
      </div>
    </section>
    <div v-else class="state" :class="{ 'wait-in': !error }" role="status">
      {{ error || '正在加载地图…' }} <UiButton v-if="error" @click="load">重新加载</UiButton>
    </div>
    <section v-if="latest.length">
      <div class="topline lower content-in">
        <h2>最近校验</h2>
        <router-link to="/lineups?sort=recent">查看全部 <UiIcon name="arrow" /></router-link>
      </div>
      <div class="cards">
        <LineupCard
          v-for="(l, i) in latest"
          :key="l.id"
          class="content-in"
          :style="{ '--order': i + 2 }"
          :lineup="l"
          :index="i"
        />
      </div>
    </section>
    <footer v-if="stats" class="content-in">
      收录 {{ stats.maps }} 张地图，{{ stats.agents }} 名英雄，{{ stats.stale }} 条待复核
    </footer>
  </main>
</template>

<style scoped>
.topline,
.counts,
.steppers {
  display: flex;
  align-items: center;
}
.topline {
  justify-content: space-between;
  margin-bottom: 22px;
}
.topline a {
  color: var(--sub);
  font-size: 14px;
}
.topline .icon {
  color: var(--accent);
  margin-left: 6px;
}
h1 {
  font-size: 31px;
}
h2 {
  font-size: 23px;
}
.atlas {
  display: grid;
  grid-template-columns: clamp(216px, 19vw, 284px) minmax(0, 1fr);
  gap: 20px;
}
.index {
  display: grid;
  position: relative;
  grid-auto-rows: 1fr;
}
.index .map {
  display: flex;
  align-items: center;
  gap: 14px;
  border-bottom: 1px solid var(--line);
  min-height: clamp(36px, 4.5vh, 47px);
  padding: 4px 15px;
  border-left: 3px solid var(--clear);
  transition: background-color 0.13s;
}
.index .map:first-of-type {
  border-top: 1px solid var(--line);
}
.index img {
  height: 28px;
  width: 29px;
  object-fit: contain;
  opacity: 0.83;
}
.salt {
  --map-tones: url(#salt-tones);
}
.index .salt img:not(.tile-scene) {
  filter: var(--map-tones);
}
.index strong {
  font-weight: 550;
}
.index span {
  margin-left: auto;
  font: 14px var(--mono);
  color: var(--sub);
}
.index .current {
  color: var(--att);
}
.index .map.current img {
  filter: var(--map-tones,) sepia(1) saturate(4);
  opacity: 1;
}
.index .current span {
  color: inherit;
}
.stage {
  isolation: isolate;
  position: relative;
  overflow: hidden;
  background: var(--panel);
  border-radius: 5px;
}
.scenery,
.stage:before,
.plot,
.mesh,
.terrain,
.terrain img {
  position: absolute;
}
.scenery {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 50% 33%;
  filter: blur(4px) saturate(0.9);
  transform: scale(1.36);
  z-index: -3;
}
.stage:before {
  content: '';
  inset: 0;
  background:
    linear-gradient(0deg, var(--shade), var(--clear) 83%),
    linear-gradient(105deg, var(--glass), var(--veil) 34%, var(--shade) 90%);
  z-index: -2;
}
.plot {
  inset: 0 0 0 28%;
  display: grid;
  place-items: center;
  z-index: -1;
}
.mesh {
  inset: 0;
  background:
    linear-gradient(var(--grid) 1px, var(--clear) 1px), linear-gradient(90deg, var(--grid) 1px, var(--clear) 1px);
  background-size: 34px 34px;
  mask-image: linear-gradient(90deg, var(--clear), var(--paper) 36%);
}
.terrain {
  height: 90%;
  width: 96%;
  filter: drop-shadow(8px 27px 18px var(--shadow));
}
.terrain img {
  width: 100%;
  height: 100%;
  object-fit: contain;
  filter: var(--map-tones,) brightness(0.32);
  transform: translateY(15px);
}
.terrain img + img {
  filter: var(--map-tones,) sepia(1) saturate(7) hue-rotate(-28deg) brightness(0.93);
  transform: translateY(8px);
}
.terrain img:last-child {
  filter: var(--map-tones,) brightness(0.83) contrast(1.3) saturate(0.6);
  transform: none;
}
.caption {
  position: absolute;
  left: 5%;
  bottom: 10%;
}
.caption h2 {
  width: fit-content;
  font-size: clamp(42px, 5vw, 76px);
  line-height: 1.24;
  letter-spacing: -0.035em;
  text-shadow: 0 2px 12px var(--shadow);
  font-weight: 800;
}
.counts {
  margin: 14px 0 30px;
  gap: 16px;
}
.counts a {
  font-size: 15px;
  color: var(--paper);
  padding: 5px 0;
}
.counts a + a {
  border-left: 1px solid var(--edge);
  padding-left: 16px;
}
.counts b {
  display: inline-block;
  min-width: 2ch;
  margin-left: 6px;
  font: 700 18px var(--mono);
  color: var(--att);
}
.counts a + a b,
.defense {
  color: var(--def);
}
.primary {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 22px;
  background: var(--accent);
  color: var(--ink);
  border-radius: 3px;
  min-height: 46px;
  font-weight: 700;
  padding: 10px 20px;
}
.steppers {
  position: absolute;
  bottom: 22px;
  right: 24px;
  gap: 5px;
}
.steppers button {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  background: var(--glass);
  border: 1px solid var(--edge);
  border-radius: 3px;
}
.lower {
  margin-top: 36px;
  margin-bottom: 18px;
}
.cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 26px 18px;
}

.index .map {
  position: relative;
}
.index .map:active {
  transform: scale(0.98);
}
.cursor {
  position: absolute;
  inset: 0 0 auto;
  background: var(--warm);
  height: calc(100% / var(--rows));
  border-left: 3px solid var(--accent);
  transition: transform 0.29s var(--ease);
  pointer-events: none;
}
.terrain {
  transform: perspective(1100px) rotateX(calc(28deg + var(--pitch, 0deg))) rotateY(var(--yaw, 0deg))
    rotateZ(-15deg);
  transition: transform 0.4s var(--ease);
}
.scenery {
  translate: var(--pan, 0px) 0;
  transition: translate 0.5s var(--ease);
}
.scenery.vista {
  filter: saturate(0.85);
  transform: scale(1.65) translate(-7%, 6%);
}
.tile-scene {
  display: none;
}
.state {
  min-height: 300px;
  display: grid;
  place-content: center;
  gap: 16px;
}
footer {
  color: var(--dim);
  margin-top: 36px;
  font-size: 13px;
  border-top: 1px solid var(--line);
  padding-top: 22px;
}
.primary .icon {
  transition: transform 0.24s var(--ease);
}
@media (hover: hover) {
  .index button:not(.current):hover {
    background: var(--hover);
  }
  .primary:hover {
    background: var(--accent-hi);
  }
  .primary:hover .icon {
    transform: translateX(5px);
  }
  .steppers button:hover,
  .counts a:hover,
  .topline a:hover {
    color: var(--att);
  }
}
@media (prefers-reduced-motion: no-preference) {
  /* The scenery and terrain move at different depths without cross-fading two maps. */
  .scenery {
    animation: pan-scene 0.68s var(--ease);
  }
  .terrain {
    animation: deploy 0.52s cubic-bezier(0.18, 0.85, 0.25, 1);
  }
  .caption h2 span {
    display: inline-block;
    animation: reveal-name 0.36s var(--ease) calc(var(--letter) * 32ms) both;
  }
  .counts,
  .primary span {
    animation: reveal-data 0.3s var(--ease) 70ms both;
  }
  .primary span {
    animation-delay: 110ms;
  }
  @keyframes pan-scene {
    from {
      scale: 1.11;
      translate: calc(var(--pan, 0px) - 4% * var(--direction)) 0;
    }
  }
  @keyframes deploy {
    from {
      translate: calc(9% * var(--direction)) -8%;
      scale: 0.88;
      rotate: calc(7deg * var(--direction));
    }
  }
  @keyframes reveal-name {
    from {
      opacity: 0.12;
      translate: 0 calc(40% * var(--direction));
    }
  }
  @keyframes reveal-data {
    from {
      opacity: 0.3;
      translate: 0 calc(9px * var(--direction));
    }
  }
}
@media (max-width: 1160px) {
  .atlas {
    gap: 14px;
    grid-template-columns: 214px minmax(0, 1fr);
  }
  .cards {
    gap: 24px 14px;
  }
  .caption h2 {
    font-size: 42px;
  }
  .terrain {
    height: 77%;
  }
  .index .map {
    min-height: 36px;
  }
}
@media (max-width: 900px) {
  .atlas {
    grid-template-columns: 180px minmax(0, 1fr);
  }
  .index .map {
    gap: 8px;
    padding: 4px 8px;
    font-size: 14px;
  }
  .caption {
    bottom: 7%;
  }
  .caption h2 {
    font-size: 36px;
  }
  .terrain {
    height: 65%;
  }
  .plot {
    inset: -20% 0 0 14%;
  }
  .cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 700px) {
  .cursor {
    display: none;
  }
  h1 {
    font-size: 24px;
  }
  h2 {
    font-size: 20px;
  }
  .atlas {
    display: block;
  }
  .stage {
    display: none;
  }
  .index {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    grid-template-rows: none;
    gap: 10px;
  }
  .index .map,
  .index .map.current {
    position: relative;
    display: flex;
    align-items: end;
    justify-content: space-between;
    isolation: isolate;
    background: var(--panel);
    border: 1px solid var(--line);
    padding: 10px;
    overflow: hidden;
    min-height: 114px;
    border-radius: 4px;
    color: var(--paper);
  }
  .index .map:after {
    content: '';
    position: absolute;
    inset: 0;
    background: linear-gradient(0deg, var(--shade) 10%, var(--clear) 70%);
    z-index: -1;
  }
  .index .map img,
  .index .map.current img {
    position: absolute;
    inset: -8% 10% auto;
    width: 80%;
    height: 96%;
    opacity: 0.85;
    filter: none;
    z-index: -2;
    transform: rotate(-10deg);
  }
  .index .map span,
  .index .map.current span {
    color: var(--att);
    line-height: 1.5;
  }

  .index .map img.tile-scene,
  .index .map.current img.tile-scene {
    display: block;
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
    transform: scale(1.35);
    object-fit: cover;
    filter: blur(2px);
    opacity: 0.35;
    z-index: -3;
  }
  .index .map img:not(.tile-scene) {
    filter: var(--map-tones,) drop-shadow(0 3px 3px var(--shadow));
    opacity: 1;
  }
}

@media (max-width: 550px) {
  .cards {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 370px) {
  .index .map {
    min-height: 98px;
  }
  .index strong {
    font-size: 13px;
  }
}

@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .index button img {
    transition: transform 0.28s var(--ease);
  }
  .index button.current img {
    transform: scale(1.14) rotate(-6deg);
  }
}
@media (max-width: 700px) and (prefers-reduced-motion: no-preference) {
  .index .map {
    transition: transform 0.18s var(--ease);
  }
  .index .map:active {
    transform: scale(0.97);
  }
  .index .map:active img:not(.tile-scene) {
    transform: translateY(-4px) rotate(-5deg);
  }
}
</style>
