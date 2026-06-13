import { Analytics } from '@vercel/analytics/next'
import type { Metadata, Viewport } from 'next'
import { Geist, Geist_Mono } from 'next/font/google'
import { Providers } from '@/components/providers'
import './globals.css'

const geistSans = Geist({ variable: '--font-geist-sans', subsets: ['latin'] })
const geistMono = Geist_Mono({
  variable: '--font-geist-mono',
  subsets: ['latin'],
})

export const metadata: Metadata = {
  title: 'TokTik · 短视频',
  description: 'TokTik 短视频应用前端原型 — 沉浸式竖屏视频流、创作发布与作品管理',
  generator: 'v0.app',
}

export const viewport: Viewport = {
  themeColor: '#0a0a0b',
  width: 'device-width',
  initialScale: 1,
  maximumScale: 1,
  // 竖屏短视频体验固定缩放，避免双指缩放破坏 Feed 的全屏滑动布局
  userScalable: false,
}

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode
}>) {
  return (
    <html
      lang="zh-CN"
      className={`dark ${geistSans.variable} ${geistMono.variable} bg-background`}
    >
      <body className="font-sans antialiased">
        {/* 全局 Provider 承载 JWT 会话和 toast，页面组件只关注业务调用 */}
        <Providers>{children}</Providers>
        {/* 生产环境再挂分析脚本，本地答辩调试不引入额外网络噪音 */}
        {process.env.NODE_ENV === 'production' && <Analytics />}
      </body>
    </html>
  )
}
