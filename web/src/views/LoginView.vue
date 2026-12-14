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
  busy.value = true
  try {
    if (isRegister.value) {
      if (!nickname.value.trim()) throw new Error('请填写昵称')
      await register({ account: account.value, password: password.value, nickname: nickname.value.trim() })
      toast('账号已创建', 'ok')
    }
    const data = await user.login({ account: account.value, password: password.value })
    const redirect = route.query.redirect
    if (redirect) router.push(String(redirect))
    else router.push(data.user.role === 'admin' ? '/admin/dashboard' : '/')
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
      <router-link to="/" class="l__brand">
        <svg viewBox="0 0 24 24" class="mark" aria-hidden="true">
          <path d="M12 2.5 21.5 12 12 21.5 2.5 12Z" fill="none" stroke="currentColor" stroke-width="1.2" />
          <path d="M12 7.5v9M7.5 12h9" stroke="currentColor" stroke-width="1" opacity=".55" />
          <circle cx="12" cy="12" r="1.6" fill="currentColor" />
        </svg>
        <span class="mono">VALOLINEUP</span>
      </router-link>

      <h1 class="l__t">无畏点位库</h1>
      <p>登录后可跨设备查看收藏，管理投稿和积分。</p>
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
          {{ isRegister ? '注册并登录' : '登录' }}
        </UiButton>

        <div class="form__alt">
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
  background:
    linear-gradient(0deg, var(--shade), var(--glass)),
    url('../assets/scenes/隐世修所.webp') center/cover;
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
</style>
