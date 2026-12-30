import { WORD_CLASSES } from './browse'
import type { Grammar, LessonInfo, SentenceRow } from './content'

// Chia câu của một cấp HSK thành các bài cố định. Bản Android: data/Sets.kt (giữ 1:1, chung số liệu thử "sets" trong vectors.json).
// Điểm từng bài nằm trong bảng flags: "<công cụ>:<cấp>-<cách chia><nhóm>-<số bài>" = phần trăm cao nhất.

/** lc = Luyện câu, vc = Viết câu, nc = Nghe chép, ln = Luyện nói, td = Luyện thanh điệu, tv = Trắc nghiệm từ vựng, np = Bài tập ngữ pháp. */
export type Tool = 'lc' | 'vc' | 'nc' | 'ln' | 'td' | 'tv' | 'np'

/** T = chủ đề, C = từ loại, U = chặng trên lộ trình, P = cặp thanh (Luyện thanh điệu để mã thanh "24" vào cột pos). */
export type SetBy = 'T' | 'C' | 'U' | 'P'
export const SET_BY_LABEL: Record<SetBy, string> = { T: 'Chủ đề', C: 'Từ loại', U: 'Chặng', P: 'Cặp thanh' }

export const SET_SIZE = 10
/** Nhóm rất lớn (động từ HSK 7–9) chỉ lấy chừng này bài đầu, là các từ thông dụng hơn. */
export const MAX_SETS = 30
/** Từ vựng thì lấy hết: nhóm lớn nhất khoảng 600 từ. */
export const MAX_WORD_SETS = 80
/** Nhóm ít câu hơn thế này thì bỏ qua. */
export const MIN_GROUP = 5
/** Cấp có nhiều chặng hơn thì không chia theo chặng, danh sách sẽ quá dài. */
export const MAX_UNITS = 24
/** Từ ngần này phần trăm là đạt. */
export const PASS = 70

export interface SentenceRef { id: number; wordId: number; topic: number; pos: string; unitNo: number; zh: string }
export interface SentenceGroup { by: SetBy; key: string; ids: number[] }

/** Bỏ câu trùng; câu đầu tiên của mọi từ đứng trước, rồi đến câu thứ hai, để hai câu cùng từ không nằm cạnh nhau. */
export function orderRefs(refs: SentenceRef[]): SentenceRef[] {
  const seen = new Set<string>()
  const nth = new Map<number, number>()
  return refs.filter((r) => !seen.has(r.zh) && !!seen.add(r.zh))
    .map((r) => { const n = nth.get(r.wordId) ?? 0; nth.set(r.wordId, n + 1); return [n, r] as const })
    .sort((a, b) => a[0] - b[0]).map(([, r]) => r)
}

/** refs đã qua orderRefs. */
export function groupRefs(refs: SentenceRef[], by: SetBy): SentenceGroup[] {
  const map = new Map<string, number[]>()
  const put = (k: string, id: number) => { const l = map.get(k); if (l) l.push(id); else map.set(k, [id]) }
  for (const r of refs) {
    if (by === 'T') put(String(r.topic), r.id)
    else if (by === 'U') put(String(r.unitNo), r.id)
    else if (by === 'P') put(r.pos, r.id)
    else r.pos.split(',').forEach((c) => put(c, r.id))
  }
  const keys = by === 'C' ? WORD_CLASSES.map((c) => c.code).filter((c) => map.has(c)) : [...map.keys()].sort((a, b) => Number(a) - Number(b))
  return keys.map((key) => ({ by, key, ids: map.get(key)! })).filter((g) => g.ids.length >= MIN_GROUP)
}

export const setByOptions = (refs: SentenceRef[]): SetBy[] => (new Set(refs.map((r) => r.unitNo)).size <= MAX_UNITS ? ['T', 'U', 'C'] : ['T', 'C'])

/** Chia đều thành các bài khoảng SET_SIZE câu. */
export function splitSets(ids: number[], max = MAX_SETS): number[][] {
  const n = Math.min(ids.length, max * SET_SIZE)
  const k = Math.max(1, Math.round(n / SET_SIZE))
  return Array.from({ length: k }, (_, i) => ids.slice(Math.floor((i * n) / k), Math.floor(((i + 1) * n) / k)))
}

export const setFlagKey = (tool: Tool, level: number, by: SetBy, key: string, no: number) => `${tool}:${level}-${by}${key}-${no}`

// ---------------------------------------------------------------- câu ví dụ ngữ pháp

export interface GrammarSentence { ref: SentenceRef; row: SentenceRow; keys: string[] }

/** Từ gần nghĩa: không đem ra làm đáp án nhiễu cho nhau, vì có thể cùng đúng. */
const NEAR = `但是 可是 不过 然而 但 却|因为 由于 因|所以 因此 因而 于是 从而|如果 要是 假如 倘若 假使 若|虽然 尽管 虽 固然|即使 哪怕 就算 即便 纵然|很 非常 特别 十分 太 真 挺 极了 相当 格外 更 最|也 还 又 再|刚 刚才 刚刚|一直 从来 始终|常常 经常 往往 总是 常|和 跟 同 与 及 以及 并|给 为 替 对 向 往 朝|在 正在 正 着|吗 吧 呢 啊|不 没 没有 别|会 能 可以 可能 想 要 得 应该 必须|几 多少|了 过 完 好|除了 除 除非|而且 并且 甚至|或者 还是 要么|从 离 自 自从|被 叫 让 由 使 令|不但 不仅 不光 不只|只要 只有 只|大概 大约 左右 上下|比较 比|按照 根据 依照 凭 据|关于 对于 至于|难道 何必 何况|竟然 居然 究竟 到底|一边 一面|越 越来越|的 地 得|个 只 条 张 本 件|这 那 哪|上 下 里 外|起来 下来 下去 出来 上来 过来 上去 出去 过去|就 才 都`
  .split('|').map((g) => g.split(' '))
export const nearWords = (word: string) => NEAR.filter((g) => g.includes(word)).flat()

/** Từ HSK 5 ngữ pháp rải mỏng trên nhiều chặng nên gộp theo vòng (6 chặng một vòng). */
export const GRAMMAR_ROUNDS_FROM = 5
export const grammarGroup = (level: number, unitNo: number) => (level >= GRAMMAR_ROUNDS_FROM ? Math.ceil(unitNo / 6) : unitNo)

/** Các từ tiếng Trung trong công thức: "即使 / 哪怕 + …" → 即使, 哪怕. */
export const patternKeys = (pattern: string) => [...new Set(pattern.match(/[\u3400-\u9fff]+/g) ?? [])]

/** Mỗi câu ví dụ thành một câu luyện tập; từ bị khoét (word) là từ khoá đầu tiên của công thức có trong câu. id = id bài × 100 + số thứ tự. */
export function grammarSentences(all: Grammar[], lessons: LessonInfo[]): GrammarSentence[] {
  const unit = new Map(lessons.map((l) => [`${l.level}-${l.lesson}`, l.unitNo]))
  return all.flatMap((g) => {
    const keys = patternKeys(g.pattern)
    const unitNo = grammarGroup(g.level, unit.get(`${g.level}-${g.afterLesson}`) ?? 1)
    return (JSON.parse(g.examples) as { zh: string; py: string; vi: string }[]).map((e, i) => {
      const id = g.id * 100 + i
      const toks = e.zh.trim().split(/\s+/)
      const zh = toks.join('')
      return {
        ref: { id, wordId: g.id, topic: 0, pos: '', unitNo, zh }, keys,
        row: { id, zh, pinyin: e.py, translation: e.vi, seg: toks.join(' '), word: toks.find((t) => keys.includes(t)) ?? '', wordPinyin: '', wordMeaning: g.title, level: g.level },
      }
    })
  })
}
