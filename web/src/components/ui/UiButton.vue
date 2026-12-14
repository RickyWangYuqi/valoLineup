<script setup>
defineProps({
  variant: { type: String, default: 'line' },
  size: { type: String, default: 'md' },
  block: Boolean,
  disabled: Boolean,
  loading: Boolean,
  to: { type: [String, Object], default: null }
})
</script>

<template>
  <component
    :is="to ? 'router-link' : 'button'"
    :to="to || undefined"
    class="btn"
    :class="[`btn--${variant}`, `btn--${size}`, { 'btn--block': block, 'btn--loading': loading }]"
    :disabled="to ? undefined : disabled || loading"
    :aria-busy="loading || undefined"
  >
    <span v-if="loading" class="btn__spin" aria-hidden="true" />
    <slot />
  </component>
</template>

<style scoped>
.btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 1px solid var(--line-2);
  background: var(--panel-2);
  color: var(--text);
  font-family: var(--sans);
  font-size: 13.5px;
  letter-spacing: normal;
  font-weight: 600;
  padding: 0 14px;
  height: 39px;
  border-radius: var(--r);
  transition:
    background var(--dur-2) var(--ease),
    border-color var(--dur-2) var(--ease),
    color var(--dur-2) var(--ease),
    box-shadow var(--dur-2) var(--ease),
    transform var(--dur-1) var(--ease);

  white-space: nowrap;
}
.btn:hover:not(:disabled) {
  background: var(--panel-hover);
  border-color: var(--line-3);
  color: var(--hi);
}
.btn:active:not(:disabled) {
  transform: scale(0.975);
  transition-duration: var(--dur-1);
}
.btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.btn--primary {
  background: var(--accent);
  border-color: var(--accent);
  color: var(--accent-ink);
}
.btn--primary:hover:not(:disabled) {
  background: var(--accent-hi);
  border-color: var(--accent-hi);
  color: var(--accent-ink);
  box-shadow: var(--shadow-glow);
}

.btn--ghost {
  background: transparent;
  border-color: transparent;
  color: var(--dim);
}
.btn--ghost:hover:not(:disabled) {
  background: var(--panel-2);
  color: var(--hi);
}

.btn--danger {
  border-color: rgba(216, 87, 63, 0.5);
  color: var(--bad);
}

.btn--sm {
  height: 28px;
  padding: 0 10px;
  font-size: 12.5px;
}
.btn--lg {
  height: 42px;
  padding: 0 22px;
  font-size: 14.5px;
}
.btn--block {
  display: flex;
  width: 100%;
}

.btn__spin {
  width: 11px;
  height: 11px;
  border: 1px solid currentColor;
  border-right-color: transparent;
  border-radius: 50%;
  animation: spin 0.7s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
