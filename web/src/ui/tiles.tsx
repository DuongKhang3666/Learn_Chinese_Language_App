import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks'
import { dropAt, flow } from '../data/tiles'
import { liftFeedback } from './feedback'

// Bài ghép từ: khung câu ở trên, các ô chữ ở dưới. Bản Android: ui/components/WordTiles.kt.
// Mỗi từ là MỘT phần tử suốt cả bài, chỉ đổi transform: chạm thì bay vào / ra, kéo thì đi theo ngón tay.

const GAP = 8
const PAD = 14
const SPACE = 16
/** Đi quá chừng này (px) mới tính là kéo, dưới đó là chạm. */
const SLOP = 6

type Size = { w: number[]; h: number; max: number; tail: number }

/**
 * picked = chỉ số các từ trong khung, theo thứ tự. bank = thứ tự các ô ở dưới.
 * tail = dấu cuối câu, hiện khi đã ghép đủ. showBank = false: thu phần dưới lại (đã chấm xong).
 * onPick: gọi khi một từ vừa được đưa vào khung.
 */
export function WordTiles({ tokens, bank, picked, onPicked, onPick, disabled = false, showBank = true, hint, tail }: {
  tokens: string[]; bank?: number[]; picked: number[]; onPicked: (p: number[]) => void; onPick?: (i: number) => void
  disabled?: boolean; showBank?: boolean; hint?: string; tail?: string
}) {
  const ids = bank ?? tokens.map((_, i) => i)
  const root = useRef<HTMLDivElement>(null)
  const tailEl = useRef<HTMLSpanElement>(null)
  const els = useRef<(HTMLDivElement | null)[]>([])
  const [size, setSize] = useState<Size | null>(null)
  const [ready, setReady] = useState(false)
  const [drag, setDrag] = useState<{ i: number; order: number[] } | null>(null)
  const [top, setTop] = useState(-1)
  const grab = useRef<{ i: number; id: number; px: number; py: number; ox: number; oy: number; x: number; y: number; on: boolean; order: number[] } | null>(null)
  const moved = useRef(false)

  useLayoutEffect(() => {
    const read = () => {
      if (!root.current) return
      const s: Size = { w: tokens.map((_, i) => els.current[i]?.offsetWidth ?? 0), h: els.current[0]?.offsetHeight ?? 0, max: root.current.clientWidth, tail: tailEl.current?.offsetWidth ?? 0 }
      setSize((o) => (o && JSON.stringify(o) === JSON.stringify(s) ? o : s))
    }
    read()
    const ro = new ResizeObserver(read)
    ro.observe(root.current!)
    els.current.forEach((e) => e && ro.observe(e))
    // Lần đặt chỗ đầu tiên không được bay từ góc màn hình ra.
    let raf = requestAnimationFrame(() => { raf = requestAnimationFrame(() => setReady(true)) })
    return () => { ro.disconnect(); cancelAnimationFrame(raf) }
  }, [])

  const order = drag?.order ?? picked
  const s = size ?? { w: tokens.map(() => 0), h: 0, max: 0, tail: 0 }
  const inner = s.max - 2 * PAD
  const rowH = s.h + GAP
  const full = !!tail && order.length === tokens.length
  const up = flow([...order.map((i) => s.w[i]), ...(full ? [s.tail] : [])], inner, GAP, rowH, false)
  const down = flow(ids.map((i) => s.w[i]), inner, GAP, rowH, true)
  // Khung cao sẵn bằng phần ô ở dưới, nên đưa từ vào không đẩy cả màn hình xuống.
  const rows = Math.max(1, up.rows, down.rows)
  const trayH = rows * rowH - GAP + 2 * PAD
  const bankY = trayH + SPACE
  const slot = (i: number): [number, number] => { const [x, y] = down.at[ids.indexOf(i)]; return [PAD + x, bankY + y] }
  const spot = (i: number): [number, number] => {
    const k = order.indexOf(i)
    return k < 0 ? slot(i) : [PAD + up.at[k][0], PAD + up.at[k][1]]
  }

  // Đặt transform bằng tay: lúc kéo, vị trí đổi liên tục mà không dựng lại giao diện.
  useLayoutEffect(() => {
    if (!size) return
    tokens.forEach((_, i) => {
      const [x, y] = drag?.i === i && grab.current ? [grab.current.x, grab.current.y] : spot(i)
      els.current[i]!.style.transform = `translate(${x}px, ${y}px)`
    })
  })
  // Chấm bài trong lúc tay kia còn giữ một ô: bỏ lượt kéo, ô về chỗ cũ.
  useEffect(() => { if (disabled && grab.current) { grab.current = null; setDrag(null) } }, [disabled])

  const toggle = (i: number) => {
    if (disabled || moved.current) return
    setTop(i)
    if (picked.includes(i)) return onPicked(picked.filter((x) => x !== i))
    onPicked([...picked, i])
    onPick?.(i)
  }
  const onDown = (e: PointerEvent, i: number) => {
    if (disabled || e.button !== 0 || grab.current) return
    // Giữ con trỏ ngay từ đầu (trên nút, để chạm vẫn ra sự kiện click): vuốt nhanh thì chuột đã rời ô trước khi kịp tính là kéo.
    els.current[i]!.querySelector('button')!.setPointerCapture(e.pointerId)
    grab.current = { i, id: e.pointerId, px: e.clientX, py: e.clientY, ox: 0, oy: 0, x: 0, y: 0, on: false, order: picked }
  }
  const onMove = (e: PointerEvent) => {
    const g = grab.current
    if (!g || g.id !== e.pointerId) return
    const el = els.current[g.i]!
    if (!g.on) {
      if (Math.hypot(e.clientX - g.px, e.clientY - g.py) < SLOP) return
      // Lấy chỗ đang nhìn thấy, vì ô có thể đang bay dở.
      const a = el.getBoundingClientRect(), b = root.current!.getBoundingClientRect()
      Object.assign(g, { on: true, px: e.clientX, py: e.clientY, ox: a.left - b.left, oy: a.top - b.top })
      liftFeedback()
      setTop(g.i)
    }
    g.x = g.ox + e.clientX - g.px
    g.y = g.oy + e.clientY - g.py
    const cx = g.x + s.w[g.i] / 2 - PAD, cy = g.y + s.h / 2
    const rest = g.order.filter((x) => x !== g.i)
    const k = dropAt(rest.map((x) => s.w[x]), inner, GAP, rowH, cx, cy - PAD)
    const next = cy > trayH + SPACE / 2 ? rest : [...rest.slice(0, k), g.i, ...rest.slice(k)]
    const first = drag?.i !== g.i
    if (first || next.join() !== g.order.join()) { g.order = next; setDrag({ i: g.i, order: next }) }
    if (!first) el.style.transform = `translate(${g.x}px, ${g.y}px)`
  }
  const onUp = (e: PointerEvent, keep: boolean) => {
    const g = grab.current
    if (!g || g.id !== e.pointerId) return
    grab.current = null
    if (!g.on) return
    moved.current = true
    setTimeout(() => { moved.current = false })
    setDrag(null)
    if (!keep || g.order.join() === picked.join()) return
    onPicked(g.order)
    if (!picked.includes(g.i)) onPick?.(g.i)
  }

  const [tx, ty] = full ? up.at[order.length] : [0, 0]
  return (
    <div ref={root} class={`tiles ${ready ? 'ready' : ''}`} lang="zh-CN" style={{ height: `${showBank ? bankY + down.rows * rowH - GAP : trayH}px`, visibility: size ? 'visible' : 'hidden' }}>
      <div class="tiles-tray" role="group" aria-label={`Câu đang ghép: ${order.map((i) => tokens[i]).join('') || 'chưa có từ nào'}`} style={{ height: `${trayH}px` }}>
        {hint && <span class={`tiles-hint small muted ${order.length ? 'off' : ''}`} lang="vi">{hint}</span>}
        {tail && <span ref={tailEl} class={`tiles-tail title-l ${full ? '' : 'off'}`} style={{ transform: `translate(${PAD + tx}px, ${PAD + ty}px)`, height: `${s.h}px` }}>{tail}</span>}
      </div>
      {ids.map((i) => {
        const [x, y] = slot(i)
        return <i key={`s${i}`} class={`tiles-slot ${showBank ? '' : 'off'}`} style={{ left: `${x}px`, top: `${y}px`, width: `${s.w[i]}px`, height: `${s.h - 4}px` }} />
      })}
      {ids.map((i) => {
        const placed = order.includes(i)
        return (
          <div key={i} ref={(e) => { els.current[i] = e }} class={`tile ${placed ? 'placed' : showBank ? '' : 'off'} ${drag?.i === i ? 'drag' : i === top ? 'top' : ''}`}
            onPointerDown={(e) => onDown(e, i)} onPointerMove={onMove} onPointerUp={(e) => onUp(e, true)} onPointerCancel={(e) => onUp(e, false)}>
            <button type="button" class="order-tok" aria-pressed={placed} disabled={disabled} onClick={() => toggle(i)}>{tokens[i]}</button>
          </div>
        )
      })}
    </div>
  )
}
