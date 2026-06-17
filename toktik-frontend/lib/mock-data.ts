import type { Video } from './types'

/**
 * 历史离线演示数据。
 * 当前主链路已切到后端真实接口，保留该文件只用于断网排查 UI 展示问题。
 */
export const MOCK_VIDEOS: Video[] = [
  {
    id: 'v_10086',
    title: '城市霓虹夜跑 · 当代赛博都市的呼吸感',
    src: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4',
    cover: '/covers/neon-city.png',
    user: { id: 'u_01', username: 'neon_runner', avatar: '/avatars/avatar-1.png' },
    likes: 12840,
    liked: false,
    status: 1,
    createdAt: '2026-05-31T18:24:00Z',
    ownedByMe: false,
  },
  {
    id: 'v_10087',
    title: '一镜到底的海岸线日落，治愈系慢生活',
    src: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4',
    cover: '/covers/coast-sunset.png',
    user: { id: 'u_02', username: 'slow_wave', avatar: '/avatars/avatar-2.png' },
    likes: 8421,
    liked: true,
    status: 1,
    createdAt: '2026-06-01T09:10:00Z',
    ownedByMe: false,
  },
  {
    id: 'v_10088',
    title: '极简厨房 60 秒备餐挑战，氛围感拉满',
    src: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4',
    cover: '/covers/kitchen.png',
    user: { id: 'u_me', username: 'me_creator', avatar: '/avatars/avatar-me.png' },
    likes: 23901,
    liked: false,
    status: 1,
    createdAt: '2026-06-02T14:02:00Z',
    ownedByMe: true,
  },
  {
    id: 'v_10089',
    title: '山地骑行第一视角，肾上腺素飙升',
    src: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4',
    cover: '/covers/mountain-bike.png',
    user: { id: 'u_03', username: 'trail_blaze', avatar: '/avatars/avatar-3.png' },
    likes: 5630,
    liked: false,
    status: 1,
    createdAt: '2026-06-03T07:48:00Z',
    ownedByMe: false,
  },
  {
    id: 'v_10090',
    title: '复古胶片色调街拍，每一帧都是壁纸',
    src: 'https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4',
    cover: '/covers/film-street.png',
    user: { id: 'u_04', username: 'film_grain', avatar: '/avatars/avatar-4.png' },
    likes: 17204,
    liked: true,
    status: 1,
    createdAt: '2026-06-04T20:31:00Z',
    ownedByMe: false,
  },
]

/** 我发布的视频 — 用于「我的视频管理页」服务端分页演示 */
export const MY_VIDEOS: Video[] = Array.from({ length: 23 }).map((_, i) => {
  const covers = [
    '/covers/neon-city.png',
    '/covers/coast-sunset.png',
    '/covers/kitchen.png',
    '/covers/mountain-bike.png',
    '/covers/film-street.png',
  ]
  const titles = [
    '深夜剪辑 · 灵感速记',
    '一条关于光影的小练习',
    '周末 vlog 第',
    '产品开箱实拍',
    '咖啡拉花的 100 种方式',
  ]
  // 离线场景模拟两条他人视频，帮助单独调试删除确认与 403 提示
  const ownedByMe = i !== 4 && i !== 11
  return {
    id: `v_2${String(1000 + i).padStart(4, '0')}`,
    title: `${titles[i % titles.length]} ${i + 1}`,
    src: MOCK_VIDEOS[i % MOCK_VIDEOS.length].src,
    cover: covers[i % covers.length],
    user: ownedByMe
      ? { id: 'u_me', username: 'me_creator', avatar: '/avatars/avatar-me.png' }
      : { id: 'u_other', username: 'someone_else', avatar: '/avatars/avatar-1.png' },
    likes: ((i * 7919 + 3137) % 39000) + 800,
    liked: false,
    status: 1,
    // 固定基准时间，避免 SSR/CSR hydration 不一致
    createdAt: new Date(1749312000000 - i * 86400000 * 1.7).toISOString(),
    ownedByMe,
  }
})
