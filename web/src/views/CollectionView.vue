<script setup>
import { computed, onMounted, ref } from 'vue'
import { storageUrl, getCollections, createGroup, removeFromCollection, listLineups } from '@/api/live'
import { rememberShot } from '@/composables/shotTransition'
import { loadMessage } from '@/composables/useCatalog'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiModal from '@/components/ui/UiModal.vue'
import { toast, toastError } from '@/composables/toast'

const groups = ref([])
const items = ref([])
const failure = ref('')
const broken = ref({})
const activeGroup = ref('all')
const loading = ref(true)
const modal = ref(false)
const name = ref('')

const shown = computed(() =>
  activeGroup.value === 'all' ? items.value : items.value.filter((i) => i.groupId === activeGroup.value)
)

function selectGroup(id) {
  activeGroup.value = id
  history.replaceState({ ...history.state, collectionGroup: id }, '')
}

const activeName = computed(() => groups.value.find((g) => g.id === activeGroup.value)?.name || '全部')

async function load() {
  loading.value = true
  try {
    failure.value = ''
    const c = await getCollections()
    groups.value = c.groups
    const saved = history.state?.collectionGroup
    activeGroup.value = c.groups.some((g) => g.id === saved) ? saved : 'all'
    items.value = c.items
    // Only fall back to the public catalog when the batch summaries are unavailable.
    if (c.items.some((item) => !item.lineup)) {
      const page = await listLineups({ size: 50 }).catch(() => null)
      const byId = new Map(page?.list.map((l) => [l.id, l]))
      items.value = c.items.map((item) => ({ ...item, lineup: item.lineup || byId.get(item.lineupId) }))
    }
  } catch (e) {
    failure.value = loadMessage(e)
  } finally {
    loading.value = false
    requestAnimationFrame(() => window.dispatchEvent(new Event('collections-ready')))
  }
}

async function remove(item) {
  try {
    await removeFromCollection(item.id)
    const c = await getCollections()
    groups.value = c.groups
    items.value = c.items
    toast('已移出点位夹')
  } catch (e) {
    toastError(e.message)
  }
}

async function addGroup() {
  if (!name.value.trim()) return
  try {
    const g = await createGroup(name.value.trim())
    const c = await getCollections()
    groups.value = c.groups
    items.value = c.items
    selectGroup(g.id)
    modal.value = false
    name.value = ''
    toast('分组已创建', 'ok')
  } catch (e) {
    toastError(e.message)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="crumb mono">
      <router-link to="/">首页</router-link><span>/</span><span class="on">点位夹</span>
    </div>

    <header class="head">
      <div>
        <h1 class="head__title">我的点位夹</h1>
        <p class="head__sub">
          <span class="mono">{{ items.length }}</span> 条已收藏
        </p>
      </div>
      <UiButton @click="modal = true">+ 新建分组</UiButton>
    </header>

    <nav class="groups" :class="{ 'content-in': groups.length }">
      <button
        v-for="g in groups"
        :key="g.id"
        class="g"
        :class="{ on: activeGroup === g.id }"
        @click="selectGroup(g.id)"
      >
        <span>{{ g.name }}</span>
        <span class="g__n mono">{{ g.count }}</span>
      </button>
    </nav>

    <div v-if="loading" class="grid wait-in">
      <div v-for="i in 4" :key="i" class="skel" />
    </div>

    <UiEmpty v-else-if="failure" title="点位夹加载失败" :hint="failure">
      <UiButton @click="load">重新加载</UiButton>
    </UiEmpty>
    <template v-else>
      <div v-if="shown.length" class="grid">
        <article v-for="(it, i) in shown" :key="it.id" class="cell panel corner" :style="{ '--i': i }">
          <router-link
            :to="`/lineups/${it.lineupId}`"
            class="cell__link"
            @click.capture="rememberShot($event, it.lineupId)"
          >
            <div class="cell__thumb card__thumb">
              <img
                v-if="it.lineup?.coverKey && !broken[it.id]"
                v-soft-load
                :src="storageUrl(it.lineup.coverKey)"
                alt=""
                class="capture card__img"
                :loading="i < 8 ? 'eager' : 'lazy'"
                @error="broken[it.id] = true"
              />
              <span v-else class="unavailable">截图暂不可用</span>
              <span v-if="it.lineup" class="cell__side" :class="`is-${it.lineup.side}`">
                {{ it.lineup.side === 'attack' ? '进攻' : '防守' }}
              </span>
            </div>
            <div class="cell__body">
              <h3 class="cell__t">{{ it.lineup?.title || '点位 ' + it.lineupId }}</h3>
              <p v-if="it.lineup" class="cell__m">
                {{ it.lineup.mapName }} · {{ it.lineup.agentName }}
                <span class="mono key">{{ it.lineup.abilityKey }}</span
                >{{ it.lineup.abilityName }}
              </p>
            </div>
          </router-link>
          <button class="cell__rm mono" title="取消收藏" @click="remove(it)">移除</button>
        </article>
      </div>

      <UiEmpty
        v-else
        code="EMPTY SET"
        :title="`「${activeName}」还是空的`"
        hint="打开点位详情，选择收藏并指定分组。"
      >
        <UiButton variant="primary" to="/lineups">去点位库</UiButton>
      </UiEmpty>
    </template>

    <UiModal v-model="modal" title="新建分组">
      <p class="m__hint">按用途命名，例如「进攻烟」「防守箭」「B 点残局」。</p>
      <input v-model="name" class="m__input" placeholder="分组名称" @keyup.enter="addGroup" />
      <template #footer>
        <UiButton @click="modal = false">取消</UiButton>
        <UiButton variant="primary" @click="addGroup">创建</UiButton>
      </template>
    </UiModal>
  </div>
</template>

<style scoped>
.crumb {
  display: flex;
  gap: 8px;
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: var(--faint);
  padding-bottom: 14px;
}
.crumb .on {
  color: var(--text);
}

.head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
}
.head__title {
  font-size: 28px;
  font-weight: 600;
  color: var(--hi);
}
.head__sub {
  margin-top: 6px;
  font-size: 13.5px;
  color: var(--dim);
}
.head__sub .mono {
  color: var(--accent);
}

.groups {
  display: flex;
  min-height: 38px;
  gap: 4px;
  flex-wrap: wrap;
  margin: 16px 0 18px;
}
.g {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 12px;
  border: 1px solid var(--line);
  background: var(--panel);
  font-size: 13.5px;
  color: var(--dim);
  transition:
    color 0.15s,
    background-color 0.15s,
    border-color 0.15s,
    transform 0.15s var(--ease);
}
.g:hover {
  color: var(--text);
  border-color: var(--line-2);
}
.g.on {
  border-color: var(--accent);
  color: var(--accent-hi);
  background: var(--accent-soft);
}
.g__n {
  font-size: 11.5px;
  color: var(--faint);
}
.g.on .g__n {
  color: currentColor;
  opacity: 0.7;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  gap: 12px;
}
.cell {
  position: relative;
  overflow: hidden;
  background: var(--panel);
  animation: rise 0.4s var(--ease) both;
  animation-delay: calc(min(var(--i), 5) * 40ms);
  transition:
    border-color 0.2s,
    transform 0.28s var(--ease);
}
.cell:hover {
  border-color: var(--line-3);
  transform: translateY(-2px);
}
.cell__link {
  display: block;
}
.cell__thumb {
  position: relative;
  aspect-ratio: 16 / 9;
  border-bottom: 1px solid var(--line);
  overflow: hidden;
}
.cell__side {
  position: absolute;
  top: 8px;
  left: 8px;
  font-family: var(--mono);
  font-size: 10.5px;
  letter-spacing: 0.14em;
  padding: 2px 6px;
  background: rgba(6, 9, 10, 0.82);
  border: 1px solid currentColor;
}
.is-attack {
  color: var(--attack);
}
.is-defense {
  color: var(--defense);
}
.cell__body {
  padding: 11px 12px 13px;
}
.cell__t {
  font-size: 14.5px;
  color: var(--text);
  font-weight: 500;
}
.cell__m {
  margin-top: 5px;
  font-size: 13px;
  color: var(--dim);
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.key {
  display: inline-grid;
  place-items: center;
  min-width: 15px;
  height: 15px;
  padding: 0 3px;
  font-size: 10.5px;
  border: 1px solid var(--line-2);
  color: var(--accent);
}
.cell__rm {
  position: absolute;
  top: 8px;
  right: 8px;
  font-size: 10.5px;
  letter-spacing: 0.12em;
  padding: 2px 6px;
  color: var(--dim);
  background: rgba(6, 9, 10, 0.82);
  border: 1px solid var(--line-2);
  opacity: 0;
  transition:
    color 0.18s,
    background-color 0.18s,
    border-color 0.18s,
    transform 0.18s var(--ease);
}
.cell:hover .cell__rm,
.cell:focus-within .cell__rm {
  opacity: 1;
}
.cell__rm:hover {
  color: var(--bad);
  border-color: var(--bad);
}

.skel {
  height: 210px;
  border: 1px solid var(--line);
  background: linear-gradient(100deg, var(--panel), var(--panel-2), var(--panel));
  background-size: 220% 100%;
  animation: shimmer 1.4s linear infinite;
}
@keyframes shimmer {
  to {
    background-position: -220% 0;
  }
}

.m__hint {
  font-size: 13.5px;
  color: var(--dim);
  margin-bottom: 12px;
}
.m__input {
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line);
  background: var(--panel);
  font-size: 14.5px;
  outline: none;
}
.m__input:focus {
  border-color: var(--line-3);
}

@media (max-width: 700px) {
  .head {
    flex-direction: column;
    align-items: flex-start;
  }
  .head__title {
    font-size: 24px;
  }
}
.unavailable {
  display: grid;
  height: 100%;
  place-items: center;
  color: var(--sub);
}
@media (hover: none) {
  .cell__rm {
    opacity: 1;
    min-height: 36px;
    padding-inline: 10px;
  }
}
.capture {
  width: 100%;
  aspect-ratio: 16/9;
  object-fit: cover;
}
</style>
