import { getAgents } from '@/api/live'
import { shallowRef } from 'vue'

const avatars = shallowRef({})
let pending
export function useAvatars() {
  if (!pending) {
    pending = getAgents()
      .then((rows) => {
        avatars.value = Object.fromEntries(rows.map((a) => [a.id, a.avatarUrl]))
      })
      .catch(() => {
        pending = null
      })
  }
  return avatars
}

export function loadMessage(error) {
  return error.code === 10003 || /频繁|429/.test(error.message)
    ? '请求较频繁，请稍后再试。'
    : '暂时无法加载，请检查网络或稍后重试。'
}
