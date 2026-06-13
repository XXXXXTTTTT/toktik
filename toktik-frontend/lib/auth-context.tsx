'use client'

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
import * as api from './api'
import type { AuthSession } from './api'
import type { AuthState } from './types'

const TOKEN_KEY = 'toktik_token'
const USER_KEY = 'toktik_username'
const TOKEN_HEAD_KEY = 'toktik_token_head'

interface AuthContextValue extends AuthState {
  login: (username: string, password: string) => Promise<AuthSession>
  register: (username: string, password: string) => Promise<AuthSession>
  logout: () => Promise<void>
  deleteAccount: (password: string) => Promise<void>
  session: AuthSession | null
  /** 是否已从 localStorage 完成初始化（避免 SSR 闪烁） */
  ready: boolean
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<AuthState>({
    isAuthenticated: false,
    username: null,
    token: null,
    tokenHead: null,
  })
  const [ready, setReady] = useState(false)

  useEffect(() => {
    try {
      // 刷新页面后从 localStorage 恢复登录态，保证答辩演示不因刷新丢 Token
      const token = localStorage.getItem(TOKEN_KEY)
      const username = localStorage.getItem(USER_KEY)
      const tokenHead = localStorage.getItem(TOKEN_HEAD_KEY)
      if (token && username && tokenHead) {
        setState({ isAuthenticated: true, username, token, tokenHead })
      }
    } catch {
      // 隐私模式或存储异常时降级为未登录，不阻断应用首屏渲染
      /* ignore */
    }
    setReady(true)
  }, [])

  const persist = useCallback((session: AuthSession) => {
    try {
      // Token、用户名和 tokenHead 一起保存，后续 API 层可自动拼 Authorization
      localStorage.setItem(TOKEN_KEY, session.token)
      localStorage.setItem(USER_KEY, session.username)
      localStorage.setItem(TOKEN_HEAD_KEY, session.tokenHead)
    } catch {
      // 本地缓存失败不影响当前内存态，用户仍可在本次页面生命周期内继续操作
      /* ignore */
    }
    setState({
      isAuthenticated: true,
      username: session.username,
      token: session.token,
      tokenHead: session.tokenHead,
    })
    return session
  }, [])

  const login = useCallback(
    async (username: string, password: string) => persist(await api.login(username, password)),
    [persist],
  )

  const register = useCallback(
    async (username: string, password: string) =>
      persist(await api.register(username, password)),
    [persist],
  )

  const clearSession = useCallback(() => {
    try {
      // 退出/注销后清掉本地凭证，配合后端 Redis 黑名单完成前后端双重失效
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      localStorage.removeItem(TOKEN_HEAD_KEY)
    } catch {
      // 清理失败时仍重置 React 状态，界面立即回到未登录
      /* ignore */
    }
    setState({ isAuthenticated: false, username: null, token: null, tokenHead: null })
  }, [])

  const session = useMemo(
    () =>
      // 只有三个关键字段齐全才视为可发起鉴权请求，避免半截缓存拼出坏 Token
      state.username && state.token && state.tokenHead
        ? { username: state.username, token: state.token, tokenHead: state.tokenHead }
        : null,
    [state.token, state.tokenHead, state.username],
  )

  const logout = useCallback(async () => {
    // 先通知后端写黑名单，再清本地缓存，避免旧 Token 留在服务端有效窗口
    await api.logout(session)
    clearSession()
  }, [clearSession, session])

  const deleteAccount = useCallback(async (password: string) => {
    if (!session) return
    // 注销使用当前密码二次核验，成功后账号和本地会话一起退出
    await api.deleteAccount(session, password)
    clearSession()
  }, [clearSession, session])

  return (
    <AuthContext.Provider
      value={{ ...state, login, register, logout, deleteAccount, session, ready }}
    >
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth 必须在 AuthProvider 内使用')
  return ctx
}
