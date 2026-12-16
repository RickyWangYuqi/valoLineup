<script setup>
import UiButton from '@/components/ui/UiButton.vue'
defineProps({ page:Number, pages:Number, error:String, loading:Boolean, count:Number })
const emit = defineEmits(['load'])
function turn(page) {
  emit('load', page)
  window.scrollTo({ top:0, behavior:'instant' })
}
</script>
<template>
  <p v-if="error" class="ops-error" role="alert">{{ error }} <UiButton @click="emit('load', 1)">重新加载</UiButton></p>
  <p v-else-if="loading && !count" class="blank" role="status">正在读取…</p>
  <div v-else-if="!count" class="blank ops-appear" role="status"><slot name="empty" /></div>
  <template v-else>
    <div class="records" :aria-busy="loading" :inert="loading"><slot /></div>
    <nav v-if="pages > 1" class="tools" aria-label="列表翻页">
      <UiButton :disabled="loading || page === 1" @click="turn(page - 1)">上一页</UiButton>
      <span class="mono">{{ page }} / {{ pages }}</span>
      <UiButton :disabled="loading || page === pages" @click="turn(page + 1)">下一页</UiButton>
    </nav>
  </template>
</template>
<style scoped>
nav { justify-content:flex-end; color:var(--dim); }
</style>
