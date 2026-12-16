<script setup>
import { computed, onMounted, ref, onBeforeUnmount, watch } from 'vue'
import { takeShot } from '@/composables/shotTransition'
import { useRoute, useRouter } from 'vue-router'
import {
  getLineup,
  getRelated,
  getCollections,
  addToCollection,
  removeFromCollection,
  createGroup
} from '@/api/live'
import TacticalFigure from '@/components/TacticalFigure.vue'
import { storageUrl } from '@/api/live'
import LineupCard from '@/components/LineupCard.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import { toast, toastError } from '@/composables/toast'

import ShotGallery from '@/components/ShotGallery.vue'
import UiIcon from '@/components/UiIcon.vue'
import { useUserStore } from '@/stores/user'
import { useAvatars, loadMessage } from '@/composables/useCatalog'

const avatars = useAvatars()
const user = useUserStore()
const failure = ref('')
const route = useRoute()
const router = useRouter()
const previous = window.history.state?.back
const source = previous && router.resolve(previous).name
const backLabel = {
  home: '首页',
  lineups: '点位库',
  collections: '点位夹',
  lineup: '上一条点位',
  submissions: '我的投稿'
}[source]
function backToSource() {
  if (backLabel) router.back()
  else router.replace({ path: '/lineups', query: { mapId: item.value?.mapId } })
}
async function share() {
  try {
    await navigator.clipboard.writeText(location.href)
    toast('链接已复制', 'ok')
  } catch {
    toastError('复制失败，请复制地址栏中的链接')
  }
}
const origin = ref(takeShot(route))
const initialFrame = history.state?.lineupFrame
function rememberFrame(lineupFrame) {
  history.replaceState({ ...history.state, lineupFrame }, '')
}
// A slow response should show the normal loading state, not a stranded cover.
let holdTimer
if (origin.value) holdTimer = setTimeout(() => (origin.value = null), 260)

const item = ref(null)
const checking = ref(false)
const related = ref([])
const recommendations = ref(null)
let detailReadyAt = 0
function ready() {
  requestAnimationFrame(() => window.dispatchEvent(new Event('lineup-ready')))
}

// Start the sequence at the fold, even when the related query finished much earlier.
watch(
  recommendations,
  (section, _, onCleanup) => {
    if (
      !section ||
      section.closest('.landing') ||
      !window.IntersectionObserver ||
      matchMedia('(prefers-reduced-motion: reduce)').matches
    )
      return
    const observer = new IntersectionObserver((entries) => {
      let order = 0
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        observer.unobserve(entry.target)
        entry.target.classList.remove('awaiting-entry')
        const delay = Math.max(0, detailReadyAt + 300 - performance.now()) + order++ * 55
        entry.target.animate(
          [
            { opacity: 0, translate: '0 16px' },
            { opacity: 1, translate: 'none' }
          ],
          { delay, duration: 340, easing: 'cubic-bezier(.2,.8,.25,1)', fill: 'backwards' }
        )
      }
    })
    section.querySelectorAll('.sec__title, .card').forEach((node) => {
      node.classList.add('awaiting-entry')
      observer.observe(node)
    })
    onCleanup(() => observer.disconnect())
  },
  { flush: 'post' }
)
const step = ref(0)

const loading = ref(true)
const groups = ref([])
const items = ref([])
const collectDown = ref(false)
const modal = ref(false)
const pickGroup = ref('')
const newName = ref('')
const busy = ref(false)

const KINDS = ['station', 'crosshair', 'landing']
const STEP_LABEL = ['站位', '准星', '落点']
const STEP_EN = ['POSITION', 'CROSSHAIR', 'IMPACT']

const current = computed(() => (item.value ? item.value.steps[step.value] : null))
const gallery = computed(() => (item.value?.images || []).map((i) => ({ ...i, url: storageUrl(i.objectKey) })))
const hasImages = computed(() => gallery.value.length > 0)
const collected = computed(() => items.value.find((i) => String(i.lineupId) === String(route.params.id)))

async function load() {
  failure.value = ''
  loading.value = true
  try {
    item.value = await getLineup(route.params.id)
    clearTimeout(holdTimer)
    if (!item.value) {
      loading.value = false
      ready()
      return
    }
    detailReadyAt = performance.now()
    getRelated(route.params.id, item.value.mapId)
      .then((data) => (related.value = data))
      .catch(() => {})
      .finally(ready)
  } catch (e) {
    clearTimeout(holdTimer)
    origin.value = null
    if (e.code !== 30001) failure.value = loadMessage(e)
    loading.value = false
    ready()
    return
  }
  loading.value = false
  if (!user.logged) return
  checking.value = true
  // 收藏依赖互动服务：它挂了只影响收藏按钮，详情照常展示
  try {
    const c = await getCollections()
    groups.value = c.groups
    items.value = c.items
    pickGroup.value = c.groups.find((g) => g.id !== 'all')?.id || ''
    collectDown.value = false
  } catch (e) {
    collectDown.value = true
  } finally {
    checking.value = false
  }
}

async function toggleCollect() {
  if (!user.logged) return router.push({ path: '/login', query: { redirect: route.fullPath } })
  if (collectDown.value || busy.value) return
  if (collected.value) {
    busy.value = true
    try {
      await removeFromCollection(collected.value.id)
      items.value = items.value.filter((i) => String(i.lineupId) !== String(item.value.id))
      toast('已取消收藏')
    } catch (e) {
      toastError(e.message)
    } finally {
      busy.value = false
    }
    return
  }
  modal.value = true
}

async function confirmCollect() {
  busy.value = true
  try {
    if (!pickGroup.value) throw new Error('请选择分组')
    await addToCollection({ groupId: pickGroup.value, lineupId: item.value.id })
    const c = await getCollections()
    items.value = c.items
    groups.value = c.groups
    modal.value = false
    toast('已加入点位夹', 'ok')
  } catch (e) {
    toastError(e.message)
  } finally {
    busy.value = false
  }
}

async function addGroup() {
  if (!newName.value.trim()) return
  try {
    const g = await createGroup(newName.value.trim())
    const c = await getCollections()
    groups.value = c.groups
    items.value = c.items
    pickGroup.value = g.id
    newName.value = ''
  } catch (e) {
    toastError(e.message)
  }
}

function go(n) {
  step.value = Math.max(0, Math.min(2, n))
}

function onKey(e) {
  if (modal.value || hasImages.value || e.altKey) return
  if (e.key === 'ArrowRight') go(step.value + 1)
  if (e.key === 'ArrowLeft') go(step.value - 1)
}

onBeforeUnmount(() => {
  clearTimeout(holdTimer)
  window.removeEventListener('keydown', onKey)
})
onMounted(() => {
  load()
  window.addEventListener('keydown', onKey)
})
</script>

<template>
  <div class="page detail">
    <div
      v-if="loading && origin"
      class="pending-cover"
      :style="{ left: origin.rect.x + 'px', top: origin.rect.y + 'px', width: origin.rect.width + 'px' }"
    >
      <img :src="origin.src" alt="" :style="{ scale: origin.zoom }" />
    </div>
    <div v-else class="crumb">
      <button class="back" @click="backToSource"><UiIcon name="prev" />返回{{ backLabel || '点位库' }}</button>
      <router-link to="/">首页</router-link><span>/</span>
      <router-link :to="{ path: '/lineups', query: { mapId: item?.mapId } }">{{
        item?.mapName || '点位库'
      }}</router-link
      ><span>/</span>
      <span class="on">{{ route.params.id }}</span>
    </div>

    <div v-if="loading" v-show="!origin" class="loading wait-in" role="status">正在加载点位…</div>

    <UiEmpty v-else-if="failure" title="点位加载失败" :hint="failure">
      <UiButton @click="load">重新加载</UiButton>
      <UiButton @click="backToSource">返回{{ backLabel || '点位库' }}</UiButton>
    </UiEmpty>
    <UiEmpty v-else-if="!item" code="NOT FOUND" title="点位不存在或已下架" hint="请检查点位编号，或返回重新选择。">
      <UiButton variant="primary" @click="backToSource">返回{{ backLabel || '点位库' }}</UiButton>
    </UiEmpty>

    <template v-else>
      <header class="head" :class="{ 'content-in': !origin }">
        <div class="head__main">
          <h1 class="head__title">{{ item.title }}</h1>
          <span v-if="item.stale" class="tag tag--warn">待复核</span>
        </div>
        <div class="head__act">
          <div class="head__btns">
            <UiButton
              class="collect"
              variant="primary"
              :class="{ saved: collected }"
              :disabled="collectDown || busy || checking"
              @click="toggleCollect"
            >
              <UiIcon name="save" />
              {{
                checking
                  ? '读取收藏中'
                  : collectDown
                    ? '收藏暂不可用'
                    : collected
                      ? '已收藏，点击取消'
                      : user.logged
                        ? '收藏点位'
                        : '登录后收藏'
              }}
            </UiButton>
            <UiButton @click="share">分享</UiButton>
          </div>
          <span v-if="collectDown" class="head__down mono">收藏服务暂时不可用，点位内容不受影响</span>
        </div>
      </header>

      <div class="layout" :class="{ 'content-in': !origin }" style="--order: 3">
        <section class="viewer panel corner">
          <ShotGallery
            v-if="hasImages"
            :images="gallery"
            :initial-frame="initialFrame"
            :origin="origin"
            :title="item.title"
            :paused="modal"
            @frame-change="rememberFrame"
          />
          <template v-else>
            <div class="viewer__tabs">
              <button
                v-for="(s, i) in item.steps"
                :key="s.key"
                class="vt"
                :class="{ on: step === i }"
                @click="go(i)"
              >
                <span class="vt__no mono">0{{ i + 1 }}</span>
                <span class="vt__cn">{{ STEP_LABEL[i] }}</span>
                <span class="vt__en mono">{{ STEP_EN[i] }}</span>
              </button>
              <span class="vt__spacer" />
              <span class="vt__hint mono">← → 切换</span>
            </div>

            <div class="viewer__stage" @click="go(step + 1)">
              <transition name="fig" mode="out-in">
                <TacticalFigure
                  :key="step"
                  :kind="KINDS[step]"
                  :seed="item.seed + step"
                  :code="item.mapCode"
                  :base-image="step === 2 ? item.mapImage || '' : ''"
                />
              </transition>
              <span class="viewer__idx mono">0{{ step + 1 }} / 03</span>
              <span class="viewer__cap">{{ STEP_LABEL[step] }} · {{ item.area }}</span>
            </div>
          </template>
        </section>
        <aside class="info">
          <div class="profile">
            <img
              v-if="avatars[item.agentId]"
              :src="avatars[item.agentId]"
              alt=""
              @error="$event.target.style.display = 'none'"
            />
            <div>
              <h2>{{ item.agentName }}</h2>
              <span v-if="item.abilityKey" class="key">{{ item.abilityKey }}</span>
              {{ item.abilityName || '技能未标注' }}
            </div>
          </div>
          <div class="info__blk panel">
            <div class="ib__row">
              地图 <strong>{{ item.mapName }}</strong>
            </div>
            <div v-if="item.area && item.area !== item.mapName" class="ib__row">
              区域 <strong>{{ item.area }}</strong>
            </div>
            <div class="ib__row">
              阵营 <strong :class="item.side">{{ item.side === 'attack' ? '进攻' : '防守' }}</strong>
            </div>
            <div class="ib__row">
              编号 <span>{{ item.id }}</span>
            </div>
          </div>
          <div class="info__blk panel">
            <div class="ib__row">
              <span class="label">难度</span>
              <span class="mono stars"
                >{{ '★'.repeat(item.difficulty) }}{{ '☆'.repeat(3 - item.difficulty) }}</span
              >
            </div>
            <div class="ib__row">
              <span class="label">收藏</span>
              <span class="mono">{{ item.collections }}</span>
            </div>
            <div class="ib__row">
              <span class="label">浏览</span>
              <span class="mono">{{ item.views }}</span>
            </div>
            <div class="ib__row">
              <span class="label">作者</span>
              <span class="author">
                {{ item.author }}
              </span>
            </div>
          </div>

          <div class="info__blk panel">
            <div v-if="item.gameVersion" class="ib__row">
              适配版本 <strong>{{ item.gameVersion }}</strong>
            </div>
            <div v-if="item.verifiedAt" class="ib__row">
              最近校验 <strong>{{ item.verifiedAt }}</strong>
            </div>
            <p v-if="item.tip" class="info__p">{{ item.tip }}</p>
          </div>

          <div v-if="item.tags.length" class="info__blk panel">
            <p class="label info__label">标记</p>
            <div class="tags">
              <span v-for="t in item.tags" :key="t" class="tag">{{ t }}</span>
            </div>
          </div>
        </aside>
      </div>

      <section v-if="!hasImages" class="steps">
        <h2 class="sec__title">操作顺序</h2>
        <ol class="steps__list">
          <li v-for="(n, i) in item.stepNotes" :key="i" class="step">
            <span class="step__no mono">0{{ i + 1 }}</span>
            <div>
              <p class="step__t">{{ STEP_LABEL[i] }}</p>
              <p class="step__d">{{ n }}</p>
            </div>
          </li>
        </ol>
      </section>

      <section v-if="related.length" ref="recommendations" class="related">
        <h2 class="sec__title">{{ item.mapName }}的其他点位</h2>
        <div class="cards">
          <LineupCard v-for="(l, i) in related" :key="l.id" :lineup="l" :index="i" />
        </div>
      </section>
    </template>

    <UiModal v-model="modal" title="收藏到点位夹">
      <p class="m__hint">选择分组，之后可在「点位夹」按用途快速调用。</p>
      <div class="m__groups">
        <button
          v-for="g in groups.filter((x) => x.id !== 'all')"
          :key="g.id"
          class="m__g"
          :class="{ on: pickGroup === g.id }"
          @click="pickGroup = g.id"
        >
          <span>{{ g.name }}</span>
          <span class="mono">{{ g.count }}</span>
        </button>
      </div>
      <div class="m__new">
        <input v-model="newName" class="m__input" placeholder="新建分组，例如：B 点残局" @keyup.enter="addGroup" />
        <UiButton size="sm" @click="addGroup">新建</UiButton>
      </div>
      <template #footer>
        <UiButton @click="modal = false">取消</UiButton>
        <UiButton variant="primary" :loading="busy" @click="confirmCollect">确认收藏</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.pending-cover {
  position: fixed;
  aspect-ratio: 16/9;
  overflow: hidden;
  border-radius: 4px;
  pointer-events: none;
}
.pending-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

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
.crumb a:hover {
  color: var(--text);
}

.loading {
  padding: 80px 0;
  text-align: center;
  font-size: 14px;
  color: var(--sub);
}

.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 22px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}
.head__tags {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-bottom: 10px;
}
.side {
  font-size: 11.5px;
  letter-spacing: 0.16em;
  padding: 2px 7px;
  border: 1px solid currentColor;
}
.is-attack {
  color: var(--attack);
}
.is-defense {
  color: var(--defense);
}
.tag {
  font-size: 11px;
  letter-spacing: 0.12em;
  padding: 2px 7px;
  border: 1px solid var(--line-2);
  color: var(--dim);
}
.tag--warn {
  color: var(--warn);
  border-color: currentColor;
}
.head__title {
  font-size: clamp(22px, 2.4vw, 30px);
  font-weight: 600;
  color: var(--hi);
  letter-spacing: 0.01em;
}
.head__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  font-size: 14px;
  color: var(--dim);
}
.head__meta i {
  font-style: normal;
  color: var(--faint);
}
.head__meta .key {
  display: inline-grid;
  place-items: center;
  min-width: 15px;
  height: 15px;
  padding: 0 3px;
  font-size: 10.5px;
  border: 1px solid var(--line-2);
  color: var(--accent);
}
.head__btns {
  display: flex;
  gap: 8px;
}
.head__down {
  font-size: 10.5px;
  letter-spacing: 0.06em;
  color: var(--warn);
}
.head__act {
  display: flex;
  gap: 8px;
  flex: none;
}

.layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 16px;
  margin-top: 20px;
  align-items: start;
}

.viewer {
  background: var(--panel);
  overflow: hidden;
}
.viewer__tabs {
  display: flex;
  align-items: stretch;
  border-bottom: 1px solid var(--line);
}
.vt {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 11px 14px;
  border-right: 1px solid var(--line);
  color: var(--dim);
  transition:
    color 0.18s,
    background-color 0.18s,
    border-color 0.18s,
    transform 0.18s var(--ease);
}
.vt:hover {
  color: var(--text);
  background: var(--panel-2);
}
.vt.on {
  color: var(--hi);
  background: var(--panel-2);
  box-shadow: inset 0 -1px 0 var(--accent);
}
.vt__no {
  font-size: 10.5px;
  color: var(--faint);
}
.vt.on .vt__no {
  color: var(--accent);
}
.vt__cn {
  font-size: 14px;
}
.vt__en {
  font-size: 10px;
  letter-spacing: 0.16em;
  color: var(--faint);
}
.vt__spacer {
  flex: 1;
}
.vt__hint {
  align-self: center;
  padding-right: 12px;
  font-size: 10.5px;
  letter-spacing: 0.14em;
  color: var(--faint);
}

.viewer__stage {
  position: relative;
  aspect-ratio: 8 / 5;
  cursor: pointer;
  overflow: hidden;
}
.viewer__stage :deep(.fig) {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.viewer__idx {
  position: absolute;
  right: 12px;
  top: 12px;
  font-size: 11.5px;
  letter-spacing: 0.18em;
  color: var(--dim);
  background: var(--glass);
  padding: 2px 6px;
  border: 1px solid var(--line);
}
.viewer__cap {
  position: absolute;
  left: 12px;
  bottom: 12px;
  font-size: 12.5px;
  letter-spacing: 0.1em;
  color: var(--text);
  background: var(--glass);
  padding: 3px 8px;
  border-left: 2px solid var(--accent);
}

.fig-enter-active,
.fig-leave-active {
  transition:
    opacity 0.24s var(--ease),
    transform 0.24s var(--ease);
}
.fig-enter-from {
  opacity: 0;
  transform: scale(1.015);
}
.fig-leave-to {
  opacity: 0;
  transform: scale(0.995);
}

.info {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.info__blk {
  padding: 12px;
  background: var(--panel);
}
.ib__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 0;
  border-bottom: 1px solid var(--line);
  font-size: 13.5px;
  color: var(--text);
}
.ib__row:last-child {
  border-bottom: 0;
}
.stars {
  color: var(--warn);
  letter-spacing: 2px;
}
.author {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.info__label {
  margin-bottom: 8px;
}
.info__p {
  margin-top: 8px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--dim);
}

.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}
.tags .tag {
  border-color: var(--line-2);
  color: var(--text);
}

.steps {
  margin-top: 34px;
}
.sec__title {
  font-size: 17px;
  font-weight: 600;
  color: var(--hi);
  margin-bottom: 14px;
}
.steps__list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.step {
  display: flex;
  gap: 12px;
  padding: 14px;
  border: 1px solid var(--line);
  background: var(--panel);
}
.step__no {
  font-size: 12.5px;
  color: var(--accent);
  letter-spacing: 0.1em;
  padding-top: 1px;
}
.step__t {
  font-size: 14px;
  color: var(--hi);
  margin-bottom: 5px;
}
.step__d {
  font-size: 13.5px;
  line-height: 1.7;
  color: var(--dim);
}

@media screen and (prefers-reduced-motion: no-preference) {
  .related .awaiting-entry:not(:focus-visible) {
    opacity: 0;
  }
}
.related {
  margin-top: 38px;
}
.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.m__hint {
  font-size: 13.5px;
  color: var(--dim);
  margin-bottom: 12px;
}
.m__groups {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.m__g {
  display: flex;
  justify-content: space-between;
  padding: 9px 11px;
  border: 1px solid var(--line);
  background: var(--panel);
  font-size: 14px;
  color: var(--text);
  transition:
    color 0.15s,
    background-color 0.15s,
    border-color 0.15s,
    transform 0.15s var(--ease);
}
.m__g.on {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent-hi);
}
.m__new {
  display: flex;
  gap: 6px;
  margin-top: 12px;
}
.m__input {
  flex: 1;
  height: 30px;
  padding: 0 9px;
  border: 1px solid var(--line);
  background: var(--panel);
  font-size: 13.5px;
}
.m__input:focus-visible {
  outline: 2px solid var(--accent-hi);
  outline-offset: 2px;
}

@media (max-width: 1080px) {
  .layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .steps__list,
  .cards {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 700px) {
  .head {
    flex-direction: column;
    align-items: flex-start;
  }
  .head__act {
    width: 100%;
  }
  .head__act > * {
    flex: 1;
  }
  .vt__en,
  .vt__hint {
    display: none;
  }
  .viewer__stage {
    aspect-ratio: 4 / 3;
  }
}

.back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--sub);
}
.back {
  padding-right: 12px;
  border-right: 1px solid var(--line-3);
}
.crumb {
  flex-wrap: wrap;
  font-size: 14px;
  letter-spacing: normal;
}
.head {
  align-items: center;
}
.head__title {
  font-size: 30px;
}
.layout {
  gap: 28px;
  grid-template-columns: minmax(0, 1fr) 260px;
}
.viewer {
  background: none;
  border: 0;
  overflow: visible;
}
.info__blk {
  border: 0;
  border-top: 1px solid var(--line);
  background: none;
  padding: 10px 0;
}
.ib__row {
  border: none;
  gap: 10px;
  overflow-wrap: anywhere;
}
.ib__row strong {
  font-weight: 500;
  color: var(--hi);
}
.ib__row .attack {
  color: var(--attack);
}
.ib__row .defense {
  color: var(--defense);
}
.profile {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 10px;
}
.profile img {
  width: 80px;
  background: var(--panel-3);
  border-radius: var(--r-lg);
}
.profile h2 {
  margin-bottom: 7px;
}
.key {
  border: 1px solid var(--edge);
  padding: 2px 5px;
  font: 14px var(--mono);
}
.collect.saved {
  background: var(--warm);
  color: var(--att);
  border-color: var(--att);
}
.collect.saved .icon {
  fill: currentColor;
}
@media (prefers-reduced-motion: no-preference) {
  .collect.saved .icon {
    animation: bookmark 0.48s var(--ease);
  }
  @keyframes bookmark {
    0% {
      transform: translateY(-8px) scale(0.65);
    }
    55% {
      transform: scale(1.35) rotate(-9deg);
    }
  }
}
@media (max-width: 900px) {
  .layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .head__title {
    font-size: 23px;
  }
  .head {
    align-items: start;
  }
}
</style>
