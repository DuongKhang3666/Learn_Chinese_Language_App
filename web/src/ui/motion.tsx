import { Fragment, type ComponentChildren } from 'preact'
import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks'
import { Check } from 'lucide-preact'
import { clozeFills } from '../data/cloze'

// Chuyển cảnh lúc đóng / rời đi. Preact gỡ phần tử ngay lập tức nên phải tự giữ lại thêm một nhịp.
// Bản Android: ui/components/Transitions.kt. Thời lượng khai báo ở đầu styles.css.

export const reducedMotion = () => matchMedia('(prefers-reduced-motion: reduce)').matches

let entering = false
/** Gọi khi cả trang sắp được thay (chuyển màn, đổi chặng). Tự hết hiệu lực sau khi trang mới lên hình. */
export function markEntering() {
  entering = true
  requestAnimationFrame(() => requestAnimationFrame(() => { entering = false }))
}

/** Lớp trượt cho câu / thẻ kế tiếp. Lúc cả trang đang vào thì để trang lo, không trượt chồng hai lần. */
export function useStep(back = false) {
  return useState(() => (entering ? '' : back ? 'slide-back' : 'slide-in'))[0]
}

/** Khối nội dung thay theo key (nhóm câu thi, thẻ pinyin). */
export function Step({ back, children }: { back?: boolean; children: ComponentChildren }) {
  return <div class={`step ${useStep(back)}`}>{children}</div>
}

/**
 * Để lại bản sao của phần tử tại chỗ, chạy hiệu ứng rời đi rồi tự gỡ. Bản sao không bấm được, trình đọc màn hình bỏ qua.
 * leave: tên lớp hiệu ứng trong styles.css (leave-left, leave-down, leave-sheet, leave-fade).
 */
export function ghost(el: HTMLElement | null | undefined, leave: string) {
  if (!el?.isConnected || reducedMotion()) return
  const g = el.cloneNode(true) as HTMLElement
  if (getComputedStyle(el).position !== 'fixed') {
    const r = el.getBoundingClientRect()
    Object.assign(g.style, { position: 'fixed', left: `${r.left}px`, top: `${r.top}px`, right: 'auto', bottom: 'auto', width: `${r.width}px`, height: `${r.height}px`, margin: '0' })
  }
  g.classList.add('ghost', leave)
  g.inert = true
  g.setAttribute('aria-hidden', 'true')
  g.removeAttribute('role')
  document.body.append(g)
  const gone = () => g.remove()
  g.addEventListener('animationend', (e) => { if (e.target === g) gone() })
  setTimeout(gone, 400)
}

/** Gắn vào phần tử hiện / ẩn theo điều kiện: khi bị gỡ thì rời đi êm thay vì biến mất. */
export function useLeave<T extends HTMLElement>(leave: string) {
  const ref = useRef<T>(null)
  const el = useRef<T | null>(null)
  useLayoutEffect(() => {
    el.current = ref.current
    return () => ghost(el.current, leave)
  }, [])
  return ref
}

/**
 * Khối mở ra / thu lại theo chiều cao. Nội dung viết dạng hàm để lúc đóng không phải dựng;
 * lúc đang thu lại vẫn giữ nội dung cuối cùng.
 */
export function Fold({ open, class: cls = '', children }: { open: boolean; class?: string; children: () => ComponentChildren }) {
  const [shown, setShown] = useState(open)
  // Mở sẵn từ lúc vào màn thì không chạy hiệu ứng, để cuộn tới đúng chỗ ngay.
  const closed = useRef(false)
  const last = useRef<ComponentChildren>(null)
  useEffect(() => {
    if (open) return setShown(true)
    if (!shown) return
    const t = setTimeout(() => { last.current = null; setShown(false) }, reducedMotion() ? 0 : 220)
    return () => clearTimeout(t)
  }, [open])
  if (!open) closed.current = true
  if (!open && !shown) return null
  if (open) last.current = children()
  return <div class={`fold ${open ? (closed.current ? 'opening' : '') : 'closing'}`}><div class={cls} inert={!open}>{last.current}</div></div>
}

/**
 * Danh sách thay theo lựa chọn ở trên nó (cấp HSK, cách chia nhóm). Chọn mục đứng sau thì danh sách vào từ phải, đứng trước thì từ trái;
 * fade: chỉ hiện dần tại chỗ. Lần đầu mở màn thì để cả trang lo.
 */
export function Swap({ on, fade, children }: { on: number; fade?: boolean; children: ComponentChildren }) {
  const last = useRef({ on, cls: '' })
  if (last.current.on !== on) last.current = { on, cls: fade ? 'fade-in' : on > last.current.on ? 'swap-next' : 'swap-back' }
  return <div key={on} class={`step ${last.current.cls}`}>{children}</div>
}

/** Con số của lần xem trước: quay lại màn thì hiện số cũ một nhịp rồi mới sang số mới, để thấy mình vừa tiến thêm. */
const shownBefore = new Map<string, number>()
export function useSeen(id: string, value: number): number {
  const [v, set] = useState(() => shownBefore.get(id) ?? value)
  useEffect(() => {
    shownBefore.set(id, value)
    if (v === value) return
    const t = setTimeout(() => set(value), reducedMotion() ? 0 : 260)
    return () => clearTimeout(t)
  }, [value])
  return v
}

/** Những mục đã từng thấy là chưa xong. */
const undone = new Set<string>()
/** true khi mục vừa xong kể từ lần thấy trước (kể cả đã sang màn khác làm bài rồi quay lại): để dấu xong nảy lên đúng một lần. */
export function useJust(id: string, done: boolean): boolean {
  const r = useRef<{ id: string; done: boolean; just: boolean } | null>(null)
  if (r.current?.id !== id || r.current.done !== done) r.current = { id, done, just: done && undone.delete(id) }
  useEffect(() => { if (!done) undone.add(id) }, [id, done])
  return r.current.just
}

/** Dấu đã xong ở cuối dòng danh sách. id: khoá tiến độ của mục. */
export function Tick({ id, done, label }: { id: string; done: boolean; label: string }) {
  const just = useJust(id, done)
  return done ? <Check size={20} class={`ok-text ${just ? 'just' : ''}`} aria-label={label} /> : null
}

/** Câu có chỗ trống: trả lời xong (full = câu đủ chữ) thì từ đúng rơi vào chỗ trống. */
export function Cloze({ text, full }: { text: string; full?: string }) {
  const parts = text.split('＿＿')
  const fills = full == null ? null : clozeFills(text, full)
  if (full != null && !fills) return <>{full}</>
  return <>{parts.map((p, i) => <Fragment key={i}>{i > 0 && (fills ? <b class="cloze">{fills[i - 1]}</b> : '＿＿')}{p}</Fragment>)}</>
}
