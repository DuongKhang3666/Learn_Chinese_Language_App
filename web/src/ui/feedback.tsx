import type { ComponentChildren } from 'preact'
import { useEffect, useRef, useState } from 'preact/hooks'
import { Check, X } from 'lucide-preact'
import { settings } from '../data/settings'
import { reducedMotion, useLeave } from './motion'

/** Rung nhẹ khi trả lời / hoàn thành bài (Safari trên iPhone chưa hỗ trợ rung từ trang web nên sẽ bỏ qua). */
function vibrate(pattern: number | number[]) {
  if (!settings.value.haptics) return
  try { navigator.vibrate?.(pattern) } catch { /* trình duyệt chặn */ }
}

/** Nhấc một ô chữ lên để kéo. */
export const liftFeedback = () => vibrate(8)
export const answerFeedback = (ok: boolean) => vibrate(ok ? 12 : [28, 50, 28])

/**
 * Con dấu đỏ đóng xuống ở màn hoàn thành. party = false (chưa đạt): ô vàng "加油", không đóng dấu.
 * seal: 1–4 chữ, xếp thành cột dọc hai chữ một như con dấu thật.
 */
export function Celebrate({ seal = '完成', party = true }: { seal?: string; party?: boolean }) {
  useEffect(() => { window.scrollTo(0, 0); vibrate(party ? [0, 180, 40] : 20) }, [])
  return (
    <div class="seal-box" aria-hidden="true">
      {party && <i />}
      {party && Array.from({ length: 10 }, (_, i) => (
        <b key={i} style={{ '--dx': `${Math.cos(i * 0.63) * (72 + (i % 3) * 12)}px`, '--dy': `${Math.sin(i * 0.63) * (68 + (i % 2) * 14)}px` }} />
      ))}
      <div class={`seal ${party ? '' : 'soft'}`} lang="zh-CN"><span>{party ? seal : '加油'}</span></div>
    </div>
  )
}

/** Bảng đúng / sai trượt lên từ cuối màn, kèm nút đi tiếp. */
export function AnswerSheet({ ok, children, next, onNext }: { ok: boolean; children?: ComponentChildren; next: string; onNext: () => void }) {
  // Đáp án đúng không được nằm khuất sau bảng này.
  useEffect(() => { document.querySelector('.option.correct')?.scrollIntoView({ block: 'nearest', behavior: reducedMotion() ? 'auto' : 'smooth' }) }, [])
  const ref = useLeave<HTMLDivElement>('leave-sheet')
  return (
    <div ref={ref} class={`answer-sheet ${ok ? 'ok' : 'bad'}`} role="status">
      <div class="answer-head">
        <span class="answer-icon">{ok ? <Check size={22} strokeWidth={3} /> : <X size={22} strokeWidth={3} />}</span>
        <div class="grow">
          <div class="title-l">{ok ? 'Chính xác!' : 'Chưa đúng'}</div>
          {children && <div>{children}</div>}
        </div>
      </div>
      <button type="button" class="btn filled block lg" onClick={onNext}>{next}</button>
    </div>
  )
}

/** Số đếm tăng dần tới giá trị ở màn kết quả. */
export function CountUp({ value, from = 0 }: { value: number; from?: number }) {
  const [n, setN] = useState(reducedMotion() ? value : from)
  const raf = useRef(0)
  useEffect(() => {
    if (reducedMotion()) return setN(value)
    if (n === value) return
    const t0 = performance.now()
    const step = (t: number) => {
      const k = Math.min(1, (t - t0) / 700)
      setN(Math.round(n + (value - n) * (1 - (1 - k) ** 3)))
      if (k < 1) raf.current = requestAnimationFrame(step)
    }
    raf.current = requestAnimationFrame(step)
    return () => cancelAnimationFrame(raf.current)
  }, [value])
  return <>{n}</>
}
