import { dayString } from './repo'
import * as U from './user'

/**
 * Sao lưu / khôi phục — cùng định dạng JSON với app Android (data/Backup.kt),
 * nên có thể chuyển tiến độ giữa điện thoại Android và iPhone.
 */

export function exportJson(): string {
  return JSON.stringify({
    app: 'hoctiengtrung',
    version: 1,
    exportedAt: Date.now(),
    cards: [...U.cards.values()],
    logs: U.logs.map(({ id: _id, ...l }) => l),
    custom: [...U.customs.values()],
    lessons: [...U.lessons.values()],
    flags: [...U.flags.entries()].map(([key, value]) => ({ key, value })),
  })
}

const num = (v: unknown, d = 0) => (typeof v === 'number' && Number.isFinite(v) ? v : d)
const str = (v: unknown, d = '') => (typeof v === 'string' ? v : d)

/** Ghi đè toàn bộ tiến độ hiện tại. Trả về số thẻ đã khôi phục. */
export async function importJson(text: string): Promise<number> {
  const root = JSON.parse(text)
  if (root?.app !== 'hoctiengtrung') throw new Error('File không phải bản sao lưu của app này')
  const arr = (v: unknown) => (Array.isArray(v) ? (v as Record<string, unknown>[]) : [])
  const cards = arr(root.cards).map((c) => ({
    key: str(c.key), due: num(c.due), stability: num(c.stability), difficulty: num(c.difficulty),
    reps: num(c.reps), lapses: num(c.lapses), state: num(c.state), step: num(c.step),
    lastReview: num(c.lastReview), addedAt: num(c.addedAt), suspended: c.suspended === true,
  })).filter((c) => c.key)
  const logs = arr(root.logs).map((l) => ({
    cardKey: str(l.cardKey), rating: num(l.rating), reviewedAt: num(l.reviewedAt), day: str(l.day),
    stateBefore: num(l.stateBefore), scheduledDays: num(l.scheduledDays),
  }))
  const custom = arr(root.custom).map((w) => ({
    id: num(w.id), simplified: str(w.simplified), pinyin: str(w.pinyin), meaning: str(w.meaning),
    note: str(w.note), createdAt: num(w.createdAt),
  }))
  const lessons = arr(root.lessons).map((p) => ({
    level: num(p.level), lesson: num(p.lesson), completedAt: num(p.completedAt), bestScore: num(p.bestScore),
  }))
  const flags = arr(root.flags).map((f) => ({ key: str(f.key), value: num(f.value) })).filter((f) => f.key)
  await U.replaceAll({ cards, logs, custom, lessons, flags })
  return cards.length
}

/** Lưu file sao lưu: trên iPhone mở bảng Chia sẻ (lưu vào Tệp, gửi đi…), nơi khác tải về. */
export async function saveBackup(): Promise<'shared' | 'downloaded' | 'cancelled'> {
  const name = `hoctiengtrung-${dayString()}.json`
  const file = new File([exportJson()], name, { type: 'application/json' })
  const nav = navigator as Navigator & { canShare?: (d: ShareData) => boolean }
  const touch = matchMedia('(pointer: coarse)').matches
  if (touch && nav.canShare?.({ files: [file] })) {
    try {
      await nav.share({ files: [file], title: name })
      return 'shared'
    } catch (e) {
      if ((e as Error).name === 'AbortError') return 'cancelled'
    }
  }
  const url = URL.createObjectURL(file)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 5000)
  return 'downloaded'
}
