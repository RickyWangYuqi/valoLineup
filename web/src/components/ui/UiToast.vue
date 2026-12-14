<script setup>
import { toastState } from '@/composables/toast'
</script>

<template>
  <div class="toast-host" aria-live="polite">
    <transition-group name="toast">
      <div v-for="t in toastState.items" :key="t.id" class="toast" :class="`toast--${t.type}`">
        <span class="toast__bar" />
        <span class="toast__msg">{{ t.message }}</span>
      </div>
    </transition-group>
  </div>
</template>

<style scoped>
.toast-host {
  position: fixed;
  right: 18px;
  bottom: 18px;
  z-index: 90;
  display: flex;
  flex-direction: column;
  gap: 8px;
  pointer-events: none;
}
.toast {
  display: flex;
  align-items: stretch;
  min-width: 220px;
  max-width: 380px;
  background: var(--panel-3);
  border: 1px solid var(--line-2);
  box-shadow: var(--shadow-2);
  font-size: 14px;
  color: var(--hi);
}
.toast__bar {
  width: 2px;
  background: var(--accent);
}
.toast--error .toast__bar {
  background: var(--bad);
}
.toast--ok .toast__bar {
  background: var(--ok);
}
.toast__msg {
  padding: 10px 14px;
  line-height: 1.45;
}
.toast-enter-active {
  transition:
    opacity var(--dur-2) var(--ease),
    transform var(--dur-3) var(--ease-spring);
}
.toast-leave-active {
  transition:
    opacity var(--dur-2) var(--ease-in),
    transform var(--dur-2) var(--ease-in);
  position: absolute;
  right: 0;
}
.toast-move {
  transition: transform var(--dur-2) var(--ease);
}
.toast-enter-from {
  opacity: 0;
  transform: translateY(16px) scale(0.97);
}
.toast-leave-to {
  opacity: 0;
  transform: translateY(-6px) scale(0.98);
}
@media (max-width: 900px) {
  .toast-host {
    left: 12px;
    right: 12px;
    bottom: 72px;
  }
  .toast {
    min-width: 0;
    max-width: none;
  }
}
</style>
