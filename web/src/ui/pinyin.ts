const V = 'aeiouüvāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜAEIOUÜĀÁǍÀĒÉĚÈĪÍǏÌŌÓǑÒŪÚǓÙ'
const SYLLABLE = new RegExp(`(zh|ch|sh|[bpmfdtnlgkhjqxrzcsyw])?[${V}]+(ng(?![${V}])|n(?![${V}])|r(?![${V}]))?`, 'gi')

/** Thanh điệu của một âm tiết pinyin có dấu: 1–4, hoặc 5 (thanh nhẹ). */
export function toneOf(syllable: string): number {
  for (const ch of syllable.normalize('NFD')) {
    if (ch === '̄') return 1
    if (ch === '́') return 2
    if (ch === '̌') return 3
    if (ch === '̀') return 4
  }
  return 5
}

/** Tách pinyin thành các đoạn [văn bản, thanh] để tô màu; thanh 0 = không phải âm tiết. */
export function pinyinParts(pinyin: string): [string, number][] {
  const out: [string, number][] = []
  let last = 0
  for (const m of pinyin.matchAll(SYLLABLE)) {
    const i = m.index ?? 0
    if (i > last) out.push([pinyin.slice(last, i), 0])
    out.push([m[0], toneOf(m[0])])
    last = i + m[0].length
  }
  if (last < pinyin.length) out.push([pinyin.slice(last), 0])
  return out
}

/** Rút gọn nghĩa để làm đáp án: lấy 1–2 nghĩa đầu. */
export function shortMeaning(m: string): string {
  const s = m.split(';').map((x) => x.trim()).filter(Boolean).slice(0, 2).join('; ')
  return s.length > 60 ? s.slice(0, 57) + '…' : s
}
