<script setup>
defineProps({
  title: { type: String, default: '暂无内容' },
  hint: { type: String, default: '' },
  code: { type: String, default: 'NO DATA' }
})
</script>

<template>
  <div class="empty content-in">
    <h3 class="empty__title">{{ title }}</h3>
    <p v-if="hint" class="empty__hint">{{ hint }}</p>
    <div v-if="$slots.default" class="empty__action"><slot /></div>
  </div>
</template>

<style scoped>
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 56px 20px;
  border: 1px dashed var(--line-2);
  background: repeating-linear-gradient(135deg, transparent 0 10px, rgba(255, 255, 255, 0.012) 10px 20px);
}
.empty__mark {
  position: relative;
  width: 34px;
  height: 34px;
  margin-bottom: 16px;
}
.empty__mark span {
  position: absolute;
  inset: 0;
  border: 1px solid var(--line-3);
}
.empty__mark span:last-child {
  inset: 9px;
  border-color: var(--faint);
}
.empty__code {
  margin-bottom: 8px;
  color: var(--faint);
}
.empty__title {
  font-size: 16px;
  font-weight: 500;
  color: var(--hi);
  letter-spacing: 0.02em;
}
.empty__hint {
  margin-top: 6px;
  max-width: 420px;
  font-size: 14px;
  color: var(--dim);
  line-height: 1.6;
}
.empty__action {
  margin-top: 18px;
}
</style>
