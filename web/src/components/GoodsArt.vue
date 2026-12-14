<script setup>
import { computed } from 'vue'
defineOptions({ inheritAttrs: false })
const props = defineProps({ goods: { type: Object, required: true }, maps: { type: Array, default: () => [] } })
const scenes = import.meta.glob('../assets/scenes/*.webp', { eager: true, import: 'default' })
const map = computed(() => props.maps.find((m) => props.goods.name.includes(m.nameCn)))
const scene = computed(() => scenes['../assets/scenes/' + map.value?.nameCn + '.webp'])
</script>
<template>
  <div
    class="art"
    :class="{ silver: goods.name.includes('银'), pack: goods.type === '点位包' }"
    role="img"
    :aria-label="goods.name + '示意图'"
  >
    <template v-if="goods.type === '点位包' && map?.image">
      <img v-if="scene" :src="scene" class="scene" alt="" />
      <img :src="map.image" class="model plan" alt="" />
    </template>
    <svg v-else class="model" viewBox="0 0 320 150" aria-hidden="true">
      <g v-if="goods.type === '徽章'" transform="translate(160 75)">
        <path
          d="M-57 -25L0 -59 57 -25 51 26 0 63 -51 26Z"
          fill="var(--bg)"
          stroke="currentColor"
          stroke-width="2"
        />
        <path d="M-51 -22 0 -52 51 -22 45 23 0 55 -45 23Z" fill="currentColor" />
        <path d="M0 -52 51 -22 45 23 0 55Z" fill="var(--bg)" opacity=".26" />
        <path d="M-51 -22 0 -52 51 -22 0 -8Z" fill="var(--paper)" opacity=".35" />
        <path d="M-33 -14 0 -35 33 -14 29 17 0 39 -29 17Z" fill="var(--panel)" />
        <path d="M-23 -9 -15 -14 0 8 15 -14 23 -9 0 25ZM0 -22 8 -13 0 -4 -8 -13Z" fill="currentColor" />
        <path d="M-80 -17 -58 -5 -55 12 -73 0ZM80 -17 58 -5 55 12 73 0Z" fill="currentColor" />
      </g>
      <g v-else-if="goods.type === '周边'" transform="matrix(.97 -.18 .42 .68 -26 54)">
        <rect
          x="45"
          y="29"
          width="230"
          height="102"
          rx="9"
          fill="var(--bg)"
          stroke="var(--line-3)"
          stroke-width="3"
        />
        <rect
          x="45"
          y="24"
          width="230"
          height="102"
          rx="9"
          fill="var(--panel-3)"
          stroke="var(--edge)"
          stroke-width="2"
        />
        <path d="M53 24H123L76 126H53Q45 126 45 118V32Q45 24 53 24Z M131 24H138L91 126H84Z" fill="var(--accent)" />
        <path d="M178 24 131 126M192 24 145 126M206 24 159 126M220 24 173 126" stroke="var(--edge)" fill="none" />
        <path
          d="M253 78 234 98 253 118 272 98Z M253 88 243 98 253 108 263 98Z"
          stroke="var(--att)"
          stroke-width="2"
          fill="none"
        />
      </g>
      <g v-else>
        <path d="M24 75 64 33H256L296 75 256 117H64Z" fill="var(--panel-2)" stroke="var(--edge)" />
        <path d="M42 75 72 44H248L278 75 248 106H72Z" fill="var(--cool)" stroke="var(--def)" stroke-width="2" />
        <path d="M56 74 76 54H87L67 74 87 95H76ZM264 74 244 54H233L253 74 233 95H244Z" fill="var(--def)" />
        <text x="160" y="84" fill="var(--hi)" text-anchor="middle" font-size="24" font-weight="700">
          {{ goods.name.split('·').at(-1).trim() }}
        </text>
        <path d="M160 18 174 33 160 48 146 33Z" fill="var(--panel)" stroke="var(--def)" stroke-width="2" />
        <path d="M160 25 167 33 160 41 153 33Z" fill="var(--def)" />
      </g>
    </svg>
  </div>
</template>
<style scoped>
.art {
  position: relative;
  display: grid;
  place-items: center;
  isolation: isolate;
  overflow: hidden;
  height: clamp(140px, 12vw, 190px);
  border-radius: var(--r-lg);
  color: var(--gold);
  background: var(--panel-2);
}
.art:before {
  position: absolute;
  content: '';
  inset: 0;
  background-image:
    linear-gradient(var(--grid) 1px, transparent 1px), linear-gradient(90deg, var(--grid) 1px, transparent 1px);
  background-size: 27px 27px;
  mask-image: linear-gradient(90deg, transparent, black, transparent);
  opacity: 0.67;
  z-index: -1;
}
.art.silver {
  color: var(--sub);
}
.model {
  position: absolute;
  height: 92%;
  width: 100%;
  object-fit: contain;
  filter: drop-shadow(0 7px 6px var(--shadow));
}
.scene {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  opacity: 0.52;
  transform: scale(1.35);
  filter: blur(2px);
  z-index: -2;
}
.plan {
  transform: perspective(620px) rotateX(30deg) rotateZ(-15deg);
  height: 96%;
  filter: drop-shadow(0 6px 0 var(--att)) drop-shadow(0 12px 8px var(--shadow));
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .model {
    transition:
      scale 0.32s var(--ease),
      translate 0.32s var(--ease);
  }
  .scene {
    transition: transform 0.48s var(--ease);
  }
  article:is(:hover, :focus-within) .model {
    scale: 1.06;
    translate: 0 -3px;
  }
  article:is(:hover, :focus-within) .scene {
    transform: scale(1.44);
  }
}
</style>
