// So khớp câu người học nói / viết với câu mẫu. Port 1:1 từ Android: ui/practice/SkillScreens.kt (phần chấm điểm).

export const HAN = /\p{Script=Han}/u
export const hanOnly = (s: string) => [...s].filter((c) => HAN.test(c))
const plain = (py: string) => [...py.toLowerCase().normalize('NFD').replace(/u([\u0300-\u0304\u030c]?)\u0308/g, 'v')].filter((c) => c >= 'a' && c <= 'z').join('')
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

/** Cách đọc mà bảng chữ không ghi (bảng chỉ có cách thường gặp); 儿 đọc cuốn lưỡi chỉ còn "r". */
const MORE_READINGS = new Map<string, string[]>()
for (const x of (
  '觉jiao 便pian 长chang 地di 调tiao 着zhao 着zhuo 行hang 乐yue 了liao 重chong 的di 匙shi 弹tan 大dai 咳ke 和huo 都du 差chai 角jue 似shi 茄qie 还huan 仔zai 给ji 模mu 会kuai 没mo 盛cheng 率shuai 薄bo 称chen 曝bao 佛fo ' +
  '幢zhuang 恶wu 降xiang 剥bao 劲jing 咽ye 嚼jiao 露lou 勒le 吁yu 削xiao 得dei 吓he 埋man 省xing 塞se 拓tuo 爪zhua 藏zang 泊bo 扎za 强jiang 传zhuan 提di 蔓wan 伺si 朝zhao 卜bu 刹cha 血xie 贾gu 畜xu 落la 卡qia 儿r'
).split(' ')) MORE_READINGS.set(x[0], [...(MORE_READINGS.get(x[0]) ?? []), x.slice(1)])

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
  const cands = hanOnly(zh).map((ch) => [...new Set([...(readings.get(ch) ?? []).map(plain).filter(Boolean), ...(MORE_READINGS.get(ch) ?? [])])].sort((a, b) => b.length - a.length))
  const out: string[] = []
  const dead = new Set<string>()
  // Thử cách đọc dài trước, kẹt ở chữ sau thì quay lại thử cách khác.
  const walk = (i: number, pos: number): boolean => {
    if (i === cands.length) return true
    if (dead.has(`${i},${pos}`)) return false
    for (const hit of cands[i]) {
      if (!text.startsWith(hit, pos)) continue
      out.push(hit + (tones.slice(pos, pos + hit.length).find((t) => t > 0) ?? 5))
      if (walk(i + 1, pos + hit.length)) return true
      out.pop()
    }
    dead.add(`${i},${pos}`)
    return false
  }
  return walk(0, 0) ? out : []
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

/** Máy nhận giọng nói đưa ra vài phương án: chấm từng phương án, lấy phương án điểm cao nhất. */
export function bestMatch(target: string, pinyin: string, alts: string[], readings: Map<string, string[]>): { text: string; flags: number[]; score: number } {
  const first = new Map([...readings].map(([k, v]) => [k, v[0]]))
  const tpy = sentencePinyin(target, pinyin, readings)
  let best = { text: '', flags: [] as number[], score: -1 }
  for (const t of alts) {
    const [flags, score] = matchScore(target, t, first, true, tpy)
    if (score > best.score) best = { text: t, flags, score }
  }
  return best
}
