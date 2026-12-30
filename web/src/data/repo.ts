import { content, type CharInfo, type DictEntry, type Radical, type Word } from './content'
import { DAY_MS, Fsrs, MIN_MS, newCard, STATE_LEARNING, STATE_NEW, STATE_RELEARNING, STATE_REVIEW, type Card } from './fsrs'
import { situationData, WORK_LEVEL, workWordsFlag } from './extras'
import { hanOnly, readingsOf, sentencePinyin } from './match'
import { toneChunks, toneItem } from './pitch'
import * as S from './sets'
import type { SentenceRef } from './sets'
import { LAYOUT_FLAG, LESSON_BONUS_FLAG, nextAfterFrontier, remapLessons, toSearchText } from './layout'
import { settings } from './settings'
import * as U from './user'

/** Một mục học thống nhất cho từ giáo trình và từ tự thêm. */
export interface StudyItem {
  key: string
  hanzi: string
  pinyin: string
  hanViet: string
  meaning: string
  meaningEn: string
  level: number
  wordId?: number
  customId?: number
}

export interface SearchHit { hanzi: string; pinyin: string; meaning: string; level: number | null; dictId: number | null
  /** Mã từ loại, chỉ có ở từ giáo trình. */
  pos: string }

export type PathItem =
  | { kind: 'vocab'; level: number; lesson: number; wordCount: number; title: string; unitNo: number; unit: string }
  | { kind: 'grammar'; level: number; id: number; afterLesson: number; title: string }
  | { kind: 'reading'; level: number; id: number; afterLesson: number; title: string; titleZh: string }

export const levelName = (level: number) => (level === WORK_LEVEL ? 'Đi làm' : level === 8 ? 'Mở rộng' : level === 7 ? 'HSK 7–9' : `HSK ${level}`)
/** Các cấp thi HSK (không gồm cấp 8 = từ mở rộng ngoài đề cương). */
export const HSK_LEVELS = [1, 2, 3, 4, 5, 6, 7]
export const grammarFlag = (id: number) => `g:${id}`
export const readingFlag = (id: number) => `r:${id}`
export const wordKey = (s: string) => `w:${s}`
export const customKey = (id: number) => `c:${id}`
export const itemRoute = (p: PathItem) =>
  p.kind === 'vocab' ? `/lesson/${p.level}/${p.lesson}` : p.kind === 'grammar' ? `/grammar/${p.id}` : `/reading/${p.id}`
export const itemLabel = (p: PathItem) =>
  p.kind === 'vocab' ? `${levelName(p.level)} · Bài ${p.lesson}${p.title ? `: ${p.title}` : ''}` : p.kind === 'grammar' ? `Ngữ pháp · ${p.title}` : `Bài đọc · ${p.title}`
export const itemKey = (p: PathItem) => (p.kind === 'vocab' ? `v${p.level}-${p.lesson}` : `${p.kind[0]}${p.id}`)

/** Ngày địa phương dạng yyyy-MM-dd. */
export function dayString(d = new Date()) {
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
}
export const today = () => dayString()

export function toPlainPinyin(s: string) {
  return s.toLowerCase().replace(/ü/g, 'v').normalize('NFD').replace(/[^a-z]/g, '')
}

const HAN = /\p{Script=Han}/u
export const hanChars = (s: string) => [...new Set([...s].filter((c) => HAN.test(c)))]

function shuffle<T>(a: T[]): T[] {
  const b = [...a]
  for (let i = b.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[b[i], b[j]] = [b[j], b[i]]
  }
  return b
}
export { shuffle }

// ---------------------------------------------------------------- chuyển đổi

export function wordToItem(w: Word): StudyItem {
  return {
    key: wordKey(w.simplified), hanzi: w.simplified, pinyin: w.pinyin, hanViet: w.hanViet,
    meaning: w.meaningVi || w.meaningEn, meaningEn: w.meaningEn, level: w.level, wordId: w.id,
  }
}

function customToItem(c: U.CustomWord): StudyItem {
  return { key: customKey(c.id), hanzi: c.simplified, pinyin: c.pinyin, hanViet: '', meaning: c.meaning, meaningEn: '', level: 0, customId: c.id }
}

export function itemsFor(keys: string[]): Map<string, StudyItem> {
  const out = new Map<string, StudyItem>()
  const simps = keys.filter((k) => k.startsWith('w:')).map((k) => k.slice(2))
  content.wordsBySimplified(simps).forEach((w) => out.set(wordKey(w.simplified), wordToItem(w)))
  keys.filter((k) => k.startsWith('c:')).forEach((k) => {
    const c = U.customs.get(Number(k.slice(2)))
    if (c) out.set(k, customToItem(c))
  })
  return out
}

export const item = (key: string) => itemsFor([key]).get(key)

// ---------------------------------------------------------------- lộ trình

let pathCache: PathItem[] | null = null

/** Toàn bộ lộ trình: mỗi cấp gồm các bài từ vựng, xen bài ngữ pháp rồi bài đọc theo afterLesson. */
export function path(): PathItem[] {
  if (pathCache) return pathCache
  const extra = new Map<string, PathItem[]>()
  const add = (p: PathItem & { afterLesson: number }) => {
    const k = `${p.level}:${p.afterLesson}`
    if (!extra.has(k)) extra.set(k, [])
    extra.get(k)!.push(p)
  }
  content.grammarAll().forEach((g) => add({ kind: 'grammar', level: g.level, id: g.id, afterLesson: g.afterLesson, title: g.title }))
  content.readingsAll().forEach((r) => add({ kind: 'reading', level: r.level, id: r.id, afterLesson: r.afterLesson, title: r.title, titleZh: r.titleZh }))
  const out: PathItem[] = []
  content.lessons().forEach((l) => {
    out.push({ kind: 'vocab', level: l.level, lesson: l.lesson, wordCount: l.wordCount, title: l.title, unitNo: l.unitNo, unit: l.unit })
    out.push(...(extra.get(`${l.level}:${l.lesson}`) ?? []))
  })
  return (pathCache = out)
}

export const lessonInfo = (level: number, lesson: number) => level === WORK_LEVEL ? content.extra('wk', lesson) : content.lessons().find((l) => l.level === level && l.lesson === lesson)
export const isLessonDone = (level: number, lesson: number) => (level === WORK_LEVEL ? U.flags.has(workWordsFlag(lesson)) : !!U.getLesson(level, lesson))

export function isDone(p: PathItem) {
  if (p.kind === 'vocab') return !!U.getLesson(p.level, p.lesson)
  return U.flags.has(p.kind === 'grammar' ? grammarFlag(p.id) : readingFlag(p.id))
}

const doneAt = (p: PathItem): number | null =>
  (p.kind === 'vocab' ? U.getLesson(p.level, p.lesson)?.completedAt : U.flags.get(p.kind === 'grammar' ? grammarFlag(p.id) : readingFlag(p.id))) ?? null

/** Mục học tiếp theo, xem nextAfterFrontier. */
export const nextItem = (): PathItem | null =>
  nextAfterFrontier(path(), U.flags.get(LAYOUT_FLAG) ?? 0, (p) => p.kind === 'vocab', doneAt)

/** Cấp HSK của mục học tiếp theo; dùng làm lựa chọn mặc định ở các màn luyện tập. */
export const currentLevel = () => nextItem()?.level ?? 1

/**
 * Tiến độ lưu theo cách xếp bài cũ (bản trước 2.0, hoặc file sao lưu cũ) thì chuyển sang bài mới, một lần duy nhất.
 * Gọi khi mở app và sau khi khôi phục sao lưu.
 */
export function migrateLayout() {
  if (U.flags.has(LAYOUT_FLAG)) return
  const words = new Map<string, string[]>()
  content.wordPositions().forEach((w) => {
    const k = `${w.level}:${w.lesson}`
    if (!words.has(k)) words.set(k, [])
    words.get(k)!.push(w.simplified)
  })
  const layout = content.lessons().map((l) => ({ level: l.level, lesson: l.lesson, words: words.get(`${l.level}:${l.lesson}`) ?? [] }))
  const addedAt = new Map([...U.cards.values()].filter((c) => c.key.startsWith('w:') && c.state !== STATE_NEW).map((c) => [c.key.slice(2), c.addedAt]))
  const { lessons, flags } = remapLessons([...U.lessons.values()], addedAt, layout, U.flags.get(LESSON_BONUS_FLAG) ?? 0)
  U.replaceLessons(lessons, [...flags, { key: LAYOUT_FLAG, value: Date.now() }])
}

/** Từ đã có thẻ ôn và đã học ít nhất một lần. */
export const isLearned = (key: string) => (U.cards.get(key)?.state ?? STATE_NEW) !== STATE_NEW

/** Số từ đã học của từng bài, khoá "cấp:bài" (chỉ các bài có ít nhất một từ đã học). */
export function learnedCounts(): Map<string, number> {
  const out = new Map<string, number>()
  content.wordPositions().forEach((w) => {
    if (isLearned(wordKey(w.simplified))) out.set(`${w.level}:${w.lesson}`, (out.get(`${w.level}:${w.lesson}`) ?? 0) + 1)
  })
  return out
}

/** Số từ của một bài đã học từ trước (ở bài khác, hoặc tự thêm). */
export const learnedInLesson = (level: number, lesson: number) => content.lessonWords(level, lesson).filter((w) => isLearned(wordKey(w.simplified))).length

export const lessonWords = (level: number, lesson: number) => (level === WORK_LEVEL ? workWords(lesson) : content.lessonWords(level, lesson)).map(wordToItem)

const workWords = (id: number) => {
  const e = content.extra('wk', id)
  return e ? (situationData(e).w ?? []).flatMap((w) => content.wordBySimplified(w) ?? []) : []
}

export const completeGrammar = (id: number) => U.setFlag(grammarFlag(id))
export const completeReading = (id: number) => U.setFlag(readingFlag(id))

/**
 * Hoàn thành bài học. Kết quả kiểm tra cuối bài là lần ôn đầu tiên:
 * đúng → "Được", sai → "Quên" (sẽ được hỏi lại sớm).
 */
export function completeLesson(level: number, lesson: number, results: Map<string, boolean>, score: number) {
  const now = Date.now()
  const f = fsrs()
  for (const [key, correct] of results) {
    const card = U.cards.get(key)
    if (card && card.state !== STATE_NEW) continue
    rateInternal(f, card ?? newCard(key, now), correct ? 3 : 1, now)
  }
  if (level === WORK_LEVEL) return saveSetScore(workWordsFlag(lesson), score)
  const old = U.getLesson(level, lesson)
  U.putLesson({ level, lesson, completedAt: now, bestScore: Math.max(score, old?.bestScore ?? 0) })
}

// ---------------------------------------------------------------- ôn tập

export const fsrs = () => new Fsrs(settings.value.retention)

const activeCards = () => [...U.cards.values()].filter((c) => !c.suspended)

export const dueCount = (now = Date.now()) => activeCards().filter((c) => c.due <= now).length

export function dueQueue(limit = 300): { card: Card; item: StudyItem }[] {
  const now = Date.now()
  const due = activeCards().filter((c) => c.due <= now).sort((a, b) => a.due - b.due).slice(0, limit)
  // Thẻ trong bước học (tính theo phút) đi trước theo giờ; thẻ ôn theo ngày xáo trộn để không nhớ theo thứ tự bài.
  const learning = due.filter((c) => c.state === STATE_LEARNING || c.state === STATE_RELEARNING)
  const review = shuffle(due.filter((c) => !(c.state === STATE_LEARNING || c.state === STATE_RELEARNING)))
  due.splice(0, due.length, ...learning, ...review)
  const items = itemsFor(due.map((c) => c.key))
  return due.flatMap((card) => {
    const it = items.get(card.key)
    return it ? [{ card, item: it }] : []
  })
}

export const rate = (card: Card, rating: number) => rateInternal(fsrs(), card, rating, Date.now())

function rateInternal(f: Fsrs, card: Card, rating: number, now: number): Card {
  const res = f.review(card, rating, now)
  let updated = res.card
  if (updated.state === STATE_REVIEW) updated = { ...updated, due: roundToDayStart(fuzz(updated.due, now)) }
  U.putCard(updated)
  U.addLog({ cardKey: card.key, rating, reviewedAt: now, day: today(), stateBefore: card.state, scheduledDays: res.scheduledDays })
  return updated
}

/**
 * Lệch ngẫu nhiên khoảng ôn từ 3 ngày trở lên (±5%, ít nhất ±1 ngày) để các từ học cùng bài
 * không đến hạn cùng một ngày, giống "fuzz" của Anki.
 */
function fuzz(due: number, now: number) {
  const days = Math.round((due - now) / DAY_MS)
  if (days < 3) return due
  const delta = Math.max(1, Math.round(days * 0.05))
  return due + (Math.floor(Math.random() * (2 * delta + 1)) - delta) * DAY_MS
}

/** Hoàn tác lần đánh giá vừa rồi: trả thẻ về trạng thái trước và xoá dòng nhật ký. */
export function undo(before: Card) {
  U.putCard(before)
  U.removeLastLog(before.key)
}

/** Quên từ ngần này lần thì coi là "từ hay quên". */
export const LEECH_LAPSES = 3

/** Từ hay quên và thẻ đang tạm ẩn. */
export function leeches(): { card: Card; item: StudyItem }[] {
  const list = [...U.cards.values()].filter((c) => c.lapses >= LEECH_LAPSES || c.suspended)
    .sort((a, b) => b.lapses - a.lapses || a.key.localeCompare(b.key))
  const items = itemsFor(list.map((c) => c.key))
  return list.flatMap((card) => { const it = items.get(card.key); return it ? [{ card, item: it }] : [] })
}

export function setSuspended(key: string, suspended: boolean) {
  const c = U.cards.get(key)
  if (c) U.putCard({ ...c, suspended })
}

/** Đưa thẻ vào hàng ôn ngay (và bỏ tạm ẩn). */
export function reviewNow(key: string) {
  const c = U.cards.get(key)
  if (c) U.putCard({ ...c, due: Date.now(), suspended: false })
}

/** Tỉ lệ nhớ thực tế 30 ngày qua: lượt ôn thẻ đã thuộc, và số lượt không bấm "Quên". */
export function retention() {
  const from = new Date(); from.setDate(from.getDate() - 29)
  const fromDay = dayString(from)
  const logs = U.logs.filter((l) => l.stateBefore === STATE_REVIEW && l.day >= fromDay)
  return { total: logs.length, passed: logs.filter((l) => l.rating > 1).length }
}

/** Thẻ đến hạn ôn tính theo ngày (từ 4 giờ sáng), giống Anki. */
function roundToDayStart(due: number) {
  const d = new Date(due)
  const start = new Date(d.getFullYear(), d.getMonth(), d.getDate(), 4, 0, 0, 0)
  if (d < start) start.setDate(start.getDate() - 1)
  return start.getTime()
}

export function addToReview(key: string) {
  if (U.cards.has(key)) return false
  U.putCard(newCard(key))
  return true
}

export const isInReview = (key: string) => U.cards.has(key)

// ---------------------------------------------------------------- luyện tập

/** Các từ đã học để làm câu hỏi; nếu chưa đủ thì lấy từ HSK 1. */
export function practicePool(n: number): StudyItem[] {
  const picked = shuffle(activeCards()).slice(0, n)
  const items = [...itemsFor(picked.map((c) => c.key)).values()]
  if (items.length < 4) items.push(...content.randomWords(1, n - items.length).map(wordToItem))
  const seen = new Set<string>()
  return items.filter((i) => !seen.has(i.hanzi) && !!seen.add(i.hanzi))
}

export const maxSentenceLen = (level: number) => [0, 12, 14, 16, 20][level] ?? 26

/** Câu biên soạn (đã tách từ) của một cấp. */
export const sentences = (level: number, n: number) => content.randomSentences(level, level, maxSentenceLen(level), n)

/** Câu của những từ đã có trong ôn tập; thiếu thì bù bằng câu HSK 1. */
export function learnedSentences(n: number) {
  const words = shuffle(activeCards()).slice(0, 400).map((c) => c.key).filter((k) => k.startsWith('w:')).map((k) => k.slice(2))
  const rows = words.length ? content.sentencesFor(words, 24, n) : []
  if (rows.length < n) rows.push(...content.randomSentences(1, 1, 14, n - rows.length))
  const seen = new Set<string>()
  return shuffle(rows).filter((r) => !seen.has(r.zh) && !!seen.add(r.zh)).slice(0, n)
}

/** Bộ thủ có trong chữ của một cấp → số chữ. */
export const radicalsAt = (level: number) => new Map(content.radicalLevels().filter((r) => r.level === level).map((r) => [r.radical, r.n]))

const refCache = new Map<number, S.SentenceRef[]>()
/** Câu của một cấp, xếp sẵn để chia bài. */
export function sentenceRefs(level: number) {
  let r = refCache.get(level)
  if (!r) refCache.set(level, r = S.orderRefs(content.sentenceRefs(level, maxSentenceLen(level))))
  return r
}
const wordRefCache = new Map<number, S.SentenceRef[]>()
export function wordRefs(level: number) {
  let r = wordRefCache.get(level)
  if (!r) wordRefCache.set(level, r = content.wordRefs(level))
  return r
}
const toneCache = new Map<number, SentenceRef[]>()
/** Từ chấm được thanh điệu của một cấp; cột pos là mã thanh ("24"). */
export function toneRefs(level: number): SentenceRef[] {
  let r = toneCache.get(level)
  if (!r) toneCache.set(level, r = content.toneRefs(level).flatMap((w) => { const t = toneItem(w.zh, w.pinyin); return t ? [{ ...w, pos: t.join('') }] : [] }))
  return r
}
/** Các cách đọc của từng chữ Hán có trong text. */
export const readings = (text: string) => readingsOf(content.chars([...new Set(hanOnly(text))]))
/** Các từ của câu chấm được thanh điệu. */
export const sentenceTones = (zh: string, seg: string, pinyin: string) => toneChunks(seg, sentencePinyin(zh, pinyin, readings(zh)))
export const isToneWord = (w: StudyItem) => !!toneItem(w.hanzi, w.pinyin)
export const wordsById = (ids: number[]) => content.wordsById(ids).map(wordToItem)

let grammarCache: S.GrammarSentence[] | null = null
/** Câu ví dụ của mọi bài ngữ pháp, kèm từ khoá của mẫu câu. */
export const grammarSentences = () => (grammarCache ??= S.grammarSentences(content.grammarAll(), content.lessons()))
export const grammarRefs = (level: number) => S.orderRefs(grammarSentences().filter((x) => x.row.level === level).map((x) => x.ref))
/** Câu của những bài ngữ pháp đã học. */
export const learnedGrammar = (n: number) => shuffle(grammarSentences().filter((x) => U.flags.has(grammarFlag(x.ref.wordId)))).slice(0, n)

/** Lưu điểm cao nhất của một bài luyện câu. */
export function saveSetScore(key: string, percent: number) {
  if (percent > (U.flags.get(key) ?? -1)) U.setFlag(key, percent)
}

export const levelWords = (level: number, n: number) => content.randomWordsAt(level, n).map(wordToItem)

export const distractors = (level: number, n: number) => content.randomWords(level === WORK_LEVEL ? 4 : level, n).map(wordToItem)

// ---------------------------------------------------------------- tra từ

export function search(raw: string): SearchHit[] {
  const q = raw.trim()
  if (!q) return []
  const hasHan = HAN.test(q)
  const plain = toPlainPinyin(q)
  const hits = new Map<string, SearchHit>()
  const put = (h: SearchHit) => { if (!hits.has(h.hanzi)) hits.set(h.hanzi, h) }
  const wordHit = (w: Word): SearchHit => ({ hanzi: w.simplified, pinyin: w.pinyin, meaning: w.meaningVi || w.meaningEn, level: w.level, dictId: null, pos: w.pos })
  const dictHit = (d: DictEntry): SearchHit => ({ hanzi: d.simplified, pinyin: d.pinyin, meaning: d.meaningVi, level: null, dictId: d.id, pos: '' })
  // Từ giáo trình đứng trước mục từ điển; gõ có dấu khớp đúng dấu trước, gõ không dấu ("hoc sinh") khớp cột đã bỏ dấu.
  const p = hasHan ? '\u0001' : plain
  const words = hasHan || q.length < 2 ? '' : toSearchText(q)
  const accented = !!words && words !== q.toLowerCase()
  if (hasHan || plain) content.searchWordsPrefix(q, p).forEach((w) => put(wordHit(w)))
  if (accented) content.searchWordsMeaning(q).forEach((w) => put(wordHit(w)))
  if (words) content.searchWordsPlain(words).forEach((w) => put(wordHit(w)))
  if (hasHan || plain) content.searchDictPrefix(q, p).forEach((d) => put(dictHit(d)))
  if (accented) content.searchDictMeaning(q).forEach((d) => put(dictHit(d)))
  if (words) content.searchDictPlain(words).forEach((d) => put(dictHit(d)))
  return [...hits.values()].slice(0, 100)
}

export function suggest(hanzi: string): SearchHit | null {
  const s = hanzi.trim()
  if (!s) return null
  const w = content.wordBySimplified(s)
  if (w) return { hanzi: w.simplified, pinyin: w.pinyin, meaning: w.meaningVi || w.meaningEn, level: w.level, dictId: null, pos: w.pos }
  const d = content.dictExact(s)[0]
  return d ? { hanzi: d.simplified, pinyin: d.pinyin, meaning: d.meaningVi, level: null, dictId: d.id, pos: '' } : null
}

let radicalCache: Radical[] | null = null
/** 214 bộ thủ; nội dung không đổi nên chỉ đọc một lần. */
export const radicals = () => (radicalCache ??= content.radicals())

export function chars(text: string): CharInfo[] {
  const list = hanChars(text)
  if (list.length === 0) return []
  const found = new Map(content.chars(list).map((c) => [c.ch, c]))
  return list.flatMap((c) => (found.has(c) ? [found.get(c)!] : []))
}

// ---------------------------------------------------------------- luyện viết

/** Cờ đánh dấu đã tự viết xong một chữ (lưu thời điểm, đi kèm file sao lưu — giống bản Android). */
export const writingFlag = (ch: string) => `wr:${ch}`

/** Một chữ trong mục lục luyện viết, xếp theo lần đầu xuất hiện trong lộ trình HSK. */
export interface WritingChar { ch: string; pinyin: string; hanViet: string; meaning: string; strokes: number; level: number; lesson: number
  /** Cấp trong bảng chữ viết tay của đề cương HSK; 0 = không yêu cầu viết tay. */
  writeLevel: number }

let writingIndexCache: WritingChar[] | null = null

export function writingIndex(): WritingChar[] {
  if (writingIndexCache) return writingIndexCache
  const rows = new Map(content.writingChars().map((r) => [r.ch, r]))
  const out = new Map<string, WritingChar>()
  for (const w of content.wordPositions()) {
    for (const ch of w.simplified) {
      if (out.has(ch)) continue
      const r = rows.get(ch)
      if (r) out.set(ch, { ch, pinyin: r.pinyin, hanViet: r.hanViet, meaning: r.meaningVi, strokes: r.strokeCount, level: w.level, lesson: w.lesson, writeLevel: r.writeLevel })
    }
  }
  return (writingIndexCache = [...out.values()])
}

/** Các chữ nằm trong những từ giáo trình đã đưa vào ôn tập. */
export function learnedChars(): Set<string> {
  const out = new Set<string>()
  U.cards.forEach((_, k) => { if (k.startsWith('w:')) for (const ch of k.slice(2)) out.add(ch) })
  return out
}

/** Chữ đã tự viết xong → thời điểm. */
export function practicedChars(): Map<string, number> {
  const out = new Map<string, number>()
  U.flags.forEach((v, k) => { if (k.startsWith('wr:')) out.set(k.slice(3), v) })
  return out
}

export const markPracticed = (ch: string) => U.setFlag(writingFlag(ch))

// ---------------------------------------------------------------- từ của tôi

export function addCustom(simplified: string, pinyin: string, meaning: string, note: string, review: boolean) {
  const id = U.insertCustom({ simplified: simplified.trim(), pinyin: pinyin.trim(), meaning: meaning.trim(), note: note.trim(), createdAt: Date.now() })
  if (review) addToReview(customKey(id))
  return id
}

export function deleteCustom(id: number) {
  U.deleteCustom(id)
  U.deleteCard(customKey(id))
}

// ---------------------------------------------------------------- thống kê

export const reviewsToday = () => { const d = today(); return U.logs.filter((l) => l.day === d).length }
export const newToday = () => { const d = today(); return U.logs.filter((l) => l.day === d && l.stateBefore === 0).length }

/** Chuỗi ngày học liên tiếp (tính cả hôm nay nếu đã học, nếu không thì tính đến hôm qua). */
export function streak() {
  const days = new Set(U.logs.map((l) => l.day))
  const d = new Date()
  if (!days.has(dayString(d))) d.setDate(d.getDate() - 1)
  let n = 0
  while (days.has(dayString(d))) { n++; d.setDate(d.getDate() - 1) }
  return n
}

export function dayCounts(days: number) {
  const from = new Date()
  from.setDate(from.getDate() - (days - 1))
  const fromDay = dayString(from)
  const m = new Map<string, { total: number; correct: number }>()
  U.logs.forEach((l) => {
    if (l.day < fromDay) return
    const e = m.get(l.day) ?? { total: 0, correct: 0 }
    e.total++
    if (l.rating > 1) e.correct++
    m.set(l.day, e)
  })
  return m
}

export function stateCounts() {
  const out = [0, 0, 0, 0]
  U.cards.forEach((c) => { out[c.state] = (out[c.state] ?? 0) + 1 })
  return out
}

export function levelProgress() {
  const learned = [...U.cards.keys()].filter((k) => k.startsWith('w:')).map((k) => k.slice(2))
  const byLevel = new Map<number, number>()
  content.levelCountsFor(learned).forEach((r) => byLevel.set(r.level, (byLevel.get(r.level) ?? 0) + r.total))
  return content.levelCounts().map((r) => ({ level: r.level, total: r.total, learned: byLevel.get(r.level) ?? 0 }))
}

export function forecast(days: number) {
  const now = Date.now()
  const out = new Array(days).fill(0)
  activeCards().forEach((c) => {
    if (c.due > now && c.due <= now + days * DAY_MS) out[Math.min(days - 1, Math.floor((c.due - now) / DAY_MS))]++
  })
  return out
}

/** Thẻ còn trong bước học (vài phút) được hỏi lại ngay trong phiên ôn. */
export const isShortStep = (card: Card) => card.due - Date.now() < 20 * MIN_MS
