<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { register } from '@/api/live'
import UiButton from '@/components/ui/UiButton.vue'
import { toast, toastError } from '@/composables/toast'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const destinations = {
  '/collections': ['点位夹', '登录或注册后，就能查看和整理收藏的点位。'],
  '/submit': ['投稿', '登录或注册后，选择地图和技能，上传你的点位截图。'],
  '/mall': ['积分商城', '登录或注册后，就能查看可用积分，用积分兑换商品。'],
  '/points': ['积分中心', '登录或注册后，查看余额、每日签到和积分流水。'],
  '/submissions': ['我的投稿', '登录或注册后，查看投稿的审核进度。']
}
const destination = computed(() => {
  const path = route.query.redirect
  if (typeof path !== 'string' || !/^\/(?!\/)/.test(path) || path.includes('\\')) return null
  const target = router.resolve(path)
  return target.meta.auth || target.meta.admin ? target : null
})
const scene = computed(() => ({ '/submit': 'submit', '/mall': 'mall', '/points': 'points', '/collections': 'collection' })[destination.value?.path] || 'default')
const intro = computed(() => destination.value?.meta.admin
  ? ['运营后台', '请使用已获得运营权限的账号登录。']
  : destinations[destination.value?.path] || ['无畏点位库', '登录后可跨设备查看收藏，管理投稿和积分。'])
const mode = ref('login')
const account = ref('')
const password = ref('')
const nickname = ref('')
const busy = ref(false)

const isRegister = computed(() => mode.value === 'register')

function switchMode() {
  mode.value = isRegister.value ? 'login' : 'register'
}

async function submit() {
  if (busy.value) return
  busy.value = true
  try {
    if (isRegister.value) {
      if (!nickname.value.trim()) throw new Error('请填写昵称')
      await register({ account: account.value, password: password.value, nickname: nickname.value.trim() })
      toast('账号已创建', 'ok')
    }
    const data = await user.login({ account: account.value, password: password.value })
    if (destination.value?.meta.admin && !user.isAdmin) toastError('当前账号没有运营权限')
    router.replace(destination.value?.fullPath || (data.user.role === 'admin' ? '/admin/dashboard' : '/'))
  } catch (e) {
    toastError(e.message)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="login">
    <section class="l">
      <transition name="scene"><div :key="scene" class="login-scene" :class="scene" aria-hidden="true"></div></transition>
      <router-link to="/" class="l__brand">
        <svg viewBox="0 0 24 24" class="mark" aria-hidden="true">
          <path d="M12 2.5 21.5 12 12 21.5 2.5 12Z" fill="none" stroke="currentColor" stroke-width="1.2" />
          <path d="M12 7.5v9M7.5 12h9" stroke="currentColor" stroke-width="1" opacity=".55" />
          <circle cx="12" cy="12" r="1.6" fill="currentColor" />
        </svg>
        <span class="mono">VALOLINEUP</span>
      </router-link>

      <div aria-live="polite" aria-atomic="true">
        <div class="destination" :key="intro[0]">
          <h1 class="l__t">{{ intro[0] }}</h1>
          <p>{{ intro[1] }}</p>
        </div>
      </div>
    </section>

    <section class="r">
      <div class="form panel corner">
        <h2 class="form__t">{{ isRegister ? '创建账号' : '账号登录' }}</h2>

        <label v-if="isRegister" class="fld">
          <span>昵称</span>
          <input v-model="nickname" class="inp" placeholder="上架时显示的作者名" @keyup.enter="submit" />
        </label>
        <label class="fld">
          <span>账号</span>
          <input
            v-model="account"
            class="inp"
            :placeholder="isRegister ? '手机号或邮箱' : '账号、手机号或邮箱'"
            @keyup.enter="submit"
          />
        </label>
        <label class="fld">
          <span>密码</span>
          <input v-model="password" class="inp" type="password" placeholder="至少 8 位" @keyup.enter="submit" />
        </label>

        <UiButton variant="primary" block :loading="busy" @click="submit">
          <span :key="intro[0]" class="login-action">{{ isRegister ? '注册并登录' : '登录' }}{{ destination ? '，前往' + intro[0] : '' }}</span>
        </UiButton>

        <div v-if="!destination?.meta.admin" class="form__alt">
          <span>{{ isRegister ? '已有账号？' : '还没有账号？' }}</span>
          <button class="link" @click="switchMode">{{ isRegister ? '直接登录' : '创建一个' }}</button>
        </div>
      </div>

      <router-link to="/" class="back mono">返回首页</router-link>
    </section>
  </div>
</template>

<style scoped>
.login {
  display: grid;
  grid-template-columns: 1fr 1fr;
  min-height: calc(100vh - var(--rail));
}

.l {
  padding: 64px 56px;
  border-right: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.l__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--accent);
  margin-bottom: 34px;
  width: fit-content;
}
.mark {
  width: 22px;
  height: 22px;
}
.l__brand .mono {
  font-size: 12.5px;
  letter-spacing: 0.2em;
  color: var(--text);
}
.l__t {
  font-size: clamp(28px, 3vw, 42px);
  line-height: 1.25;
  font-weight: 600;
  color: var(--hi);
  letter-spacing: -0.01em;
}
.l__list {
  margin-top: 34px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.l__list li {
  display: flex;
  gap: 12px;
  font-size: 14px;
  color: var(--dim);
}
.l__list .mono {
  color: var(--faint);
  font-size: 11.5px;
  padding-top: 2px;
}

.r {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  padding: 32px;
}
.form {
  width: min(380px, 100%);
  padding: 26px;
  background: var(--panel);
}
.form__t {
  font-size: 21px;
  font-weight: 600;
  color: var(--hi);
  margin: 10px 0 22px;
}
.fld {
  display: block;
  margin-bottom: 14px;
}
.fld span {
  display: block;
  font-size: 13px;
  color: var(--text);
  margin-bottom: 7px;
}
.inp {
  width: 100%;
  height: 36px;
  padding: 0 11px;
  border: 1px solid var(--line);
  background: var(--panel-2);
  color: var(--hi);
  font-size: 14.5px;
  outline: none;
  transition: border-color 0.16s;
}
.inp:focus {
  border-color: var(--line-3);
}
.form__alt {
  display: flex;
  gap: 6px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--line);
  font-size: 13px;
  color: var(--dim);
}
.link {
  color: var(--accent);
  font-size: 13px;
}
.link:hover {
  text-decoration: underline;
}
.back {
  font-size: 11.5px;
  letter-spacing: 0.12em;
  color: var(--faint);
}
.back:hover {
  color: var(--text);
}

@media (max-width: 900px) {
  .login {
    grid-template-columns: 1fr;
  }
  .l {
    padding: 36px 20px 20px;
    border-right: 0;
    border-bottom: 1px solid var(--line);
  }
  .l__t {
    font-size: 28px;
  }
  .l__list {
    display: none;
  }
  .r {
    padding: 24px 16px 40px;
  }
}

.l {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  background: var(--panel);
}
.l__t {
  margin: 0 0 14px;
}
.l p {
  color: var(--hi);
}
.form {
  border: 0;
  background: transparent;
  max-width: 440px;
}
.form__t {
  margin: 0 0 24px;
}
.back {
  font-size: 14px;
  letter-spacing: normal;
}
@media (max-width: 900px) {
  .l__brand {
    display: none;
  }
  .l {
    padding: 24px 16px;
  }
  .form {
    padding: 14px 0;
  }
}
.login-scene {
  position: absolute;
  inset: 0;
  z-index: -1;
  overflow: hidden;
  --scene: url('../assets/scenes/隐世修所.webp');
}
.login-scene.points { --scene: url('../assets/scenes/霓虹町.webp'); }
.login-scene.collection { --scene: url('../assets/scenes/莲花古城.webp'); }
.login-scene.submit {
  --scene: url('../assets/scenes/日落之城.webp');
  --focus: 65%;
}
.login-scene.mall {
  --scene: url('../assets/scenes/天枢云阙.webp');
  --focus: 27%;
}
.login-scene::before,
.login-scene::after {
  content: '';
  position: absolute;
  inset: 0;
}
.login-scene::before {
  background: var(--scene) center / cover no-repeat;
}
.login-scene::after {
  background: linear-gradient(90deg, rgba(7,9,10,.82), rgba(7,9,10,.48));
}
/* Crop out the game HUD. Blur only the scenery, keeping the destination and brand sharp. */
.login-scene:is(.collection, .submit, .mall)::before {
  inset: -18% -12% -38%;
  background-position: var(--focus, 50%) center;
  filter: blur(clamp(5px, .52vw, 10px));
}
@media (max-width: 900px) {
  .login-scene:is(.collection, .submit, .mall)::after {
    background: linear-gradient(110deg, rgba(7,9,10,.78), rgba(7,9,10,.62));
  }
  .login-scene:is(.collection, .submit, .mall)::before {
    inset: -16% -10%;
    background-position: var(--focus, 50%) 38%;
  }
}
@media (prefers-reduced-motion:no-preference) {
  .scene-enter-active,.scene-leave-active { transition: opacity .3s ease, transform .55s var(--ease); }
  .scene-enter-from { opacity:0; transform: scale(1.04); }
  .scene-leave-to { opacity:0; }
}
.destination { position: relative; padding-left: 22px; max-width: 34em; }
.destination::before { content: ''; position: absolute; inset: 3px auto 3px 0; width: 3px; background: var(--accent); transform-origin: top; }
.destination .l__t { font-size: clamp(30px,4vw,58px); letter-spacing: -.025em; }
.form .inp { height: 45px; border-color: var(--line-3); background: var(--panel); border-radius: var(--r-md); }
.form .inp:focus { border-color: var(--accent-hi); outline: none; }
@media (prefers-reduced-motion: no-preference) {
  .destination::before { animation: mark-in .36s var(--ease); }
  .destination h1, .destination p, .login-action { animation: context-in .38s var(--ease) backwards; }
  .destination p { animation-delay: 55ms; }
  @keyframes context-in { from { transform: translateY(10px); opacity: .15; clip-path: inset(0 0 75%); } to { clip-path: inset(0); } }
  @keyframes mark-in { from { transform: scaleY(0); } }
}
</style>
