<script setup>
defineProps({ tabs: Array, current: [Number,String], label: String })
defineEmits(['select'])
</script>
<template>
  <div class="modes" role="group" :aria-label="label"
    :style="{ '--count': tabs.length, '--at': tabs.findIndex(t => t.value === current) }">
    <button v-for="t in tabs" :key="t.value" type="button" :aria-pressed="current === t.value"
      @click="$emit('select', t.value)">{{ t.label }}</button>
  </div>
</template>
<style scoped>
.modes { display:grid; grid-template-columns:repeat(var(--count),1fr); position:relative; border:1px solid var(--line-2); }
.modes::before { content:''; position:absolute; inset:0 auto 0 0; width:calc(100% / var(--count)); background:var(--panel-3);
  box-shadow:inset 0 -2px var(--accent); transform:translateX(calc(var(--at) * 100%)); transition:transform .34s var(--ease); }
button { position:relative; min-height:42px; color:var(--dim); font-size:14px; padding:0 19px; transition:color .2s; }
button[aria-pressed=true],button:hover { color:var(--hi); }
@media(max-width:600px) { .modes { width:100%; } button { padding:0 5px; } }
</style>
