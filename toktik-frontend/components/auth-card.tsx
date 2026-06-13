'use client'

import { useState } from 'react'
import { Eye, EyeOff, Lock, User, ArrowRight } from 'lucide-react'
import { useAuth } from '@/lib/auth-context'
import { useToast } from '@/lib/toast'
import { cn } from '@/lib/utils'

export function AuthCard() {
  const { login, register } = useAuth()
  const { toast } = useToast()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [showPwd, setShowPwd] = useState(false)
  const [loading, setLoading] = useState(false)

  const submit = async (e: React.FormEvent) => {
    e.preventDefault()
    // 前端先挡空值，后端仍有 DTO 校验兜底，减少无意义请求
    if (!username.trim() || !password.trim()) {
      toast('请填写完整', { description: '用户名和密码均不能为空', variant: 'error' })
      return
    }
    if (mode === 'register' && password !== confirm) {
      // 注册确认密码只在前端做体验校验，真实后端 DTO 仍只接收 username/password
      toast('两次密码不一致', { description: '请确认两次输入的密码相同', variant: 'error' })
      return
    }
    setLoading(true)
    try {
      // 注册成功后 api.register 会自动登录，保证账号链路一次提交闭环
      const session =
        mode === 'login'
          ? await login(username.trim(), password)
          : await register(username.trim(), password)
      setLoading(false)
      toast(mode === 'login' ? '登录成功' : '注册成功', {
        // 展示 Token 片段是为了答辩时证明后端确实返回了 JWT
        description: `JWT 已写入 localStorage（${session.token.slice(0, 18)}…）`,
        variant: 'success',
      })
      setPassword('')
      setConfirm('')
    } catch (error) {
      setLoading(false)
      toast(mode === 'login' ? '登录失败' : '注册失败', {
        description: error instanceof Error ? error.message : '后端请求失败',
        variant: 'error',
      })
    }
  }

  return (
    <div className="animate-float-card w-full rounded-3xl border border-border bg-card p-6 shadow-2xl">
      {/* Tab 切换 */}
      <div className="mb-6 flex rounded-2xl bg-secondary p-1">
        {(['login', 'register'] as const).map((m) => (
          <button
            key={m}
            onClick={() => setMode(m)}
            className={cn(
              'flex-1 rounded-xl py-2.5 text-sm font-semibold transition-all',
              mode === m
                ? 'bg-brand text-brand-foreground shadow'
                : 'text-muted-foreground hover:text-foreground',
            )}
          >
            {m === 'login' ? '登录' : '注册'}
          </button>
        ))}
      </div>

      <form onSubmit={submit} className="flex flex-col gap-4">
        {/* 用户名 */}
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">用户名</span>
          <div className="flex items-center gap-2 rounded-xl border border-input bg-background px-3.5 py-3 focus-within:border-brand">
            <User className="size-4 shrink-0 text-muted-foreground" />
            <input
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="输入你的用户名"
              autoComplete="username"
              className="w-full bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground"
            />
          </div>
        </label>

        {/* 密码 */}
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-muted-foreground">密码</span>
          <div className="flex items-center gap-2 rounded-xl border border-input bg-background px-3.5 py-3 focus-within:border-brand">
            <Lock className="size-4 shrink-0 text-muted-foreground" />
            <input
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              type={showPwd ? 'text' : 'password'}
              placeholder="输入密码"
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              className="w-full bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground"
            />
            <button
              type="button"
              onClick={() => setShowPwd((s) => !s)}
              className="text-muted-foreground transition-colors hover:text-foreground"
              aria-label={showPwd ? '隐藏密码' : '显示密码'}
            >
              {showPwd ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
            </button>
          </div>
        </label>

        {/* 确认密码（仅注册） */}
        {mode === 'register' ? (
          <label className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-muted-foreground">确认密码</span>
            <div className="flex items-center gap-2 rounded-xl border border-input bg-background px-3.5 py-3 focus-within:border-brand">
              <Lock className="size-4 shrink-0 text-muted-foreground" />
              <input
                value={confirm}
                onChange={(e) => setConfirm(e.target.value)}
                type={showPwd ? 'text' : 'password'}
                placeholder="再次输入密码"
                autoComplete="new-password"
                className="w-full bg-transparent text-sm text-foreground outline-none placeholder:text-muted-foreground"
              />
            </div>
          </label>
        ) : null}

        <button
          type="submit"
          disabled={loading}
          className="mt-2 flex items-center justify-center gap-2 rounded-xl bg-brand py-3.5 text-sm font-bold text-brand-foreground transition-all hover:opacity-90 active:scale-[0.98] disabled:opacity-60"
        >
          {loading ? '处理中…' : mode === 'login' ? '登录' : '创建账户'}
          {!loading ? <ArrowRight className="size-4" /> : null}
        </button>
      </form>

      <p className="mt-4 text-center text-xs leading-relaxed text-muted-foreground text-pretty">
        登录成功后将颁发 JWT 并存入{' '}
        <code className="rounded bg-secondary px-1 py-0.5 font-mono text-[11px] text-cyan">
          localStorage
        </code>
        ，后续点赞 / 上传 / 删除请求都会携带{' '}
        <code className="rounded bg-secondary px-1 py-0.5 font-mono text-[11px] text-cyan">
          Authorization
        </code>{' '}
        头。
      </p>
    </div>
  )
}
