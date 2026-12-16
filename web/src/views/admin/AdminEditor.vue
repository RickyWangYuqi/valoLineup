<script setup>
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'

const visible = defineModel({ type: Boolean, required: true })
const props = defineProps({
  title: String,
  mediaLabel: String,
  fieldsLabel: String,
  saveLabel: { type: String, default: '保存修改' },
  saving: Boolean,
  uploading: Boolean,
  invalid: Boolean
})
defineEmits(['save'])

function cancel() {
  if (!props.saving) visible.value = false
}
</script>

<template>
  <UiModal detail :model-value="visible" :title="title" width="1060px" @update:model-value="cancel">
    <div class="editor" :inert="saving">
      <section class="media">
        <header>
          <h3>{{ mediaLabel }}</h3>
          <slot name="counter" />
        </header>
        <slot name="media" />
      </section>
      <section>
        <header>
          <h3>{{ fieldsLabel }}</h3>
          <span><b>*</b> 必填</span>
        </header>
        <div class="fields"><slot /></div>
      </section>
    </div>
    <template #footer>
      <span v-if="uploading" class="progress" role="status">正在上传…</span>
      <UiButton :disabled="saving" @click="cancel">取消</UiButton>
      <UiButton variant="primary" :loading="saving" :disabled="uploading || invalid" @click="$emit('save')">
        {{ saveLabel }}
      </UiButton>
    </template>
  </UiModal>
</template>

<style scoped>
.editor {
  display: grid;
  grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr);
  gap: clamp(24px, 3vw, 38px);
  align-items: start;
  font-size: 14px;
  color: var(--text);
}
section { min-width: 0; }
header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  color: var(--dim);
  font-size: 13px;
}
h3 { color: var(--hi); font-size: 16px; font-weight: 600; }
.fields { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 14px; }
.fields :deep(.field) { min-width: 0; display: grid; gap: 7px; grid-template-columns: minmax(0,1fr); }
.fields :deep(.wide) { grid-column: 1/-1; }
.fields :deep(.field b), header b { color: var(--accent-hi); font-weight: 500; }
.fields :deep(.inp) {
  width: 100%;
  min-width: 0;
  min-height: 44px;
  font-size: 14px;
  color: var(--hi);
  background: var(--panel-2);
  border: 1px solid var(--line-3);
  border-radius: var(--r-md);
  transition: border-color .18s, background .18s;
}
.fields :deep(input.inp), .fields :deep(textarea.inp) { padding: 10px 12px; }
.fields :deep(.inp:focus) { outline: none; border-color: var(--accent); background: var(--panel); }
.fields :deep(select.inp) { text-overflow: ellipsis; }
.media :deep(.stage) {
  display: grid;
  place-items: center;
  position: relative;
  width: 100%;
  background: var(--bg);
  overflow: hidden;
  border-radius: var(--r-md);
}
.media :deep(.stage img) { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: contain; }
.media :deep(.controls) { display:flex; gap: 8px; align-items:center; flex-wrap:wrap; margin-top: 12px; }
.media :deep(.controls button) {
  min-height: 38px;
  padding: 0 10px;
  border: 1px solid var(--line-2);
  border-radius: var(--r-md);
  transition: color .18s, background .18s, border-color .18s;
}
.media :deep(.controls button:enabled:hover) { color: var(--accent-hi); border-color: currentColor; }
.media :deep(.controls .remove) { margin-left:auto; border-color: transparent; color: var(--dim); }
.media :deep(.controls .remove:enabled:hover) { color: var(--bad); }
.media :deep(button:disabled) { opacity: .45; cursor: default; }
.media :deep(.hint), .progress { color: var(--dim); font-size: 13px; line-height: 1.6; }
.media :deep(.hint) { margin-top: 10px; }
.progress { margin-right: auto; }
@media (prefers-reduced-motion: no-preference) {
  .media :deep(.stage img) { animation: preview-in .25s var(--ease); }
  @keyframes preview-in { from { opacity: .3; } }
}
@media (max-width: 800px) {
  .editor { grid-template-columns: minmax(0, 1fr); }
  .media { padding-bottom: 18px; border-bottom: 1px solid var(--line); }
  .fields { gap: 12px; }
  header { margin-bottom: 12px; }
}
/* Leave the pinned action row visible when a previous operation posts a toast. */
:global(body:has(.modal .editor) .toast-host) { bottom: max(116px, calc(4dvh + 82px)); }
@media (max-width: 370px) {
  .fields { grid-template-columns: minmax(0, 1fr); }
}
@media (max-width: 440px) {
  .editor { gap: 18px; }
  .fields { gap: 12px 10px; }
  .media { padding-bottom: 14px; }
  .media :deep(.controls) { gap: 5px; }
  .media :deep(.controls button) { padding: 0 8px; }
}
</style>
