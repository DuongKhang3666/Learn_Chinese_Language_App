import type { WordBrief } from './content'

// Kho từ vựng: lọc và chia nhóm. Bản Android: data/Browse.kt (giữ 1:1, chung số liệu thử "browse" trong vectors.json).

/** Từ loại; code là mã trong cột words.pos (tools/word_class.py). */
export const WORD_CLASSES = [
  { code: 'n', label: 'Danh từ', sample: '人 书 家' },
  { code: 'v', label: 'Động từ', sample: '吃 看 去' },
  { code: 'a', label: 'Tính từ', sample: '大 好 贵' },
  { code: 'd', label: 'Phó từ', sample: '很 都 不' },
  { code: 'q', label: 'Lượng từ', sample: '个 本 张' },
  { code: 'm', label: 'Số từ', sample: '一 十 百' },
  { code: 'r', label: 'Đại từ', sample: '我 你 这' },
  { code: 'o', label: 'Động từ năng nguyện', sample: '能 会 想' },
  { code: 't', label: 'Từ chỉ thời gian', sample: '今天 早上' },
  { code: 'f', label: 'Phương hướng, nơi chốn', sample: '上 里 旁边' },
  { code: 'p', label: 'Giới từ', sample: '在 从 把' },
  { code: 'c', label: 'Liên từ', sample: '和 但是' },
  { code: 'u', label: 'Trợ từ', sample: '的 了 吗' },
  { code: 'e', label: 'Thán từ, tượng thanh', sample: '啊 哈哈' },
  { code: 'k', label: 'Tiền tố, hậu tố', sample: '第 们 化' },
  { code: 'i', label: 'Thành ngữ, cụm bốn chữ', sample: '一心一意' },
  { code: 'l', label: 'Cụm từ', sample: '没关系' },
]

export const classesOf = (w: { pos: string }) => w.pos.split(',')

/** "n,v" → "Danh từ, động từ". */
export const classLabel = (pos: string) =>
  pos.split(',').flatMap((c) => WORD_CLASSES.find((x) => x.code === c)?.label ?? [])
    .map((s, i) => (i ? s[0].toLowerCase() + s.slice(1) : s)).join(', ')

/** 0 / rỗng = không lọc theo tiêu chí đó. */
export interface WordFilter { level: number; cls: string; topic: number }
export const matches = (f: WordFilter, w: WordBrief) =>
  (!f.level || w.level === f.level) && (!f.cls || classesOf(w).includes(f.cls)) && (!f.topic || w.topic === f.topic)

export type GroupBy = 'LEVEL' | 'CLASS' | 'TOPIC' | 'LETTER'
export const GROUP_LABEL: Record<GroupBy, string> = { LEVEL: 'Cấp', CLASS: 'Từ loại', TOPIC: 'Chủ đề', LETTER: 'A–Z' }

/** key: số cấp, mã từ loại, số chủ đề hoặc chữ cái đầu của pinyin. */
export interface WordGroup { by: GroupBy; key: string; words: WordBrief[] }

/** Nhóm nhiều hơn chừng này từ thì không trải ra mà mở thành màn riêng để chia nhỏ tiếp. */
export const GROUP_LIMIT = 40

/** Các cách chia nhóm còn ý nghĩa với bộ lọc đang chọn; cách đầu tiên là mặc định. */
export function groupOptions(f: WordFilter): GroupBy[] {
  const out: GroupBy[] = []
  if (!f.level) out.push('LEVEL')
  if (!f.cls) out.push('CLASS')
  if (!f.topic) out.push('TOPIC')
  return [...out, 'LETTER']
}

/** Chia nhóm, giữ thứ tự từ như trong lộ trình. Từ có nhiều từ loại nằm ở mọi nhóm từ loại của nó. */
export function groupWords(words: WordBrief[], by: GroupBy): WordGroup[] {
  const map = new Map<string, WordBrief[]>()
  const put = (k: string, w: WordBrief) => { const l = map.get(k); if (l) l.push(w); else map.set(k, [w]) }
  for (const w of words) {
    if (by === 'LEVEL') put(String(w.level), w)
    else if (by === 'CLASS') classesOf(w).forEach((c) => put(c, w))
    else if (by === 'TOPIC') put(String(w.topic), w)
    else put(w.pinyinPlain.slice(0, 1).toUpperCase(), w)
  }
  const keys = by === 'CLASS' ? WORD_CLASSES.map((c) => c.code).filter((c) => map.has(c))
    : by === 'LETTER' ? [...map.keys()].sort() : [...map.keys()].sort((a, b) => Number(a) - Number(b))
  const cmp = (a: WordBrief, b: WordBrief) => (a.pinyinPlain < b.pinyinPlain ? -1 : a.pinyinPlain > b.pinyinPlain ? 1 : 0)
  return keys.map((key) => ({ by, key, words: by === 'LETTER' ? [...map.get(key)!].sort(cmp) : map.get(key)! }))
}

/** Bộ lọc hẹp hơn khi mở một nhóm lớn thành màn riêng. */
export const narrow = (f: WordFilter, g: WordGroup): WordFilter =>
  g.by === 'LEVEL' ? { ...f, level: Number(g.key) } : g.by === 'CLASS' ? { ...f, cls: g.key } : g.by === 'TOPIC' ? { ...f, topic: Number(g.key) } : f

export const wordsPath = (f: Partial<WordFilter>) => `/words/${f.level ?? 0}/${f.cls || '-'}/${f.topic ?? 0}`
