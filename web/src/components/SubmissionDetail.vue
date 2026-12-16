<script setup>
import { computed, ref, watch } from 'vue'
import { storageUrl } from '@/api/live'
import ShotGallery from './ShotGallery.vue'
import UiButton from './ui/UiButton.vue'
import UiModal from './ui/UiModal.vue'

const props = defineProps({ item: Object, busy: Boolean })
const emit = defineEmits(['close'])
const statuses = { pending: '审核中', approved: '已通过', rejected: '已驳回' }
const images = computed(() => (props.item?.images || []).filter(img => img.objectKey)
  .map(img => ({ ...img, url: storageUrl(img.objectKey) })))
const current = ref('')
watch(() => props.item, () => { current.value = '' })
const original = computed(() => images.value.find(img => img.objectKey === current.value) || images.value[0])
</script>

<template>
  <UiModal detail :model-value="!!item" width="1060px" title="投稿详情" @update:model-value="!busy && emit('close')">
    <div v-if="item" class="submission-detail">
      <section class="shots" aria-label="投稿截图">
        <ShotGallery v-if="images.length" :key="item.id" :images="images" :title="item.title"
          @frame-change="current = $event" />
        <p v-else class="no-images">这条投稿没有截图。</p>
      </section>
      <section class="info">
        <div class="status">
          <span :class="item.status">{{ statuses[item.status] }}</span>
          <span class="mono">#{{ item.id }}</span>
        </div>
        <h2>{{ item.title }}</h2>
        <p class="byline">{{ item.author }} · {{ item.createdAt }}</p>
        <dl>
          <div><dt>地图</dt><dd>{{ item.mapName }}</dd></div>
          <div><dt>区域</dt><dd>{{ item.area }}</dd></div>
          <div><dt>阵营</dt><dd :class="item.side">{{ item.side === 'attack' ? '进攻' : '防守' }}</dd></div>
          <div><dt>英雄 / 技能</dt><dd>{{ item.agentName }} · {{ item.abilityName }}</dd></div>
          <div v-if="item.gameVersion"><dt>游戏版本</dt><dd>{{ item.gameVersion }}</dd></div>
        </dl>
        <p v-if="item.desc">{{ item.desc }}</p>
        <div v-if="item.reason" class="reason"><strong>驳回原因</strong><p>{{ item.reason }}</p></div>
        <a v-if="original" class="original" :href="original.url" target="_blank" rel="noopener">查看当前原图 ↗</a>
      </section>
    </div>
    <template #footer>
      <UiButton :disabled="busy" @click="emit('close')">关闭</UiButton>
      <slot name="actions" />
    </template>
  </UiModal>
</template>

<style scoped>
.submission-detail {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(255px, 1fr);
  align-items: start;
  gap: clamp(18px, 2vw, 32px);
}
.shots { min-width: 0; }
.shots :deep(.gallery__thumb) { width: clamp(72px, 8vw, 110px); }
.shots :deep(.gallery__thumbs) { padding-bottom: 5px; }
.no-images { display: grid; place-items: center; aspect-ratio: 16/9; color: var(--dim); background: var(--bg); }
.info { font-size: 14px; color: var(--text); overflow-wrap: anywhere; line-height: 1.6; }
.status { display: flex; align-items: center; justify-content: space-between; font-size: 13px; color: var(--dim); }
.status :first-child::before {
  content: ''; display: inline-block; width: 6px; height: 6px; vertical-align: middle;
  background: currentColor; border-radius: 50%; margin-right: 8px;
}
.pending { color: var(--warn); }
.approved { color: var(--ok); }
.rejected, .reason strong { color: var(--bad); }
.attack { color: var(--attack); }
.defense { color: var(--defense); }
h2 { margin: 10px 0 6px; font-size: clamp(20px, 2vw, 25px); line-height: 1.4; color: var(--hi); }
.byline { font-size: 13px; color: var(--dim); }
dl { display: grid; gap: 10px; margin: 18px 0; padding: 16px 0; border-block: 1px solid var(--line); }
dl div { display: grid; grid-template-columns: 80px minmax(0, 1fr); gap: 12px; }
dt { color: var(--dim); }
dd { margin: 0; text-align: right; }
.reason { margin: 14px 0; white-space: pre-wrap; }
.reason p { margin-top: 4px; }
.original { color: var(--accent-hi); }
.original:hover { text-decoration: underline; }
@media (max-width: 760px) {
  .submission-detail { grid-template-columns: minmax(0,1fr); }
  .info { display: contents; }
  .status, h2, .byline { order: -1; }
  h2, .byline { margin: -10px 0 0; }
  dl, .reason { margin: 0; }
  .shots :deep(.gallery__nav), .shots :deep(.expand) { width: 36px; height: 36px; }
  .shots :deep(.gallery__nav) { top: calc(50% - 18px); }
}
</style>
