<script setup>
import { computed, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import UiChoice from './ui/UiChoice.vue'

const open = ref(false)

const props = defineProps({
  maps: { type: Array, default: () => [] },
  agents: { type: Array, default: () => [] },
  abilities: { type: Array, default: () => [] },
  mapId: { type: String, default: '' },
  side: { type: String, default: '' },
  agentId: { type: String, default: '' },
  abilityId: { type: String, default: '' },
  total: { type: Number, default: 0 }
})
const emit = defineEmits(['update:mapId', 'update:side', 'update:agentId', 'update:abilityId', 'reset'])

const hasFilter = computed(() => Boolean(props.mapId || props.side || props.agentId || props.abilityId))

const mapOptions = computed(() => [
  { value: '', label: '全部地图' },
  ...props.maps.map((map) => ({ value: String(map.id), label: map.nameCn, count: map.lineupCount }))
])
function selectMap(id) {
  if (id === props.mapId) return
  emit('update:mapId', id)
  emit('update:agentId', '')
  emit('update:abilityId', '')
}

const agentList = ref(null)
const blocks = ref(null)
let savedScroll = history.state?.agentScroll
const savedPanel = history.state?.filterScroll
onBeforeRouteLeave((to) => {
  if (to.name !== 'lineup') return
  history.replaceState(
    { ...history.state, agentScroll: agentList.value.scrollTop, filterScroll: blocks.value.scrollTop },
    ''
  )
})
// Restoring a detail should also restore the independently scrolled list of agents.
watch(
  () => [props.agents, props.abilities, props.agentId],
  () => {
    const list = agentList.value
    if (!list || !props.agents.length || (props.agentId && !props.abilities.length)) return
    if (savedScroll != null) {
      list.scrollTop = savedScroll
      blocks.value.scrollTop = savedPanel || 0
      savedScroll = null
      return
    }
    const selected = list.querySelector('[aria-pressed="true"]')
    if (!selected || list.scrollHeight <= list.clientHeight) return
    const top = selected.offsetTop
    if (top < list.scrollTop) list.scrollTop = top
    else if (top + selected.offsetHeight > list.scrollTop + list.clientHeight)
      list.scrollTop = top + selected.offsetHeight - list.clientHeight
  },
  { flush: 'post' }
)
function setSide(v) {
  emit('update:side', props.side === v ? '' : v)
}
function pickAgent(id) {
  const key = String(id)
  emit('update:agentId', String(props.agentId) === key ? '' : key)
  emit('update:abilityId', '')
}
function pickAbility(id) {
  const key = String(id)
  emit('update:abilityId', String(props.abilityId) === key ? '' : key)
}
</script>

<template>
  <aside class="rail" :class="{ 'is-open': open }">
    <div class="rail__head">
      <button class="rail__toggle" :aria-expanded="open" @click="open = !open">
        {{ open ? '收起筛选' : '筛选' }}
      </button>
      <button v-if="hasFilter" class="rail__reset" @click="emit('reset')">清空筛选</button>
    </div>
    <div ref="blocks" class="blocks">
      <label for="filter-map">地图</label>
      <UiChoice
        id="filter-map"
        class="map-picker"
        label="地图"
        list-id="filter-maps"
        :model-value="mapId"
        :choices="mapOptions"
        @update:model-value="selectMap"
      />
      <fieldset>
        <legend>阵营</legend>
        <div class="sides">
          <button
            v-for="v in ['attack', 'defense']"
            :key="v"
            class="opt opt--half"
            :class="v"
            :aria-pressed="side === v"
            @click="setSide(v)"
          >
            {{ v === 'attack' ? '进攻' : '防守' }}
          </button>
        </div>
      </fieldset>
      <div class="agent-filter" role="group" aria-labelledby="agent-label">
        <div id="agent-label">英雄</div>
        <div ref="agentList" class="agents" :class="{ 'content-in': agents.length }">
          <button
            v-for="a in agents"
            :key="a.id"
            class="opt opt--mini"
            :aria-pressed="String(a.id) === agentId"
            @click="pickAgent(a.id)"
          >
            <img
              v-if="a.avatarUrl"
              class="opt__av"
              :src="a.avatarUrl"
              alt=""
              @error="$event.target.style.display = 'none'"
            />{{ a.nameCn }}
          </button>
        </div>
      </div>
      <fieldset v-if="agentId">
        <legend>技能</legend>
        <div class="skills">
          <button
            v-for="ab in abilities"
            :key="ab.id"
            class="opt opt--mini"
            :aria-pressed="String(ab.id) === abilityId"
            @click="pickAbility(ab.id)"
          >
            <b>{{ ab.keyBind }}</b
            >{{ ab.nameCn }}
          </button>
        </div>
      </fieldset>
    </div>
  </aside>
</template>
<style scoped>
aside {
  padding-right: 22px;
  border-right: 1px solid var(--line);
  min-width: 0;
}
.map-picker {
  margin-top: 12px;
  z-index: 2;
}
.sides button {
  flex: 1;
}
.sides button.attack[aria-pressed='true'],
.agents [aria-pressed='true'],
.skills [aria-pressed='true'] {
  color: var(--att);
  background: var(--warm);
  border-color: var(--att);
}
.sides button.defense[aria-pressed='true'] {
  color: var(--def);
  border-color: var(--def);
  background: var(--cool);
}
.agents,
.skills {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
}
.agents button,
.skills button {
  min-height: 38px;
  display: flex;
  align-items: center;
  padding: 4px;
  gap: 7px;
  color: var(--sub);
  font-size: 14px;
  border-radius: 3px;
  border: 1px solid var(--clear);
}
.agents img {
  width: 29px;
}
.skills {
  grid-template-columns: 1fr;
}
.skills b {
  font: 15px var(--mono);
  width: 28px;
}

fieldset,
legend {
  margin: 0;
  padding: 0;
  border: none;
  min-width: 0;
}
fieldset,
.agent-filter {
  margin-top: 20px;
}
legend,
#agent-label {
  margin-bottom: 10px;
}
.sides {
  display: flex;
  gap: 6px;
}
.sides button,
.rail__toggle {
  border: 1px solid var(--edge);
  padding: 8px;
  border-radius: var(--r-md);
}
.sides .attack[aria-pressed='true'],
.sides .defense[aria-pressed='true'],
.opt[aria-pressed='true'] {
  box-shadow: inset 3px 0 currentColor;
}
.rail__head {
  display: none;
}
@media (min-width: 901px) {
  aside {
    position: sticky;
    top: var(--filter-top);
    align-self: start;
    z-index: 2;
    padding-right: 12px;
  }
  .blocks {
    max-height: var(--filter-height);
    display: flex;
    flex-direction: column;
  }
  .blocks > :not(.agent-filter) {
    flex-shrink: 0;
    margin-right: 10px;
  }
  .agent-filter {
    display: flex;
    flex-direction: column;
    min-height: 0;
  }
  .agents {
    position: relative;
    min-height: 0;
    overflow-y: auto;
    overflow-anchor: none;
    scrollbar-gutter: stable;
  }
  .blocks:has(.map-picker select[aria-expanded='true']) .agents {
    scrollbar-color: transparent transparent;
  }
  .agents button:focus-visible {
    outline-offset: -2px;
  }
}
@media (min-width: 901px) and (max-height: 640px) {
  .blocks {
    overflow-y: auto;
  }
  .agent-filter {
    flex-shrink: 0;
  }
  .agents {
    overflow: visible;
  }
}
@media (hover: hover) {
  .opt:not([aria-pressed='true']):hover {
    background: var(--hover);
    color: var(--hi);
  }
}
@media (prefers-reduced-motion: no-preference) {
  .opt {
    transition:
      background-color 0.15s,
      box-shadow 0.2s,
      transform 0.15s var(--ease);
  }
  .opt img {
    transition: transform 0.24s var(--ease);
  }
  .opt[aria-pressed='true'] img {
    transform: translateY(-2px) scale(1.14);
  }
  .skills,
  .is-open .blocks {
    animation: rise 0.22s var(--ease);
  }
}
@media (max-width: 900px) {
  aside {
    border: none;
    padding: 0 0 16px;
  }
  .rail__head {
    display: flex;
    align-items: center;
    gap: 16px;
  }
  .rail__toggle {
    padding: 6px 18px;
  }
  .rail__reset {
    color: var(--dim);
  }
  .blocks {
    display: none;
    margin-top: 16px;
  }
  .is-open .blocks {
    display: block;
  }
  .agents,
  .skills {
    grid-template-columns: repeat(auto-fit, minmax(100px, 1fr));
  }
}
</style>
