'use client'

import { Heart, Trash2, Clock, Hash } from 'lucide-react'
import type { Video } from '@/lib/types'

function formatCount(n: number) {
  if (n >= 10000) return `${(n / 10000).toFixed(1)}w`
  if (n >= 1000) return `${(n / 1000).toFixed(1)}k`
  return String(n)
}

function formatDate(iso: string) {
  const d = new Date(iso)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

interface VideoGridCardProps {
  video: Video
  onDelete: (video: Video) => void
}

export function VideoGridCard({ video, onDelete }: VideoGridCardProps) {
  return (
    <div className="group animate-float-card overflow-hidden rounded-2xl border border-border bg-card">
      <div className="relative aspect-[3/4] overflow-hidden bg-black">
        <img
          // 封面来自后端第 1 秒截图，加载失败时回落占位图保证作品网格不塌
          src={video.cover || '/placeholder.svg'}
          alt={video.title}
          className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-black/70 to-transparent" />

        {/* 点赞数 */}
        <span className="absolute bottom-2 left-2 flex items-center gap-1 text-xs font-semibold text-white drop-shadow">
          <Heart className="size-3.5 fill-white" />
          {formatCount(video.likes)}
        </span>

        {/* 删除按钮 */}
        <button
          // 这里先弹确认框，真正权限校验仍在后端按 JWT UID 对比 video.userId
          onClick={() => onDelete(video)}
          aria-label="删除视频"
          className="absolute right-2 top-2 flex size-8 items-center justify-center rounded-full bg-black/50 text-white backdrop-blur transition-colors hover:bg-destructive"
        >
          <Trash2 className="size-4" />
        </button>

        {/* 他人视频标记 */}
        {!video.ownedByMe ? (
          // 调试聚合视图时能直观看出 ownedByMe 是否来自后端计算
          <span className="absolute left-2 top-2 rounded-full bg-brand/90 px-2 py-0.5 text-[10px] font-medium text-brand-foreground">
            他人
          </span>
        ) : null}
      </div>

      <div className="p-3">
        <p className="line-clamp-2 text-sm font-medium text-card-foreground text-pretty">
          {video.title}
        </p>
        <div className="mt-2 flex items-center justify-between text-[11px] text-muted-foreground">
          <span className="flex items-center gap-1">
            <Clock className="size-3" />
            {formatDate(video.createdAt)}
          </span>
          <span className="flex items-center gap-0.5 font-mono">
            <Hash className="size-3" />
            {video.id.replace('v_', '')}
          </span>
        </div>
      </div>
    </div>
  )
}
