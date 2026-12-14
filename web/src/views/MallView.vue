<script setup>
import { computed, onMounted, ref } from 'vue'
import { getGoods, getMaps, getPointsAccount, redeem } from '@/api/live'
import { useUserStore } from '@/stores/user'
import UiButton from '@/components/ui/UiButton.vue'
import UiModal from '@/components/ui/UiModal.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiIcon from '@/components/UiIcon.vue'
import GoodsArt from '@/components/GoodsArt.vue'
import { toast } from '@/composables/toast'
import { loadMessage } from '@/composables/useCatalog'

const user = useUserStore()
const goods = ref([])
const maps = ref([])
const acc = ref(null)
const type = ref('')
const types = ['', '徽章', '点位包', '称号', '周边']
const picked = ref(null)
const modal = ref(false)
const busy = ref(false)
const requestId = ref('')
const loading = ref(true)
const failure = ref('')
const orderError = ref('')

const list = computed(() => (type.value ? goods.value.filter((g) => g.type === type.value) : goods.value))
const available = (g) => acc.value && acc.value.balance >= g.points && g.stock > 0
async function load() {
  loading.value = true
  failure.value = ''
  const [catalog, account] = await Promise.allSettled([getGoods({}), getPointsAccount()])
  goods.value = catalog.status === 'fulfilled' ? catalog.value.list : []
  acc.value = account.status === 'fulfilled' ? account.value : null
  if (catalog.status === 'rejected') failure.value = loadMessage(catalog.reason)
  loading.value = false
}
function open(g) {
  if (busy.value || !available(g)) return
  picked.value = g
  orderError.value = ''
  requestId.value = crypto.randomUUID?.() || 'req-' + Date.now() + '-' + Math.random().toString(16).slice(2)
  modal.value = true
}
async function confirm() {
  if (!modal.value || busy.value || !available(picked.value)) return
  busy.value = true
  orderError.value = ''
  try {
    const order = await redeem({ goodsId: picked.value.id, requestId: requestId.value })
    modal.value = false
    toast('兑换成功' + (order?.orderNo ? ' · 订单 ' + order.orderNo : ''), 'ok', 3600)
    // A failed balance refresh must not turn a completed order into a failed one.
    await Promise.allSettled([load(), user.refresh()])
  } catch (err) {
    orderError.value = err.message || '未能确认兑换结果，请先查看积分流水。'
  } finally {
    busy.value = false
  }
}
onMounted(() => {
  getMaps()
    .then((data) => (maps.value = data))
    .catch(() => {})
  load()
})
</script>

<template>
  <main class="page mall">
    <header class="head">
      <h1 class="head__title">积分商城</h1>
      <div class="head__bal">
        <span>可用积分</span>
        <strong :key="acc?.balance">{{ acc?.balance ?? '—' }} <small>PT</small></strong>
        <router-link to="/points">积分流水 <UiIcon name="arrow" /></router-link>
      </div>
    </header>
    <nav
      class="filters content-in"
      aria-label="商品分类"
      :style="{ '--selected': types.indexOf(type), '--order': 2 }"
    >
      <button
        v-for="t in types"
        :key="t"
        class="f"
        :class="{ on: type === t }"
        :aria-pressed="type === t"
        @click="type = t"
      >
        {{ t || '全部' }}
      </button>
    </nav>
    <UiEmpty v-if="failure" title="商品加载失败" :hint="failure"><UiButton @click="load">重试</UiButton></UiEmpty>
    <div v-else-if="loading && !goods.length" class="status wait-in" role="status">正在加载商品…</div>
    <template v-else>
      <p v-if="!acc && !loading" class="warning" role="alert">
        暂时无法读取积分，兑换已暂停。<UiButton @click="load">重试</UiButton>
      </p>
      <div v-if="list.length" class="grid" :key="type">
        <article
          v-for="(g, i) in list"
          :key="g.id"
          class="card"
          :class="{ sold: !g.stock }"
          :style="{ '--i': Math.min(i, 5) }"
        >
          <GoodsArt :goods="g" :maps="maps" />
          <div class="card__top">
            <h2 class="card__name">{{ g.name }}</h2>
            <span class="card__stock">{{ g.stock > 0 ? '库存 ' + g.stock : '已售罄' }}</span>
          </div>
          <p class="card__note">{{ g.note }}</p>
          <div class="card__foot">
            <span class="card__pt">{{ g.points }} <small>PT</small></span>
            <UiButton
              :variant="available(g) ? 'primary' : 'line'"
              :disabled="!available(g) || busy || loading"
              @click="open(g)"
              :aria-label="g.name + '，' + (available(g) ? '兑换' : !g.stock ? '售罄' : '不可兑换')"
            >
              {{
                !g.stock
                  ? '暂无库存'
                  : !acc
                    ? '暂不可兑'
                    : !available(g)
                      ? '还差 ' + (g.points - acc.balance) + ' PT'
                      : '兑换'
              }}
            </UiButton>
          </div>
        </article>
      </div>
      <UiEmpty v-else title="该分类暂无商品"><UiButton v-if="type" @click="type = ''">查看全部</UiButton></UiEmpty>
    </template>

    <UiModal
      :model-value="modal"
      @update:model-value="
        (value) => {
          if (!busy) modal = value
        }
      "
      title="确认兑换"
      width="430px"
    >
      <template v-if="picked && acc">
        <h2 class="m__name">{{ picked.name }}</h2>
        <p v-if="picked.type === '周边'" class="m__note">商品图为示意图，实物外观可能不同。</p>
        <dl class="m__dl">
          <div>
            <dt>所需积分</dt>
            <dd>{{ picked.points }} PT</dd>
          </div>
          <div>
            <dt>兑换后余额</dt>
            <dd>{{ acc.balance - picked.points }} PT</dd>
          </div>
          <div>
            <dt>剩余库存</dt>
            <dd>{{ picked.stock }}</dd>
          </div>
        </dl>
        <p class="m__note">确认后将立即扣除积分。库存或积分不足时，兑换不会生效。</p>
        <p class="warning" v-if="orderError" role="alert">{{ orderError }}</p>
      </template>
      <template #footer>
        <UiButton :disabled="busy" @click="modal = false">取消</UiButton>
        <UiButton variant="primary" :loading="busy" @click="confirm">确认兑换</UiButton>
      </template>
    </UiModal>
  </main>
</template>

<style scoped>
.head,
.head__bal,
.card__top,
.card__foot,
.m__dl > div,
.warning {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.head {
  flex-wrap: wrap;
  margin-bottom: 20px;
}
.head__title {
  font-size: 31px;
}
.head__bal,
.card__stock,
.card__note,
.m__note,
.status,
.warning {
  color: var(--sub);
  font-size: 14px;
}
.head__bal strong,
.card__pt,
.m__dl dd {
  color: var(--hi);
  font: 600 21px var(--mono);
}
.head__bal strong {
  color: var(--att);
  font-size: 24px;
}
.head__bal a {
  margin-left: 8px;
  border-left: 1px solid var(--line-3);
  padding-left: 18px;
}
.head__bal .icon,
.head__bal a:hover,
.warning {
  color: var(--att);
}
small {
  font-size: 14px;
  font-weight: 500;
}
.filters {
  display: flex;
  position: relative;
  border-bottom: 1px solid var(--line);
  margin-bottom: 24px;
  --tab: min(20%, 88px);
}
.filters:after {
  content: '';
  position: absolute;
  bottom: -1px;
  height: 2px;
  width: var(--tab);
  background: var(--accent);
  transform: translateX(calc(var(--selected) * 100%));
  transition: transform 0.27s var(--ease);
}
.f {
  width: var(--tab);
  height: 44px;
  color: var(--sub);
  font-size: 15px;
}
.f.on,
.f:hover {
  color: var(--hi);
}
.f.on {
  font-weight: 700;
}
.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 32px 24px;
}
.card {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.card__top {
  margin: 14px 0 6px;
}
.card__name,
.m__name {
  font-size: 19px;
}
.card__stock {
  white-space: nowrap;
  font-size: 13px;
}
.card__note {
  margin-bottom: 14px;
  flex: 1;
}
.card__pt small {
  color: var(--sub);
}
.card__foot .btn {
  min-width: 94px;
  height: 38px;
}
.card__foot .btn:disabled {
  cursor: not-allowed;
  opacity: 1;
  color: var(--sub);
  background: var(--panel);
  border-color: var(--line);
}
.sold .art {
  opacity: 0.62;
}
.status {
  text-align: center;
  padding: 60px;
}
.warning {
  justify-content: flex-start;
  margin-bottom: 16px;
}
.m__note {
  margin-top: 16px;
}
.m__dl {
  margin: 12px 0 0;
}
.m__dl > div {
  border-bottom: 1px solid var(--line);
  padding: 10px 0;
}
.m__dl dd {
  font-size: 16px;
  margin: 0;
}
@media (prefers-reduced-motion: no-preference) {
  .card {
    animation: rise 0.32s var(--ease) calc(var(--i) * 36ms) backwards;
  }
  .head__bal strong {
    animation: rise 0.25s var(--ease);
  }
}
@media (max-width: 1000px) {
  .grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 900px) {
  .head__title {
    font-size: 24px;
  }
}
@media (max-width: 620px) {
  .head {
    gap: 16px;
    margin-bottom: 10px;
  }
  .head__bal {
    width: 100%;
    justify-content: start;
    gap: 10px;
  }
  .head__bal strong {
    font-size: 21px;
  }
  .head__bal a {
    margin-left: auto;
    border: none;
    padding: 0;
  }
  .grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 28px;
  }
  .card__top {
    margin-top: 10px;
  }
  .card__name {
    font-size: 18px;
  }
  .filters {
    margin-bottom: 16px;
  }
  .f {
    font-size: 14px;
  }
}
</style>
