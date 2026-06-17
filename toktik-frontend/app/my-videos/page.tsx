'use client'

import { useCallback, useEffect, useMemo, useState } from 'react'
import { Clapperboard, Heart, FileVideo2, AlertTriangle, Lock } from 'lucide-react'
import { BottomNav } from '@/components/bottom-nav'
import { VideoGridCard } from '@/components/video-grid-card'
import { PaginationBar } from '@/components/pagination-bar'
import { deleteVideo, fetchMyVideos } from '@/lib/api'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'
import {
  getPendingUploadMatches,
  hasPendingUploads,
  removePendingUpload,
  VIDEO_STATUS_FAILED,
  VIDEO_STATUS_READY,
} from '@/lib/upload-status'
import type { Video } from '@/lib/types'

const PAGE_SIZE = 6

export default function MyVideosPage() {
  const { toast } = useToast()
  const { isAuthenticated, ready, session } = useAuth()
  const [videos, setVideos] = useState<Video[]>([])
  const [page, setPage] = useState(1)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(1)
  const [loading, setLoading] = useState(false)
  const [pending, setPending] = useState<Video | null>(null)

  // 当前页点赞总数只用于页面统计，真实推荐热度仍以后端 likes_count 为准
  const totalLikes = useMemo(
    () => videos.reduce((s, v) => s + v.likes, 0),
    [videos],
  )

  const notifyTrackedUploadStatus = useCallback(
    (list: Video[]) => {
      const matches = getPendingUploadMatches(list)
      matches.forEach(({ pending, video }) => {
        if (video.status === VIDEO_STATUS_READY) {
          removePendingUpload(video.id)
          toast('上传成功', {
            description: `${video.title || pending.title} 已完成转码，并出现在作品列表中。`,
            variant: 'success',
          })
        }
        if (video.status === VIDEO_STATUS_FAILED) {
          removePendingUpload(video.id)
          toast('上传失败', {
            description: `${video.title || pending.title} 转码失败，请重新上传合规视频。`,
            variant: 'error',
          })
        }
      })
    },
    [toast],
  )

  const loadVideos = useCallback(
    async (targetPage: number, options?: { silent?: boolean; updateList?: boolean }) => {
      if (!session) return
      const shouldUpdateList = options?.updateList !== false
      if (!options?.silent) setLoading(true)
      try {
        const data = await fetchMyVideos(session, targetPage, PAGE_SIZE)
        if (shouldUpdateList) {
          setVideos(data.list)
          setTotal(data.total)
          setTotalPages(Math.max(1, data.totalPage))
        }
        notifyTrackedUploadStatus(data.list)
      } catch (error) {
        if (!options?.silent) {
          toast('作品列表加载失败', {
            description: error instanceof Error ? error.message : '后端请求失败',
            variant: 'error',
          })
        }
      } finally {
        if (!options?.silent) setLoading(false)
      }
    },
    [notifyTrackedUploadStatus, session, toast],
  )

  useEffect(() => {
    if (!ready || !session) {
      // 未登录或鉴权态未恢复时清空作品，避免展示上一个账号的缓存内容
      setVideos([])
      setTotal(0)
      setTotalPages(1)
      return
    }
    // 页码变化即重新请求后端分页，前端不做本地切片，保证删除后 total 准确
    void loadVideos(page)
  }, [loadVideos, page, ready, session])

  useEffect(() => {
    if (!ready || !session || !hasPendingUploads()) return
    let cancelled = false
    let attempts = 0
    const timer = window.setInterval(() => {
      if (cancelled || !hasPendingUploads()) {
        window.clearInterval(timer)
        return
      }
      attempts += 1
      // 只检查第一页的刚上传记录；用户切到其他页时不静默改动当前列表内容。
      void loadVideos(1, { silent: true, updateList: page === 1 })
      if (attempts >= 12) {
        window.clearInterval(timer)
      }
    }, 2500)
    return () => {
      cancelled = true
      window.clearInterval(timer)
    }
  }, [loadVideos, page, ready, session])

  const goPage = (p: number) => {
    // 分页条所有跳转都先过边界校验，避免请求不存在的页码
    if (p < 1 || p > totalPages) return
    setPage(p)
    if (typeof window !== 'undefined') window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const confirmDelete = async () => {
    if (!pending || !session) return
    const target = pending
    // 先关闭弹窗，避免接口慢时用户重复点击删除
    setPending(null)
    try {
      // 后端会再次校验视频所有权，前端确认弹窗只负责降低误操作
      await deleteVideo(target.id, session)
      toast('删除成功', {
        description: `视频 ${target.id} 已从列表移除`,
        variant: 'success',
      })
      if (videos.length === 1 && page > 1) {
        // 删除当前页最后一条时回退一页，避免停留在空白页
        setPage((p) => p - 1)
      } else {
        // 删除后重新拉当前页，保证 total/totalPage 与后端分页状态一致
        await loadVideos(page)
      }
    } catch (error) {
      toast('删除失败', {
        description: error instanceof Error ? error.message : '后端请求失败',
        variant: 'error',
      })
    }
  }

  return (
    <main className="relative mx-auto flex min-h-dvh max-w-md flex-col bg-background pb-28">
      <header className="px-5 pb-4 pt-8">
        <span className="text-sm font-black tracking-tight">
          <span className="text-gradient-brand">TokTik</span>
        </span>
        <h1 className="mt-3 text-2xl font-bold tracking-tight text-foreground text-balance">
          我的视频
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">创作者作品控制台</p>
      </header>

      {/* 统计区 */}
      <div className="grid grid-cols-3 gap-3 px-5">
        {[
          { label: '视频总数', value: total, icon: FileVideo2 },
          { label: '总点赞数', value: totalLikes.toLocaleString(), icon: Heart },
          { label: '当前页', value: `${page}/${totalPages}`, icon: Clapperboard },
        ].map(({ label, value, icon: Icon }) => (
          <div
            key={label}
            className="flex flex-col gap-1 rounded-2xl border border-border bg-card p-3.5"
          >
            <Icon className="size-4 text-cyan" />
            <span className="text-lg font-bold leading-none text-card-foreground">
              {value}
            </span>
            <span className="text-[11px] text-muted-foreground">{label}</span>
          </div>
        ))}
      </div>

      {/* 视频网格 / 空状态 */}
      <div className="flex-1 px-5 pt-5">
        {!ready ? null : !isAuthenticated ? (
          <div className="flex flex-col items-center justify-center gap-3 py-20 text-center">
            <span className="flex size-16 items-center justify-center rounded-2xl bg-secondary text-muted-foreground">
              <Lock className="size-8" />
            </span>
            <p className="text-base font-semibold text-foreground">请先登录</p>
            <p className="max-w-[16rem] text-sm text-muted-foreground text-pretty">
              登录后可以查看、分页管理并删除自己发布的视频。
            </p>
          </div>
        ) : loading ? (
          <div className="flex flex-col items-center justify-center gap-3 py-20 text-center">
            <span className="text-sm text-muted-foreground">正在加载作品列表…</span>
          </div>
        ) : videos.length === 0 ? (
          <div className="flex flex-col items-center justify-center gap-3 py-20 text-center">
            <span className="flex size-16 items-center justify-center rounded-2xl bg-secondary text-muted-foreground">
              <FileVideo2 className="size-8" />
            </span>
            <p className="text-base font-semibold text-foreground">
              还没有发布任何视频
            </p>
            <p className="max-w-[16rem] text-sm text-muted-foreground text-pretty">
              去发布页上传你的第一个作品，它会出现在这里。
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-2 gap-3">
            {videos.map((v) => (
              <VideoGridCard key={v.id} video={v} onDelete={setPending} />
            ))}
          </div>
        )}
      </div>

      {/* 分页 */}
      {isAuthenticated && total > 0 ? (
        <div className="px-5 pt-6">
          <PaginationBar
            page={page}
            totalPages={totalPages}
            pageSize={PAGE_SIZE}
            total={total}
            onChange={goPage}
          />
        </div>
      ) : null}

      {/* 删除确认弹窗 */}
      {pending ? (
        <div className="fixed inset-0 z-[100] flex items-center justify-center bg-black/60 px-6 backdrop-blur-sm">
          <div className="animate-float-card w-full max-w-xs rounded-2xl border border-border bg-card p-5 text-center">
            <span className="mx-auto flex size-12 items-center justify-center rounded-full bg-destructive/15 text-destructive">
              <AlertTriangle className="size-6" />
            </span>
            <h2 className="mt-3 text-base font-bold text-card-foreground">
              确认删除该视频？
            </h2>
            <p className="mt-1.5 line-clamp-2 text-sm text-muted-foreground text-pretty">
              {pending.title}
            </p>
            <div className="mt-5 flex gap-3">
              <button
                onClick={() => setPending(null)}
                className="flex-1 rounded-xl border border-border bg-secondary py-2.5 text-sm font-semibold text-foreground transition-colors hover:bg-accent"
              >
                取消
              </button>
              <button
                onClick={confirmDelete}
                className="flex-1 rounded-xl bg-destructive py-2.5 text-sm font-semibold text-white transition-opacity hover:opacity-90"
              >
                删除
              </button>
            </div>
          </div>
        </div>
      ) : null}

      <BottomNav />
    </main>
  )
}
