'use client'

import { Heart, MessageCircle, Share2, Bookmark } from 'lucide-react'
import { cn } from '@/lib/utils'

function formatCount(n: number) {
  if (n >= 10000) return `${(n / 10000).toFixed(1)}w`
  if (n >= 1000) return `${(n / 1000).toFixed(1)}k`
  return String(n)
}

interface VideoActionBarProps {
  avatar: string
  username: string
  likes: number
  liked: boolean
  onLike: () => void
}

export function VideoActionBar({
  avatar,
  username,
  likes,
  liked,
  onLike,
}: VideoActionBarProps) {
  return (
    <div className="flex flex-col items-center gap-5">
      {/* 用户头像 */}
      <div className="relative">
        <img
          src={avatar || '/placeholder.svg'}
          alt={`${username} 的头像`}
          className="size-12 rounded-full border-2 border-background object-cover ring-2 ring-brand"
        />
        <span className="absolute -bottom-1.5 left-1/2 flex size-5 -translate-x-1/2 items-center justify-center rounded-full bg-brand text-xs font-bold text-brand-foreground">
          +
        </span>
      </div>

      {/* 点赞 */}
      <button
        // 点赞按钮只触发状态切换，计数增减由后端 video_like 与 likes_count 统一决定
        onClick={onLike}
        className="flex flex-col items-center gap-1"
        aria-pressed={liked}
        aria-label={liked ? '取消点赞' : '点赞'}
      >
        <span
          className={cn(
            'flex size-11 items-center justify-center rounded-full bg-black/30 backdrop-blur-sm transition-colors',
            liked && 'bg-brand/15',
          )}
        >
          <Heart
            key={liked ? 'liked' : 'unliked'}
            className={cn(
              'size-7 transition-colors',
              // liked 来自后端聚合字段，前端只负责把真实状态展示成动效
              liked ? 'animate-like-pop fill-brand text-brand' : 'text-white',
            )}
          />
        </span>
        <span className="text-xs font-semibold text-white drop-shadow">
          {formatCount(likes)}
        </span>
      </button>

      {/* 评论（装饰，原型不实现） */}
      {/* 评论/收藏/分享保留视觉占位，答辩聚焦推荐、点赞、发布、管理四条主链路 */}
      <button className="flex flex-col items-center gap-1" aria-label="评论">
        <span className="flex size-11 items-center justify-center rounded-full bg-black/30 backdrop-blur-sm">
          <MessageCircle className="size-7 text-white" />
        </span>
        <span className="text-xs font-semibold text-white drop-shadow">328</span>
      </button>

      {/* 收藏 */}
      <button className="flex flex-col items-center gap-1" aria-label="收藏">
        <span className="flex size-11 items-center justify-center rounded-full bg-black/30 backdrop-blur-sm">
          <Bookmark className="size-7 text-white" />
        </span>
        <span className="text-xs font-semibold text-white drop-shadow">收藏</span>
      </button>

      {/* 分享 */}
      <button className="flex flex-col items-center gap-1" aria-label="分享">
        <span className="flex size-11 items-center justify-center rounded-full bg-black/30 backdrop-blur-sm">
          <Share2 className="size-7 text-white" />
        </span>
        <span className="text-xs font-semibold text-white drop-shadow">分享</span>
      </button>
    </div>
  )
}
