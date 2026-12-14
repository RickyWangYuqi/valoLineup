import { reactive } from 'vue'
import {
  maps as defaultMaps, agents, lineups, collectionGroups, collectionItems,
  pointsAccount, pointsRecords, goods, submissions, expiredLineups
} from './data'

const MAPS_KEY = 'vl_maps_v1'

function loadMaps() {
  try {
    const raw = localStorage.getItem(MAPS_KEY)
    if (raw) {
      const arr = JSON.parse(raw)
      if (Array.isArray(arr) && arr.length) {
        return arr.map((m) => ({ ...m, sites: m.sites || [], image: m.image || null }))
      }
    }
  } catch {
    /* 缓存损坏时回落到内置地图 */
  }
  return defaultMaps.map((m) => ({ ...m, image: null }))
}

/** 前端内存态：G1 期间替代后端，地图底图与新地图在本地留档 */
export const state = reactive({
  maps: loadMaps(),
  agents,
  lineups,
  groups: collectionGroups.map((g) => ({ ...g })),
  items: collectionItems.map((i) => ({ ...i })),
  points: { ...pointsAccount },
  records: pointsRecords.map((r) => ({ ...r })),
  goods: goods.map((g) => ({ ...g })),
  submissions: submissions.map((s) => ({ ...s })),
  expired: expiredLineups.map((e) => ({ ...e })),
  orders: []
})

export function recountGroups() {
  state.groups.forEach((g) => {
    g.count = g.id === 'all' ? state.items.length : state.items.filter((i) => i.groupId === g.id).length
  })
}

export function recountMaps() {
  state.maps.forEach((m) => {
    m.lineupCount = state.lineups.filter((l) => l.mapId === m.id).length
  })
}

/** 只持久化可序列化字段，避免把排班数据写进缓存 */
export function saveMaps() {
  const slim = state.maps.map(({ id, code, nameCn, sites, note, image, custom }) => ({
    id,
    code,
    nameCn,
    sites,
    note,
    image: image || null,
    custom: Boolean(custom)
  }))
  try {
    localStorage.setItem(MAPS_KEY, JSON.stringify(slim))
  } catch {
    /* 超出本地存储配额时忽略，仅保留内存态 */
  }
}

export function mapById(id) {
  return state.maps.find((m) => m.id === id)
}

recountGroups()
recountMaps()
