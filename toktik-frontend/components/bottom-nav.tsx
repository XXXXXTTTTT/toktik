'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import { Home, Plus, Clapperboard, User } from 'lucide-react'
import { cn } from '@/lib/utils'

const ITEMS = [
  // 四个入口覆盖验收链路：首页推荐、发布、我的作品、账号生命周期
  { href: '/', label: '首页', icon: Home },
  { href: '/upload', label: '上传', icon: Plus, primary: true },
  { href: '/my-videos', label: '我的视频', icon: Clapperboard },
  { href: '/account', label: '账户', icon: User },
]

export function BottomNav() {
  const pathname = usePathname()

  return (
    <nav
      aria-label="主导航"
      className="fixed inset-x-0 bottom-0 z-50 mx-auto flex max-w-md items-stretch border-t border-border bg-background/80 px-2 pb-[env(safe-area-inset-bottom)] pt-2 backdrop-blur-xl"
    >
      {ITEMS.map(({ href, label, icon: Icon, primary }) => {
        // 当前路由高亮让移动端演示时能清楚看到所处业务模块
        const active = pathname === href

        return (
          <Link
            key={href}
            href={href}
            aria-label={label}
            aria-current={active ? 'page' : undefined}
            className="flex flex-1 flex-col items-center justify-center gap-1 py-1"
          >
            <Icon
              className={cn(
                'size-[22px] transition-colors',
                // 发布入口作为创作者动作保持品牌色，降低移动端导航查找成本
                primary
                  ? 'text-brand'
                  : active
                    ? 'text-foreground'
                    : 'text-muted-foreground',
              )}
              strokeWidth={active || primary ? 2.4 : 2}
            />
            <span
              className={cn(
                'text-[10px] font-medium transition-colors',
                primary
                  ? 'text-brand'
                  : active
                    ? 'text-foreground'
                    : 'text-muted-foreground',
              )}
            >
              {label}
            </span>
          </Link>
        )
      })}
    </nav>
  )
}
