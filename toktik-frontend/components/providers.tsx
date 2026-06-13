'use client'

import type { ReactNode } from 'react'
import { AuthProvider } from '@/lib/auth-context'
import { ToastProvider } from '@/lib/toast'

export function Providers({ children }: { children: ReactNode }) {
  return (
    // AuthProvider 在外层，Toast 内部页面可同时读取登录态并展示接口反馈
    <AuthProvider>
      <ToastProvider>{children}</ToastProvider>
    </AuthProvider>
  )
}
