import { request, delay, isMock } from './client'
import { state, recountGroups, recountMaps, saveMaps, mapById } from '@/mock/state'
import { agentById, abilityById, detailOf } from '@/mock/data'

const PAGE_MAX = 50

/* ---------------- A01–A06 账号与用户 ---------------- */

export async function login({ account, password }) {
  if (!account || !password) throw new Error('请输入账号与密码')
  if (isMock()) {
    const nick = account.includes('@') ? account.split('@')[0] : account
    return delay({
      token: 'local.' + Date.now(),
      refreshToken: 'local.refresh.' + Date.now(),
      user: {
        id: 'u1',
        nickname: nick || 'Kuro',
        role: account.includes('admin') ? 'admin' : 'creator',
        points: state.points.balance
      }
    }, 420)
  }
  return request('/auth/login', { method: 'POST', body: { account, password } })
}

export async function register({ account, password, nickname }) {
  if (!account || !password) throw new Error('请填写完整注册信息')
  if (password.length < 8) throw new Error('密码至少 8 位')
  if (isMock()) return delay({ userId: 'u1', nickname: nickname || account, token: 'local.' + Date.now() }, 420)
  return request('/auth/register', { method: 'POST', body: { account, password, nickname } })
}

export async function logout() {
  if (isMock()) return delay({ ok: true }, 120)
  return request('/auth/logout', { method: 'POST' })
}

export async function getMe() {
  if (isMock()) return delay({ id: 'u1', nickname: 'Kuro', role: 'creator', points: state.points.balance })
  return request('/users/me')
}

/* ---------------- A07–A09 字典 ---------------- */

export async function getMaps() {
  if (isMock()) return delay(state.maps)
  return request('/catalog/maps')
}

export async function getAgents(mapId) {
  if (isMock()) {
    const ids = new Set(state.lineups.filter((l) => !mapId || l.mapId === mapId).map((l) => l.agentId))
    return delay(state.agents.filter((a) => ids.has(a.id)).map((a) => ({ ...a, lineupCount: state.lineups.filter((l) => l.agentId === a.id && (!mapId || l.mapId === mapId)).length })))
  }
  return request(`/catalog/maps/${mapId}/agents`)
}

export async function getAbilities(agentId) {
  if (isMock()) {
    const a = agentById(agentId)
    return delay(a ? a.abilities : [])
  }
  return request(`/catalog/agents/${agentId}/abilities`)
}

/* ---------------- A10–A14 点位 ---------------- */

export async function listLineups({ mapId, side, agentId, abilityId, q, page = 1, size = 10 } = {}) {
  if (isMock()) {
    let rows = state.lineups.slice()
    if (mapId) rows = rows.filter((l) => l.mapId === mapId)
    if (side) rows = rows.filter((l) => l.side === side)
    if (agentId) rows = rows.filter((l) => l.agentId === agentId)
    if (abilityId) rows = rows.filter((l) => l.abilityId === abilityId)
    if (q) {
      const kw = q.trim().toLowerCase()
      rows = rows.filter((l) => {
        const m = mapById(l.mapId)
        const a = agentById(l.agentId)
        const ab = abilityById(l.abilityId)
        return [l.title, l.area, m?.nameCn, m?.code, a?.nameCn, a?.code, ab?.nameCn, ...l.tags]
          .filter(Boolean).join(' ').toLowerCase().includes(kw)
      })
    }
    rows.sort((x, y) => y.collections - x.collections)
    const s = Math.min(Number(size) || 10, PAGE_MAX)
    const total = rows.length
    const slice = rows.slice((page - 1) * s, page * s)
    return delay({ list: slice.map(decorate), total, page: Number(page), size: s })
  }
  return request('/lineups', { query: { mapId, side, agentId, abilityId, q, page, size } })
}

function decorate(l) {
  return {
    ...l,
    mapName: mapById(l.mapId)?.nameCn,
    mapCode: mapById(l.mapId)?.code,
    mapImage: mapById(l.mapId)?.image || null,
    agentName: agentById(l.agentId)?.nameCn,
    abilityName: abilityById(l.abilityId)?.nameCn,
    abilityKey: abilityById(l.abilityId)?.keyBind,
    stale: daysSince(l.verifiedAt) > 90
  }
}

function daysSince(dateStr) {
  const then = new Date(dateStr + 'T00:00:00')
  return Math.floor((Date.now() - then.getTime()) / 86400000)
}

export async function getLineup(id) {
  if (isMock()) {
    const l = state.lineups.find((x) => x.id === id)
    if (!l) throw new Error('点位不存在')
    const d = detailOf(id)
    return delay({
      ...decorate(l),
      ...d,
      steps: [
        { key: 'station', title: '站位', index: 1 },
        { key: 'crosshair', title: '准星', index: 2 },
        { key: 'landing', title: '落点', index: 3 }
      ]
    })
  }
  return request(`/lineups/${id}`)
}

export async function getRelated(id) {
  if (isMock()) {
    const l = state.lineups.find((x) => x.id === id)
    if (!l) return delay([])
    return delay(state.lineups.filter((x) => x.id !== id && x.mapId === l.mapId).slice(0, 3).map(decorate))
  }
  return request(`/lineups/${id}/related`)
}

/* ---------------- A15–A19 收藏 ---------------- */

export async function getCollections() {
  if (isMock()) {
    recountGroups()
    return delay({ groups: state.groups, items: state.items.slice(), total: state.items.length })
  }
  return request('/collections')
}

export async function createGroup(name) {
  if (!name) throw new Error('请填写分组名')
  if (isMock()) {
    const g = { id: 'g-' + Date.now(), name, count: 0 }
    state.groups.push(g)
    return delay(g, 180)
  }
  return request('/collections', { method: 'POST', body: { name } })
}

export async function addToCollection({ groupId, lineupId }) {
  if (isMock()) {
    const exists = state.items.find((i) => i.lineupId === lineupId && i.groupId === groupId)
    if (exists) throw new Error('该点位已在此分组中')
    const item = { id: 'ci-' + Date.now(), groupId, lineupId, createdAt: new Date().toISOString().slice(0, 10) }
    state.items.push(item)
    recountGroups()
    return delay({ itemId: item.id }, 260)
  }
  return request(`/collections/${groupId}/items`, { method: 'POST', body: { lineupId } })
}

export async function removeFromCollection(itemId) {
  if (isMock()) {
    const i = state.items.findIndex((x) => x.id === itemId)
    if (i >= 0) state.items.splice(i, 1)
    recountGroups()
    return delay({ ok: true }, 200)
  }
  return request(`/collections/items/${itemId}`, { method: 'DELETE' })
}

export async function isCollected(lineupId) {
  if (isMock()) return delay(state.items.some((i) => i.lineupId === lineupId), 90)
  return request('/collections/contains', { query: { lineupId } })
}

/* ---------------- A20–A23 / A36 投稿与审核 ---------------- */

export async function uploadImage(file) {
  if (isMock()) return delay({ objectKey: 'mock/' + (file?.name || 'img') + '/' + Date.now(), url: '' }, 500)
  const fd = new FormData()
  fd.append('file', file)
  return request('/files', { method: 'POST', body: fd })
}

export async function submitLineup(payload) {
  if (isMock()) {
    const s = {
      id: 'S-' + (2200 + state.submissions.length + 1),
      title: payload.title,
      mapId: payload.mapId,
      agentId: payload.agentId,
      status: 'pending',
      createdAt: new Date().toISOString().slice(0, 16).replace('T', ' '),
      reason: ''
    }
    state.submissions.unshift(s)
    return delay({ submissionId: s.id, status: 'pending' }, 620)
  }
  return request('/submissions', { method: 'POST', body: payload })
}

export async function mySubmissions({ page = 1, size = 10 } = {}) {
  if (isMock()) {
    const rows = state.submissions.map((s) => ({
      ...s,
      mapName: mapById(s.mapId)?.nameCn,
      mapCode: mapById(s.mapId)?.code,
      mapImage: mapById(s.mapId)?.image || null,
      agentName: agentById(s.agentId)?.nameCn,
      abilityName: abilityById(s.abilityId)?.nameCn
    }))
    return delay({ list: rows, total: rows.length, page, size })
  }
  return request('/submissions/mine', { query: { page, size } })
}

export async function getSubmission(id) {
  if (isMock()) return delay(state.submissions.find((s) => s.id === id))
  return request(`/submissions/${id}`)
}

export async function reviewSubmission({ id, pass, reason, reviewerId = 'u9' }) {
  if (isMock()) {
    const s = state.submissions.find((x) => x.id === id)
    if (!s) throw new Error('投稿不存在')
    s.status = pass ? 'approved' : 'rejected'
    s.reason = pass ? '' : reason
    if (pass) {
      state.points.balance += 50
      state.points.totalEarned += 50
      state.records.unshift({
        id: 'p-' + Date.now(),
        source: `投稿被采纳 · ${s.id}`,
        change: 50,
        balance: state.points.balance,
        time: new Date().toISOString().slice(0, 19).replace('T', ' ')
      })
    }
    return delay({ ok: true }, 380)
  }
  return request(`/submissions/${id}/review`, { method: 'PUT', body: { pass, reason, reviewerId } })
}

/* ---------------- A24–A28 积分 ---------------- */

export async function getPointsAccount() {
  if (isMock()) return delay({ ...state.points })
  return request('/points/account')
}

export async function checkin() {
  if (isMock()) {
    if (state.points.checkedToday) throw new Error('今日已签到')
    state.points.checkedToday = true
    state.points.balance += 10
    state.points.totalEarned += 10
    state.records.unshift({
      id: 'p-' + Date.now(),
      source: '签到',
      change: 10,
      balance: state.points.balance,
      time: new Date().toISOString().slice(0, 19).replace('T', ' ')
    })
    return delay({ gained: 10, balance: state.points.balance }, 300)
  }
  return request('/points/checkin', { method: 'POST' })
}

export async function getPointsRecords({ page = 1, size = 10, source } = {}) {
  if (isMock()) {
    let rows = state.records.slice()
    if (source) rows = rows.filter((r) => r.source.includes(source))
    return delay({ list: rows.slice((page - 1) * size, page * size), total: rows.length, page, size })
  }
  return request('/points/records', { query: { page, size, source } })
}

/* ---------------- A29–A32 商城 ---------------- */

export async function getGoods({ type, page = 1, size = 20 } = {}) {
  if (isMock()) {
    let rows = state.goods.slice()
    if (type) rows = rows.filter((g) => g.type === type)
    return delay({ list: rows, total: rows.length, page, size })
  }
  return request('/goods', { query: { type, page, size } })
}

export async function redeem({ goodsId, couponId }) {
  if (isMock()) {
    const g = state.goods.find((x) => x.id === goodsId)
    if (!g) throw new Error('商品不存在')
    if (g.stock <= 0) throw new Error('库存不足')
    if (state.points.balance < g.points) throw new Error('积分不足')
    g.stock -= 1
    state.points.balance -= g.points
    state.records.unshift({
      id: 'p-' + Date.now(),
      source: `兑换 · ${g.name}`,
      change: -g.points,
      balance: state.points.balance,
      time: new Date().toISOString().slice(0, 19).replace('T', ' ')
    })
    const order = {
      orderNo: 'R' + Date.now(),
      goodsName: g.name,
      pointsCost: g.points,
      status: 'SUCCESS',
      createdAt: new Date().toISOString().slice(0, 19).replace('T', ' ')
    }
    state.orders.unshift(order)
    return delay(order, 780)
  }
  return request('/orders', { method: 'POST', body: { goodsId, couponId } })
}

export async function getOrders() {
  if (isMock()) return delay(state.orders.slice())
  return request('/orders')
}

/* ---------------- A33–A35 / A38 运营 ---------------- */

export async function getDashboard() {
  if (isMock()) return delay({ ...(await import('@/mock/data')).adminStats })
  return request('/admin/dashboard')
}

export async function getExpired({ page = 1, size = 10 } = {}) {
  if (isMock()) {
    const rows = state.expired.map((e) => ({ ...e, mapName: mapById(e.mapId)?.nameCn, mapCode: mapById(e.mapId)?.code, mapImage: mapById(e.mapId)?.image || null, agentName: agentById(e.agentId)?.nameCn, abilityName: abilityById(e.abilityId)?.nameCn }))
    return delay({ list: rows, total: rows.length, page, size })
  }
  return request('/admin/lineups/expired', { query: { page, size } })
}

export async function batchOffline(ids) {
  if (isMock()) {
    state.expired = state.expired.filter((e) => !ids.includes(e.id))
    return delay({ affected: ids.length }, 360)
  }
  return request('/admin/lineups/batch-offline', { method: 'POST', body: { ids } })
}

/* ---------------- 地图管理（运营） ---------------- */

function slug(text) {
  return String(text || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '')
}

export async function createMap({ code, nameCn, sites, note, image = null }) {
  const key = slug(code)
  if (!key) throw new Error('请填写地图代号，例如 ASCENT')
  if (!nameCn?.trim()) throw new Error('请填写地图名称')
  if (state.maps.some((m) => m.id === key || m.code.toLowerCase() === code.trim().toLowerCase())) {
    throw new Error('这个地图代号已经存在')
  }
  if (isMock()) {
    const m = {
      id: key,
      code: code.trim().toUpperCase(),
      nameCn: nameCn.trim(),
      sites: (sites || []).map((s) => String(s).trim()).filter(Boolean),
      note: note?.trim() || '运营新增地图',
      image: image || null,
      lineupCount: 0,
      tone: 20,
      custom: true
    }
    state.maps.push(m)
    recountMaps()
    saveMaps()
    return delay(m, 420)
  }
  return request('/admin/maps', { method: 'POST', body: { code, nameCn, sites, note, image } })
}

export async function updateMap({ id, image, nameCn, sites, note }) {
  const m = state.maps.find((x) => x.id === id)
  if (!m) throw new Error('地图不存在')
  if (isMock()) {
    if (image !== undefined) m.image = image
    if (nameCn !== undefined) m.nameCn = nameCn
    if (sites !== undefined) m.sites = sites
    if (note !== undefined) m.note = note
    saveMaps()
    return delay({ ...m }, 320)
  }
  return request(`/admin/maps/${id}`, { method: 'PUT', body: { image, nameCn, sites, note } })
}



/* ---------------- 版本复核（管理员手动圈定影响范围） ---------------- */

export async function getRecheckCandidates({ mapIds = [], agentIds = [] } = {}) {
  if (isMock()) {
    let rows = state.lineups.slice()
    if (mapIds.length) rows = rows.filter((l) => mapIds.includes(l.mapId))
    if (agentIds.length) rows = rows.filter((l) => agentIds.includes(l.agentId))
    rows.sort((a, b) => (a.verifiedAt < b.verifiedAt ? -1 : 1))
    return delay({ list: rows.map(decorate), total: rows.length }, 260)
  }
  return request('/admin/rechecks/candidates', { method: 'POST', body: { mapIds, agentIds } })
}

/** valid=true：确认仍有效，刷新校验时间与版本；false：判定失效并下架 */
export async function confirmRecheck({ id, valid, version }) {
  if (isMock()) {
    const l = state.lineups.find((x) => x.id === id)
    if (!l) throw new Error('点位不存在')
    if (valid) {
      l.verifiedAt = new Date().toISOString().slice(0, 10)
      if (version) l.gameVersion = version
    } else {
      const i = state.lineups.indexOf(l)
      if (i >= 0) state.lineups.splice(i, 1)
      recountMaps()
    }
    return delay({ ok: true }, 180)
  }
  return request(`/admin/lineups/${id}/recheck`, { method: 'PUT', body: { valid, version } })
}
