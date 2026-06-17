'use client'

import { Heart, Trash2, Clock, Hash, Loader2, AlertTriangle } from 'lucide-react'
import type { Video } from '@/lib/types'
import {
  VIDEO_STATUS_FAILED,
  VIDEO_STATUS_READY,
} from '@/lib/upload-status'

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
  const isReady = video.status === VIDEO_STATUS_READY
  const isFailed = video.status === VIDEO_STATUS_FAILED

  return (
    <div className="group animate-float-card overflow-hidden rounded-2xl border border-border bg-card">
      <div className="relative aspect-[3/4] overflow-hidden bg-black">
        {isReady ? (
          <img
            // 封面来自后端第 1 秒截图，加载失败时回落占位图保证作品网格不塌
            src={video.cover || '/placeholder.svg'}
            alt={video.title}
            className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-105"
          />
        ) : (
          <div className="flex h-full w-full flex-col items-center justify-center gap-3 bg-secondary px-4 text-center">
            <span
              className={`flex size-14 items-center justify-center rounded-2xl ${
                isFailed ? 'bg-destructive/15 text-destructive' : 'bg-brand/15 text-brand'
              }`}
            >
              {isFailed ? (
                <AlertTriangle className="size-7" />
              ) : (
                <Loader2 className="size-7 animate-spin" />
              )}
            </span>
            <span className="text-sm font-bold text-foreground">
              {isFailed ? '上传失败' : '转码中'}
            </span>
            <span className="text-xs leading-relaxed text-muted-foreground">
              {isFailed ? '请重新上传合规视频' : '完成后会自动可播放'}
            </span>
          </div>
        )}
        <div className="absolute inset-0 bg-gradient-to-t from-black/70 to-transparent" />

        {/* 点赞数 */}
        {isReady ? (
          <span className="absolute bottom-2 left-2 flex items-center gap-1 text-xs font-semibold text-white drop-shadow">
            <Heart className="size-3.5 fill-white" />
            {formatCount(video.likes)}
          </span>
        ) : null}

        {/* 删除按钮 */}
        <button
          // 这里先弹确认框，真正权限校验仍在后端按 JWT UID 对比 video.userId
          onClick={() => onDelete(video)}
          aria-label="删除视频"
          className="absolute right-2 top-2 flex size-8 items-center justify-center rounded-full bg-black/50 text-white backdrop-blur transition-colors hover:bg-destructive"
        >
          <Trash2 className="size-4" />
        </button>

        {!isReady ? (
          <span
            className={`absolute bottom-2 left-2 rounded-full px-2 py-0.5 text-[10px] font-medium text-white ${
              isFailed ? 'bg-destructive' : 'bg-brand'
            }`}
          >
            {isFailed ? '失败' : '处理中'}
          </span>
        ) : null}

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
