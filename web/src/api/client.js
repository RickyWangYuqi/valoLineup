/**
 * 统一请求层。
 * - 所有请求带 Authorization
 * - 收到 401 / 20001 / 20002 时用 refreshToken 静默续期一次，再重放请求
 * - 续期失败才清理本地登录态并跳登录页
 */
const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'
const BASE = import.meta.env.VITE_API_BASE || '/api/v1'

const TOKEN_KEY = 'vl_token'
const REFRESH_KEY = 'vl_refresh'
const USER_KEY = 'vl_user'

export function isMock() {
  return USE_MOCK
}

function buildUrl(path, query) {
  const url = new URL(BASE + path, window.location.origin)
  if (query) {
    Object.entries(query).forEach(([k, v]) => {
      if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, v)
    })
  }
  return url.toString().replace(window.location.origin, '')
}

function saveTokens(data) {
  if (data?.token) localStorage.setItem(TOKEN_KEY, data.token)
  if (data?.refreshToken) localStorage.setItem(REFRESH_KEY, data.refreshToken)
}

function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_KEY)
  localStorage.removeItem(USER_KEY)
}

let refreshing = null

// 只上报原因，失败时不触发登录跳转，也不影响本地校验或其他截图上传。
export function reportUploadRejection(reason) {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return
  fetch(buildUrl('/files/rejections', { reason }), {
    method: 'POST',
    headers: { Authorization: `Bearer ${token}` }
  }).catch(() => {})
}

/** 单飞：并发 401 只触发一次刷新 */
function refreshAccessToken() {
  const rt = localStorage.getItem(REFRESH_KEY)
  if (!rt) return Promise.resolve(false)
  if (!refreshing) {
    refreshing = fetch(BASE + '/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: rt })
    })
      .then((r) => r.json())
      .then((p) => {
        if (p.code === 0 && p.data?.token) {
          saveTokens(p.data)
          return true
        }
        return false
      })
      .catch(() => false)
      .finally(() => {
        refreshing = null
      })
  }
  return refreshing
}

export async function request(path, { method = 'GET', query, body, headers } = {}) {
  return send(path, { method, query, body, headers }, true)
}

async function send(path, { method, query, body, headers } = {}, allowRetry) {
  const token = localStorage.getItem(TOKEN_KEY)
  const res = await fetch(buildUrl(path, query), {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers
    },
    body: body ? JSON.stringify(body) : undefined
  })

  let payload = {}
  try {
    payload = await res.json()
  } catch {
    payload = { code: -1, message: `HTTP ${res.status}` }
  }

  if (payload.code === 0) return payload.data

  const expired = res.status === 401 || payload.code === 20001 || payload.code === 20002
  if (expired && allowRetry && !path.startsWith('/auth/')) {
    const ok = await refreshAccessToken()
    if (ok) return send(path, { method, query, body, headers }, false)
    clearAuth()
    if (!window.location.pathname.startsWith('/login')) {
      window.location.assign('/login?redirect=' + encodeURIComponent(location.pathname + location.search))
    }
  }

  const err = new Error(payload.message || '请求失败')
  err.code = payload.code
  throw err
}

/** 模拟网络与后端处理耗时，让骨架态的加载/空态也能被看见 */
export function delay(data, ms = 220) {
  // 不能用 structuredClone：入参可能是 Vue 的响应式代理，无法结构化克隆
  const snapshot = JSON.parse(JSON.stringify(data ?? null))
  return new Promise((resolve) => setTimeout(() => resolve(snapshot), ms))
}

/** multipart 上传：不设置 Content-Type，交给浏览器带 boundary */
export async function upload(path, formData) {
  return sendUpload(path, formData, true)
}

async function sendUpload(path, formData, allowRetry) {
  const token = localStorage.getItem(TOKEN_KEY)
  const res = await fetch(buildUrl(path), {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: formData
  })
  let payload = {}
  try {
    payload = await res.json()
  } catch {
    payload = { code: -1, message: `HTTP ${res.status}` }
  }
  if (payload.code === 0) return payload.data

  const expired = res.status === 401 || payload.code === 20001 || payload.code === 20002
  if (expired && allowRetry) {
    const ok = await refreshAccessToken()
    if (ok) return sendUpload(path, formData, false)
    clearAuth()
    if (!window.location.pathname.startsWith('/login')) {
      window.location.assign('/login?redirect=' + encodeURIComponent(location.pathname + location.search))
    }
  }

  const err = new Error(payload.message || '上传失败')
  err.code = payload.code
  throw err
}
