/**
 * 高保真前端的本地数据源（G1 阶段无后端）。
 * 结构与 C04/C05/C06/C07/C03/C08 的接口出参保持一致，
 * G2 之后把 api/index.js 的 mock 分支切到真实请求即可，视图层不用改。
 */

export const maps = [
  { id: 'ascent', code: 'ASCENT', nameCn: '隐世修所', sites: ['A', 'B', 'MID'], lineupCount: 186, tone: 18, note: '双点位 + 中门控制' },
  { id: 'haven', code: 'HAVEN', nameCn: '亚海悬城', sites: ['A', 'B', 'C'], lineupCount: 142, tone: 32, note: '三点位，防守轮转距离长' },
  { id: 'bind', code: 'BIND', nameCn: '源工重镇', sites: ['A', 'B'], lineupCount: 97, tone: 8, note: '无中路，传送门改变动线' },
  { id: 'split', code: 'SPLIT', nameCn: '霓虹町', sites: ['A', 'B', 'MID'], lineupCount: 163, tone: 44, note: '高低差大，绳索决定交火角度' },
  { id: 'breeze', code: 'BREEZE', nameCn: '微风岛屿', sites: ['A', 'B'], lineupCount: 74, tone: 52, note: '长距离，狙击与烟位价值高' },
  { id: 'pearl', code: 'PEARL', nameCn: '深海明珠', sites: ['A', 'B', 'MID'], lineupCount: 118, tone: 26, note: '无传送，纯地面推进' }
]

export const agents = [
  {
    id: 'sova', code: 'SOVA', nameCn: '猎枭', role: '先手', roleKey: 'initiator',
    abilities: [
      { id: 'sova-q', nameCn: '震荡箭', keyBind: 'Q' },
      { id: 'sova-e', nameCn: '侦查箭', keyBind: 'E' },
      { id: 'sova-c', nameCn: '枭之本能', keyBind: 'C' },
      { id: 'sova-x', nameCn: '猎手之怒', keyBind: 'X' }
    ]
  },
  {
    id: 'fade', code: 'FADE', nameCn: '黑梦', role: '先手', roleKey: 'initiator',
    abilities: [
      { id: 'fade-q', nameCn: '惊惧', keyBind: 'Q' },
      { id: 'fade-e', nameCn: '窥视', keyBind: 'E' },
      { id: 'fade-c', nameCn: '徘徊', keyBind: 'C' },
      { id: 'fade-x', nameCn: '猎杀', keyBind: 'X' }
    ]
  },
  {
    id: 'brimstone', code: 'BRIMSTONE', nameCn: '布史东', role: '控场', roleKey: 'controller',
    abilities: [
      { id: 'brim-q', nameCn: '燃烧弹', keyBind: 'Q' },
      { id: 'brim-e', nameCn: '烟幕', keyBind: 'E' },
      { id: 'brim-c', nameCn: '激励信标', keyBind: 'C' },
      { id: 'brim-x', nameCn: '轨道打击', keyBind: 'X' }
    ]
  },
  {
    id: 'cypher', code: 'CYPHER', nameCn: '零', role: '哨卫', roleKey: 'sentinel',
    abilities: [
      { id: 'cy-q', nameCn: '电子烟', keyBind: 'Q' },
      { id: 'cy-e', nameCn: '监控', keyBind: 'E' },
      { id: 'cy-c', nameCn: '陷阱线', keyBind: 'C' },
      { id: 'cy-x', nameCn: '神经窃取', keyBind: 'X' }
    ]
  },
  {
    id: 'omen', code: 'OMEN', nameCn: '幽影', role: '控场', roleKey: 'controller',
    abilities: [
      { id: 'om-q', nameCn: '幽暗之触', keyBind: 'Q' },
      { id: 'om-e', nameCn: '遮蔽', keyBind: 'E' },
      { id: 'om-c', nameCn: '暗影步', keyBind: 'C' },
      { id: 'om-x', nameCn: '从阴影中来', keyBind: 'X' }
    ]
  },
  {
    id: 'jett', code: 'JETT', nameCn: '捷风', role: '决斗', roleKey: 'duelist',
    abilities: [
      { id: 'je-q', nameCn: '上升气流', keyBind: 'Q' },
      { id: 'je-e', nameCn: '疾风', keyBind: 'E' },
      { id: 'je-c', nameCn: '顺风', keyBind: 'C' },
      { id: 'je-x', nameCn: '刃舞', keyBind: 'X' }
    ]
  }
]

const raw = [
  ['L-1042', 'ascent', 'attack', 'sova', 'sova-e', 'A 大', 'A 大门口 · 封警家', 1, 214, 3120, '2026-10-28', 'v12.08', 'Kuro', 1, ['封锁视野', '单点']],
  ['L-1038', 'ascent', 'attack', 'sova', 'sova-q', 'A 大', 'A 大 · 震荡箭反清角', 2, 96, 1440, '2026-10-21', 'v12.08', 'Kuro', 2, ['反清', '配合']],
  ['L-0994', 'ascent', 'attack', 'brimstone', 'brim-e', 'MID', '中门口 · 三连烟推中', 3, 341, 5210, '2026-10-30', 'v12.08', 'Sable', 1, ['封锁视野', '控图']],
  ['L-0971', 'ascent', 'defense', 'cypher', 'cy-c', 'A', 'A 点 · 陷阱线守管', 2, 128, 2030, '2026-09-18', 'v12.05', 'Lin', 2, ['守点', '信息']],
  ['L-1102', 'ascent', 'attack', 'fade', 'fade-e', 'A 大', 'A 大 · 窥视开路', 1, 187, 2650, '2026-11-01', 'v12.08', 'Moth', 1, ['反清', '信息']],
  ['L-1061', 'haven', 'attack', 'sova', 'sova-e', 'A', 'A 长 · 封天台', 2, 154, 2300, '2026-10-26', 'v12.08', 'Kuro', 2, ['封锁视野']],
  ['L-1044', 'haven', 'defense', 'omen', 'om-e', 'C', 'C 点 · 遮蔽拆点', 3, 88, 1180, '2026-10-12', 'v12.05', 'Vex', 3, ['守点', '残局']],
  ['L-1002', 'haven', 'attack', 'brimstone', 'brim-q', 'B', 'B 车库 · 燃烧弹逼位', 2, 73, 970, '2026-09-29', 'v12.05', 'Sable', 2, ['逼位']],
  ['L-0987', 'bind', 'attack', 'brimstone', 'brim-e', 'B', 'B 长 · 双烟切钩子', 3, 265, 4180, '2026-10-24', 'v12.08', 'Sable', 1, ['封锁视野', '控图']],
  ['L-0955', 'split', 'defense', 'sova', 'sova-e', 'MID', '中塔 · 侦查箭看 B 长', 2, 143, 2210, '2026-10-08', 'v12.05', 'Kuro', 2, ['信息']],
  ['L-0921', 'split', 'attack', 'jett', 'je-c', 'A', 'A 点 · 顺风上箱', 1, 312, 4890, '2026-10-19', 'v12.08', 'Rin', 3, ['突破']],
  ['L-0899', 'breeze', 'attack', 'sova', 'sova-q', 'A', 'A 大 · 远点震荡', 3, 64, 810, '2026-09-11', 'v12.03', 'Kuro', 3, ['反清']],
  ['L-0877', 'pearl', 'attack', 'fade', 'fade-e', 'B', 'B 长 · 窥视压烟', 2, 119, 1760, '2026-10-31', 'v12.08', 'Moth', 2, ['反清', '信息']],
  ['L-0854', 'pearl', 'defense', 'cypher', 'cy-e', 'A', 'A 点 · 监控盯拱门', 1, 97, 1340, '2026-09-25', 'v12.05', 'Lin', 1, ['守点', '信息']]
]

const curated = raw.map((r) => ({
  id: r[0],
  mapId: r[1],
  side: r[2],
  agentId: r[3],
  abilityId: r[4],
  area: r[5],
  title: r[6],
  difficulty: r[7],
  collections: r[8],
  views: r[9],
  verifiedAt: r[10],
  gameVersion: r[11],
  author: r[12],
  seed: r[13],
  tags: r[14]
}))

/**
 * 在精选样本之外补齐「地图 × 英雄」组合，让筛选器每一层都有结果，
 * 同时保证 地图卡片上的点位数 = 该地图真实条目数（验收 V04 的口径）。
 */
const AREAS = {
  ascent: ['A 大', 'A 点', '中门', 'B 主'],
  haven: ['A 长', 'B 车库', 'C 点', '中窗'],
  bind: ['A 短', 'B 长', '钩子', '浴室'],
  split: ['A 坡', '中塔', 'B 主', '绳索'],
  breeze: ['A 大', '中门', 'B 长', '洞穴'],
  pearl: ['A 主', 'B 长', '中庭', '拱门']
}
const SUFFIX = ['封角', '单点', '反清', '控图', '守点', '残局', '连招', '逼位']
const AUTHORS = ['Kuro', 'Sable', 'Lin', 'Moth', 'Vex', 'Rin']

const generated = []
let cursor = 1300
maps.forEach((m, mi) => {
  agents.forEach((a, ai) => {
    for (let k = 0; k < 2; k++) {
      const side = (mi + ai + k) % 2 === 0 ? 'attack' : 'defense'
      const ability = a.abilities[(mi + k) % a.abilities.length]
      const area = AREAS[m.id][(ai + k) % AREAS[m.id].length]
      const suffix = SUFFIX[(mi * 3 + ai + k) % SUFFIX.length]
      generated.push({
        id: `L-${cursor++}`,
        mapId: m.id,
        side,
        agentId: a.id,
        abilityId: ability.id,
        area,
        title: `${area} · ${ability.nameCn}${suffix}`,
        difficulty: ((mi + ai + k) % 3) + 1,
        collections: 20 + ((mi * 17 + ai * 29 + k * 13) % 180),
        views: 400 + ((mi * 311 + ai * 197 + k * 91) % 3000),
        verifiedAt: ['2026-10-24', '2026-10-12', '2026-09-30', '2026-07-18'][(mi + ai + k) % 4],
        gameVersion: (mi + ai + k) % 5 === 0 ? 'v12.05' : 'v12.08',
        author: AUTHORS[(mi + ai) % AUTHORS.length],
        seed: 1 + ((mi * 7 + ai * 3 + k) % 12),
        tags: [[suffix, '示意'][0], '已校验']
      })
    }
  })
})

export const lineups = curated.concat(generated)

// 地图卡上的点位数直接由真实条目推导，避免两处数字对不上
maps.forEach((m) => {
  m.lineupCount = lineups.filter((l) => l.mapId === m.id).length
})

/** 详情补充字段：站位 / 准星 / 落点三步说明与提示 */
export const lineupDetails = {
  'L-1042': {
    stepNotes: [
      '贴在 A 大门口左侧的箱体凹槽，背部贴墙，准星高度与门框上沿齐平。',
      '对准警家方向第二根灯柱与屋檐交界处，准星中心落在阴影边缘。',
      '箭落点在警家出口内侧，可覆盖两名守方轮转位，落地后 1.2 秒开始生效。'
    ],
    tip: '必须在 3 秒内完成站位到释放，否则守方会先听到拉弓声。',
    videoRef: null
  }
}

/** 通用兜底说明，避免只有一条点位有文字 */
export function detailOf(id) {
  return (
    lineupDetails[id] || {
      stepNotes: [
        '站位贴近掩体边缘，保持身体三分之一露出，便于快速撤回。',
        '准星压在目标区域的固定参照物上，不要跟移动目标。',
        '落点确认后立刻报点，队友按落点位置同步推进。'
      ],
      tip: '版本更新后需重新校验落点，超过 90 天会进入待复核。',
      videoRef: null
    }
  )
}

export const collectionGroups = [
  { id: 'all', name: '全部', count: 0 },
  { id: 'g-attack-smoke', name: '进攻烟', count: 3 },
  { id: 'g-defense-arrow', name: '防守箭', count: 2 },
  { id: 'g-clutch', name: '残局', count: 2 }
]

export const collectionItems = [
  { id: 'ci-1', groupId: 'g-attack-smoke', lineupId: 'L-1042', createdAt: '2026-10-29' },
  { id: 'ci-2', groupId: 'g-attack-smoke', lineupId: 'L-0994', createdAt: '2026-10-29' },
  { id: 'ci-3', groupId: 'g-attack-smoke', lineupId: 'L-0987', createdAt: '2026-10-30' },
  { id: 'ci-4', groupId: 'g-defense-arrow', lineupId: 'L-0955', createdAt: '2026-10-31' },
  { id: 'ci-5', groupId: 'g-defense-arrow', lineupId: 'L-1061', createdAt: '2026-11-01' },
  { id: 'ci-6', groupId: 'g-clutch', lineupId: 'L-1044', createdAt: '2026-11-02' },
  { id: 'ci-7', groupId: 'g-clutch', lineupId: 'L-1102', createdAt: '2026-11-02' }
]

export const pointsAccount = { balance: 340, totalEarned: 470, checkedToday: false }

export const pointsRecords = [
  { id: 'p1', source: '签到', change: 10, balance: 340, time: '2026-11-02 09:12:03' },
  { id: 'p2', source: '兑换 · 作者徽章·铜', change: -120, balance: 330, time: '2026-11-01 21:47:10' },
  { id: 'p3', source: '投稿被采纳 · L-1042', change: 50, balance: 450, time: '2026-10-28 16:20:44' },
  { id: 'p4', source: '签到', change: 10, balance: 400, time: '2026-10-28 08:55:12' },
  { id: 'p5', source: '签到', change: 10, balance: 390, time: '2026-10-27 09:03:58' },
  { id: 'p6', source: '投稿被采纳 · L-1038', change: 50, balance: 380, time: '2026-10-21 19:32:06' }
]

export const goods = [
  { id: 'gr-01', name: '作者徽章 · 铜', type: '徽章', points: 120, stock: 999, note: '展示在点位详情页作者名旁' },
  { id: 'gr-02', name: '点位包 · 隐世修所 A 大', type: '点位包', points: 260, stock: 41, note: '12 条已验证点位，含三连图' },
  { id: 'gr-03', name: '点位包 · 亚海悬城 B', type: '点位包', points: 300, stock: 18, note: '9 条点位，覆盖进攻与防守' },
  { id: 'gr-04', name: '称号 · 战术顾问', type: '称号', points: 600, stock: 12, note: '个人页限定称谓，30 天有效' },
  { id: 'gr-05', name: '限定周边 · 桌垫', type: '周边', points: 900, stock: 3, note: '实物周边，兑换后 7 个工作日内寄出' },
  { id: 'gr-06', name: '作者徽章 · 银', type: '徽章', points: 480, stock: 0, note: '累计被采纳 5 条后解锁' }
]

export const submissions = [
  {
    id: 'S-2201', title: 'A 大 · 单向烟压警家', mapId: 'ascent', agentId: 'sova', abilityId: 'sova-e',
    side: 'attack', area: 'A 大', status: 'pending', createdAt: '2026-11-02 22:10', reason: '',
    author: 'Moth', seed: 4,
    desc: '贴 A 大门口左侧箱体，准星压在警家灯柱与屋檐交界，落点覆盖警家出口与轮转位。'
  },
  {
    id: 'S-2198', title: 'B 长 · 封钩子双烟', mapId: 'bind', agentId: 'brimstone', abilityId: 'brim-e',
    side: 'attack', area: 'B 长', status: 'approved', createdAt: '2026-10-24 18:02', reason: '',
    author: 'Sable', seed: 2,
    desc: '两段烟分别封钩子与浴室口，间隔 1.5 秒释放，避免守方从侧面绕出。'
  },
  {
    id: 'S-2187', title: 'A 长 · 封天台', mapId: 'haven', agentId: 'sova', abilityId: 'sova-q',
    side: 'attack', area: 'A 长', status: 'approved', createdAt: '2026-10-26 11:41', reason: '',
    author: 'Kuro', seed: 6,
    desc: '贴 A 长右侧墙，准星对天台边缘，箭落点在台阶外侧可覆盖两名守方。'
  },
  {
    id: 'S-2170', title: 'C 点 · 遮蔽拆点', mapId: 'haven', agentId: 'omen', abilityId: 'om-e',
    side: 'defense', area: 'C 点', status: 'rejected', createdAt: '2026-10-11 20:15',
    reason: '第三张落点图遮挡了关键参照物，无法判断落点位置，请补拍。',
    author: 'Vex', seed: 3,
    desc: 'C 点回防时用遮蔽切断枪线，配合队友从后台绕出。'
  }
]

export const adminStats = {
  lineups: 1284,
  pending: 23,
  users: 3120,
  redeemToday: 18,
  weekly: [12, 18, 15, 26, 31, 22, 28],
  staleSoon: 47
}

export const expiredLineups = [
  {
    id: 'L-0702', title: 'B 点 · 老版封烟', mapId: 'bind', agentId: 'brimstone', abilityId: 'brim-e',
    side: 'attack', area: 'B 点', gameVersion: 'v11.09', verifiedAt: '2026-06-14', days: 142,
    author: 'Sable', seed: 5,
    desc: '旧版 B 点封烟位，新版本墙体改动后落点偏移，需重新校验。'
  },
  {
    id: 'L-0688', title: '中门 · 侦查箭看管', mapId: 'ascent', agentId: 'sova', abilityId: 'sova-e',
    side: 'defense', area: '中门', gameVersion: 'v11.09', verifiedAt: '2026-06-21', days: 135,
    author: 'Kuro', seed: 1,
    desc: '中门侦查箭覆盖 A 短与管口，版本更新后音效判定范围变化。'
  },
  {
    id: 'L-0651', title: 'A 大 · 顺风上箱', mapId: 'split', agentId: 'jett', abilityId: 'je-c',
    side: 'attack', area: 'A 大', gameVersion: 'v11.04', verifiedAt: '2026-07-02', days: 124,
    author: 'Rin', seed: 7,
    desc: '顺风上 A 大高箱的位移点，新版本箱体高度调整后落点变化。'
  }
]

export const heroes = [
  { id: 'u1', nickname: 'Kuro', role: 'creator', points: 340, badge: '铜', joined: '2026-08-12' },
  { id: 'u9', nickname: '审核员 · 陈', role: 'admin', points: 0, badge: '', joined: '2026-08-01' }
]

export function mapById(id) {
  return maps.find((m) => m.id === id)
}
export function agentById(id) {
  return agents.find((a) => a.id === id)
}
export function abilityById(id) {
  for (const a of agents) {
    const found = a.abilities.find((x) => x.id === id)
    if (found) return { ...found, agentId: a.id }
  }
  return null
}
