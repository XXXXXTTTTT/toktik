'use client'

import { useEffect, useState } from 'react'
import { Loader2, Search, WifiOff } from 'lucide-react'
import { VideoFeed } from '@/components/video-feed'
import { BottomNav } from '@/components/bottom-nav'
import { fetchRecommendVideos } from '@/lib/api'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'
import type { Video } from '@/lib/types'
import { cn } from '@/lib/utils'

export default function HomePage() {
  const { session, ready } = useAuth()
  const { toast } = useToast()
  const [tab, setTab] = useState<'recommend' | 'following'>('recommend')
  const [videos, setVideos] = useState<Video[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!ready) return
    let ignore = false
    setLoading(true)
    setError(null)
    // 首页只接真实推荐接口；登录态存在时后端会启用 Redis 已看去重和点赞态聚合
    fetchRecommendVideos(session)
      .then((items) => {
        if (ignore) return
        setVideos(items)
      })
      .catch((err) => {
        if (ignore) return
        const message = err instanceof Error ? err.message : '推荐流加载失败'
        setError(message)
        toast('推荐流加载失败', { description: message, variant: 'error' })
      })
      .finally(() => {
        if (!ignore) setLoading(false)
      })
    return () => {
      // 登录态切换或页面卸载时忽略旧请求，避免过期推荐流覆盖当前用户数据
      ignore = true
    }
  }, [ready, session, toast])

  return (
    <main className="relative mx-auto flex h-dvh max-w-md flex-col overflow-hidden bg-black">
      {/* 顶部栏 */}
      <header className="absolute inset-x-0 top-0 z-40 flex items-center justify-between px-4 pt-3">
        <span className="text-sm font-black tracking-tight">
          <span className="text-gradient-brand">TokTik</span>
        </span>
        <div className="flex items-center gap-5">
          <button
            onClick={() => setTab('following')}
            className={cn(
              'relative text-base font-semibold transition-colors',
              tab === 'following' ? 'text-white' : 'text-white/55',
            )}
          >
            关注
          </button>
          <span className="text-white/30">|</span>
          <button
            onClick={() => setTab('recommend')}
            className={cn(
              'relative text-base font-semibold transition-colors',
              tab === 'recommend' ? 'text-white' : 'text-white/55',
            )}
          >
            推荐
            {tab === 'recommend' ? (
              <span className="absolute -bottom-1.5 left-1/2 h-0.5 w-6 -translate-x-1/2 rounded-full bg-brand" />
            ) : null}
          </button>
        </div>
        <button aria-label="搜索" className="text-white">
          <Search className="size-6" />
        </button>
      </header>

      {/* Feed 主体 */}
      <div className="flex-1">
        {tab === 'recommend' ? (
          loading ? (
            <div className="flex h-full flex-col items-center justify-center gap-3 px-8 text-center text-white">
              <Loader2 className="size-8 animate-spin text-brand" />
              <p className="text-sm text-white/70">正在连接后端推荐流</p>
            </div>
          ) : error ? (
            <div className="flex h-full flex-col items-center justify-center gap-3 px-8 text-center text-white">
              <WifiOff className="size-9 text-brand" />
              <p className="text-lg font-semibold">推荐流暂时不可用</p>
              <p className="text-sm text-white/60 text-pretty">{error}</p>
            </div>
          ) : videos.length > 0 ? (
            <VideoFeed videos={videos} />
          ) : (
            <div className="flex h-full flex-col items-center justify-center gap-3 px-8 text-center text-white">
              <p className="text-lg font-semibold">暂无可推荐视频</p>
              <p className="text-sm text-white/60 text-pretty">
                发布视频转码完成后，作品会进入推荐流。
              </p>
            </div>
          )
        ) : (
          <div className="flex h-full flex-col items-center justify-center gap-3 px-8 text-center">
            <p className="text-lg font-semibold text-white">还没有关注的人</p>
            <p className="text-sm text-white/60 text-pretty">
              去推荐页发现喜欢的创作者，关注后这里会展示他们的最新视频。
            </p>
            <button
              onClick={() => setTab('recommend')}
              className="mt-2 rounded-full bg-brand px-6 py-2.5 text-sm font-semibold text-brand-foreground"
            >
              去逛推荐
            </button>
          </div>
        )}
      </div>

      <BottomNav />
    </main>
  )
}
