'use client'

import {
  createContext,
  useCallback,
  useContext,
  useState,
  type ReactNode,
} from 'react'
import { Check, Info, TriangleAlert, X } from 'lucide-react'

type ToastVariant = 'success' | 'error' | 'info'

interface Toast {
  id: number
  message: string
  description?: string
  variant: ToastVariant
}

interface ToastContextValue {
  toast: (
    message: string,
    opts?: { description?: string; variant?: ToastVariant },
  ) => void
}

const ToastContext = createContext<ToastContextValue | null>(null)

const ICONS = {
  success: Check,
  error: TriangleAlert,
  info: Info,
}

const ACCENT = {
  success: 'text-cyan',
  error: 'text-destructive',
  info: 'text-foreground',
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])

  const dismiss = useCallback((id: number) => {
    // toast 只做轻量反馈，不阻断用户继续刷视频或上传
    setToasts((t) => t.filter((x) => x.id !== id))
  }, [])

  const toast = useCallback<ToastContextValue['toast']>(
    (message, opts) => {
      const id = Date.now() + Math.random()
      const variant = opts?.variant ?? 'info'
      // 所有接口错误统一进入 toast，页面组件不需要重复实现提示层
      setToasts((t) => [...t, { id, message, description: opts?.description, variant }])
      // 自动消失避免移动端屏幕被历史提示长期遮挡
      setTimeout(() => dismiss(id), 3200)
    },
    [dismiss],
  )

  return (
    <ToastContext.Provider value={{ toast }}>
      {children}
      <div className="pointer-events-none fixed inset-x-0 top-4 z-[200] flex flex-col items-center gap-2 px-4">
        {toasts.map((t) => {
          const Icon = ICONS[t.variant]
          return (
            <div
              key={t.id}
              role="status"
              className="animate-toast-in pointer-events-auto flex w-full max-w-sm items-start gap-3 rounded-2xl border border-border bg-card/95 px-4 py-3 shadow-2xl backdrop-blur-xl"
            >
              <span
                className={`mt-0.5 flex size-6 shrink-0 items-center justify-center rounded-full bg-secondary ${ACCENT[t.variant]}`}
              >
                <Icon className="size-3.5" />
              </span>
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-card-foreground text-balance">
                  {t.message}
                </p>
                {t.description ? (
                  <p className="mt-0.5 text-xs leading-relaxed text-muted-foreground">
                    {t.description}
                  </p>
                ) : null}
              </div>
              <button
                onClick={() => dismiss(t.id)}
                className="rounded-md p-0.5 text-muted-foreground transition-colors hover:text-foreground"
                aria-label="关闭提示"
              >
                <X className="size-4" />
              </button>
            </div>
          )
        })}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  const ctx = useContext(ToastContext)
  if (!ctx) throw new Error('useToast 必须在 ToastProvider 内使用')
  return ctx
}
