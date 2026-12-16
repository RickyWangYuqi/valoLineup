<script setup>
import { ref, onMounted } from 'vue'
import UiButton from '@/components/ui/UiButton.vue'
import { adminGoods, restockGoods } from '@/api/live'
import OperationDialog from './OperationDialog.vue'
const goods = ref([])
const item = ref(null)
const busy = ref(false)
const error = ref('')
const failed = ref('')
const message = ref('')
async function load() {
  if (busy.value) return
  busy.value = true
  error.value = message.value = ''
  try { goods.value = await adminGoods() }
  catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function apply(amount) {
  busy.value = true
  message.value = ''
  const { id, stock, version, name } = item.value
  try {
    await restockGoods(id, { stock, version, amount })
    item.value.stock = stock + amount
    item.value.version++
    item.value = null
    message.value = name + ' 已补货 ' + amount + ' 件'
  } catch (e) { failed.value = e.message + '。请先核对最新库存。' }
  finally { busy.value = false }
}
function close() {
  item.value = null
  if (failed.value) { failed.value = ''; load() }
}
onMounted(load)
</script>
<template>
  <div class="view">
    <header class="head"><div><h1 class="head__t">商品库存</h1><p class="head__s">按商品核对可兑换数量，补货后商城同步使用新库存。</p></div>
      <UiButton :loading="busy && !item" @click="load">刷新库存</UiButton></header>
    <p v-if="message" class="ops-success" role="status">{{ message }}</p>
    <p v-if="error" role="alert" class="ops-error">{{ error }}，请刷新库存。</p>
    <p v-else-if="!goods.length" class="ops-success" role="status">{{ busy ? '读取库存中…' : '暂无可补货的商品' }}</p>
    <section v-else class="ops-appear">
      <div class="product columns"><span>商品</span><span>兑换积分</span><span>库存</span><span></span></div>
      <div class="product" v-for="g in goods" :key="g.id">
        <div><b>{{ g.name }}</b><small>{{ g.type }} · #{{ g.id }}</small></div>
        <span class="mono">{{ g.points }}</span>
        <strong class="mono" :class="{out:!g.stock}" :key="g.stock">{{ g.stock || '售罄' }}</strong>
        <UiButton :aria-label="g.name + ' 补货'" :disabled="busy" @click="item = g">补货</UiButton>
      </div>
    </section>
    <OperationDialog v-if="item" action="stock" :subject="item" :busy="busy" :error="failed" @apply="apply" @close="close" />
  </div>
</template>
<style scoped>
.product { display:grid; grid-template-columns:minmax(0,1fr) 18% 16% 76px; align-items:center; padding:18px 12px; gap:12px; border-bottom:1px solid var(--line); color:var(--text); transition:background .18s }
.product:not(.columns):hover { background:var(--panel) }
.columns,small { color:var(--dim); font-size:13px }
b,strong { color:var(--hi); overflow-wrap:anywhere }
small { display:block; margin-top:4px }
.out { color:var(--warn) }
@media(max-width:600px){.product { grid-template-columns:minmax(0,1fr) 58px 45px 62px; gap:5px; padding:15px 0; font-size:13px } }
</style>
