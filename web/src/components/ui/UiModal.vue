<script setup>
import { ref, nextTick, watch, onBeforeUnmount } from 'vue'

const panel = ref(null)
let previousFocus
const props = defineProps({
  modelValue: Boolean,
  detail: Boolean,
  title: { type: String, default: '' },
  width: { type: String, default: '520px' }
})
const emit = defineEmits(['update:modelValue'])

function close() {
  emit('update:modelValue', false)
}
function onKey(e) {
  // The full-screen screenshot dialog owns Escape and Tab while it is open.
  if (panel.value?.querySelector('dialog[open]')) return
  if (e.key === 'Escape' && !e.defaultPrevented) close()
  if (e.key !== 'Tab' || !panel.value) return
  const controls = [
    ...panel.value.querySelectorAll(
      'button:enabled,input:enabled,select:enabled,textarea:enabled,a[href],[tabindex="0"]'
    )
  ].filter((e) => e.getClientRects().length)
  const first = controls[0],
    last = controls.at(-1)
  if (first && (e.shiftKey ? first : last) === document.activeElement) {
    e.preventDefault()
    ;(e.shiftKey ? last : first).focus()
  }
}
watch(
  () => props.modelValue,
  (v) => {
    document.body.style.overflow = v ? 'hidden' : ''
    if (v) {
      previousFocus = document.activeElement
      window.addEventListener('keydown', onKey)
      nextTick(() => panel.value?.querySelector('button')?.focus())
    } else {
      window.removeEventListener('keydown', onKey)
      previousFocus?.focus({ preventScroll: true })
    }
  }
)
onBeforeUnmount(() => {
  document.body.style.overflow = ''
  window.removeEventListener('keydown', onKey)
})
</script>

<template>
  <teleport to="body">
    <transition name="modal">
      <div v-if="modelValue" class="mask" :class="{ 'detail-mask': detail }" @click.self="close">
        <div
          class="modal panel" :class="{ corner: !detail }"
          :style="{ '--w': width }"
          ref="panel"
          :aria-label="title"
          role="dialog"
          aria-modal="true"
        >
          <header class="modal__head">
            <span class="modal__title">{{ title }}</span>
            <button class="modal__x" aria-label="关闭" @click="close">✕</button>
          </header>
          <div class="modal__body"><slot /></div>
          <footer v-if="$slots.footer" class="modal__foot"><slot name="footer" /></footer>
        </div>
      </div>
    </transition>
  </teleport>
</template>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  z-index: 80;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(3, 4, 5, 0.72);
  backdrop-filter: blur(4px);
  transition:
    backdrop-filter var(--dur-3) var(--ease),
    background var(--dur-3) var(--ease);
}
.modal {
  width: min(var(--w), 100%);
  max-height: 84vh;
  display: flex;
  flex-direction: column;
  background: var(--panel-2);
  box-shadow: var(--shadow-2);
}
.modal__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-bottom: 1px solid var(--line);
}
.modal__title {
  font-size: 13.5px;
  font-family: var(--mono);
  letter-spacing: 0.14em;
  text-transform: uppercase;
  color: var(--hi);
}
.modal__x {
  color: var(--dim);
  font-size: 13.5px;
  padding: 4px 6px;
  transition: color 0.16s;
}
.modal__x:hover {
  color: var(--hi);
}
.modal__body {
  padding: 18px 16px;
  overflow: auto;
}
.modal__foot {
  padding: 12px 16px;
  border-top: 1px solid var(--line);
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
.modal-enter-active,
.modal-leave-active {
  transition: opacity var(--dur-2) var(--ease);
}
.modal-enter-active .modal {
  transition:
    transform var(--dur-3) var(--ease-spring),
    opacity var(--dur-2) var(--ease);
}
.modal-leave-active .modal {
  transition:
    transform var(--dur-2) var(--ease-in),
    opacity var(--dur-2) var(--ease-in);
}
.modal-enter-from,
.modal-leave-to {
  opacity: 0;
}
.modal-enter-from .modal {
  transform: translateY(18px) scale(0.955);
}
.modal-leave-to .modal {
  transform: translateY(6px) scale(0.985);
}
.modal__body {
  overscroll-behavior: contain;
}
.detail-mask {
  grid-template-columns: minmax(0, 1fr);
  padding: clamp(10px, 3vw, 32px);
}
.detail-mask .modal {
  max-height: min(92dvh, calc(100dvh - 24px));
  background: var(--panel);
  border-radius: var(--r-md);
  overflow: hidden;
  min-width: 0;
}
.detail-mask .modal__head, .detail-mask .modal__foot {
  padding: 12px clamp(12px, 2vw, 24px);
}
.detail-mask .modal__title {
  font: 600 16px var(--sans);
  letter-spacing: normal;
}
.detail-mask .modal__x {
  width: 34px;
  height: 34px;
  font-size: 16px;
}
.detail-mask .modal__body {
  padding: clamp(14px, 2vw, 24px);
  overflow-x: hidden;
}
.detail-mask .modal__foot {
  flex-wrap: wrap;
  background: var(--panel-2);
}
.detail-mask.modal-enter-active .modal {
  transition: transform .26s var(--ease);
}
.detail-mask.modal-enter-from .modal, .detail-mask.modal-leave-to .modal {
  transform: translateY(8px);
}
@media (max-width: 400px) {
  .detail-mask .modal__foot :deep(.btn) { padding: 0 10px; }
}
</style>
