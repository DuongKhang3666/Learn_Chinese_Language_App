import type { ComponentChildren } from 'preact'
import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks'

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
