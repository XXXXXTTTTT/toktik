import type { Video } from './types'

// 统一后端地址入口，答辩/部署时只改环境变量，不散落修改每个请求
export const API_BASE_URL =
  process.env.NEXT_PUBLIC_TOKTIK_API_BASE_URL ?? 'http://localhost:8080'

export interface AuthSession {
  username: string
  token: string
  tokenHead: string
}

export interface BackendVideoView {
  // 后端 Long 已转成字符串，前端全程按 string 处理，避免 64 位主键被 JS Number 吃精度
  id: string
  userId: string
  title: string
  videoUrl: string
  coverUrl: string | null
  likesCount: number
  status: number
  createTime: string
  username: string | null
  avatar: string | null
  liked: boolean
  ownedByMe: boolean
}

export interface BackendPage<T> {
  pageNum: number
  pageSize: number
  totalPage: number
  total: number
  list: T[]
}

type ErrorMessage =
  | string
  | {
      error?: string
      msg?: string
      message?: string
    }
  | null
  | undefined

interface CommonResult<T> {
  code: number
  message: T | ErrorMessage
}

interface LoginPayload {
  token: string
  tokenHead: string
}

function buildUrl(path: string) {
  // 所有接口路径集中拼接，避免页面组件手写 localhost 造成环境切换困难
  return `${API_BASE_URL}${path}`
}

function authHeader(session: AuthSession | null): HeadersInit {
  if (!session?.token) return {}
  const tokenHead = session.tokenHead || 'Bearer '
  // Token 前缀使用后端返回值，防止前端硬编码 Bearer 后与服务端配置不一致
  return {
    Authorization: `${tokenHead}${session.token}`,
  }
}

async function readResult<T>(response: Response): Promise<T> {
  // 后端统一 CommonResult：HTTP 只表示链路通不通，业务成败统一看 code=0。
  const body = (await response.json()) as CommonResult<T>
  if (!response.ok || body.code !== 0) {
    throw new Error(extractErrorMessage(body.message, body.code, response.status))
  }
  // 成功响应把业务载荷直接放在 message，和课程项目中成熟 FastAPI 后端的约定保持一致。
  return body.message as T
}

function extractErrorMessage(message: ErrorMessage | unknown, code: number, status: number) {
  if (typeof message === 'string' && message.trim()) return message
  if (message && typeof message === 'object') {
    const payload = message as { error?: unknown; msg?: unknown; message?: unknown }
    // 失败响应固定带 error/msg，toast 优先展示 msg，括号中保留错误类型方便答辩和联调定位。
    if (typeof payload.msg === 'string' && payload.msg.trim()) {
      return typeof payload.error === 'string' && payload.error.trim()
        ? `${payload.error}：${payload.msg}`
        : payload.msg
    }
    if (typeof payload.message === 'string' && payload.message.trim()) return payload.message
    if (typeof payload.error === 'string' && payload.error.trim()) return payload.error
  }
  return responseErrorText(code, status)
}

function responseErrorText(code: number, status: number) {
  if (code !== 0) return `请求失败：${code}`
  return `请求失败：${status}`
}

async function request<T>(
  path: string,
  options: RequestInit = {},
  session: AuthSession | null = null,
) {
  // 轻量 fetch 拦截层：业务页面只传 session，Authorization 自动注入
  const response = await fetch(buildUrl(path), {
    ...options,
    headers: {
      ...(options.headers ?? {}),
      ...authHeader(session),
    },
  })
  return readResult<T>(response)
}

export function toFrontendVideo(video: BackendVideoView): Video {
  // 后端字段偏数据库语义，前端转换成播放器组件直接消费的 src/cover/user 结构
  return {
    id: video.id,
    title: video.title,
    src: absoluteAssetUrl(video.videoUrl),
    cover: absoluteAssetUrl(video.coverUrl) || '/placeholder.svg',
    user: {
      id: video.userId,
      username: video.username || `用户${video.userId}`,
      avatar: absoluteAssetUrl(video.avatar) || '/placeholder-user.jpg',
    },
    likes: video.likesCount,
    liked: video.liked,
    status: video.status,
    createdAt: video.createTime,
    ownedByMe: video.ownedByMe,
  }
}

export function absoluteAssetUrl(path: string | null | undefined) {
  if (!path) return ''
  if (/^https?:\/\//.test(path)) return path
  // 本地上传文件以 /uploads 开头，必须补后端域名才能被 Next 页面直接加载
  return `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`
}

export async function login(username: string, password: string): Promise<AuthSession> {
  // 登录只拿 Token，不额外拉用户资料，保持账号链路最小闭环
  const data = await request<LoginPayload>('/user/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  return { username, token: data.token, tokenHead: data.tokenHead }
}

export async function register(username: string, password: string): Promise<AuthSession> {
  // 注册成功后立即登录，用户不用重复输入即可进入点赞/上传等鉴权链路
  await request('/user/register', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  })
  return login(username, password)
}

export async function logout(session: AuthSession | null) {
  if (!session) return
  // 后端会把当前 JWT 写入 Redis 黑名单，本地再清理缓存完成双端失效
  await request('/user/logout', { method: 'POST' }, session)
}

export async function deleteAccount(session: AuthSession, password: string) {
  // 注销必须提交当前密码，前端配合后端 Re-Auth 防线防止 Token 被盗后直接销户
  await request(
    '/user/delete',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ password }),
    },
    session,
  )
}

export async function fetchRecommendVideos(session: AuthSession | null) {
  // 推荐接口匿名可用；登录态会让后端启用 Redis 已看去重和 liked/ownedByMe 聚合
  const videos = await request<BackendVideoView[]>('/video/recommend', {}, session)
  return videos.map(toFrontendVideo)
}

export async function recordVideoView(videoId: string, session: AuthSession | null) {
  if (!session) return
  // 只有真正切到当前视频时才记观看历史，避免一次拉取推荐流就把列表全算已看
  await request(`/video/view/${encodeURIComponent(videoId)}`, { method: 'POST' }, session)
}

export async function toggleVideoLike(videoId: string, session: AuthSession) {
  // 点赞后直接用后端返回的 VideoView 刷新本地状态，避免计数和 liked 状态前后端漂移
  const video = await request<BackendVideoView>(
    `/video/like/${encodeURIComponent(videoId)}`,
    { method: 'POST' },
    session,
  )
  return toFrontendVideo(video)
}

export async function createVideo(file: File, title: string, session: AuthSession) {
  const form = new FormData()
  // 字段名固定为 file，对齐 Spring 的 @RequestPart("file")
  form.append('file', file)
  // 标题放 Query，视频二进制放 FormData，严格匹配后端 multipart 接口设计
  const video = await request<BackendVideoView>(
    `/video/create?title=${encodeURIComponent(title)}`,
    { method: 'POST', body: form },
    session,
  )
  return toFrontendVideo(video)
}

export async function fetchMyVideos(
  session: AuthSession,
  pageNum: number,
  pageSize: number,
) {
  // 我的作品中心走后端真实分页，前端只负责页码状态和展示
  const page = await request<BackendPage<BackendVideoView>>(
    `/video/list?pageSize=${pageSize}&pageNum=${pageNum}`,
    {},
    session,
  )
  return {
    ...page,
    list: page.list.map(toFrontendVideo),
  }
}

export async function deleteVideo(videoId: string, session: AuthSession) {
  // 删除权限最终由后端校验 userId 归属，前端只传视频资源 ID
  await request(`/video/delete/${encodeURIComponent(videoId)}`, { method: 'POST' }, session)
}
