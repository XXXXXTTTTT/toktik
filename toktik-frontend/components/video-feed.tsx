'use client'

import { useCallback, useEffect, useRef, useState } from 'react'
import { ChevronUp, ChevronDown, Play, Music2 } from 'lucide-react'
import type { Video } from '@/lib/types'
import { VideoActionBar } from '@/components/video-action-bar'
import { recordVideoView, toggleVideoLike } from '@/lib/api'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'
import { cn } from '@/lib/utils'

interface VideoFeedProps {
  videos: Video[]
}

export function VideoFeed({ videos: initial }: VideoFeedProps) {
  // Feed 内部保留一份可变列表，点赞后可以局部更新当前视频而不重新拉整条推荐流
  const [videos, setVideos] = useState(initial)
  const [index, setIndex] = useState(0)
  const [playing, setPlaying] = useState(true)
  const videoRef = useRef<HTMLVideoElement>(null)
  const wheelLock = useRef(false)
  const touchStartY = useRef<number | null>(null)
  const { toast } = useToast()
  const { session } = useAuth()

  useEffect(() => {
    // 推荐流重新加载时从第一条开始，避免旧 index 指向新列表的越界位置
    setVideos(initial)
    setIndex(0)
  }, [initial])

  const go = useCallback(
    (dir: 1 | -1) => {
      const next = index + dir
      // 边界直接拦住，防止滚轮惯性把下标推到不存在的视频
      if (next < 0 || next >= videos.length) return

      // 所有输入方式最终都收敛到 index 步进，滑动状态机保持单一出口
      setIndex(next)
      toast('已切换视频', {
        description: `已为你切换到第 ${next + 1} / ${videos.length} 个视频`,
        variant: 'info',
      })
    },
    [index, videos.length, toast],
  )

  // 鼠标滚轮切换：桌面答辩演示最顺手，同时用锁避免一次滚轮触发多次跳转
  useEffect(() => {
    const handler = (e: WheelEvent) => {
      e.preventDefault()
      if (wheelLock.current) return
      if (Math.abs(e.deltaY) < 12) return
      wheelLock.current = true
      // deltaY 正负直接映射到下一个/上一个视频
      go(e.deltaY > 0 ? 1 : -1)
      setTimeout(() => (wheelLock.current = false), 650)
    }
    const el = document.getElementById('feed-stage')
    el?.addEventListener('wheel', handler, { passive: false })
    return () => el?.removeEventListener('wheel', handler)
  }, [go])

  // 键盘上下键：补齐非触屏设备可访问性，空格保留播放暂停习惯
  useEffect(() => {
    const handler = (e: KeyboardEvent) => {
      if (e.key === 'ArrowUp') {
        e.preventDefault()
        go(-1)
      } else if (e.key === 'ArrowDown') {
        e.preventDefault()
        go(1)
      } else if (e.key === ' ') {
        e.preventDefault()
        setPlaying((p) => !p)
      }
    }
    window.addEventListener('keydown', handler)
    return () => window.removeEventListener('keydown', handler)
  }, [go])

  // 手机触摸滑动：只记录 Y 轴起点，结束时用位移方向决定切换方向
  const onTouchStart = (e: React.TouchEvent) => {
    touchStartY.current = e.touches[0].clientY
  }
  const onTouchEnd = (e: React.TouchEvent) => {
    if (touchStartY.current === null) return
    const delta = touchStartY.current - e.changedTouches[0].clientY
    // 50px 阈值过滤轻微误触，避免点按视频暂停时误切换
    if (Math.abs(delta) > 50) go(delta > 0 ? 1 : -1)
    touchStartY.current = null
  }

  // 切换后把播放器拉回 0 秒并自动播放，模拟短视频上下滑“秒开”的体验
  useEffect(() => {
    setPlaying(true)
    const v = videoRef.current
    if (v) {
      v.currentTime = 0
      v.play().catch(() => {})
    }
  }, [index])

  useEffect(() => {
    const current = videos[index]
    if (!current) return
    // 当前视频真正展示后再写观看历史，支撑后端 Redis Set 推荐去重
    recordVideoView(current.id, session).catch(() => {})
  }, [index, session, videos])

  useEffect(() => {
    const v = videoRef.current
    if (!v) return
    if (playing) v.play().catch(() => {})
    else v.pause()
  }, [playing])

  const toggleLike = async (id: string) => {
    if (!session) {
      // 点赞是登录态互动，未登录时前端先挡住，后端仍有 401 兜底
      toast('请先登录', { description: '登录后才能点赞视频', variant: 'error' })
      return
    }
    try {
      const updated = await toggleVideoLike(id, session)
      // 用后端返回值覆盖当前项，确保 likes 与 liked 与数据库状态一致
      setVideos((vs) => vs.map((v) => (v.id === id ? updated : v)))
    } catch (error) {
      toast('点赞失败', {
        description: error instanceof Error ? error.message : '后端请求失败',
        variant: 'error',
      })
    }
  }

  const current = videos[index]

  return (
    <div
      id="feed-stage"
      className="relative h-full w-full touch-none overflow-hidden bg-black"
      onTouchStart={onTouchStart}
      onTouchEnd={onTouchEnd}
    >
      {/* 视频层 */}
      <div
        key={current.id}
        className="animate-slide-up-in absolute inset-0"
        onClick={() => setPlaying((p) => !p)}
      >
        <video
          ref={videoRef}
          src={current.src}
          poster={current.cover}
          className="h-full w-full object-cover"
          loop
          muted
          playsInline
          autoPlay
        />
        {/* 渐变遮罩 */}
        <div className="pointer-events-none absolute inset-0 bg-gradient-to-t from-black/70 via-transparent to-black/40" />

        {/* 暂停指示 */}
        {!playing ? (
          <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
            <span className="flex size-20 items-center justify-center rounded-full bg-black/40 backdrop-blur-sm">
              <Play className="size-10 fill-white text-white" />
            </span>
          </div>
        ) : null}
      </div>

      {/* 右侧互动栏 */}
      <div className="absolute bottom-28 right-3 z-20">
        <VideoActionBar
          avatar={current.user.avatar}
          username={current.user.username}
          likes={current.likes}
          liked={current.liked}
          onLike={() => toggleLike(current.id)}
        />
      </div>

      {/* 底部信息 */}
      <div className="absolute inset-x-0 bottom-24 z-10 max-w-[78%] px-4">
        <p className="text-base font-bold text-white drop-shadow">
          @{current.user.username}
        </p>
        <p className="mt-2 text-sm leading-relaxed text-white/90 text-pretty drop-shadow">
          {current.title}
        </p>
        <div className="mt-3 flex items-center gap-2 text-xs text-white/80">
          <Music2 className="size-3.5" />
          <span className="truncate">原创音乐 · {current.user.username}</span>
        </div>
      </div>

      {/* 桌面端上下切换按钮 */}
      <div className="absolute bottom-28 right-3 z-30 hidden translate-x-[120%] flex-col gap-3 lg:flex">
        <button
          onClick={() => go(-1)}
          disabled={index === 0}
          aria-label="上一个视频"
          className="flex size-11 items-center justify-center rounded-full border border-border bg-card/80 text-foreground backdrop-blur transition-colors hover:bg-secondary disabled:opacity-30"
        >
          <ChevronUp className="size-5" />
        </button>
        <button
          onClick={() => go(1)}
          disabled={index === videos.length - 1}
          aria-label="下一个视频"
          className="flex size-11 items-center justify-center rounded-full border border-border bg-card/80 text-foreground backdrop-blur transition-colors hover:bg-secondary disabled:opacity-30"
        >
          <ChevronDown className="size-5" />
        </button>
      </div>

      {/* 进度点 */}
      <div className="absolute right-1.5 top-1/2 z-10 hidden -translate-y-1/2 flex-col gap-1.5 sm:flex">
        {videos.map((v, i) => (
          <span
            key={v.id}
            className={cn(
              'h-5 w-1 rounded-full transition-colors',
              i === index ? 'bg-brand' : 'bg-white/30',
            )}
          />
        ))}
      </div>
    </div>
  )
}
