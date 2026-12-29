import type { ComponentChildren } from 'preact'
import { Check, ChevronDown } from 'lucide-preact'
import { groupInOrder } from '../data/folds'
import { Card } from './components'
import { Fold } from './motion'
import { useKept } from './router'

// Danh sách chia nhóm, mở từng nhóm. Bản Android: ui/components/Groups.kt

interface FoldHead { title: ComponentChildren; sub?: ComponentChildren; mark?: ComponentChildren; done?: boolean; on: boolean; onToggle: () => void; children: () => ComponentChildren }

/** Dòng tiêu đề bấm để xổ nội dung ngay bên dưới. Dùng trong Card class="word-group" hoặc lồng trong một FoldRow khác. */
export function FoldRow({ title, sub, mark, done, on, onToggle, children }: FoldHead) {
  return (
    <>
      <button type="button" class="list-row" aria-expanded={on} onClick={onToggle}>
        {mark}
        <span class="grow"><span class="title-m block">{title}</span>{sub && <span class="small muted fold-sub">{sub}</span>}</span>
        {done && <Check size={20} class="ok-text" aria-label="Đã xong hết" />}
        <ChevronDown size={20} class={`muted turn ${on ? 'on' : ''}`} aria-hidden="true" />
      </button>
      <Fold open={on}>{children}</Fold>
    </>
  )
}

/** Một phần của trang gập thành một thẻ. pad: nội dung là chữ, nút… nên cần lề. */
export function FoldCard({ pad, children, ...head }: FoldHead & { pad?: boolean }) {
  return <Card class="word-group"><FoldRow {...head}>{pad ? () => <div class="fold-pad">{children()}</div> : children}</FoldRow></Card>
}

/**
 * Các phần đang mở của một trang: mở và đóng riêng từng phần để chỗ đang đọc không bị nhảy, sang màn khác quay lại vẫn còn.
 * init: phần mở sẵn. saved: nhớ cả khi tắt app.
 */
export function useFolds(store: string, init: () => string[] = () => [], saved = false) {
  const key = `fold.${store}`
  const [st, set] = useKept(key, () => {
    try { return { open: (saved && JSON.parse(localStorage.getItem(key) ?? 'null')) || init() } as { open: string[] } } catch { return { open: init() } }
  })
  return {
    has: (k: string) => st.open.includes(k),
    /** also: các phần con mở theo khi mở phần này. */
    toggle: (k: string, also: string[] = []) => {
      const open = st.open.includes(k) ? st.open.filter((x) => x !== k) : [...st.open, k, ...also]
      if (saved) localStorage.setItem(key, JSON.stringify(open))
      set({ open })
    },
  }
}

export interface FoldGroup { key: string; title: string; mark: ComponentChildren; total: number; done: number; body: () => ComponentChildren; /** Nhóm lớn chứa nhóm này ("Vòng 2"). */ family?: string }

const progress = (done: number, total: number) => (done > 0 ? `Đã xong ${done}/${total} bài` : `${total} bài`)

/** Mỗi lúc mở một nhóm. open: nhóm mở sẵn khi mới vào hoặc vừa đổi cấp (nhóm chứa bài nên học tiếp). */
export function FoldGroups({ store, level, groups, open }: { store: string; level: number; groups: FoldGroup[]; open?: string }) {
  const familyOf = (key?: string) => groups.find((g) => g.key === key)?.family ?? null
  const [st, set] = useKept(`fold${store}${level}`, () => ({ open: open ?? null as string | null, family: familyOf(open) }))
  const row = (g: FoldGroup) => (
    <FoldRow
      key={level + g.key} title={g.title} mark={g.mark} sub={progress(g.done, g.total)} done={g.done === g.total}
      on={st.open === g.key} onToggle={() => set({ open: st.open === g.key ? null : g.key })}
    >{() => <div class="fold-list">{g.body()}</div>}</FoldRow>
  )
  return (
    <>
      {groupInOrder(groups, (g) => g.family ?? g.key).map(([key, gs]) => {
        if (!gs[0].family) return <Card class="word-group" key={level + key}>{row(gs[0])}</Card>
        const total = gs.reduce((n, g) => n + g.total, 0)
        const done = gs.reduce((n, g) => n + g.done, 0)
        return (
          <FoldCard key={level + key} title={key} sub={`${gs.length} chặng, ${progress(done, total).toLowerCase()}`} done={done === total}
            on={st.family === key} onToggle={() => set({ family: st.family === key ? null : key })}>{() => <div class="fold-list">{gs.map(row)}</div>}</FoldCard>
        )
      })}
    </>
  )
}
