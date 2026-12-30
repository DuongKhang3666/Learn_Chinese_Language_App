import type { Extra } from './content'

// Nội dung luyện thêm (bảng extras). Bản Android: data/Extras.kt (giữ 1:1).
// Khoá tiến độ: "cf:<id>", "er:<id>", "st:<id>", "wk:<id>" (đóng vai), "wv:<id>" (điểm bài từ), "sp:<id>", nằm trong file sao lưu.

export type Line = [zh: string, pinyin: string, vi: string]
/** "他 是 学生 。" → "他是学生。" */
export const join = (seg: string) => seg.replace(/ /g, '')

export const extraFlag = (e: { kind: string; id: number }) => `${e.kind}:${e.id}`

// ---------------------------------------------------------------- từ dễ nhầm

export interface Confuse {
  tip: string
  w: { w: string; py: string; d: string; ex: Line[] }[]
  n: string[]
  q: { s: string; a: string; o: string[]; zh: string; py: string; vi: string }[]
  g: number[]
}
export const confuseData = (e: Extra): Confuse => JSON.parse(e.data)

export interface FillQuestion { group: Extra; tip: string; before: string; zh: string; pinyin: string; vi: string; options: string[]; answer: number }

export function fillQuestions(groups: Extra[], shuffle: <T>(a: T[]) => T[]): FillQuestion[] {
  return groups.flatMap((group) => {
    const d = confuseData(group)
    return d.q.map((q) => {
      const options = shuffle(q.o)
      return { group, tip: d.tip, before: q.s.split('___').map(join).join('＿＿'), zh: join(q.zh), pinyin: q.py, vi: q.vi, options, answer: options.indexOf(q.a) }
    })
  })
}

// ---------------------------------------------------------------- câu sai

/** w = các từ của câu sai, b = vị trí sai; zh = câu đúng. */
export interface Mistake { w: string[]; b: number[]; zh: string; py: string; vi: string; n: string }
export const mistakeData = (e: Extra): Mistake => JSON.parse(e.data)

export const isPunct = (t: string) => !/[\u3400-\u9fff0-9]/.test(t)

// ---------------------------------------------------------------- hội thoại, đề nói

/** l = [ai nói, câu tách từ, pinyin, nghĩa]; k = mẫu câu. Vai B là người học. */
export interface Situation { icon: string; scene: string; a: string; b: string; l: [string, string, string, string][]; k: Line[]; /** Chỉ có ở lộ trình Đi làm: nhóm bài và các từ của bài. */ g?: string; w?: string[] }
export const situationData = (e: Extra): Situation => JSON.parse(e.data)

/** Một lượt đóng vai: máy nói các câu của A, rồi người học nói câu của B (null khi A nói câu cuối). */
export interface Turn { a: Situation['l']; b: Situation['l'][number] | null }
export function turnsOf(lines: Situation['l']): Turn[] {
  const out: Turn[] = []
  let a: Situation['l'] = []
  for (const l of lines) {
    if (l[0] === 'A') a.push(l)
    else { out.push({ a, b: l }); a = [] }
  }
  if (a.length) out.push({ a, b: null })
  return out
}

/** Từ ngần này điểm thì coi như nói được câu, hội thoại đi tiếp. */
export const TURN_PASS = 60

/** Bài của lộ trình Đi làm dùng chung màn học từ với cấp số 0; điểm bài kiểm tra ở cờ này. */
export const WORK_LEVEL = 0
export const workWordsFlag = (id: number) => `wv:${id}`

export type SpeakKind = 'repeat' | 'photo' | 'retell' | 'story' | 'answer'
export interface SpeakItem { t: SpeakKind; p?: string[]; q?: string; qpy?: string; qvi?: string; zh: string; py: string; vi: string }
export const speakData = (e: Extra): SpeakItem[] => JSON.parse(e.data)

export const SPEAK_LABEL: Record<SpeakKind, [name: string, todo: string]> = {
  repeat: ['Nghe và nhắc lại', 'Nghe một lần rồi nói lại cả câu.'],
  photo: ['Tả tranh', 'Nói một, hai câu về bức tranh.'],
  retell: ['Nghe và kể lại', 'Nghe một lần rồi kể lại nội dung bằng lời của bạn.'],
  story: ['Kể chuyện theo tranh', 'Nhìn các tranh theo thứ tự và kể thành một câu chuyện.'],
  answer: ['Trả lời câu hỏi', 'Nói ý kiến của bạn, có lý do và ví dụ.'],
}
/** Phần nghe trước rồi mới nói. */
export const isListen = (k: SpeakKind) => k === 'repeat' || k === 'retell'

/** [giây chuẩn bị, giây nói] theo cấu trúc phần nói của HSK mới. */
export function speakTimes(level: number, k: SpeakKind): [prep: number, talk: number] {
  switch (k) {
    case 'repeat': return [0, 10]
    case 'photo': return [5, 15]
    case 'retell': return [0, level <= 4 ? 40 : 90]
    case 'story': return [180, 120]
    case 'answer': return level === 3 ? [180, 90] : level === 4 ? [210, 120] : [210, 150]
  }
}

/** Điểm tối đa của từng câu, cộng lại đủ 100. Cách chia này của app, đề thật không công bố. */
export const speakPoints = (level: number, k: SpeakKind) => (level >= 4 ? 20 : k === 'repeat' ? 5 : k === 'photo' ? 6 : 15)

/** grades: 0 = chưa được, 1 = tạm, 2 = tốt. */
export const speakScore = (level: number, items: SpeakItem[], grades: number[]) =>
  Math.round(items.reduce((s, it, i) => s + (speakPoints(level, it.t) * (grades[i] ?? 0)) / 2, 0))

// ---------------------------------------------------------------- nghe chép

export interface Dictation { zh: string; pinyin: string; vi: string; words: string[]; tiles: string[] }

/** tiles = các từ của câu trộn với vài từ lấy ở câu khác. */
export function dictations(rows: { zh: string; pinyin: string; translation: string; seg: string }[], shuffle: <T>(a: T[]) => T[]): Dictation[] {
  const wordsOf = (r: { seg: string }) => r.seg.split(' ').filter((t) => t && !isPunct(t))
  return rows.map((r, i) => {
    const words = wordsOf(r)
    const extra = [...new Set(shuffle(rows.filter((_, j) => j !== i).flatMap(wordsOf)))].filter((t) => !words.includes(t)).slice(0, words.length > 6 ? 3 : 2)
    return { zh: r.zh, pinyin: r.pinyin, vi: r.translation, words, tiles: shuffle([...words, ...extra]) }
  })
}

/** 他, 她, 它 đọc giống hệt nhau nên khi nghe chép coi là một. */
export const sameSound = (s: string) => s.replace(/[她它]/g, '他')
