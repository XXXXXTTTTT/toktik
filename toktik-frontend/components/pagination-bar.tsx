'use client'

import { ChevronLeft, ChevronRight } from 'lucide-react'
import { cn } from '@/lib/utils'

interface PaginationBarProps {
  page: number
  totalPages: number
  pageSize: number
  total: number
  onChange: (page: number) => void
}

export function PaginationBar({
  page,
  totalPages,
  pageSize,
  total,
  onChange,
}: PaginationBarProps) {
  return (
    <div className="flex flex-col items-center gap-3">
      <div className="flex items-center gap-2">
        <button
          // 页码边界在父页面和按钮禁用态双重兜底，避免请求 pageNum=0
          onClick={() => onChange(page - 1)}
          disabled={page <= 1}
          className="flex size-9 items-center justify-center rounded-lg border border-border bg-card text-foreground transition-colors hover:bg-secondary disabled:opacity-30"
          aria-label="上一页"
        >
          <ChevronLeft className="size-4" />
        </button>

        {Array.from({ length: totalPages }).map((_, i) => {
          const p = i + 1
          return (
            <button
              key={p}
              // 页码按钮直接驱动后端分页请求，不做前端数组切片
              onClick={() => onChange(p)}
              aria-current={p === page ? 'page' : undefined}
              className={cn(
                'size-9 rounded-lg text-sm font-semibold transition-colors',
                p === page
                  ? 'bg-brand text-brand-foreground'
                  : 'border border-border bg-card text-muted-foreground hover:bg-secondary',
              )}
            >
              {p}
            </button>
          )
        })}

        <button
          // 禁用最后一页后的下一页入口，减少无效接口请求
          onClick={() => onChange(page + 1)}
          disabled={page >= totalPages}
          className="flex size-9 items-center justify-center rounded-lg border border-border bg-card text-foreground transition-colors hover:bg-secondary disabled:opacity-30"
          aria-label="下一页"
        >
          <ChevronRight className="size-4" />
        </button>
      </div>

      <p className="font-mono text-[11px] text-muted-foreground">
        {/* 直接展示分页参数，答辩时能说明前端与 /video/list 的 pageNum/pageSize 对齐 */}
        服务端分页 · pageNum={page} · pageSize={pageSize} · 共 {total} 条
      </p>
    </div>
  )
}
