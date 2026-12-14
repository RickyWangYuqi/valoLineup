<script setup>
defineProps({ name: String })
const paths = {
  arrow: 'M3 12h18M14 5l7 7-7 7',
  prev: 'm15 5-7 7 7 7',
  close: 'M5 5l14 14M5 19 19 5',
  expand: 'M3 9V3h6m6 0h6v6M3 15v6h6m6 0h6v-6',
  save: 'M5 3h14v18l-7-5-7 5Z'
}
</script>
<template>
  <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path :d="paths[name]" /></svg>
</template>
<style scoped>
.icon {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
  vertical-align: middle;
  flex: none;
}
.flip {
  transform: rotate(180deg);
}
</style>
