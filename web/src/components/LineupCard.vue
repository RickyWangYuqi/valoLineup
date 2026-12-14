<script setup>
import { rememberShot } from '@/composables/shotTransition'
import { ref } from 'vue'
import TacticalFigure from './TacticalFigure.vue'
import { storageUrl } from '@/api/live'
import { useAvatars } from '@/composables/useCatalog'

defineProps({ lineup: { type: Object, required: true }, index: { type: Number, default: 0 } })
const avatars = useAvatars()
const broken = ref(false)
</script>
<template>
  <router-link
    :to="'/lineups/' + lineup.id"
    class="card"
    @click.capture="rememberShot($event, lineup.id)"
    :title="lineup.title"
  >
    <div class="cover card__thumb">
      <img
        v-if="lineup.coverKey && !broken"
        v-soft-load
        class="card__img"
        :src="storageUrl(lineup.coverKey)"
        alt=""
        :loading="index < 6 ? 'eager' : 'lazy'"
        @error="broken = true"
      />
      <span v-else-if="broken" class="unavailable">截图暂不可用</span>
      <TacticalFigure
        v-else
        kind="landing"
        :seed="lineup.seed"
        :code="lineup.mapCode"
        :base-image="lineup.mapImage || ''"
        compact
      />
      <span :class="lineup.side">{{ lineup.side === 'attack' ? '进攻' : '防守' }}</span>
      <span v-if="lineup.stale" class="warn">待复核</span>
    </div>
    <div class="summary">
      <h3 class="card__title">{{ lineup.title }}</h3>
      <div class="where">
        {{ lineup.mapName }}<span v-if="lineup.area">{{ lineup.area }}</span
        ><small v-if="lineup.collections">{{ lineup.collections }} 收藏</small>
      </div>
      <div class="agent">
        <img
          v-if="avatars[lineup.agentId]"
          :src="avatars[lineup.agentId]"
          alt=""
          @error="$event.target.hidden = true"
        />{{ lineup.agentName }} <kbd v-if="lineup.abilityKey">{{ lineup.abilityKey }}</kbd
        >{{ lineup.abilityName }}
        <span
          class="difficulty"
          :aria-label="'难度 ' + lineup.difficulty + ' 级'"
          :title="'难度 ' + lineup.difficulty + ' 级'"
          ><i v-for="i in 3" :key="i" :class="{ lit: i <= lineup.difficulty }"></i
        ></span>
      </div>
    </div>
  </router-link>
</template>
<style scoped>
.card {
  display: block;
  min-width: 0;
}
.cover {
  aspect-ratio: 16/9;
  background: var(--panel);
  border-radius: 4px;
  overflow: hidden;
  position: relative;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover:after {
  position: absolute;
  content: '';
  inset: 0;
  border: 1px solid var(--grid);
  border-radius: inherit;
}
.cover span {
  position: absolute;
  left: 9px;
  top: 9px;
  background: var(--shade);
  padding: 3px 8px;
  font-size: 13px;
  border-radius: 2px;
  font-weight: 600;
}
.cover .warn {
  left: 62px;
}
.attack,
.warn {
  color: var(--att);
}
.summary {
  padding: 12px 1px 0;
}
.summary h3 {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color 0.12s;
}
.where {
  color: var(--muted);
  font-size: 13px;
  margin-top: 4px;
  gap: 10px;
}
.where span {
  border-left: 1px solid var(--edge);
  padding-left: 10px;
  line-height: 1.1;
}
.agent,
.ability {
  gap: 8px;
  font-size: 14px;
  color: var(--sub);
}
.agent {
  margin-top: 11px;
}
.agent img {
  width: 29px;
  height: 29px;
  background: var(--hover);
  border-radius: 50%;
}
kbd {
  font: 600 13px var(--mono);
  border: 1px solid var(--edge);
  border-radius: 3px;
  padding: 2px 5px;
  color: var(--paper);
}
.difficulty {
  display: flex;
  gap: 3px;
  margin-left: auto;
  transform: skew(-16deg);
}
.difficulty i {
  width: 4px;
  height: 12px;
  background: var(--edge);
}
.difficulty .lit {
  background: var(--gold);
}

.where,
.agent {
  display: flex;
  align-items: center;
}
.where small {
  font-size: 12px;
  margin-left: auto;
}
.cover .unavailable {
  inset: 0;
  display: grid;
  place-items: center;
  color: var(--sub);
}
.card {
  transition: transform 0.26s var(--ease);
}
.card__img {
  transition: transform 0.42s var(--ease);
}
.card .cover:after {
  transition: border-color 0.18s;
}
.card .agent img[hidden] {
  display: none;
}
@media (hover: hover) {
  .card:hover .cover:after,
  .card:focus-visible .cover:after {
    border-color: var(--accent);
  }
  .card:hover h3 {
    color: var(--att);
  }
}
@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .card:hover .card__img {
    transform: scale(1.045);
  }
  .card:active {
    transform: scale(0.982);
  }
}
</style>
