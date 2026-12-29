// So khớp câu người học nói / viết với câu mẫu. Port 1:1 từ Android: ui/practice/SkillScreens.kt (phần chấm điểm).

export const HAN = /\p{Script=Han}/u
export const hanOnly = (s: string) => [...s].filter((c) => HAN.test(c))
const plain = (py: string) => [...py.toLowerCase().replace(/ü/g, 'v').normalize('NFD')].filter((c) => c >= 'a' && c <= 'z').join('')
const MARKS: Record<string, number> = { '̄': 1, '́': 2, '̌': 3, '̀': 4 }

/** Thanh điệu của một âm tiết pinyin (có dấu, hoặc dạng "hao3"): 1–4, 5 = thanh nhẹ. */
export function toneOf(py: string): number {
  const last = Number(py.slice(-1))
  if (!Number.isNaN(last) && py.length > 1) return last >= 1 && last <= 4 ? last : 5
  for (const c of py.normalize('NFD')) if (MARKS[c]) return MARKS[c]
  return 5
}

/** Trạng thái từng chữ của câu mẫu sau khi chấm. */
export const M_MISS = 0
export const M_OK = 1
export const M_TONE = 2

/** Các cách đọc của từng chữ (cột pinyin của bảng chữ). */
export const readingsOf = (rows: { ch: string; pinyin: string }[]) =>
  new Map(rows.map((r) => [r.ch, r.pinyin.split(/[ ,;]/).filter(Boolean)]))

/**
 * Pinyin theo ngữ cảnh cho từng chữ Hán của câu mẫu ("hao3"…), dò theo pinyin của cả câu nên đúng
 * cả chữ đa âm. Không dò được thì trả về rỗng. Port từ Android sentencePinyin.
 */
export function sentencePinyin(zh: string, pinyin: string, readings: Map<string, string[]>): string[] {
  const letters: string[] = []
  const tones: number[] = []
  for (const c of pinyin.toLowerCase().normalize('NFD')) {
    if (MARKS[c]) { if (tones.length) tones[tones.length - 1] = MARKS[c] }
    else if (c === '̈') { if (letters.length) letters[letters.length - 1] = 'v' }
    else if (c >= 'a' && c <= 'z') { letters.push(c); tones.push(0) }
  }
  const text = letters.join('')
  const out: string[] = []
  let pos = 0
  for (const ch of zh) {
    if (!HAN.test(ch)) continue
    const cands = [...new Set((readings.get(ch) ?? []).map(plain).filter(Boolean))].sort((a, b) => b.length - a.length)
    const hit = cands.find((c) => text.startsWith(c, pos))
    if (!hit) return []
    let t = 5
    for (let i = pos; i < pos + hit.length; i++) if (tones[i]) { t = tones[i]; break }
    out.push(hit + t)
    pos += hit.length
  }
  return out
}

/**
 * So khớp từng chữ bằng LCS. byPinyin = chấp nhận chữ đồng âm; cùng âm khác thanh → M_TONE (nửa điểm).
 * targetPy = pinyin theo ngữ cảnh của câu mẫu (có thể rỗng), pinyin = bảng pinyin chữ.
 */
export function matchScore(target: string, got: string, pinyin: Map<string, string>, byPinyin: boolean, targetPy: string[] = []): [number[], number] {
  const a = hanOnly(target)
  const b = hanOnly(got)
  if (!a.length) return [[], 0]
  const pyA = (i: number) => targetPy[i] ?? pinyin.get(a[i])
  const same = (i: number, y: string) => {
    if (a[i] === y) return true
    if (!byPinyin) return false
    const pa = pyA(i)
    const pb = pinyin.get(y)
    return !!pa && !!pb && plain(pa) === plain(pb)
  }
  const dp = Array.from({ length: a.length + 1 }, () => new Array<number>(b.length + 1).fill(0))
  for (let i = a.length - 1; i >= 0; i--) for (let j = b.length - 1; j >= 0; j--) {
    dp[i][j] = same(i, b[j]) ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1])
  }
  const st = new Array<number>(a.length).fill(M_MISS)
  let i = 0
  let j = 0
  while (i < a.length && j < b.length) {
    if (same(i, b[j])) {
      const pa = pyA(i)
      const pb = pinyin.get(b[j])
      st[i] = a[i] === b[j] || !pa || !pb || toneOf(pa) === toneOf(pb) || toneOf(pa) === 5 ? M_OK : M_TONE
      i++; j++
    } else if (dp[i + 1][j] >= dp[i][j + 1]) i++
    else j++
  }
  const points = st.filter((x) => x === M_OK).length * 2 + st.filter((x) => x === M_TONE).length
  return [st, Math.floor((points * 50) / Math.max(a.length, b.length))]
}
