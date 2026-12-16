<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { enterShot } from '@/composables/shotTransition'
import UiIcon from './UiIcon.vue'

const props = defineProps({
  images: { type: Array, required: true },
  title: String,
  initialFrame: String,
  origin: Object,
  paused: Boolean
})
const emit = defineEmits(['frame-change'])
const index = ref(
  Math.max(
    0,
    props.images.findIndex((image) => image.objectKey === props.initialFrame)
  )
)
const current = computed(() => props.images[index.value])
const viewer = ref(null)
const dialog = ref(null)
const zoomed = ref(false)
const broken = ref({})
const strip = ref(null)
const belt = ref(null)
const neighbor = ref(-1)
const side = ref(1)
const requested = ref(index.value)
const reduced = window.matchMedia('(prefers-reduced-motion: reduce)')
let drag, slide, suppressClick = false, disposed = false
let running = false
const wrap = (i) => (i + props.images.length) % props.images.length

// Keep the current image visible until the incoming file is ready. Rapid input
// updates one destination instead of queuing a separate animation per click.
async function settle(progress = 0, velocity = 0) {
  if (running || disposed) return
  running = true
  const target = requested.value
  const advance = target !== index.value
  if (advance) neighbor.value = target
  const dir = side.value
  await nextTick()
  const photo = belt.value?.querySelector('.incoming img')
  if (advance && photo && !photo.complete) {
    try { await photo.decode() } catch { /* the image error handler offers retry */ }
  }
  if (disposed) return
  const from = -dir * progress * 100
  const to = advance ? -dir * 100 : 0
  const speed = Math.min(Math.abs(velocity), 1.5)
  if (!reduced.matches && belt.value.animate && from !== to) {
    const duration = advance ? Math.max(140, (370 - speed * 85) * (1 - progress * .7)) : 210
    slide = belt.value.animate(
      [from, to].map(x => ({ transform: 'translate3d(' + x + '%,0,0)' })),
      { duration, easing: progress ? 'cubic-bezier(.16,.84,.25,1)' : 'cubic-bezier(.24,.74,.2,1)', fill: 'both' }
    )
    await slide.finished.catch(() => {})
    if (disposed) return
  }
  if (advance) {
    index.value = target
    emit('frame-change', current.value.objectKey)
  }
  neighbor.value = -1
  belt.value.style.transform = ''
  slide?.cancel()
  slide = null
  running = false
  if (requested.value !== index.value) {
    side.value = queuedDirection
    settle()
  }
}
let queuedDirection = 1
function jump(i, dir = Math.sign(i - requested.value)) {
  if (props.paused || drag || requested.value === i) return
  requested.value = i
  queuedDirection = dir
  if (running) {
    if (slide) slide.playbackRate = 2.6
    return
  }
  side.value = dir
  settle()
}
function move(dir) {
  jump(wrap(requested.value + dir), dir)
}
function onKey(e) {
  if (props.paused || e.altKey || e.ctrlKey || e.metaKey || /INPUT|TEXTAREA|SELECT/.test(e.target.tagName)) return
  if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
    e.preventDefault()
    move(e.key === 'ArrowLeft' ? -1 : 1)
  }
}
function start(e) {
  suppressClick = false
  if (!e.isPrimary || e.button !== 0 || props.paused || props.images.length < 2 || running) return
  drag = { id: e.pointerId, x: e.clientX, y: e.clientY, last: e.clientX, time: e.timeStamp,
    width: e.currentTarget.clientWidth, speed: 0, progress: 0, locked: false }
  e.currentTarget.setPointerCapture(e.pointerId)
}
function follow(e) {
  if (!drag || drag.id !== e.pointerId) return
  const dx = e.clientX - drag.x, dy = e.clientY - drag.y
  if (!drag.locked) {
    if (Math.max(Math.abs(dx), Math.abs(dy)) < 7) return
    suppressClick = true
    if (Math.abs(dx) <= Math.abs(dy)) { drag = null; return }
    drag.locked = true
  }
  const dt = Math.max(1, e.timeStamp - drag.time)
  drag.speed = (e.clientX - drag.last) / dt
  drag.last = e.clientX
  drag.time = e.timeStamp
  drag.progress = Math.min(1, Math.abs(dx) / drag.width)
  side.value = dx < 0 ? 1 : -1
  neighbor.value = wrap(index.value + side.value)
  if (!reduced.matches) belt.value.style.transform = 'translate3d(' + (-side.value * drag.progress * 100) + '%,0,0)'
}
function finish(e, cancel = false) {
  if (!drag || e.pointerId !== drag.id) return
  const { locked, progress, width, speed, time } = drag
  drag = null
  if (!locked) return
  const velocity = e.timeStamp - time < 90 ? -speed * side.value : 0
  if (!cancel && (progress * width > Math.min(100, width * .2) || (progress * width > 16 && velocity > .45))) {
    requested.value = neighbor.value
  }
  settle(progress, velocity)
}
function tap(e) {
  if (suppressClick && e.detail) { suppressClick = false; return }
  if (zoomed.value || props.images.length === 1) zoom()
  else move(1)
}
async function zoom() {
  if (zoomed.value) {
    dialog.value.close()
    return
  }
  viewer.value.getAnimations?.().forEach((animation) => animation.finish())
  zoomed.value = true
  await nextTick()
  dialog.value.showModal()
  viewer.value.querySelector('.expand').focus()
}
function close() {
  zoomed.value = false
  alignThumb()
  nextTick(() => viewer.value?.querySelector('.expand').focus({ preventScroll: true }))
}
function alignThumb() {
  const row = strip.value
  if (!row || zoomed.value) return
  const thumb = row.children[index.value]
  const offset = thumb.getBoundingClientRect().left - row.getBoundingClientRect().left
  if (offset < 0 || offset + thumb.offsetWidth > row.clientWidth)
    row.scrollBy({ left: offset - (row.clientWidth - thumb.offsetWidth) / 2, behavior: reduced.matches ? 'instant' : 'smooth' })
}
watch(index, alignThumb, { flush: 'post' })
onMounted(() => {
  window.addEventListener('keydown', onKey)
  if (index.value) alignThumb()
  enterShot(viewer.value, props.origin)
})
onBeforeUnmount(() => {
  disposed = true
  slide?.cancel()
  window.removeEventListener('keydown', onKey)
})
</script>
<template>
  <div class="gallery">
    <dialog ref="dialog" aria-label="查看大图" @close="close"></dialog>
    <Teleport :to="dialog || 'body'" :disabled="!zoomed">
      <div ref="viewer" class="gallery__main">
        <button class="frame"
          :aria-label="zoomed ? '退出大图' : images.length > 1 ? '查看下一张' : '放大截图'"
          @click="tap" @pointerdown="start" @pointermove="follow" @pointerup="finish"
          @pointercancel="finish($event, true)" @lostpointercapture="finish($event, true)">
          <span ref="belt" class="belt">
            <span v-for="i in neighbor < 0 ? [index] : [index, neighbor]" :key="i"
              class="slide" :class="{incoming: i !== index}" :aria-hidden="i !== index"
              :style="{ '--side': side }">
              <img v-if="!broken[images[i].url]" :src="images[i].url" draggable="false"
                :alt="title + ' 第 ' + (i + 1) + ' 张'" @error="broken[images[i].url] = true" />
              <span v-else>截图加载失败</span>
            </span>
          </span>
        </button>
        <button v-if="broken[current.url]" class="retry" @click="broken[current.url] = false">重试</button>
        <button class="expand" :aria-label="zoomed ? '关闭大图' : '放大'" @click="zoom">
          <UiIcon :name="zoomed ? 'close' : 'expand'" />
        </button>
        <template v-if="images.length > 1">
          <button class="gallery__nav gallery__nav--prev" aria-label="上一张" @click="move(-1)">
            <UiIcon name="prev" />
          </button>
          <button class="gallery__nav gallery__nav--next" aria-label="下一张" @click="move(1)">
            <UiIcon name="prev" class="flip" />
          </button>
          <output class="gallery__idx">{{ index + 1 }} / {{ images.length }}</output>
        </template>
      </div>
    </Teleport>
    <div ref="strip" v-if="images.length > 1" class="gallery__thumbs">
      <button
        v-for="(img, i) in images"
        :key="img.objectKey"
        :class="{ on: i === index }"
        class="gallery__thumb"
        :aria-pressed="i === index"
        :aria-label="'第 ' + (i + 1) + ' 张'"
        @click="jump(i)"
      >
        <img :src="img.url" alt="" />
      </button>
    </div>
  </div>
</template>
<style scoped>
.gallery__main {
  position: relative;
  aspect-ratio: 16/9;
  overflow: hidden;
  background: var(--bg-2);
  touch-action: pan-y pinch-zoom;
}
.frame {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  cursor: pointer;
}
.frame:focus-visible {
  outline-offset: -3px;
}
.frame:active {
  cursor: grabbing;
  transform: none;
}
.belt, .slide {
  position:absolute;
  inset:0;
  display:grid;
  place-items:center;
  pointer-events:none;
  user-select:none;
}
.slide { grid-template: minmax(0,1fr) / minmax(0,1fr); background:var(--bg-2) }
.slide.incoming { transform:translateX(calc(var(--side) * 100%)) }
.frame img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.gallery__nav,
.expand,
output,
.retry {
  position: absolute;
  z-index: 1;
  background: var(--glass);
  border-radius: 3px;
  color: var(--hi);
}
.gallery__nav,
.expand {
  width: 44px;
  height: 44px;
  border: 1px solid var(--edge);
}
.gallery__nav:hover,
.expand:hover {
  background: var(--panel);
  color: var(--accent-hi);
}
.gallery__nav {
  top: calc(50% - 22px);
}
.gallery__nav--prev {
  left: 9px;
}
.gallery__nav--next {
  right: 9px;
}
.expand {
  right: 9px;
  top: 9px;
}
.retry {
  top: 60%;
  left: 50%;
  translate: -50%;
  padding: 8px 20px;
}
output {
  left: 9px;
  top: 9px;
  padding: 5px 10px;
  font: 14px var(--mono);
}
.gallery__thumbs {
  display: flex;
  gap: 10px;
  padding: 14px 3px;
  overflow: auto;
  overscroll-behavior: contain;
}
.gallery__thumb {
  width: clamp(84px, 9vw, 136px);
  flex: none;
  opacity: 0.65;
  aspect-ratio: 16/9;
}
.gallery__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.gallery__thumb.on {
  opacity: 1;
  outline: 2px solid var(--accent);
  outline-offset: 1px;
}
dialog {
  width: 100%;
  max-width: 100%;
  padding: 0;
  max-height: 100dvh;
  background: var(--bg);
  border: none;
}
dialog::backdrop {
  background: var(--bg);
}
dialog .gallery__main {
  width: 100%;
  height: 100dvh;
}
dialog .frame {
  cursor: zoom-out;
}
:global(body:has(dialog[open])) {
  overflow: clip;
}
@media (prefers-reduced-motion: no-preference) {
  .gallery__nav, .expand { transition: transform .22s var(--ease), color .2s, background .2s }
  .gallery__nav:active, .expand:active { transform: scale(.91) }
  .gallery__thumb {
    transition:
      opacity 0.18s,
      transform 0.24s var(--ease);
  }
  .gallery__thumb.on {
    transform: translateY(-4px);
  }
  dialog[open] {
    animation: zoom 0.24s var(--ease);
  }
  @keyframes zoom {
    from {
      opacity: 0.45;
      transform: scale(0.9);
    }
  }
}
</style>
