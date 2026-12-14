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
const direction = ref(1)
const current = computed(() => props.images[index.value])
const viewer = ref(null)
const dialog = ref(null)
const zoomed = ref(false)
const broken = ref({})
const strip = ref(null)
let touch
function jump(i, dir = Math.sign(i - index.value)) {
  direction.value = dir
  index.value = (i + props.images.length) % props.images.length
  emit('frame-change', current.value.objectKey)
}
function move(d) {
  jump(index.value + d, d)
}
function onKey(e) {
  if (props.paused || e.altKey || e.ctrlKey || e.metaKey || /INPUT|TEXTAREA|SELECT/.test(e.target.tagName)) return
  if (e.key === 'ArrowLeft' || e.key === 'ArrowRight') {
    e.preventDefault()
    move(e.key === 'ArrowLeft' ? -1 : 1)
  }
}
function start(e) {
  touch = e.touches.length === 1 ? e.touches[0] : null
}
// Chrome can suppress the first click immediately after a swipe.
function tapZoom(e) {
  if (!touch || e.touches.length) return
  const pt = e.changedTouches[0]
  const distance = Math.hypot(pt.clientX - touch.clientX, pt.clientY - touch.clientY)
  touch = null
  if (distance < 10 && e.cancelable) {
    e.preventDefault()
    zoom()
  }
}
function end(e) {
  if (!touch) return
  const dx = e.changedTouches[0].clientX - touch.clientX
  const dy = e.changedTouches[0].clientY - touch.clientY
  touch = null
  if (Math.abs(dx) > 48 && Math.abs(dx) > Math.abs(dy) * 1.5) move(dx < 0 ? 1 : -1)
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
  nextTick(() => viewer.value?.querySelector('.expand').focus({ preventScroll: true }))
}
function alignThumb() {
  const row = strip.value
  if (!row || zoomed.value) return
  const thumb = row.children[index.value]
  const offset = thumb.getBoundingClientRect().left - row.getBoundingClientRect().left
  if (offset < 0 || offset + thumb.offsetWidth > row.clientWidth)
    row.scrollLeft += offset - (row.clientWidth - thumb.offsetWidth) / 2
}
watch(index, alignThumb, { flush: 'post' })
onMounted(() => {
  window.addEventListener('keydown', onKey)
  if (index.value) alignThumb()
  enterShot(viewer.value, props.origin)
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
</script>
<template>
  <div class="gallery">
    <dialog ref="dialog" aria-label="查看大图" @close="close"></dialog>
    <Teleport :to="dialog || 'body'" :disabled="!zoomed">
      <div
        ref="viewer"
        class="gallery__main"
        :style="{ '--dir': direction }"
        @touchstart.passive="start"
        @touchend.passive="end"
        @touchcancel="touch = null"
      >
        <Transition name="swap">
          <button
            class="frame"
            :key="current.url"
            :aria-label="zoomed ? '退出大图' : images.length > 1 ? '查看下一张' : '放大截图'"
            @click="zoomed || images.length === 1 ? zoom() : move(1)"
          >
            <img
              v-if="!broken[current.url]"
              v-soft-load
              :src="current.url"
              :alt="title + ' 第 ' + (index + 1) + ' 张'"
              @error="broken[current.url] = true"
            />
            <span v-else>截图加载失败</span>
          </button>
        </Transition>
        <button v-if="broken[current.url]" class="retry" @click="broken[current.url] = false">重试</button>
        <button class="expand" @touchend.stop="tapZoom" :aria-label="zoomed ? '关闭大图' : '放大'" @click="zoom">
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
  transform: none;
}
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
  color: var(--att);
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
  .swap-leave-active {
    pointer-events: none;
  }
  .swap-enter-active,
  .swap-leave-active {
    transition:
      opacity 0.18s,
      transform 0.26s var(--ease);
  }
  .swap-enter-from {
    opacity: 0;
    transform: translateX(calc(5% * var(--dir))) scale(0.98);
  }
  .swap-leave-to {
    opacity: 0;
    transform: translateX(calc(-4% * var(--dir)));
  }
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
