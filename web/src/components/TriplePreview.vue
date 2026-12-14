<script setup>
import TacticalFigure from './TacticalFigure.vue'

const props = defineProps({
  seed: { type: Number, default: 1 },
  mapCode: { type: String, default: '' },
  baseImage: { type: String, default: '' }
})

const shots = [
  { kind: 'station', label: '站位' },
  { kind: 'crosshair', label: '准星' },
  { kind: 'landing', label: '落点' }
]
</script>

<template>
  <div class="triple">
    <figure v-for="(s, i) in shots" :key="s.kind" class="shot">
      <div class="shot__fig">
        <TacticalFigure
          :kind="s.kind"
          :seed="seed + i"
          :code="mapCode"
          :base-image="i === 2 ? baseImage : ''"
          compact
        />
      </div>
      <figcaption class="shot__cap">
        <span class="mono">0{{ i + 1 }}</span>{{ s.label }}
      </figcaption>
    </figure>
  </div>
</template>

<style scoped>
.triple {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.shot {
  margin: 0;
  border: 1px solid var(--line);
  background: var(--panel);
}
.shot__fig {
  aspect-ratio: 8 / 5;
  overflow: hidden;
  border-bottom: 1px solid var(--line);
}
.shot__cap {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  font-size: 11px;
  color: var(--text);
}
.shot__cap .mono {
  font-size: 9px;
  color: var(--accent);
  letter-spacing: 0.1em;
}
@media (max-width: 700px) {
  .triple {
    grid-template-columns: 1fr;
  }
}
</style>
