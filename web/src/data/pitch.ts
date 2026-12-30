// Đo cao độ giọng nói rồi so thanh điệu. Port 1:1 sang Android: data/Pitch.kt (vector "pitch").
// Không dùng nhận giọng nói: máy đo thẳng tần số cơ bản nên nói sai thanh là thấy, và chạy không cần mạng.

import { HAN, toneOf } from './match'

/** Tần số lấy mẫu khi phân tích, và bước giữa hai khung (10 ms). */
export const RATE = 16000
const HOP = 160
const WIN = 400
const LAG_MIN = 36 // 444 Hz
const LAG_MAX = 246 // 65 Hz
const CANDS = 4
const VOICED = 0.36

/** Đổi về 16 kHz một kênh: lấy trung bình các mẫu trong mỗi khoảng để không bị nhiễu tần số cao. */
export function resample(x: Float32Array, rate: number): Float32Array {
  if (rate === RATE) return x
  const step = rate / RATE
  const out = new Float32Array(Math.floor(x.length / step))
  for (let i = 0; i < out.length; i++) {
    const a = Math.floor(i * step)
    const b = Math.max(a + 1, Math.min(x.length, Math.floor((i + 1) * step)))
    let s = 0
    for (let k = a; k < b; k++) s += x[k]
    out[i] = s / (b - a)
  }
  return out
}

export interface Track { /** Cao độ từng khung, tính bằng nửa cung (12·log2(Hz/55)); 0 = không có thanh. */ st: number[]; /** Độ to từng khung. */ amp: number[] }

/** Dò cao độ: tự tương quan chuẩn hoá, giữ vài ứng viên mỗi khung rồi chọn đường liền mạch nhất (Viterbi) để không nhảy quãng tám. */
export function track(x: Float32Array): Track {
  const n = Math.max(0, Math.floor((x.length - WIN - LAG_MAX) / HOP) + 1)
  const amp: number[] = []
  let loud = 0
  for (let f = 0; f < n; f++) {
    let e = 0
    for (let i = f * HOP; i < f * HOP + WIN; i++) e += x[i] * x[i]
    amp.push(Math.sqrt(e / WIN))
    loud = Math.max(loud, amp[f])
  }
  // Mỗi khung: các đỉnh tự tương quan [nửa cung, độ mạnh]; ứng viên đầu là "không có thanh".
  const cands: [number, number][][] = []
  const r = new Float64Array(LAG_MAX + 2)
  for (let f = 0; f < n; f++) {
    const list: [number, number][] = [[0, VOICED]]
    if (amp[f] > loud * 0.03) {
      const s = f * HOP
      let e0 = 0
      for (let i = 0; i < WIN; i++) e0 += x[s + i] * x[s + i]
      let e1 = 0
      for (let i = 0; i < WIN; i++) e1 += x[s + LAG_MIN - 1 + i] * x[s + LAG_MIN - 1 + i]
      for (let l = LAG_MIN - 1; l <= LAG_MAX; l++) {
        let c = 0
        for (let i = 0; i < WIN; i++) c += x[s + i] * x[s + i + l]
        r[l] = c / Math.sqrt(e0 * e1 + 1e-9)
        e1 += x[s + l + WIN] * x[s + l + WIN] - x[s + l] * x[s + l]
      }
      const peaks: [number, number][] = []
      for (let l = LAG_MIN; l < LAG_MAX; l++) {
        if (r[l] < 0.3 || r[l] < r[l - 1] || r[l] <= r[l + 1]) continue
        const d = r[l - 1] - 2 * r[l] + r[l + 1]
        const lag = l + (d < 0 ? (0.5 * (r[l - 1] - r[l + 1])) / d : 0)
        // Trễ dài gấp đôi cũng khớp gần bằng: trừ nhẹ để ưu tiên chu kỳ ngắn nhất.
        peaks.push([12 * Math.log2(RATE / lag / 55), r[l] - 0.06 * Math.log2(lag / LAG_MIN)])
      }
      peaks.sort((a, b) => b[1] - a[1])
      list.push(...peaks.slice(0, CANDS))
    }
    cands.push(list)
  }
  const st = new Array<number>(n).fill(0)
  if (!n) return { st, amp }
  let score = cands[0].map((c) => c[1])
  const back: number[][] = [[]]
  for (let f = 1; f < n; f++) {
    const bk: number[] = []
    const sc = cands[f].map(([p, g]) => {
      let best = -1e9
      let at = 0
      cands[f - 1].forEach(([q], j) => {
        const cost = p && q ? 0.05 * Math.abs(p - q) : p || q ? 0.12 : 0
        const v = score[j] - cost
        if (v > best) { best = v; at = j }
      })
      bk.push(at)
      return best + g
    })
    back.push(bk)
    score = sc
  }
  let k = score.indexOf(Math.max(...score))
  for (let f = n - 1; f >= 0; f--) { st[f] = cands[f][k][0]; k = back[f][k] ?? 0 }
  return { st, amp }
}

// ====================================================================== Quãng giọng của người học

/** Tần suất cao độ đã nói, ô 0,5 nửa cung. Lần nói cũ nhạt dần nên quãng giọng tự theo người đang dùng máy. */
export const RANGE_BINS = 120
const FADE = 0.92

const voicedOf = (t: Track) => t.st.filter((v) => v > 0)
const median = (a: number[]) => { const s = [...a].sort((x, y) => x - y); return s[s.length >> 1] }

export function addRange(hist: number[], t: Track): number[] {
  const v = voicedOf(t)
  if (v.length < 8) return hist
  const mid = median(v)
  const keep = v.filter((x) => Math.abs(x - mid) < 12)
  const out = Array.from({ length: RANGE_BINS }, (_, i) => (hist[i] ?? 0) * FADE)
  keep.forEach((x) => { out[Math.min(RANGE_BINS - 1, Math.floor(x * 2))] += 1 / keep.length })
  return out
}

/** [giữa giọng, nửa quãng giọng] tính bằng nửa cung. */
export function rangeOf(hist: number[]): [number, number] {
  const total = hist.reduce((s, x) => s + x, 0)
  const at = (q: number) => {
    let s = 0
    for (let i = 0; i < hist.length; i++) {
      if (hist[i] > 0 && s + hist[i] >= q * total) return (i + (q * total - s) / hist[i]) / 2
      s += hist[i]
    }
    return hist.length / 2
  }
  return [at(0.5), Math.max(3, (at(0.9) - at(0.1)) / 2)]
}

// ====================================================================== Chấm thanh

interface Gauss { /** trung bình: 5 điểm cao độ + phần có thanh */ m: number[]; /** ma trận 6×6 */ p: number[]; l: number }
export interface ToneModel { one: Gauss[]; first: Gauss[]; second: Gauss[][] }

export interface Contour { /** Cao độ theo quãng giọng: 0 = giữa giọng, 1 = cao, -1 = thấp. */ x: number[]; voiced: boolean[]; loud: number[] }

/** Cắt lấy phần có tiếng, bỏ khung lạc, kéo dài đoạn hạ nhanh khi giọng khàn đi (cuối thanh 4). */
export function contour(t: Track, range: [number, number]): Contour | null {
  const [mid, half] = range
  const n = t.st.length
  const idx: number[] = []
  t.st.forEach((v, i) => { if (v > 0) idx.push(i) })
  if (idx.length < 8) return null
  const top = Math.max(...idx.map((i) => t.amp[i]), 1e-9)
  const amp = t.amp.map((a) => Math.min(1, a / top))
  const med = median(idx.map((i) => t.st[i]))
  const runs: number[][] = []
  idx.forEach((i, k) => {
    if (!k || i - idx[k - 1] > 1 || Math.abs(t.st[i] - t.st[idx[k - 1]]) > 4) runs.push([])
    runs[runs.length - 1].push(i)
  })
  const mean = (r: number[]) => r.reduce((s, i) => s + t.st[i], 0) / r.length
  const good = runs.filter((r) => r.length >= 4 && Math.abs(mean(r) - med) < 9)
  if (!good.length) return null
  const voiced = new Array<boolean>(n).fill(false)
  const y = new Array<number>(n).fill(0)
  good.forEach((r) => r.forEach((i) => { voiced[i] = true; y[i] = t.st[i] }))
  const low = mid - 1.4 * half
  for (const r of good) {
    const e = r[r.length - 1]
    let slope = (t.st[e] - t.st[r[r.length - 4]]) / 3
    if (slope > -0.25) continue
    slope = Math.max(slope, -1.5)
    let v = t.st[e]
    for (let k = e + 1; k < Math.min(n, e + 9); k++) {
      if (voiced[k] || amp[k] < 0.15) break
      v = v < low ? v : Math.max(low, v + slope)
      y[k] = v
    }
  }
  const known: number[] = []
  y.forEach((v, i) => { if (v > 0) known.push(i) })
  const from = known[0]
  let to = known[known.length - 1]
  // Hơi cuối âm (tiếng to mà không đo được cao độ) vẫn thuộc âm tiết, nhưng không quá 0,3 giây.
  const end = Math.min(n, to + 30)
  while (to + 1 < end && amp[to + 1] > 0.12) to++
  const x: number[] = []
  let k = 0
  for (let i = from; i <= to; i++) {
    while (k + 1 < known.length && known[k + 1] <= i) k++
    const a = known[k]
    const b = known[Math.min(k + 1, known.length - 1)]
    const v = b > a ? y[a] + ((y[b] - y[a]) * (i - a)) / (b - a) : y[a]
    x.push((v - mid) / half)
  }
  return { x, voiced: voiced.slice(from, to + 1), loud: amp.slice(from, to + 1) }
}

const GRID = [0.05, 0.25, 0.45, 0.65, 0.85]
const MIN_LEN = 6

function features(c: Contour, s: number, e: number): number[] {
  const f = GRID.map((g) => {
    const p = s + g * (e - s - 1)
    const i = Math.floor(p)
    return c.x[i] + (c.x[Math.min(i + 1, c.x.length - 1)] - c.x[i]) * (p - i)
  })
  let act = 0
  let v = 0
  for (let i = s; i < e; i++) if (c.loud[i] > 0.12) { act++; if (c.voiced[i]) v++ }
  return [...f, v / Math.max(1, act)]
}

function likelihood(f: number[], g: Gauss): number {
  let q = 0
  for (let i = 0; i < 6; i++) for (let j = 0; j < 6; j++) q += (f[i] - g.m[i]) * g.p[i * 6 + j] * (f[j] - g.m[j])
  return g.l - 0.5 * q
}

/** Các cách lệch giọng được bỏ qua: nói cao/thấp hơn thường lệ, lên xuống mạnh/nhẹ hơn. */
const SHIFTS: [number, number, number][] = []
for (let k = -4; k <= 4; k++) for (const s of [0.75, 1, 1.33]) SHIFTS.push([k * 0.2, s, -0.5 * ((k * 0.2) / 0.3) ** 2 - 0.5 * (Math.log(s) / 0.25) ** 2])
const shifted = (f: number[], [o, s]: [number, number, number]) => f.map((v, i) => (i < 5 ? (v + o) * s : v))

export interface ToneGuess { /** Điểm khớp của thanh 1–4. */ score: number[]; /** Đoạn của âm tiết trong đường cao độ [từ, đến). */ span: [number, number] }

/** Điểm khớp từng thanh cho từ 1 hoặc 2 âm tiết. neutral = âm sau là thanh nhẹ (chỉ chấm âm đầu). */
export function guessTones(c: Contour, count: 1 | 2, neutral: boolean, model: ToneModel): ToneGuess[] | null {
  const n = c.x.length
  if (count === 1) {
    if (n < MIN_LEN) return null
    const f = features(c, 0, n)
    return [{ score: model.one.map((g) => Math.max(...SHIFTS.map((s) => likelihood(shifted(f, s), g) + s[2]))), span: [0, n] }]
  }
  if (n < 20) return null
  const second = neutral ? 5 : 4
  const best = Array.from({ length: 4 }, () => new Array<number>(second).fill(-1e9))
  const cut = Array.from({ length: 4 }, () => new Array<number>(second).fill(n >> 1))
  for (let k = Math.max(MIN_LEN, Math.floor(n * 0.2)); k <= Math.min(n - MIN_LEN, Math.floor(n * 0.8)); k++) {
    // Ranh giới hai âm tiết hay nằm ở chỗ nhỏ tiếng, không có thanh.
    const edge = (-2 * c.loud[k] - (c.voiced[k] ? 1 : 0)) * 1.5
    const fa = features(c, 0, k)
    const fb = features(c, k, n)
    for (const s of SHIFTS) {
      const a = shifted(fa, s)
      const b = shifted(fb, s)
      const la = model.first.map((g) => likelihood(a, g))
      const lb = model.second.map((m) => m.slice(0, second).map((g) => likelihood(b, g)))
      for (let i = 0; i < 4; i++) for (let j = 0; j < second; j++) {
        const v = la[i] + lb[i < 2 ? 0 : 1][j] + s[2] + edge
        if (v > best[i][j]) { best[i][j] = v; cut[i][j] = k }
      }
    }
  }
  let bi = 0
  let bj = 0
  best.forEach((row, i) => row.forEach((v, j) => { if (v > best[bi][bj]) { bi = i; bj = j } }))
  const at = cut[bi][bj]
  const one: ToneGuess = { score: best.map((row) => Math.max(...row)), span: [0, at] }
  const two: ToneGuess = { score: [0, 1, 2, 3].map((j) => (neutral ? 0 : Math.max(...best.map((row) => row[j])))), span: [at, n] }
  return [one, two]
}

export const T_WRONG = 0
export const T_OK = 1
/** Nằm giữa hai thanh: máy không dám chắc, nói rõ như vậy thay vì chấm bừa. */
export const T_UNSURE = 2

export interface ToneMark { want: number; heard: number; state: number }

export function judge(g: ToneGuess, want: number): ToneMark {
  const top = Math.max(...g.score)
  const heard = g.score.indexOf(top) + 1
  const gap = top - g.score[want - 1]
  return { want, heard, state: gap <= 1.5 ? T_OK : gap <= 3 ? T_UNSURE : T_WRONG }
}

/** Thanh thật sự phát ra: hai thanh 3 liền nhau thì âm đầu đọc thanh 2. 5 = thanh nhẹ. */
export const spoken = (tones: number[]) => (tones.length === 2 && tones[0] === 3 && tones[1] === 3 ? [2, 3] : tones)

/** Thanh của từ 1–2 âm tiết; null = không chấm được (dài hơn, đọc nhẹ ngay từ đầu, hoặc có 一 / 不 đổi thanh theo chữ sau). */
export function toneItem(zh: string, pinyin: string): number[] | null {
  const syl = pinyin.trim().split(/\s+/)
  const n = [...zh].length
  if (n > 2 || syl.length !== n || (n === 2 && /[一不]/.test(zh))) return null
  const t = syl.map(toneOf)
  return t[0] === 5 ? null : t
}

/** Tên nhóm luyện thanh: "2" → Thanh 2, "24" → Thanh 2 + thanh 4. */
export const toneGroupName = (key: string) => [...key].map((c, i) => `${i ? 'thanh' : 'Thanh'} ${c === '5' ? 'nhẹ' : c}`).join(' + ')

/** Điểm của một từ: đúng = 1, chưa chắc = nửa điểm, sai = 0 (thang 100). */
export const toneScore = (marks: ToneMark[]) => Math.round((marks.reduce((s, m) => s + (m.state === T_OK ? 2 : m.state === T_UNSURE ? 1 : 0), 0) * 50) / Math.max(1, marks.length))

/** Đường mẫu của một thanh (5 điểm, cùng thang với contour) để vẽ cạnh giọng người học. */
export function toneShape(model: ToneModel, tones: number[]): number[][] {
  if (tones.length === 1) return [model.one[tones[0] - 1].m.slice(0, 5)]
  return [model.first[tones[0] - 1].m.slice(0, 5), model.second[tones[0] < 3 ? 0 : 1][tones[1] - 1].m.slice(0, 5)]
}

// ---------------------------------------------------------------- lúc nào thì ngừng ghi

export type ClipState = 'wait' | 'speaking' | 'end' | 'silent'
/** levels = độ to từng khúc ghi, dài step ms mỗi khúc. end: nói xong rồi im lặng; silent: chờ mãi không nghe thấy gì. */
export function clipState(levels: number[], step: number): ClipState {
  const heard = levels.filter((v) => v > 0)
  if (!heard.length) return levels.length * step > 5000 ? 'silent' : 'wait'
  const floor = Math.max(0.002, Math.min(...heard))
  const limit = Math.max(floor * 3, Math.max(...heard) * 0.15)
  const loud: number[] = []
  levels.forEach((v, i) => { if (v > limit) loud.push(i) })
  if (loud.length * step < 100) return levels.length * step > 5000 ? 'silent' : 'wait'
  return (levels.length - 1 - loud[loud.length - 1]) * step >= 700 || levels.length * step > 6000 ? 'end' : 'speaking'
}

// ---------------------------------------------------------------- tách câu thành từng từ để chấm thanh

const ACCENT = ['', '̄', '́', '̌', '̀']
/** "hao3" → "hǎo", "nv3" → "nǚ". Dấu đặt ở a, e, rồi o của "ou", còn lại ở nguyên âm cuối. */
export function markTone(py: string): string {
  const t = toneOf(py)
  const s = py.replace(/\d$/, '')
  if (t > 4) return s.replace(/v/g, 'ü')
  let at = s.indexOf('a')
  if (at < 0) at = s.indexOf('e')
  if (at < 0) at = s.indexOf('ou')
  if (at < 0) for (let i = 0; i < s.length; i++) if ('iouv'.includes(s[i])) at = i
  if (at < 0) return s
  return (s.slice(0, at + 1) + ACCENT[t] + s.slice(at + 1)).replace(/v/g, 'ü').normalize('NFC')
}

export interface ToneChunk { zh: string; pinyin: string; tones: number[]; /** Vị trí chữ đầu tiên trong các chữ Hán của câu. */ at: number }

/** Câu đã tách từ + pinyin từng chữ (sentencePinyin) → các từ 1–2 âm tiết chấm được thanh. Từ dài thì cắt đôi. */
export function toneChunks(seg: string, py: string[]): ToneChunk[] {
  const out: ToneChunk[] = []
  let at = 0
  for (const tok of seg.split(' ')) {
    const han = [...tok].filter((c) => HAN.test(c))
    for (let i = 0; i < han.length; i += 2) {
      const zh = han.slice(i, i + 2).join('')
      const p = py.slice(at + i, at + i + 2).slice(0, [...zh].length)
      // 一, 不 đổi thanh theo chữ đứng sau nên không tách ra chấm riêng.
      const tones = p.length && !/[一不]/.test(zh) ? toneItem(zh, p.join(' ')) : null
      if (tones && !out.some((c) => c.zh === zh)) out.push({ zh, pinyin: p.map(markTone).join(' '), tones, at: at + i })
    }
    at += han.length
  }
  return out
}
