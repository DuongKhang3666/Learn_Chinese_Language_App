/**
 * Đề thi thử theo cấu trúc HSK mới: kiểu dữ liệu và chấm điểm. Đề do tools/exams.py tạo từ tools/curated/exam_*.txt.
 * Logic thuần, port 1:1 với Android ui/practice/Exam.kt.
 */

/** Chuỗi thường, hoặc [[từ, pinyin], …] ở HSK 1–2 (đề thật in pinyin trên chữ). */
export type ExamText = string | [string, string][]
export type PartKind = 'pick' | 'judge' | 'match' | 'order' | 'type' | 'short' | 'write' | 'speak'

export interface ExamItem {
  /** Câu hỏi / vế trái. */ q?: ExamText
  /** Câu hỏi được đọc lên (phần Nghe). */ s?: string
  /** Lời thoại riêng của câu (phần Nghe, dạng nối). */ a?: [string, string][]
  /** Các lựa chọn. */ o?: ExamText[]
  /** Chỉ số đáp án đúng trong o hoặc trong ngân hàng của nhóm. */ r?: number
  /** Đáp án chữ / bài mẫu. */ x?: string
  /** Từ bắt buộc dùng. */ w?: string
  /** Số chữ tối thiểu. */ n?: number
}
export interface ExamGroup { a?: [string, string][]; t?: ExamText[]; b?: ExamText[]; i: ExamItem[] }
export interface ExamPart { k: PartKind; h: string; g: ExamGroup[] }
export interface ExamSection { n: string; m: number; p: ExamPart[] }

/** Trả lời: chỉ số lựa chọn (pick, judge, match, order) hoặc bài viết. Khoá "phần.dạng.nhóm.câu". */
export type Answers = Record<string, number | string>
/** Điểm tự chấm 0..1 của câu short/write/speak. */
export type SelfScores = Record<string, number>

export const PASS = 60
export const isSelfGraded = (k: PartKind) => k === 'short' || k === 'write' || k === 'speak'
export const itemKey = (s: number, p: number, g: number, i: number) => `${s}.${p}.${g}.${i}`

/** Trọng số trong một phần: bài văn > viết câu, nói > câu trắc nghiệm. */
export const weight = (k: PartKind, it: ExamItem) => (k === 'write' ? (it.n ? 5 : 2) : k === 'speak' ? 3 : 1)

const bare = (s: string) => s.replace(/[\s，。、！？；：“”‘’《》（）,.!?;:'"()]/g, '')

/** Bài làm khớp đáp án (gõ chữ, trả lời ngắn): bỏ qua dấu câu và khoảng trắng. */
export const sameText = (answer: string, key: string) => bare(answer) !== '' && bare(answer) === bare(key)

/** Điểm một câu 0..1; câu tự chấm chưa chấm: trả lời ngắn khớp đáp án thì được điểm, còn lại 0. */
export function itemScore(k: PartKind, it: ExamItem, answer: number | string | undefined, self: number | undefined): number {
  if (isSelfGraded(k)) return self ?? (k === 'short' && typeof answer === 'string' && sameText(answer, it.x ?? '') ? 1 : 0)
  if (k === 'type') return typeof answer === 'string' && sameText(answer, it.x ?? '') ? 1 : 0
  return answer !== undefined && answer === it.r ? 1 : 0
}

/** Điểm 0..100 của từng phần thi. */
export function sectionScores(sections: ExamSection[], answers: Answers, self: SelfScores): number[] {
  return sections.map((s, si) => {
    let got = 0, all = 0
    s.p.forEach((p, pi) => p.g.forEach((g, gi) => g.i.forEach((it, ii) => {
      const key = itemKey(si, pi, gi, ii)
      const w = weight(p.k, it)
      all += w
      got += w * itemScore(p.k, it, answers[key], self[key])
    })))
    return all ? Math.round((got * 100) / all) : 0
  })
}

export const average = (scores: number[]) => (scores.length ? Math.round(scores.reduce((a, b) => a + b, 0) / scores.length) : 0)
export const countItems = (s: ExamSection) => s.p.reduce((n, p) => n + p.g.reduce((m, g) => m + g.i.length, 0), 0)
/** Số chữ Hán đã viết. */
export const hanCount = (s: string) => (s.match(/[㐀-鿿]/g) ?? []).length
