export interface VideoUser {
  id: string
  username: string
  avatar: string
}

export interface Video {
  /** 后端 Long 主键序列化为字符串，前端不再碰 64 位数字精度风险 */
  id: string
  title: string
  /** 后端 /uploads/videos 下的真实播放地址 */
  src: string
  /** 后端 /uploads/covers 下的第 1 秒封面地址 */
  cover: string
  user: VideoUser
  likes: number
  liked: boolean
  /** 0-转码中，1-播放就绪，2-转码失败；作品中心据此提示刚上传结果 */
  status: number
  /** 上传时间 ISO 字符串，用于作品中心展示发布时间 */
  createdAt: string
  /** 是否属于当前登录用户，前端展示删除入口，后端仍做最终权限判断 */
  ownedByMe: boolean
}

export interface AuthState {
  isAuthenticated: boolean
  username: string | null
  token: string | null
  tokenHead: string | null
}
