import { clsx, type ClassValue } from 'clsx'
import { twMerge } from 'tailwind-merge'

export function cn(...inputs: ClassValue[]) {
  // Tailwind 类合并集中在这里，组件里可以按业务状态安全叠加 className
  return twMerge(clsx(inputs))
}
