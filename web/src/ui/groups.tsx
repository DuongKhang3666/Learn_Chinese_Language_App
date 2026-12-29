import type { ComponentChildren } from 'preact'
import { Check, ChevronDown } from 'lucide-preact'
import { Card } from './components'
import { Fold } from './motion'
import { useKept } from './router'

// Danh sách chia nhóm, mở từng nhóm một. Bản Android: ui/components/Groups.kt

export interface FoldGroup { key: string; title: string; mark: ComponentChildren; total: number; done: number; body: () => ComponentChildren }

/** open: nhóm mở sẵn khi mới vào hoặc vừa đổi cấp (nhóm chứa bài nên học tiếp). */
export function FoldGroups({ store, level, groups, open }: { store: string; level: number; groups: FoldGroup[]; open?: string }) {
  const [st, set] = useKept(`fold${store}${level}`, () => ({ open: open ?? null as string | null }))
  return (
    <>
      {groups.map((g) => {
        const on = st.open === g.key
        return (
          <Card class="word-group" key={level + g.key}>
            <button type="button" class="list-row" aria-expanded={on} onClick={() => set({ open: on ? null : g.key })}>
              {g.mark}
              <span class="grow"><span class="title-m block">{g.title}</span><span class="small muted block">{g.done > 0 ? `Đã xong ${g.done}/${g.total} bài` : `${g.total} bài`}</span></span>
              {g.done === g.total && <Check size={20} class="ok-text" aria-label="Đã xong hết" />}
              <ChevronDown size={20} class={`muted turn ${on ? 'on' : ''}`} />
            </button>
            <Fold open={on}>{() => <div class="fold-list">{g.body()}</div>}</Fold>
          </Card>
        )
      })}
    </>
  )
}
