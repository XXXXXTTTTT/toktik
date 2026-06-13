'use client'

import { useState } from 'react'
import { LogOut, ShieldCheck, KeyRound, BadgeCheck, Copy, Trash2, Lock } from 'lucide-react'
import { BottomNav } from '@/components/bottom-nav'
import { AuthCard } from '@/components/auth-card'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'

export default function AccountPage() {
  const { isAuthenticated, username, token, logout, deleteAccount, ready } = useAuth()
  const { toast } = useToast()
  const [deleting, setDeleting] = useState(false)
  const [deletePassword, setDeletePassword] = useState('')

  const copyToken = () => {
    if (token) {
      // 答辩调试时可复制 JWT 到 Swagger，验证受保护接口和 Redis 黑名单
      navigator.clipboard?.writeText(token).catch(() => {})
      toast('已复制 Token', { variant: 'success' })
    }
  }

  return (
    <main className="relative mx-auto flex min-h-dvh max-w-md flex-col bg-background pb-24">
      {/* 顶部品牌区 */}
      <header className="px-5 pb-6 pt-8">
        <span className="text-sm font-black tracking-tight">
          <span className="text-gradient-brand">TokTik</span>
        </span>
        <h1 className="mt-3 text-2xl font-bold tracking-tight text-foreground text-balance">
          账户中心
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">
          管理登录状态、身份凭证与本地缓存
        </p>
      </header>

      <div className="flex-1 px-5">
        {!ready ? null : !isAuthenticated ? (
          // 未登录只展示 AuthCard，避免用户误以为本地存在可用 Token
          <AuthCard />
        ) : (
          <div className="animate-float-card flex flex-col gap-5">
            {/* 个人卡片 */}
            <div className="overflow-hidden rounded-3xl border border-border bg-card">
              <div className="flex items-center gap-4 bg-gradient-to-br from-brand/20 to-cyan/10 p-5">
                <img
                  src="/avatars/avatar-me.png"
                  alt="当前用户头像"
                  className="size-16 rounded-full border-2 border-background object-cover ring-2 ring-brand"
                />
                <div className="min-w-0">
                  <div className="flex items-center gap-1.5">
                    <p className="truncate text-lg font-bold text-card-foreground">
                      {username}
                    </p>
                    <BadgeCheck className="size-4 shrink-0 text-cyan" />
                  </div>
                  <span className="mt-1 inline-flex items-center gap-1 rounded-full bg-cyan/15 px-2 py-0.5 text-xs font-medium text-cyan">
                    <ShieldCheck className="size-3" />
                    已登录
                  </span>
                </div>
              </div>

              {/* 状态明细 */}
              <dl className="divide-y divide-border">
                <div className="flex items-center justify-between px-5 py-3.5">
                  <dt className="text-sm text-muted-foreground">登录状态</dt>
                  <dd className="text-sm font-semibold text-cyan">已认证</dd>
                </div>
                <div className="flex items-center justify-between px-5 py-3.5">
                  <dt className="text-sm text-muted-foreground">当前用户名</dt>
                  <dd className="text-sm font-semibold text-card-foreground">
                    {username}
                  </dd>
                </div>
                <div className="flex items-center justify-between px-5 py-3.5">
                  <dt className="text-sm text-muted-foreground">Token 状态</dt>
                  <dd className="flex items-center gap-1.5 text-sm font-semibold text-card-foreground">
                    <KeyRound className="size-3.5 text-cyan" />
                    已保存到 localStorage
                  </dd>
                </div>
              </dl>
            </div>

            {/* Token 预览 */}
            <div className="rounded-2xl border border-border bg-card p-4">
              <div className="mb-2 flex items-center justify-between">
                <span className="text-xs font-medium text-muted-foreground">
                  JWT Token
                </span>
                <button
                  onClick={copyToken}
                  className="flex items-center gap-1 text-xs text-cyan transition-opacity hover:opacity-80"
                >
                  <Copy className="size-3" />
                  复制
                </button>
              </div>
              <code className="block break-all rounded-lg bg-background p-3 font-mono text-[11px] leading-relaxed text-muted-foreground">
                {token}
              </code>
            </div>

            {/* 退出登录 */}
            <button
              onClick={() => {
                // logout 会先通知后端写 Redis 黑名单，再清理本地 localStorage
                logout()
                  .then(() => {
                    toast('已退出登录', {
                      description: '本地 Token 已清除，已回到未登录状态',
                      variant: 'info',
                    })
                  })
                  .catch((error) => {
                    toast('退出登录失败', {
                      description: error instanceof Error ? error.message : '后端请求失败',
                      variant: 'error',
                    })
                  })
              }}
              className="flex items-center justify-center gap-2 rounded-xl border border-destructive/40 bg-destructive/10 py-3.5 text-sm font-bold text-destructive transition-colors hover:bg-destructive/20"
            >
              <LogOut className="size-4" />
              退出登录
            </button>

            <label className="flex flex-col gap-1.5">
              <span className="text-xs font-medium text-muted-foreground">
                注销账号密码核验
              </span>
              <div className="flex items-center gap-2 rounded-xl border border-destructive/40 bg-card px-3.5 py-3 focus-within:border-destructive">
                <Lock className="size-4 shrink-0 text-destructive" />
                <input
                  value={deletePassword}
                  onChange={(event) => setDeletePassword(event.target.value)}
                  type="password"
                  placeholder="输入当前密码后才能注销"
                  autoComplete="current-password"
                  className="w-full bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground"
                />
              </div>
            </label>

            <button
              onClick={() => {
                setDeleting(true)
                // 注销必须带当前密码，配合后端 BCrypt 二次核验防止盗用 Token 销户
                deleteAccount(deletePassword)
                  .then(() => {
                    toast('账号已注销', {
                      description: '后端已完成身份核验并软删除账号与作品数据',
                      variant: 'success',
                    })
                    setDeletePassword('')
                  })
                  .catch((error) => {
                    toast('注销失败', {
                      description: error instanceof Error ? error.message : '后端请求失败',
                      variant: 'error',
                    })
                  })
                  .finally(() => setDeleting(false))
              }}
              disabled={deleting || !deletePassword.trim()}
              className="flex items-center justify-center gap-2 rounded-xl bg-destructive py-3.5 text-sm font-bold text-white transition-opacity hover:opacity-90 disabled:opacity-60"
            >
              <Trash2 className="size-4" />
              {deleting ? '注销中…' : '注销账号'}
            </button>
          </div>
        )}
      </div>

      <BottomNav />
    </main>
  )
}
