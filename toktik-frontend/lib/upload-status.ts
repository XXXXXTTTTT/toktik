import type { Video } from './types'

const UPLOAD_STATUS_KEY = 'toktik_pending_uploads_v1'
const UPLOAD_STATUS_TTL_MS = 30 * 60 * 1000

export const VIDEO_STATUS_TRANSCODING = 0
export const VIDEO_STATUS_READY = 1
export const VIDEO_STATUS_FAILED = 2

export interface PendingUpload {
  id: string
  title: string
  createdAt: number
  notified?: boolean
}

function canUseStorage() {
  return typeof window !== 'undefined' && typeof window.localStorage !== 'undefined'
}

function isPendingUpload(value: unknown): value is PendingUpload {
  if (!value || typeof value !== 'object') return false
  const item = value as Record<string, unknown>
  return typeof item.id === 'string' && typeof item.title === 'string' && typeof item.createdAt === 'number'
}

function readPendingUploads(): PendingUpload[] {
  if (!canUseStorage()) return []
  try {
    const raw = window.localStorage.getItem(UPLOAD_STATUS_KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw)
    if (!Array.isArray(parsed)) return []
    const now = Date.now()
    // 只保留半小时内的上传记录，避免旧任务在答辩演示时重复弹提示。
    return parsed
      .filter(isPendingUpload)
      .filter((item) => now - item.createdAt <= UPLOAD_STATUS_TTL_MS)
  } catch {
    return []
  }
}

function writePendingUploads(items: PendingUpload[]) {
  if (!canUseStorage()) return
  try {
    if (items.length === 0) {
      window.localStorage.removeItem(UPLOAD_STATUS_KEY)
      return
    }
    window.localStorage.setItem(UPLOAD_STATUS_KEY, JSON.stringify(items))
  } catch {
    // 上传结果提示是体验增强，存储失败不能影响主上传链路。
    /* ignore */
  }
}

export function trackPendingUpload(video: Video) {
  const items = readPendingUploads().filter((item) => item.id !== video.id)
  items.unshift({
    id: video.id,
    title: video.title,
    createdAt: Date.now(),
    notified: false,
  })
  writePendingUploads(items.slice(0, 5))
}

export function removePendingUpload(videoId: string) {
  writePendingUploads(readPendingUploads().filter((item) => item.id !== videoId))
}

export function getPendingUploadMatches(videos: Video[]) {
  const pending = readPendingUploads()
  if (pending.length === 0 || videos.length === 0) {
    return [] as Array<{ pending: PendingUpload; video: Video }>
  }
  const videoById = new Map(videos.map((video) => [video.id, video]))
  const matches: Array<{ pending: PendingUpload; video: Video }> = []
  for (const item of pending) {
    const video = videoById.get(item.id)
    if (video) {
      matches.push({ pending: item, video })
    }
  }
  return matches
}

export function hasPendingUploads() {
  return readPendingUploads().length > 0
}
