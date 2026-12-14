<script setup>
defineProps({
  active: Boolean,
  tone: { type: String, default: 'default' },
  size: { type: String, default: 'md' }
})
</script>

<template>
  <button type="button" class="chip" :class="[`chip--${tone}`, `chip--${size}`, { 'is-active': active }]">
    <slot />
  </button>
</template>

<style scoped>
.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 11px;
  border: 1px solid var(--line);
  background: var(--panel);
  color: var(--text);
  font-size: 13.5px;
  border-radius: var(--r);
  transition: color 0.15s, background-color 0.15s, border-color 0.15s, transform 0.15s var(--ease);
  white-space: nowrap;
}
.chip:hover {
  border-color: var(--line-3);
  color: var(--hi);
  background: var(--panel-2);
}
.chip.is-active {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent-hi);
}
.chip--sm {
  height: 24px;
  padding: 0 8px;
  font-size: 12.5px;
}
.chip--attack.is-active {
  border-color: var(--attack);
  background: rgba(255, 122, 69, 0.12);
  color: var(--attack);
}
.chip--defense.is-active {
  border-color: var(--defense);
  background: rgba(90, 169, 201, 0.12);
  color: var(--defense);
}
.chip--quiet {
  background: transparent;
  border-color: transparent;
  color: var(--dim);
}
</style>
