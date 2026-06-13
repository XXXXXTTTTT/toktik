'use client'

import { useRef, useState } from 'react'
import { UploadCloud, FileVideo, X } from 'lucide-react'
import { cn } from '@/lib/utils'

interface UploadDropzoneProps {
  file: File | null
  onFile: (file: File | null) => void
}

function formatSize(bytes: number) {
  if (bytes >= 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(1)} MB`
  return `${(bytes / 1024).toFixed(0)} KB`
}

export function UploadDropzone({ file, onFile }: UploadDropzoneProps) {
  const [dragging, setDragging] = useState(false)
  const inputRef = useRef<HTMLInputElement>(null)
  // 本地预览 URL 只服务发布前确认，真正播放地址由后端转码后返回 /uploads
  const previewUrl = useRef<string>('')

  const handleFile = (f: File | undefined) => {
    if (!f) return
    // 前端先过滤非视频文件，后端仍负责最终格式解析和转码失败兜底
    if (!f.type.startsWith('video/')) return
    // 替换文件时释放旧 blob，避免多次选择大视频造成浏览器内存堆积
    if (previewUrl.current) URL.revokeObjectURL(previewUrl.current)
    previewUrl.current = URL.createObjectURL(f)
    onFile(f)
  }

  if (file) {
    return (
      <div className="relative overflow-hidden rounded-2xl border border-border bg-card">
        <video
          src={previewUrl.current}
          className="aspect-video w-full bg-black object-contain"
          controls
          muted
        />
        <div className="flex items-center gap-3 p-4">
          <span className="flex size-10 shrink-0 items-center justify-center rounded-lg bg-brand/15 text-brand">
            <FileVideo className="size-5" />
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-semibold text-card-foreground">
              {file.name}
            </p>
            <p className="text-xs text-muted-foreground">
              {formatSize(file.size)} · {file.type}
            </p>
          </div>
          <button
            onClick={() => {
              // 移除文件时同步释放预览资源，保持上传页长时间停留也不泄漏内存
              if (previewUrl.current) URL.revokeObjectURL(previewUrl.current)
              previewUrl.current = ''
              onFile(null)
            }}
            className="flex size-8 items-center justify-center rounded-full bg-secondary text-muted-foreground transition-colors hover:text-foreground"
            aria-label="移除文件"
          >
            <X className="size-4" />
          </button>
        </div>
      </div>
    )
  }

  return (
    <button
      type="button"
      onClick={() => inputRef.current?.click()}
      onDragOver={(e) => {
        e.preventDefault()
        setDragging(true)
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={(e) => {
        e.preventDefault()
        setDragging(false)
        // 拖拽与点击选择复用同一处理入口，确保校验规则一致
        handleFile(e.dataTransfer.files?.[0])
      }}
      className={cn(
        'flex w-full flex-col items-center justify-center gap-3 rounded-2xl border-2 border-dashed px-6 py-14 text-center transition-colors',
        dragging
          ? 'border-brand bg-brand/10'
          : 'border-border bg-card hover:border-brand/60 hover:bg-secondary/50',
      )}
    >
      <span className="flex size-14 items-center justify-center rounded-2xl bg-brand/15 text-brand">
        <UploadCloud className="size-7" />
      </span>
      <span className="text-sm font-semibold text-foreground">
        点击选择，或拖拽视频到这里
      </span>
      <span className="text-xs text-muted-foreground">
        支持 .mp4 等 video/* 格式
      </span>
      <input
        ref={inputRef}
        type="file"
        accept="video/*,.mp4"
        className="hidden"
        onChange={(e) => handleFile(e.target.files?.[0])}
      />
    </button>
  )
}
