import type { Flag, LessonProgress } from './user'

/**
 * Chuyển tiến độ bài học khi nội dung giáo trình được xếp lại (đề cương HSK 2025: từ đổi cấp, bài theo chủ đề).
 * Logic thuần, port 1:1 từ Android data/Layout.kt. Thẻ ôn tập lưu theo chữ nên không bị ảnh hưởng.
 */

/** Cờ đánh dấu tiến độ đã theo cách xếp bài mới; giá trị = thời điểm chuyển. */
export const LAYOUT_FLAG = 'layout_topics'
/** Số bài từ vựng "hụt" sau khi chuyển, cộng bù vào XP để điểm không bị tụt. */
export const LESSON_BONUS_FLAG = 'xp_lessons'

export interface LessonWords { level: number; lesson: number; words: string[] }

/**
 * Bài mới coi là xong khi mọi từ của nó đã có thẻ ôn ([addedAt]: chữ → lúc thêm thẻ).
 * Tiến độ cũ được giữ lại dưới dạng cờ "old:<cấp>-<bài>:<điểm>".
 */
export function remapLessons(old: LessonProgress[], addedAt: Map<string, number>, layout: LessonWords[], bonus = 0): { lessons: LessonProgress[]; flags: Flag[] } {
  if (old.length === 0) return { lessons: [], flags: [] }
  const score = Math.round(old.reduce((s, p) => s + p.bestScore, 0) / old.length)
  const lessons = layout
    .filter((l) => l.words.length > 0 && l.words.every((w) => addedAt.has(w)))
    .map((l) => ({ level: l.level, lesson: l.lesson, completedAt: Math.max(...l.words.map((w) => addedAt.get(w)!)), bestScore: score }))
  return {
    lessons,
    flags: [
      ...old.map((p) => ({ key: `old:${p.level}-${p.lesson}:${p.bestScore}`, value: p.completedAt })),
      { key: LESSON_BONUS_FLAG, value: bonus + Math.max(0, old.length - lessons.length) },
    ],
  }
}

/**
 * Mục học tiếp theo: mục chưa học đầu tiên sau bài TỪ VỰNG học xa nhất kể từ khi có cách xếp bài hiện tại ([since]).
 * Chỉ tính bài từ vựng: đọc thử một bài đọc hay ngữ pháp ở cấp cao không làm lộ trình nhảy theo.
 * Nhờ vậy bài mới chèn vào đoạn đã qua không kéo người học quay lại, và vài mục đã học từ trước nay nằm ở
 * cấp cao không làm nhảy cóc. Chưa học gì từ [since] thì bắt đầu ở bài từ vựng chưa xong đầu tiên.
 * [doneAt] trả về thời điểm học xong, hoặc null.
 */
export function nextAfterFrontier<T>(path: T[], since: number, isVocab: (x: T) => boolean, doneAt: (x: T) => number | null): T | null {
  let last = -1
  path.forEach((x, i) => { const at = doneAt(x); if (isVocab(x) && at !== null && at > since) last = i })
  const todo = (x: T) => doneAt(x) === null
  if (last < 0) return path.find((x) => isVocab(x) && todo(x)) ?? path.find(todo) ?? null
  return path.slice(last + 1).find(todo) ?? path.find(todo) ?? null
}

/** Bỏ dấu tiếng Việt, chữ thường, các từ cách nhau một dấu cách (khớp cột searchText trong content.db). */
export const toSearchText = (s: string) =>
  s.toLowerCase().replace(/đ/g, 'd').normalize('NFD').replace(/\p{M}+/gu, '').split(/[^a-z0-9]+/).filter(Boolean).join(' ')
