/** Tạo tiếng thử có cao độ biết trước: mỗi âm tiết là 5 điểm nửa cung nối thẳng, thêm hoạ âm cho giống giọng nói. Bản Kotlin nằm trong LogicTest.kt. */
export function synth(syllables, gap) {
  const HOP = 160
  const total = syllables.reduce((s, [, n]) => s + n, 0) + gap * (syllables.length - 1) + 40
  const x = new Float32Array(total * HOP)
  let at = 20 * HOP
  for (const [pts, frames] of syllables) {
    const n = frames * HOP
    let phase = 0
    for (let i = 0; i < n; i++) {
      const p = (i / (n - 1)) * 4
      const k = Math.min(3, Math.floor(p))
      phase += (2 * Math.PI * 55 * 2 ** ((pts[k] + (pts[k + 1] - pts[k]) * (p - k)) / 12)) / 16000
      const env = Math.min(1, i / 800, (n - i) / 800)
      let v = 0
      for (let h = 1; h <= 5; h++) v += Math.sin(phase * h) / h
      x[at + i] = v * env * 0.3
    }
    at += n + gap * HOP
  }
  return x
}
