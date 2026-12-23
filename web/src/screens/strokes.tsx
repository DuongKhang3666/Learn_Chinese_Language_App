import { useEffect, useRef } from 'preact/hooks'
import { reducedMotion } from '../ui/motion'

/**
 * Nét chữ từ Make Me a Hanzi: mỗi nét là một đường SVG (hình nét) và một trung tuyến
 * (median) để vẽ hoạt ảnh và chấm điểm. Hệ toạ độ 1024×1024, trục y lật (y' = 900 − y).
 */

type Pt = { x: number; y: number }
export interface StrokeData { strokes: Path2D[]; medians: Pt[][] }

export function parseStrokes(json: string): StrokeData | null {
  try {
    const o = JSON.parse(json) as { s: string[]; m: number[][][] }
    return {
      strokes: o.s.map((d) => new Path2D(d)),
      medians: o.m.map((arr) => arr.map(([x, y]) => ({ x, y: 900 - y }))),
    }
  } catch {
    return null
  }
}

const dist = (a: Pt, b: Pt) => Math.hypot(b.x - a.x, b.y - a.y)
const length = (pts: Pt[]) => pts.slice(1).reduce((s, p, i) => s + dist(pts[i], p), 0)

function resample(points: Pt[], n = 16): Pt[] {
  if (points.length < 2) return Array.from({ length: n }, () => points[0] ?? { x: 0, y: 0 })
  const total = length(points)
  if (total === 0) return Array.from({ length: n }, () => points[0])
  const step = total / (n - 1)
  const out = [points[0]]
  let acc = 0
  let i = 1
  let prev = points[0]
  while (i < points.length && out.length < n) {
    const cur = points[i]
    const d = dist(prev, cur)
    if (acc + d >= step && d > 0) {
      const t = (step - acc) / d
      const q = { x: prev.x + t * (cur.x - prev.x), y: prev.y + t * (cur.y - prev.y) }
      out.push(q)
      prev = q
      acc = 0
    } else {
      acc += d
      prev = cur
      i++
    }
  }
  while (out.length < n) out.push(points[points.length - 1])
  return out
}

/** So khớp nét người dùng vẽ (toạ độ 1024) với trung tuyến của nét cần viết. */
function strokeMatches(user: Pt[], median: Pt[]): boolean {
  if (user.length === 0) return false
  const medLen = length(median)
  const userLen = length(user)
  // Nét chấm rất ngắn: chỉ cần đặt bút gần đúng chỗ.
  if (medLen < 120) return dist(user[0], median[Math.floor(median.length / 2)]) < 200 && userLen < 450
  const a = resample(user)
  const b = resample(median)
  const avg = a.reduce((s, p, i) => s + dist(p, b[i]), 0) / a.length
  const startOk = dist(a[0], b[0]) < 220
  const endOk = dist(a[a.length - 1], b[b.length - 1]) < 220
  const dirOk = (a[a.length - 1].x - a[0].x) * (b[b.length - 1].x - b[0].x) + (a[a.length - 1].y - a[0].y) * (b[b.length - 1].y - b[0].y) > 0
  const lenOk = userLen > medLen * 0.35 && userLen < Math.max(medLen * 2.5, 300)
  return avg < 170 && startOk && endOk && dirOk && lenOk
}

/** Điểm trên trung tuyến ở vị trí `t` (0..1) theo chiều dài; trả về các điểm từ đầu đến đó. */
function partialMedian(pts: Pt[], t: number): Pt[] {
  const target = length(pts) * t
  const out = [pts[0]]
  let acc = 0
  for (let i = 1; i < pts.length; i++) {
    const d = dist(pts[i - 1], pts[i])
    if (acc + d >= target) {
      const k = d === 0 ? 0 : (target - acc) / d
      out.push({ x: pts[i - 1].x + k * (pts[i].x - pts[i - 1].x), y: pts[i - 1].y + k * (pts[i].y - pts[i - 1].y) })
      return out
    }
    acc += d
    out.push(pts[i])
  }
  return out
}

function cssVar(name: string) {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim() || '#000'
}

interface Colors { ink: string; outline: string; grid: string; hint: string; user: string }
const colors = (): Colors => ({
  ink: cssVar('--on-bg'), outline: cssVar('--stroke-outline'), grid: cssVar('--stroke-grid'),
  hint: cssVar('--stroke-hint'), user: cssVar('--stroke-user'),
})

/** Chuẩn bị canvas theo mật độ điểm ảnh; trả về hàm đặt hệ toạ độ. */
function setup(canvas: HTMLCanvasElement) {
  const w = canvas.clientWidth
  const dpr = window.devicePixelRatio || 1
  if (canvas.width !== Math.round(w * dpr)) { canvas.width = Math.round(w * dpr); canvas.height = Math.round(w * dpr) }
  const ctx = canvas.getContext('2d')!
  const s = (w / 1024) * dpr
  return {
    ctx, w,
    /** Toạ độ gốc của dữ liệu nét (y hướng lên). */
    flip: () => ctx.setTransform(s, 0, 0, -s, 0, 900 * s),
    /** Toạ độ đã lật (giống trung tuyến). */
    plain: () => ctx.setTransform(s, 0, 0, s, 0, 0),
  }
}

/** Vẽ khung ô chữ (米字格). */
function grid(ctx: CanvasRenderingContext2D, color: string) {
  ctx.save()
  ctx.strokeStyle = color
  ctx.lineWidth = 3
  ctx.strokeRect(1, 1, 1022, 1022)
  ctx.setLineDash([24, 20])
  ctx.lineWidth = 2.5
  ctx.beginPath()
  ctx.moveTo(512, 0); ctx.lineTo(512, 1024); ctx.moveTo(0, 512); ctx.lineTo(1024, 512)
  ctx.moveTo(0, 0); ctx.lineTo(1024, 1024); ctx.moveTo(1024, 0); ctx.lineTo(0, 1024)
  ctx.stroke()
  ctx.restore()
}

function polyline(ctx: CanvasRenderingContext2D, pts: Pt[]) {
  ctx.beginPath()
  pts.forEach((p, i) => (i ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y)))
}

/** Hoạt ảnh thứ tự nét. Đổi `playKey` để phát lại. */
export function StrokeAnimation({ data, playKey }: { data: StrokeData; playKey: number }) {
  const ref = useRef<HTMLCanvasElement>(null)
  useEffect(() => {
    const canvas = ref.current!
    const c = colors()
    let raf = 0
    let current = 0
    let started = performance.now()
    const durationOf = (i: number) => Math.min(1100, 250 + length(data.medians[i]) * 0.9)
    const PAUSE = 120

    const frame = (now: number) => {
      const { ctx, flip, plain } = setup(canvas)
      ctx.setTransform(1, 0, 0, 1, 0, 0)
      ctx.clearRect(0, 0, canvas.width, canvas.height)
      plain(); grid(ctx, c.grid)
      flip()
      ctx.fillStyle = c.outline
      data.strokes.forEach((p) => ctx.fill(p))
      ctx.fillStyle = c.ink
      for (let i = 0; i < Math.min(current, data.strokes.length); i++) ctx.fill(data.strokes[i])
      if (current < data.strokes.length) {
        const t = Math.min(1, (now - started) / durationOf(current))
        ctx.save()
        ctx.clip(data.strokes[current])
        plain()
        ctx.strokeStyle = c.ink
        ctx.lineWidth = 120
        ctx.lineCap = 'round'
        ctx.lineJoin = 'round'
        polyline(ctx, partialMedian(data.medians[current], t))
        ctx.stroke()
        ctx.restore()
        if (now - started >= durationOf(current) + PAUSE) { current++; started = now }
        raf = requestAnimationFrame(frame)
      }
    }
    raf = requestAnimationFrame(frame)
    return () => cancelAnimationFrame(raf)
  }, [data, playKey])
  return <canvas ref={ref} class="stroke-canvas" aria-label="Hoạt ảnh thứ tự nét" />
}

/**
 * Bảng luyện viết: vẽ từng nét theo đúng thứ tự. Sai 3 lần ở một nét thì nét đó được gợi ý.
 */
export function StrokeQuiz({ data, resetKey, showOutline, onProgress }: {
  data: StrokeData; resetKey: number; showOutline: boolean; onProgress: (done: number, mistakes: number) => void
}) {
  const ref = useRef<HTMLCanvasElement>(null)
  const s = useRef({ done: 0, mistakes: 0, misses: 0, drawing: [] as Pt[], hint: false, pointer: -1, inkAt: 0 })

  const raf = useRef(0)
  useEffect(() => () => cancelAnimationFrame(raf.current), [])
  const draw = () => {
    const canvas = ref.current
    if (!canvas) return
    const c = colors()
    const { ctx, w, flip, plain } = setup(canvas)
    const st = s.current
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.clearRect(0, 0, canvas.width, canvas.height)
    plain(); grid(ctx, c.grid)
    flip()
    if (showOutline) { ctx.fillStyle = c.outline; data.strokes.forEach((p) => ctx.fill(p)) }
    ctx.fillStyle = c.ink
    // Nét vừa viết đúng: nét mẫu hiện dần lên thay chỗ nét tay.
    const settle = reducedMotion() ? 1 : Math.min(1, (performance.now() - st.inkAt) / 220)
    for (let i = 0; i < st.done; i++) {
      ctx.globalAlpha = i === st.done - 1 ? settle : 1
      ctx.fill(data.strokes[i])
    }
    ctx.globalAlpha = 1
    if (st.done && settle < 1) { cancelAnimationFrame(raf.current); raf.current = requestAnimationFrame(draw) }
    if (st.hint && st.done < data.strokes.length) { ctx.fillStyle = c.hint; ctx.fill(data.strokes[st.done]) }
    if (st.drawing.length > 1) {
      plain()
      const k = 1024 / w
      ctx.strokeStyle = c.user
      ctx.lineWidth = 56
      ctx.lineCap = 'round'
      ctx.lineJoin = 'round'
      polyline(ctx, st.drawing.map((p) => ({ x: p.x * k, y: p.y * k })))
      ctx.stroke()
    }
  }

  useEffect(() => {
    s.current = { done: 0, mistakes: 0, misses: 0, drawing: [], hint: false, pointer: -1, inkAt: 0 }
    onProgress(0, 0)
    draw()
    const onResize = () => draw()
    window.addEventListener('resize', onResize)
    return () => window.removeEventListener('resize', onResize)
  }, [data, resetKey])
  useEffect(draw, [showOutline])

  const pos = (e: PointerEvent): Pt => {
    const r = ref.current!.getBoundingClientRect()
    return { x: e.clientX - r.left, y: e.clientY - r.top }
  }

  const down = (e: PointerEvent) => {
    e.preventDefault()
    ;(e.target as HTMLElement).setPointerCapture(e.pointerId)
    s.current.pointer = e.pointerId
    s.current.drawing = [pos(e)]
  }
  const move = (e: PointerEvent) => {
    if (e.pointerId !== s.current.pointer) return
    s.current.drawing.push(pos(e))
    draw()
  }
  const up = (e: PointerEvent) => {
    const st = s.current
    if (e.pointerId !== st.pointer) return
    st.pointer = -1
    if (st.done < data.strokes.length) {
      const k = 1024 / ref.current!.clientWidth
      const pts = st.drawing.map((p) => ({ x: p.x * k, y: p.y * k }))
      const med = data.medians[st.done]
      const enough = pts.length >= 2 || length(med) < 120
      if (enough && strokeMatches(pts.length === 1 ? [pts[0], pts[0]] : pts, med)) {
        st.done++
        st.inkAt = performance.now()
        st.misses = 0
      } else {
        st.mistakes++
        st.misses++
        if (st.misses >= 3) {
          st.hint = true
          setTimeout(() => { st.hint = false; draw() }, 900)
        }
      }
      onProgress(st.done, st.mistakes)
    }
    st.drawing = []
    draw()
  }

  return (
    <canvas
      ref={ref}
      class="stroke-canvas drawable"
      aria-label="Bảng viết chữ"
      onPointerDown={down}
      onPointerMove={move}
      onPointerUp={up}
      onPointerCancel={up}
    />
  )
}
