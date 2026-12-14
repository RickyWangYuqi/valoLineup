<script setup>
const props = defineProps({
  modelValue: { type: String, default: '' },
  options: { type: Array, default: () => [] }
})
const emit = defineEmits(['update:modelValue'])
</script>

<template>
  <div class="seg" role="tablist">
    <button
      v-for="o in options"
      :key="o.value"
      type="button"
      role="tab"
      class="seg__item"
      :class="{ 'is-active': modelValue === o.value }"
      :aria-selected="modelValue === o.value"
      @click="emit('update:modelValue', o.value)"
    >
      <span>{{ o.label }}</span>
      <span v-if="o.meta !== undefined" class="seg__meta mono">{{ o.meta }}</span>
    </button>
  </div>
</template>

<style scoped>
.seg {
  display: inline-flex;
  border: 1px solid var(--line);
  background: var(--panel-2);
  padding: 2px;
  gap: 2px;
  border-radius: var(--r);
}
.seg__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 28px;
  padding: 0 12px;
  font-size: 13.5px;
  color: var(--dim);
  border-radius: 1px;
  transition: background 0.18s var(--ease), color 0.18s;
}
.seg__item:hover {
  color: var(--text);
}
.seg__item.is-active {
  background: var(--panel-3);
  color: var(--hi);
  box-shadow: inset 0 -1px 0 var(--accent);
}
.seg__meta {
  font-size: 11.5px;
  color: var(--faint);
}
.seg__item.is-active .seg__meta {
  color: var(--accent);
}
</style>
