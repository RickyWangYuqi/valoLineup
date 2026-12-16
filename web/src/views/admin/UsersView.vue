<script setup>
import { ref } from 'vue'
import { lookupMember, creditMember, promoteMember } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import OperationDialog from './OperationDialog.vue'
const mode = ref('account')
const query = ref('')
const member = ref(null)
const busy = ref(false)
const message = ref('')
const error = ref('')
const action = ref('')
const failed = ref('')
function reset() {
  member.value = null
  message.value = error.value = ''
}
async function lookup() {
  if (busy.value) return
  reset()
  if (!query.value) return
  if (mode.value === 'id' && (!/^[1-9]\d*$/.test(query.value) || !Number.isSafeInteger(+query.value))) {
    error.value = '请输入有效的用户编号'
    return
  }
  busy.value = true
  try {
    member.value = await lookupMember(mode.value === 'id' ? { id: Number(query.value) } : { account: query.value })
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
function close() {
  action.value = ''
  if (failed.value) { reset(); error.value = failed.value; failed.value = '' }
}
async function apply(amount) {
  const { id, balance, version } = member.value
  busy.value = true
  message.value = ''
  try {
    const grant = action.value === 'promote'
    member.value = grant ? await promoteMember(id, amount) : await creditMember(id, { amount, balance, version })
    message.value = grant ? '已授权，请让对方退出账号后重新登录。' : '已补发 ' + amount + ' 分，可在积分流水中核对。'
    close()
  } catch (e) { failed.value = e.message + '。请先重新查询用户再操作。' }
  finally { busy.value = false }
}
</script>
<template>
  <div class="view">
    <header class="head"><div><h1 class="head__t">用户管理</h1>
      <p class="head__s">按完整账号或编号查找用户，核对昵称后再补分或授权。</p></div></header>
    <form class="lookup" @submit.prevent="lookup">
      <div class="modes">
        <button v-for="(text, key) in { account: '账号', id: '编号' }" type="button" :key="key" :disabled="busy"
          :aria-pressed="mode === key" @click="mode = key; query = ''; reset()">{{ text }}</button>
      </div>
      <input v-model.trim="query" :disabled="busy" :placeholder="mode === 'id' ? '用户编号' : '完整登录账号'" aria-label="查找用户" maxlength="64" @input="reset" />
      <UiButton variant="primary" type="submit" :loading="busy && !action" :disabled="!query || busy">查询</UiButton>
    </form>
    <p v-if="error" class="ops-error" role="alert">{{ error }}</p>
    <section v-if="member" :key="member.id" class="member ops-appear">
      <div><span class="mono">#{{ member.id }}</span><h2>{{ member.nickname }}</h2>
        <p>{{ member.role === 'admin' ? '管理员' : '普通用户' }}</p></div>
      <div><p>可用积分</p><strong class="mono" :key="member.balance">{{ member.balance }}</strong></div>
      <div class="actions">
        <UiButton @click="action = 'points'">补发积分</UiButton>
        <UiButton v-if="member.role === 'creator'" @click="action = 'promote'">设为管理员</UiButton>
      </div>
    </section>
    <p v-if="message" role="status" class="ops-success">{{ message }}</p>
    <OperationDialog v-if="action" :action="action" :subject="member" :busy="busy" :error="failed" @apply="apply" @close="close" />
  </div>
</template>
<style scoped>
.lookup,.modes,.member,.actions { display:flex; align-items:center; gap:10px }
.lookup { margin:26px 0; max-width:710px }
.modes { gap:0; border:1px solid var(--line-2) }
.modes button { padding:0 15px; height:37px; color:var(--dim); transition:background .22s var(--ease) }
.modes [aria-pressed=true] { background:var(--panel-3); color:var(--hi); box-shadow:inset 0 -2px var(--accent) }
input { flex:1; min-width:0; height:39px; border:1px solid var(--line-3); background:var(--panel); padding:0 14px; color:var(--hi) }
.member { flex-wrap:wrap; padding:26px 0; justify-content:space-between; border-block:1px solid var(--line); color:var(--dim); gap:24px }
.member h2 { color:var(--hi); margin:4px 0; overflow-wrap:anywhere }
.member strong { font-size:28px; color:var(--hi) }
.actions { flex-wrap:wrap }
@media(max-width:600px){ .lookup { display:grid; grid-template-columns:1fr auto } .modes { grid-column:1/-1; justify-self:start } input { width:100% } }
</style>
