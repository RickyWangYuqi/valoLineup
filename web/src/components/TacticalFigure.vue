<script setup>
import { computed } from 'vue'

const props = defineProps({
  kind: { type: String, default: 'landing' }, // station | crosshair | landing
  seed: { type: Number, default: 1 },
  code: { type: String, default: 'ASCENT' },
  baseImage: { type: String, default: '' },
  compact: Boolean
})

/**
 * 由 seed 派生的确定性几何。
 * 目的不是还原某张真实地图，而是让同一页上的多张示意图彼此可区分：
 * 布局取模 3、朝向取模 2、落点抖动 ±10px。
 */
const g = computed(() => {
  const n = props.seed
  return {
    layout: n % 3,
    flip: n % 2 === 0,
    dx: ((n * 13) % 22) - 11,
    dy: ((n * 7) % 16) - 8,
    tilt: ((n % 5) - 2) * 2.2,
    reach: 0.82 + ((n % 4) * 0.06)
  }
})

const uid = computed(() => `f-${props.kind}-${props.seed}`)

const L = computed(() => {
  const { layout, flip, dx, dy } = g.value
  const sx = flip ? 1 : -1
  if (layout === 0) {
    return {
      a: { x: 132 + dx * sx, y: 62 + dy, w: 96, h: 66, tag: 'A SITE' },
      b: { x: 268 + dx * sx, y: 148 + dy, w: 78, h: 52, tag: 'B SITE' },
      c: { x: 152 + dx * sx, y: 168 + dy, w: 58, h: 36, tag: 'CT' },
      spawn: { x: 120, y: 246 },
      corridor: [[108, 140], [246, 140], [246, 96]]
    }
  }
  if (layout === 1) {
    return {
      a: { x: 118 + dx * sx, y: 52 + dy, w: 104, h: 58, tag: 'A SITE' },
      b: { x: 262 + dx * sx, y: 52 + dy, w: 72, h: 58, tag: 'B SITE' },
      c: { x: 176 + dx * sx, y: 152 + dy, w: 92, h: 60, tag: 'MID' },
      spawn: { x: 300, y: 250 },
      corridor: [[150, 120], [150, 196], [300, 196]]
    }
  }
  return {
    a: { x: 118 + dx * sx, y: 96 + dy, w: 112, h: 74, tag: 'A SITE' },
    b: { x: 258 + dx * sx, y: 46 + dy, w: 70, h: 46, tag: 'B SITE' },
    c: { x: 246 + dx * sx, y: 150 + dy, w: 88, h: 46, tag: 'HEAVEN' },
    spawn: { x: 116, y: 250 },
    corridor: [[132, 200], [300, 200], [300, 130]]
  }
})

const impact = computed(() => ({
  x: L.value.a.x + L.value.a.w * 0.55,
  y: L.value.a.y + L.value.a.h * 0.5
}))

const arc = computed(() => {
  const s = L.value.spawn
  const i = impact.value
  const cx = (s.x + i.x) / 2 - 10
  const cy = Math.min(s.y, i.y) - 52 * g.value.reach
  return `M${s.x} ${s.y} Q${cx} ${cy} ${i.x} ${i.y}`
})
</script>

<template>
  <svg class="fig" :class="{ 'fig--compact': compact }" viewBox="0 0 480 300" role="img"
       :aria-label="kind === 'station' ? '站位示意' : kind === 'crosshair' ? '准星示意' : '落点示意'">
    <defs>
      <pattern :id="`${uid}-grid`" width="24" height="24" patternUnits="userSpaceOnUse">
        <path d="M24 0H0V24" fill="none" stroke="#fff" stroke-opacity="0.05" stroke-width="1" />
      </pattern>
      <radialGradient :id="`${uid}-vig`" cx="50%" cy="45%" r="74%">
        <stop offset="52%" stop-color="#000" stop-opacity="0" />
        <stop offset="100%" stop-color="#000" stop-opacity="0.58" />
      </radialGradient>
      <linearGradient :id="`${uid}-wall`" x1="0" y1="0" x2="0" y2="1">
        <stop offset="0" stop-color="#1b262c" />
        <stop offset="1" stop-color="#121a1e" />
      </linearGradient>
    </defs>

    <rect width="480" height="300" fill="#080c0e" />
    <rect width="480" height="300" :fill="`url(#${uid}-grid)`" />

    <!-- 站位：俯视块面 + 人位与朝向锥 -->
    <g v-if="kind === 'station'">
      <g :transform="`translate(240 152) rotate(${g.tilt})`">
        <rect x="-150" y="-96" width="300" height="192" fill="none" stroke="#2c3940" stroke-width="1" stroke-dasharray="3 5" vector-effect="non-scaling-stroke" />
        <rect x="-118" y="-72" width="92" height="60" :fill="`url(#${uid}-wall)`" stroke="#3a4952" stroke-width="1" vector-effect="non-scaling-stroke" />
        <rect x="26" y="-64" width="78" height="52" :fill="`url(#${uid}-wall)`" stroke="#3a4952" stroke-width="1" vector-effect="non-scaling-stroke" />
        <rect x="-70" y="24" width="64" height="42" fill="#162025" stroke="#33424a" stroke-width="1" vector-effect="non-scaling-stroke" />
        <rect x="44" y="18" width="40" height="34" fill="#162025" stroke="#33424a" stroke-width="1" vector-effect="non-scaling-stroke" transform="rotate(8 64 35)" />
        <path d="M-150 0h300M0 -96v192" stroke="#fff" stroke-opacity="0.035" />
        <circle cx="-104" cy="-42" r="2" fill="#5d6a72" />
        <rect x="-30" y="-24" width="20" height="15" fill="#1c272d" stroke="#3f4e57" stroke-width="1" vector-effect="non-scaling-stroke" transform="rotate(-12 -20 -16)" />
        <rect x="58" y="58" width="16" height="12" fill="#1c272d" stroke="#3f4e57" stroke-width="1" vector-effect="non-scaling-stroke" />
        <path d="M-26 -72v14M12 -72v14M-30 36h12M-30 58h12M98 -10h14M98 6h14"
              stroke="#48575f" stroke-width="1" vector-effect="non-scaling-stroke" />
        <g v-if="!compact" fill="#5f6d75" font-family="monospace" font-size="7.5" letter-spacing="1.2">
          <text x="-118" y="-80">A SITE</text>
          <text x="30" y="-72">BOX</text>
          <text x="48" y="30">CT</text>
        </g>
      </g>

      <g :transform="`translate(210 196)`">
        <path d="M0 0 L104 -38 A110 110 0 0 1 104 38 Z" fill="#ff4d12" fill-opacity="0.1" />
        <path d="M0 0 L104 -38" stroke="#ff4d12" stroke-opacity="0.45" stroke-width="1" vector-effect="non-scaling-stroke" />
        <path d="M0 0 L104 38" stroke="#ff4d12" stroke-opacity="0.45" stroke-width="1" vector-effect="non-scaling-stroke" />
        <circle r="8" fill="#ff4d12" fill-opacity="0.14" stroke="#ff4d12" stroke-opacity="0.5" stroke-width="1" vector-effect="non-scaling-stroke" />
        <circle r="2.8" fill="#ff4d12" />
        <path d="M0 -17v-6M0 17v6M-17 0h-6M17 0h6" stroke="#ff4d12" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      </g>

      <path d="M216 188 L300 156" stroke="#ff7a45" stroke-width="1" stroke-dasharray="3 4" stroke-opacity="0.5" vector-effect="non-scaling-stroke" />

      <g transform="translate(314 158)">
        <circle r="10" fill="none" stroke="#ff7a45" stroke-opacity="0.55" stroke-dasharray="2 3" stroke-width="1" vector-effect="non-scaling-stroke" />
        <path d="M-3.5 -3.5 3.5 3.5M3.5 -3.5-3.5 3.5" stroke="#ff7a45" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      </g>

      <g v-if="!compact" stroke="#48575f" stroke-width="1" vector-effect="non-scaling-stroke">
        <path d="M150 272h180M150 268v8M210 270v4M270 270v4M330 268v8" />
      </g>
      <text v-if="!compact" x="150" y="264" class="fig__ruler">0</text>
      <text v-if="!compact" x="312" y="264" class="fig__ruler">20m</text>

      <text v-if="!compact" x="18" y="30" class="fig__tag">站位 · POSITION</text>
    </g>

    <!-- 准星：墙面相接 + 准星刻度 -->
    <g v-else-if="kind === 'crosshair'">
      <polygon points="0,300 0,92 196,40 300,74 300,300" fill="#101a1f" stroke="#33424a" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      <polygon points="300,300 300,74 480,24 480,300" fill="#142026" stroke="#33424a" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      <path d="M0 92 L196 40 L300 74 L480 24" fill="none" stroke="#4a5a64" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      <path d="M0 162 L300 138 L480 104" stroke="#fff" stroke-opacity="0.05" />
      <rect x="206" y="46" width="26" height="18" fill="#1a252b" stroke="#3d4c55" stroke-width="1" vector-effect="non-scaling-stroke" />

      <g :transform="`translate(${232 + g.dx} ${146 + g.dy})`">
        <circle r="30" fill="#000" fill-opacity="0.14" />
        <path d="M-18 0h10M8 0h10M0 -18v10M0 8v10" stroke="#ff4d12" stroke-width="1.5" vector-effect="non-scaling-stroke" />
        <circle r="1.6" fill="#ff4d12" />
        <circle r="16" fill="none" stroke="#ff4d12" stroke-opacity="0.2" stroke-dasharray="1 4" />
      </g>

      <g stroke="#fff" stroke-opacity="0.18" stroke-width="1" vector-effect="non-scaling-stroke">
        <path v-for="i in 6" :key="i" :d="`M26 ${86 + i * 28}h${i % 2 ? 7 : 13}`" />
      </g>
      <text v-if="!compact" x="18" y="30" class="fig__tag">准星 · CROSSHAIR</text>
    </g>

    <!-- 落点：地图底图（可选）+ 抛物线 + 落点与覆盖半径 -->
    <g v-else>
      <template v-if="baseImage">
        <image
          :href="baseImage"
          x="0" y="0" width="480" height="300"
          preserveAspectRatio="xMidYMid slice"
          opacity="0.92"
        />
        <rect width="480" height="300" fill="#06090b" opacity="0.34" />
      </template>
      <template v-else>
        <rect x="86" y="42" width="308" height="216" fill="#0b1114" stroke="#2b3740" stroke-width="1" vector-effect="non-scaling-stroke" />
        <g :fill="`url(#${uid}-wall)`" stroke="#3a4952" stroke-width="1" vector-effect="non-scaling-stroke">
          <rect :x="L.a.x" :y="L.a.y" :width="L.a.w" :height="L.a.h" />
          <rect :x="L.b.x" :y="L.b.y" :width="L.b.w" :height="L.b.h" />
          <rect :x="L.c.x" :y="L.c.y" :width="L.c.w" :height="L.c.h" fill="#141d22" />
        </g>
        <path :d="`M${L.corridor.map((p) => p.join(' ')).map((p, i) => (i === 0 ? 'M' + p : 'L' + p)).join(' ')}`"
              fill="none" stroke="#2b3740" stroke-width="1" stroke-dasharray="2 5" vector-effect="non-scaling-stroke" />

        <g v-if="!compact" fill="#5f6d75" font-family="monospace" font-size="8.5" letter-spacing="1">
          <text :x="L.a.x + 4" :y="L.a.y - 6">{{ L.a.tag }}</text>
          <text :x="L.b.x + 4" :y="L.b.y - 6">{{ L.b.tag }}</text>
          <text :x="L.c.x + 4" :y="L.c.y - 6">{{ L.c.tag }}</text>
        </g>
      </template>

      <path :d="arc" fill="none" stroke="#ff4d12" stroke-width="1.3" stroke-dasharray="5 4"
            stroke-opacity="0.85" vector-effect="non-scaling-stroke" />
      <circle :cx="impact.x" :cy="impact.y" r="34" fill="#ff4d12" fill-opacity="0.07"
              stroke="#ff4d12" stroke-opacity="0.32" stroke-dasharray="2 4" stroke-width="1" vector-effect="non-scaling-stroke" />
      <circle :cx="impact.x" :cy="impact.y" r="18" fill="none" stroke="#ff4d12" stroke-opacity="0.22" stroke-width="1" vector-effect="non-scaling-stroke" />
      <g :transform="`translate(${impact.x} ${impact.y})`">
        <path d="M-8 -8 8 8M8 -8-8 8" stroke="#ff4d12" stroke-width="1.6" vector-effect="non-scaling-stroke" />
      </g>

      <circle :cx="L.spawn.x" :cy="L.spawn.y" r="4" fill="none" stroke="#ff7a45" stroke-width="1.2" vector-effect="non-scaling-stroke" />
      <circle :cx="L.spawn.x" :cy="L.spawn.y" r="1.4" fill="#ff7a45" />
      <text v-if="!compact" x="18" y="30" class="fig__tag">落点 · IMPACT</text>
    </g>

    <rect width="480" height="300" :fill="`url(#${uid}-vig)`" />
    <g stroke="#3b464e" stroke-width="1" fill="none" opacity="0.5" vector-effect="non-scaling-stroke">
      <path d="M8 22V8h14M458 8h14v14M8 278v14h14M472 278v14h-14" />
    </g>
  </svg>
</template>

<style scoped>
.fig {
  display: block;
  width: 100%;
  height: 100%;
  background: #080c0e;
}
.fig__tag {
  font-family: var(--mono);
  font-size: 6.5px;
  letter-spacing: 0.18em;
  fill: #7b8890;
}
.fig__meta {
  font-family: var(--mono);
  font-size: 5.5px;
  letter-spacing: 0.22em;
  fill: #4c5a63;
}
.fig__ruler {
  font-family: var(--mono);
  font-size: 5px;
  fill: #4c5a63;
}
.lb {
  font-family: var(--mono);
  font-size: 8px;
  letter-spacing: 1.4px;
  fill: #5f6d75;
}
</style>


