import { defineStore } from 'pinia'
import { login as apiLogin, getMe, logout as apiLogout } from '@/api/live'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('vl_token') || '',
    profile: JSON.parse(localStorage.getItem('vl_user') || 'null')
  }),
  getters: {
    logged: (s) => Boolean(s.token),
    nickname: (s) => s.profile?.nickname || '未登录',
    points: (s) => s.profile?.points ?? 0,
    isAdmin: (s) => s.profile?.role === 'admin'
  },
  actions: {
    async login(payload) {
      const data = await apiLogin(payload)
      this.token = data.token
      localStorage.setItem('vl_token', data.token)
      if (data.refreshToken) localStorage.setItem('vl_refresh', data.refreshToken)
      this.profile = data.user
      localStorage.setItem('vl_user', JSON.stringify(data.user))
      await this.refresh()
      return data
    },
    /** 拉取最新资料与积分，签到/兑换后调用 */
    async refresh() {
      if (!this.token) return
      try {
        const me = await getMe()
        this.profile = me
        localStorage.setItem('vl_user', JSON.stringify(me))
      } catch (e) {
        if (e.code === 20001 || e.code === 20002) this.signOut()
        throw e
      }
    },
    async signOut() {
      try {
        if (this.token) await apiLogout()
      } catch {
        /* 令牌已失效也照常清理本地 */
      }
      this.token = ''
      this.profile = null
      localStorage.removeItem('vl_token')
      localStorage.removeItem('vl_refresh')
      localStorage.removeItem('vl_user')
    }
  }
})
