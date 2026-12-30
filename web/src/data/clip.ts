import { clipState, RATE, resample } from './pitch'

// Ghi một từ ngắn để đo thanh điệu, nói xong thì tự dừng. Bản Android: tts/ClipRecorder.kt
// Lấy thẳng mẫu âm thanh từ micro (không qua nén) để đo được cao độ; bản ghi chỉ nằm trong bộ nhớ.

export const canClip = typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia && typeof AudioContext !== 'undefined'

export interface Clip { pcm: Float32Array; url: string }
export interface ClipRecording { /** Dừng ngay và giữ phần đã ghi. */ stop(): void; /** Bỏ, không lấy kết quả. */ cancel(): void; /** null: không nghe thấy gì hoặc đã bỏ. */ done: Promise<Clip | null> }

const SIZE = 2048

/** Ném lỗi khi không được dùng micro. */
export async function recordClip(): Promise<ClipRecording> {
  // Tạo ngay trong lúc chạm, nếu không Safari để im tiếng.
  const ctx = new AudioContext()
  let stream: MediaStream
  try {
    // Lọc ồn và tự chỉnh âm lượng làm méo cao độ nên tắt.
    stream = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false } })
  } catch (e) {
    void ctx.close()
    throw e
  }
  if (ctx.state === 'suspended') void ctx.resume()
  const src = ctx.createMediaStreamSource(stream)
  const node = ctx.createScriptProcessor(SIZE, 1, 1)
  const parts: Float32Array[] = []
  const levels: number[] = []
  let finish: (c: Clip | null) => void
  let over = false
  const done = new Promise<Clip | null>((ok) => { finish = ok })
  const end = (keep: boolean) => {
    if (over) return
    over = true
    node.onaudioprocess = null
    src.disconnect()
    node.disconnect()
    stream.getTracks().forEach((t) => t.stop())
    const rate = ctx.sampleRate
    void ctx.close()
    if (!keep || !parts.length) return finish(null)
    const all = new Float32Array(parts.length * SIZE)
    parts.forEach((p, i) => all.set(p, i * SIZE))
    const pcm = resample(all, rate)
    finish({ pcm, url: URL.createObjectURL(wav(pcm)) })
  }
  node.onaudioprocess = (e) => {
    const x = e.inputBuffer.getChannelData(0).slice()
    let s = 0
    for (const v of x) s += v * v
    parts.push(x)
    levels.push(Math.sqrt(s / x.length))
    const st = clipState(levels, (SIZE * 1000) / ctx.sampleRate)
    if (st === 'end') end(true)
    else if (st === 'silent') end(false)
  }
  src.connect(node)
  node.connect(ctx.destination)
  return { stop: () => end(true), cancel: () => end(false), done }
}

function wav(pcm: Float32Array): Blob {
  const v = new DataView(new ArrayBuffer(44 + pcm.length * 2))
  const text = (at: number, s: string) => { for (let i = 0; i < s.length; i++) v.setUint8(at + i, s.charCodeAt(i)) }
  text(0, 'RIFF'); v.setUint32(4, 36 + pcm.length * 2, true); text(8, 'WAVEfmt ')
  v.setUint32(16, 16, true); v.setUint16(20, 1, true); v.setUint16(22, 1, true)
  v.setUint32(24, RATE, true); v.setUint32(28, RATE * 2, true); v.setUint16(32, 2, true); v.setUint16(34, 16, true)
  text(36, 'data'); v.setUint32(40, pcm.length * 2, true)
  // Tắt tự chỉnh âm lượng nên bản ghi thường nhỏ: nâng lên cho dễ nghe lại.
  let top = 0.05
  for (const x of pcm) top = Math.max(top, Math.abs(x))
  pcm.forEach((x, i) => v.setInt16(44 + i * 2, Math.round((x / top) * 29000), true))
  return new Blob([v.buffer], { type: 'audio/wav' })
}
