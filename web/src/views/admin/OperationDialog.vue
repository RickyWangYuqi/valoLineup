<script setup>
import { computed, ref, onMounted } from 'vue'
import UiModal from '@/components/ui/UiModal.vue'
import UiButton from '@/components/ui/UiButton.vue'
const props = defineProps({ action: String, subject: Object, busy: Boolean, error: String })
const emit = defineEmits(['close', 'apply'])
const shown = ref(false)
onMounted(() => { shown.value = true })
const value = ref('')
const promote = computed(() => props.action === 'promote')
const stock = computed(() => props.action === 'stock')
const title = computed(() => promote.value ? '授予管理员权限' : stock.value ? '补充库存' : '补发积分')
const max = computed(() => stock.value ? 10000 : 1000)
const before = computed(() => stock.value ? props.subject.stock : props.subject.balance)
const unit = computed(() => stock.value ? '件' : '分')
const valid = computed(() => promote.value
  ? value.value === String(props.subject.id)
  : /^[1-9]\d*$/.test(value.value) && Number(value.value) <= max.value)
function apply() {
  if (valid.value && !props.busy && !props.error) emit('apply', Number(value.value))
}
</script>
<template>
  <UiModal :model-value="shown" :title="title" width="440px" @update:model-value="!busy && emit('close')">
    <div class="confirm-ops">
      <strong>{{ subject.name || subject.nickname }} <small class="mono">#{{ subject.id }}</small></strong>
      <p v-if="promote">授权后，该用户重新登录即可审核投稿、管理点位、补货、补分和授权其他用户。后台暂不支持撤销授权。</p>
      <p v-else>当前{{ stock ? '库存' : '余额' }} {{ before }} {{ unit }}，确认后将{{ stock ? '增加库存' : '写入积分流水' }}。</p>
      <label>
        {{ promote ? '再次输入上方用户编号以确认授权' : stock ? '补货数量' : '补发积分' }}
        <input v-model.trim="value" :disabled="busy || !!error" inputmode="numeric" autocomplete="off"
          :placeholder="promote ? '输入用户编号' : '输入 1 到 ' + max + ' 的整数'" />
      </label>
      <p v-if="error" role="alert">{{ error }}</p>
      <p v-else-if="value && !valid" role="alert">{{ promote ? '用户编号不匹配' : '请输入 1 到 ' + max + ' 的整数' }}</p>
      <p v-else-if="valid && !promote" class="after" aria-live="polite">确认后为 <b>{{ before + Number(value) }}</b> {{ unit }}</p>
    </div>
    <template #footer>
      <UiButton :disabled="busy" @click="emit('close')">{{ error ? '关闭并核对' : '取消' }}</UiButton>
      <UiButton variant="primary" :loading="busy" :disabled="!valid || !!error" @click="apply">{{ promote ? '确认授权' : stock ? '确认补货' : '确认补分' }}</UiButton>
    </template>
  </UiModal>
</template>
<style scoped>
.confirm-ops { display:grid; gap:16px; color:var(--text); line-height:1.65; overflow-wrap:anywhere }
strong,label { color:var(--hi) }
small { color:var(--dim) }
input { display:block; width:100%; padding:12px; background:var(--bg); border:1px solid var(--line-3); color:var(--hi); margin-top:6px; font:inherit }
.after b,[role=alert] { color:var(--attack) }
</style>
