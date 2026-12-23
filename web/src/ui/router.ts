import { signal } from '@preact/signals'
import { useState } from 'preact/hooks'
import { markEntering } from './motion'

/** Định tuyến bằng hash (#/lesson/1/2) — chạy được trên GitHub Pages và khi offline. */

const current = () => decodeURI(location.hash.replace(/^#/, '')) || '/'

export const route = signal(current())
let depth = 0

/** Hướng chuyển màn, để CSS trượt đúng chiều: go = vào sâu, back = quay lại, tab = đổi tab. */
let way: 'go' | 'back' | 'tab' = 'back'

/** Chỗ đang cuộn của từng màn, để quay lại đúng chỗ vừa rời đi. */
const scrolls = new Map<string, number>()
history.scrollRestoration = 'manual'
export const cameBack = () => document.documentElement.dataset.nav === 'back' && !!scrolls.get(route.value)

let moving = false
/** Đang dựng màn vừa chuyển tới (khác với chỉ đổi chặng trong cùng một màn). */
export const justNavigated = () => moving

window.addEventListener('hashchange', () => {
  moving = true
  markEntering()
  requestAnimationFrame(() => requestAnimationFrame(() => { moving = false }))
  scrolls.set(route.value, window.scrollY)
  document.documentElement.dataset.nav = way
  way = 'back' // nút Back của máy không đi qua nav
  route.value = current()
  window.scrollTo(0, 0)
  if (cameBack()) requestAnimationFrame(() => requestAnimationFrame(() => window.scrollTo(0, scrolls.get(route.value) ?? 0)))
})

export const TABS = ['/', '/course', '/review', '/dict', '/more']

export const nav = {
  go(path: string) {
    way = 'go'
    depth++
    location.hash = encodeURI(path)
  },
  /** Chuyển tab: không chồng thêm lịch sử. */
  tab(path: string) {
    way = 'tab'
    depth = 0
    location.replace('#' + encodeURI(path))
  },
  back() {
    if (depth > 0) {
      depth--
      history.back()
    } else {
      location.replace('#/')
    }
  },
  /** Thay màn hình hiện tại (ví dụ "Tiếp theo" sau khi xong bài). */
  replace(path: string) {
    way = 'go'
    location.replace('#' + encodeURI(path))
  },
}

/** So khớp mẫu "/lesson/:level/:lesson" và trả về tham số. */
export function match(pattern: string, path: string): Record<string, string> | null {
  const a = pattern.split('/')
  const b = path.split('?')[0].split('/')
  if (a.length !== b.length) return null
  const out: Record<string, string> = {}
  for (let i = 0; i < a.length; i++) {
    if (a[i].startsWith(':')) out[a[i].slice(1)] = b[i]
    else if (a[i] !== b[i]) return null
  }
  return out
}

/** Giữ trạng thái màn hình (bài đang học, hàng đợi ôn…) khi đi sang màn khác rồi quay lại. */
const kept = new Map<string, unknown>()
export function keep<T>(key: string, init: () => T): T {
  if (!kept.has(key)) kept.set(key, init())
  return kept.get(key) as T
}
export const forget = (key: string) => kept.delete(key)

/** Trạng thái giữ được qua các lần rời màn hình; `set` gộp thay đổi rồi vẽ lại. */
export function useKept<T extends object>(key: string, init: () => T): [T, (patch: Partial<T>) => void] {
  const obj = keep(key, init)
  const [, tick] = useState(0)
  return [obj, (patch) => { Object.assign(obj, patch); tick((t) => t + 1) }]
}
