/**
 * 真实接口层：已实现的后端模块走这里，其余模块仍用 @/mock。
 * 路径前缀 /api/v1 由 client.js 统一加，开发环境经 Vite 代理到网关 8080。
 *
 * 这里同时承担「后端字段 → 前端视图字段」的适配：
 * side 用 1/2 存储，视图用 attack/defense；状态 0/1/2 映射为 pending/approved/rejected。
 */
import { request, upload } from './client'

export const lookupMember = (body) => request('/admin/users/lookup', { method: 'POST', body })
export const creditMember = (id, body) => request('/admin/users/' + id + '/points', { method: 'POST', body })
export const promoteMember = (id, confirmId) => request('/admin/users/' + id + '/promote', { method: 'POST', body: { confirmId } })
export const adminGoods = () => request('/admin/goods')
export const restockGoods = (id, body) => request('/admin/goods/' + id + '/restock', { method: 'POST', body })

const ATTACK = 1
const DEFENSE = 2

const seedOf = (id) => (Number(id) % 12) + 1

const STATUS_MAP = { 0: 'pending', 1: 'approved', 2: 'rejected' }
const STATUS_LABEL = { pending: '审核中', approved: '已通过', rejected: '已驳回' }

function adaptLineup(l) {
  if (!l) return l
  return {
    ...l,
    side: l.side === ATTACK || l.side === 'attack' ? 'attack' : 'defense',
    seed: l.seed || seedOf(l.id),
    mapImage: l.mapImage || null,
    tags: l.tags || []
  }
}

function adaptSubmission(s) {
  if (!s) return s
  return {
    ...s,
    status: typeof s.status === 'number' ? STATUS_MAP[s.status] : s.status,
    statusText: typeof s.status === 'number' ? STATUS_LABEL[STATUS_MAP[s.status]] : '',
    side: s.side === ATTACK ? 'attack' : 'defense',
    seed: seedOf(s.id),
    createdAt: s.createdAt || ''
  }
}

export const storageUrl = (objectKey) =>
  `${import.meta.env.VITE_STORAGE_BASE || 'http://127.0.0.1:8333/valolineup'}/${objectKey}`

/* ---------------- 账号 ---------------- */
export async function login({ account, password }) {
  const d = await request('/auth/login', { method: 'POST', body: { account, password } })
  return {
    token: d.token,
    refreshToken: d.refreshToken,
    user: { id: d.userId, nickname: d.nickname, role: d.role }
  }
}

export async function register({ account, password, nickname }) {
  const d = await request('/auth/register', { method: 'POST', body: { account, password, nickname } })
  return {
    token: d.token,
    refreshToken: d.refreshToken,
    user: { id: d.userId, nickname: d.nickname, role: d.role }
  }
}

export const logout = () => request('/auth/logout', { method: 'POST' })

export const getMe = () => request('/users/me')

/* ---------------- 字典 ---------------- */
export async function getMaps() {
  const list = await request('/catalog/maps')
  return list.map((m) => ({
    ...m,
    key: String(m.code || '').toLowerCase(),
    sites: Array.isArray(m.sites)
      ? m.sites
      : String(m.sites || '')
          .split('/')
          .filter(Boolean),
    lineupCount: m.lineupCount || 0,
    image: m.coverUrl || null
  }))
}

export async function getAgents(mapId) {
  const list = await request(`/catalog/maps/${mapId || 0}/agents`)
  return list.map((a) => ({ ...a, abilities: [] }))
}

export const getAbilities = (agentId) => request(`/catalog/agents/${agentId}/abilities`)

/* ---------------- 点位 ---------------- */
export async function listLineups({ mapId, side, agentId, abilityId, q, sort, page = 1, size = 10 } = {}) {
  const d = await request('/lineups', {
    query: {
      mapId,
      side: side === 'attack' ? ATTACK : side === 'defense' ? DEFENSE : undefined,
      agentId,
      abilityId,
      q,
      sort,
      page,
      size
    }
  })
  return { ...d, list: (d.list || []).map(adaptLineup) }
}

export async function getLineup(id) {
  const d = adaptLineup(await request(`/lineups/${id}`))
  return {
    ...d,
    steps: [
      { key: 'station', title: '站位', index: 1 },
      { key: 'crosshair', title: '准星', index: 2 },
      { key: 'landing', title: '落点', index: 3 }
    ],
    stepNotes: [
      `站位贴近 ${d.area} 的掩体边缘，保持身体三分之一露出，便于快速撤回。`,
      '准星压在目标区域的固定参照物上，不要跟移动目标。',
      '落点确认后立刻报点，队友按落点位置同步推进。'
    ],
    tip: d.tip || '版本更新后需重新校验截图与落点，超过 90 天会标记待复核。'
  }
}

export async function getRelated(id, mapId) {
  const resolvedMap = mapId ?? (await request(`/lineups/${id}`)).mapId
  const list = await listLineups({ mapId: resolvedMap, size: 20 })
  return list.list.filter((x) => String(x.id) !== String(id)).slice(0, 3)
}

export const getLineupStats = () => request('/lineups/stats')

export async function getHotSearches(limit = 8) {
  try {
    return await request('/lineups/hot', { query: { limit } })
  } catch (e) {
    return []
  }
}

/* ---------------- 收藏 ---------------- */
export async function getCollections() {
  const [g, items] = await Promise.all([request('/collections'), request('/collections/items')])
  const groups = [{ id: 'all', name: '全部', count: g.total || 0 }].concat(g.groups || [])
  return {
    groups,
    items: (items || []).map((i) => ({ ...i, lineup: adaptLineup(i.lineup) })),
    total: g.total || 0
  }
}

export const createGroup = (name) => request('/collections', { method: 'POST', body: { name } })
export const addToCollection = ({ groupId, lineupId }) =>
  request(`/collections/${groupId}/items`, { method: 'POST', body: { lineupId } })
export const removeFromCollection = (itemId) => request(`/collections/items/${itemId}`, { method: 'DELETE' })

export async function isCollected(lineupId) {
  const d = await request('/collections/contains', { query: { lineupId } })
  return Boolean(d?.contains)
}

/* ---------------- 投稿 ---------------- */
export const uploadImage = (file, imgType) => {
  const fd = new FormData()
  fd.append('file', file)
  if (imgType) fd.append('imgType', imgType)
  return upload('/files', fd)
}

export const submitLineup = (payload) => request('/submissions', { method: 'POST', body: payload })

export async function mySubmissions({ page = 1, size = 10 } = {}) {
  const d = await request('/submissions/mine', { query: { page, size } })
  return { ...d, list: (d.list || []).map(adaptSubmission) }
}

export async function getSubmission(id) {
  return adaptSubmission(await request(`/submissions/${id}`))
}

/* ---------------- 运营：审核 ---------------- */
export async function adminSubmissions({ status, page = 1, size = 20 } = {}) {
  const d = await request('/admin/submissions', { query: { status, page, size } })
  return { ...d, list: (d.list || []).map(adaptSubmission) }
}

export async function getAdminSubmission(id) {
  const d = await request(`/admin/submissions/${id}`)
  return { ...adaptSubmission(d), images: d.images || [] }
}

export const reviewSubmission = ({ id, pass, reason }) =>
  request(`/admin/submissions/${id}/review`, { method: 'PUT', body: { pass, reason } })

/* ---------------- 运营：版本复核 ---------------- */
export const adminRecheckCandidates = ({ mapIds, agentIds } = {}) =>
  request('/admin/recheck/candidates', { query: { mapIds, agentIds } })

export const adminRecheckApply = (body) => request('/admin/recheck/apply', { method: 'POST', body })

/* ---------------- 运营：点位 ---------------- */
export async function adminListLineups({ mapId, status, q, page = 1, size = 20 } = {}) {
  const d = await request('/admin/lineups', { query: { mapId, status, q, page, size } })
  return { ...d, list: (d.list || []).map(adaptLineup) }
}

export async function getAdminLineup(id) {
  const d = await request(`/admin/lineups/${id}`)
  return adaptLineup(d)
}

export const adminUpdateLineup = ({ id, ...body }) => request(`/admin/lineups/${id}`, { method: 'PUT', body })

/* ---------------- 运营：地图 ---------------- */
export async function getAdminMaps() {
  const list = await request('/admin/maps')
  return list.map((m) => ({
    ...m,
    sites: Array.isArray(m.sites)
      ? m.sites
      : String(m.sites || '')
          .split('/')
          .filter(Boolean),
    image: m.coverUrl || null
  }))
}

export const updateMap = ({ id, ...body }) => request(`/admin/maps/${id}`, { method: 'PUT', body })
export const createMap = (body) => request('/admin/maps', { method: 'POST', body })

/* ---------------- 积分 ---------------- */
export const getPointsAccount = () => request('/points/account')
export const checkin = () => request('/points/checkin', { method: 'POST' })
export const getPointsRecords = ({ page = 1, size = 10, source } = {}) =>
  request('/points/records', { query: { page, size, source } })

/* ---------------- 商城 ---------------- */
export async function getGoods({ type, page = 1, size = 20 } = {}) {
  const list = await request('/goods', { query: { type } })
  return { list, total: list.length, page, size }
}

export const redeem = ({ goodsId, requestId }) =>
  request('/orders', {
    method: 'POST',
    body: { goodsId },
    headers: requestId ? { 'X-Request-Id': requestId } : {}
  })
