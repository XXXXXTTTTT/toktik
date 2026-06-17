'use client'

import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { Send, Terminal, Lock } from 'lucide-react'
import { BottomNav } from '@/components/bottom-nav'
import { UploadDropzone } from '@/components/upload-dropzone'
import { createVideo } from '@/lib/api'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'
import { trackPendingUpload } from '@/lib/upload-status'

export default function UploadPage() {
  const router = useRouter()
  const { isAuthenticated, token, session } = useAuth()
  const { toast } = useToast()
  const [file, setFile] = useState<File | null>(null)
  const [title, setTitle] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // 预览后端真实请求形态，答辩时能直观看到标题走 Query、文件走 FormData
  const encodedTitle = encodeURIComponent(title || 'your-title')

  const publish = async () => {
    if (!file) return
    if (!session) {
      // 发布必须携带 JWT，前端禁用入口只是体验优化，后端仍会校验 Authorization
      toast('请先登录', { description: '登录后才能发布视频', variant: 'error' })
      return
    }
    if (!title.trim()) {
      toast('请填写标题', { description: '发布前需要填写视频标题', variant: 'error' })
      return
    }
    setSubmitting(true)
    try {
      // createVideo 会组装 multipart/form-data，后端拿到后立即落库并异步转码
      const video = await createVideo(file, title.trim(), session)
      trackPendingUpload(video)
      setSubmitting(false)
      toast('已提交上传', {
        description: '作品列表会继续追踪转码结果，成功或失败都会提示你。',
        variant: 'success',
      })
      // 给用户留出提交反馈时间，再跳到作品中心追踪刚上传视频的真实状态
      setTimeout(() => router.push('/my-videos'), 900)
    } catch (error) {
      setSubmitting(false)
      toast('发布失败', {
        description: error instanceof Error ? error.message : '后端请求失败',
        variant: 'error',
      })
    }
  }

  return (
    <main className="relative mx-auto flex min-h-dvh max-w-md flex-col bg-background pb-28">
      <header className="px-5 pb-5 pt-8">
        <span className="text-sm font-black tracking-tight">
          <span className="text-gradient-brand">TokTik</span>
        </span>
        <h1 className="mt-3 text-2xl font-bold tracking-tight text-foreground text-balance">
          发布视频
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">
          上传你的作品，分享给全世界
        </p>
      </header>

      <div className="flex flex-1 flex-col gap-5 px-5">
        {/* 未登录提示 */}
        {!isAuthenticated ? (
          <div className="flex items-center gap-2 rounded-xl border border-brand/30 bg-brand/10 px-4 py-3 text-xs text-foreground">
            <Lock className="size-4 shrink-0 text-brand" />
            <span>
              当前未登录，发布请求将无法携带{' '}
              <code className="font-mono text-cyan">Authorization</code>{' '}
              头，请先到账户页登录。
            </span>
          </div>
        ) : null}

        {/* 拖拽上传 */}
        <UploadDropzone file={file} onFile={setFile} />

        {/* 标题 */}
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">
            视频标题
          </span>
          <input
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="给视频起个吸引人的标题…"
            maxLength={50}
            className="rounded-xl border border-input bg-card px-4 py-3.5 text-sm text-foreground outline-none transition-colors placeholder:text-muted-foreground focus:border-brand"
          />
          <span className="self-end text-[11px] text-muted-foreground">
            {title.length}/50
          </span>
        </label>

        {/* 接口请求预览 */}
        <div className="overflow-hidden rounded-2xl border border-border bg-card">
          <div className="flex items-center gap-2 border-b border-border bg-secondary/50 px-4 py-2.5">
            <Terminal className="size-4 text-cyan" />
            <span className="text-xs font-semibold text-card-foreground">
              接口请求预览
            </span>
            <span className="ml-auto rounded-full bg-brand/15 px-2 py-0.5 text-[10px] font-medium text-brand">
              混合传参
            </span>
          </div>
          <div className="space-y-2.5 p-4 font-mono text-[12px] leading-relaxed">
            <div className="flex flex-wrap items-center gap-2">
              <span className="rounded bg-cyan/15 px-1.5 py-0.5 font-bold text-cyan">
                POST
              </span>
              <span className="break-all text-foreground">
                /video/create?title=
                <span className="text-brand">{encodedTitle}</span>
              </span>
            </div>
            <p className="text-muted-foreground">
              <span className="text-foreground">body:</span> FormData(file
              {file ? ` → ${file.name}` : ''})
            </p>
            <p className="text-muted-foreground">
              <span className="text-foreground">header:</span> Authorization:
              Bearer{' '}
              <span className="text-cyan">
                {token ? `${token.slice(0, 14)}…` : '<需登录>'}
              </span>
            </p>
            <p className="mt-1 border-t border-border pt-2.5 text-[11px] text-muted-foreground text-pretty">
              注意：标题不放入 body，而是拼接到 URL 的 query 参数；视频文件以
              binary 进制流放进 FormData 的 body。
            </p>
          </div>
        </div>

        {/* 发布按钮 */}
        <button
          onClick={publish}
          disabled={!file || submitting || !isAuthenticated}
          className="flex items-center justify-center gap-2 rounded-xl bg-brand py-4 text-sm font-bold text-brand-foreground transition-all hover:opacity-90 active:scale-[0.98] disabled:cursor-not-allowed disabled:opacity-40"
        >
          <Send className="size-4" />
          {submitting
            ? '发布中…'
            : !isAuthenticated
              ? '请先登录'
              : !file
                ? '请先选择视频文件'
                : '立即发布'}
        </button>
      </div>

      <BottomNav />
    </main>
  )
}
