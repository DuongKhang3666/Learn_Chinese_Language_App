import type { CharPart, Radical } from './content'

// Bộ thủ và cấu tạo chữ. Bản Android: data/Radicals.kt (giữ 1:1).

/** Bộ có từ ngần này chữ trong đề cương thì xếp vào nhóm "Hay gặp". */
export const COMMON_RADICAL = 20

/** Chỉ lấy dạng nằm trong khối chữ Hán thường, dạng khác nhiều máy không có phông để hiện. */
const showable = (c: string) => c >= '\u4e00' && c <= '\u9fff'

/** Các dạng của bộ: dạng gốc trước, rồi các biến thể hiện được (人 亻). */
export const forms = (r: Radical) => [r.ch, ...r.variants.split(' ').filter((v) => v && showable(v))]

/** "人 (亻)" */
export const formsLabel = (r: Radical) => { const [a, ...b] = forms(r); return b.length ? `${a} (${b.join(' ')})` : a }

export const parseParts = (json: string): CharPart[] => (json ? JSON.parse(json) : [])

export const KIND_LABEL: Record<string, [string, string]> = {
  p: ['Chữ hình thanh', 'Một phần gợi nghĩa, một phần gợi cách đọc.'],
  i: ['Chữ hội ý', 'Ghép nghĩa của các phần lại với nhau.'],
  x: ['Chữ tượng hình', 'Vẽ lại hình dáng của vật.'],
}
export const ROLE_LABEL: Record<string, string> = { s: 'Gợi nghĩa', p: 'Gợi âm', '': 'Thành phần' }

export type RKind = 'MEANING' | 'GLYPH' | 'IN_CHAR'
/** Một câu hỏi bộ thủ. prompt = chữ hiện to (bộ thủ hoặc chữ), options = bốn bộ để chọn. */
export interface RQuestion { kind: RKind; radical: Radical; prompt: string; options: Radical[]; answer: number }

/** chars: vài chữ thuộc từng bộ, dùng cho câu "chữ này thuộc bộ nào". */
export function radicalQuestions(targets: Radical[], all: Radical[], chars: Map<number, string[]>, shuffle: <T>(a: T[]) => T[]): RQuestion[] {
  return targets.map((r, i) => {
    const own = chars.get(r.no) ?? []
    const kind: RKind = i % 3 === 2 && own.length ? 'IN_CHAR' : i % 3 === 1 ? 'GLYPH' : 'MEANING'
    const others = shuffle(all.filter((x) => x.no !== r.no && x.meaningVi !== r.meaningVi)).slice(0, 3)
    const options = shuffle([r, ...others])
    const f = forms(r)
    const prompt = kind === 'IN_CHAR' ? shuffle(own)[0] : kind === 'MEANING' ? shuffle(f)[0] : r.ch
    return { kind, radical: r, prompt, options, answer: options.indexOf(r) }
  })
}
