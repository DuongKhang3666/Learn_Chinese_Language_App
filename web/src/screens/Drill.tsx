import type { ComponentChildren } from 'preact'
import { Page } from '../ui/components'
import { AnswerSheet, answerFeedback, Celebrate, CountUp } from '../ui/feedback'
import { Step } from '../ui/motion'
import { forget, nav, useKept } from '../ui/router'

// Khung làm bài dùng chung: từng câu, bảng đúng / sai, kết quả. Bản Android: ui/practice/Drill.kt

interface DrillState<Q> { qs: Q[]; index: number; chosen: number; ok: boolean; correct: number; wrong: Q[] }

export interface DrillProps<Q> {
  /** Khoá giữ trạng thái khi sang màn khác rồi quay lại. */
  store: string
  title: string
  make: () => Q[]
  /** Hiện câu hỏi; chosen = -1 là chưa trả lời. Gọi answer(lựa chọn, đúng hay không). */
  view: (q: Q, chosen: number, answer: (chosen: number, ok: boolean) => void) => ComponentChildren
  /** Lời giải trong bảng kết quả. */
  explain: (q: Q, ok: boolean) => ComponentChildren
  /** Một dòng trong danh sách câu sai. */
  review: (q: Q) => ComponentChildren
  onAnswer?: (q: Q, ok: boolean) => void
  onDone?: (correct: number, total: number) => void
  /** Nút sang bài sau ở màn kết quả. */
  next?: { label: string; go: () => void }
  /** Khung câu hỏi đã tự rung khi trả lời. */
  silent?: boolean
}

export function Drill<Q>({ store, title, make, view, explain, review, onAnswer, onDone, next, silent }: DrillProps<Q>) {
  const fresh = (): DrillState<Q> => ({ qs: make(), index: 0, chosen: -1, ok: false, correct: 0, wrong: [] })
  const [st, set] = useKept<DrillState<Q>>(store, fresh)
  const leave = () => { forget(store); nav.back() }
  const total = st.qs.length

  if (st.index >= total) {
    return (
      <Page phase="result" title={title} onBack={leave}>
        <div class="result">
          {total > 0 && <Celebrate seal={st.correct === total ? '满分' : '真棒'} party={st.correct * 10 >= total * 7} />}
          <div class="display"><CountUp value={st.correct} />/{total}</div>
          <div class="title-m center">
            {total === 0 ? 'Chưa có câu nào ở phần này.' : st.correct === total ? 'Tuyệt vời! Không sai câu nào.' : st.correct * 10 >= total * 7 ? 'Tốt lắm! Tiếp tục phát huy.' : 'Cần luyện thêm một chút nhé.'}
          </div>
          {st.wrong.length > 0 && (
            <section class="card left-text">
              <div class="title-s">Câu trả lời sai</div>
              {st.wrong.map((q, i) => <div class="divided" key={i}>{review(q)}</div>)}
            </section>
          )}
          {next && <button type="button" class="btn filled block" onClick={() => { forget(store); next.go() }}>{next.label}</button>}
          <button type="button" class={`btn ${next ? 'outlined' : 'filled'} block`} onClick={() => set(fresh())}>{next ? 'Làm lại' : 'Làm lượt mới'}</button>
          <button type="button" class="btn outlined block" onClick={leave}>Xong</button>
        </div>
      </Page>
    )
  }

  const q = st.qs[st.index]
  const answer = (chosen: number, ok: boolean) => {
    if (st.chosen >= 0) return
    if (!silent) answerFeedback(ok)
    onAnswer?.(q, ok)
    if (st.index + 1 === total) onDone?.(st.correct + (ok ? 1 : 0), total)
    set({ chosen, ok, correct: st.correct + (ok ? 1 : 0), wrong: ok ? st.wrong : [...st.wrong, q] })
  }
  return (
    <Page phase="run" title={title} onBack={leave} step={[st.index + 1, total]} footer={st.chosen >= 0 && (
      <AnswerSheet key={st.index} ok={st.ok} next={st.index + 1 < total ? 'Câu tiếp' : 'Xem kết quả'} onNext={() => set({ index: st.index + 1, chosen: -1 })}>
        {explain(q, st.ok)}
      </AnswerSheet>
    )}>
      <Step key={st.index}>{view(q, st.chosen, answer)}</Step>
    </Page>
  )
}

/** Các lựa chọn trắc nghiệm của một câu; đúng tô xanh, chọn sai tô đỏ. */
export function Options({ items, answer, chosen, onPick, wide = false }: { items: ComponentChildren[]; answer: number; chosen: number; onPick: (i: number) => void; wide?: boolean }) {
  return (
    <div class={wide ? 'options two' : 'options'}>
      {items.map((o, i) => (
        <button
          type="button" key={i} disabled={chosen >= 0 && i !== answer && i !== chosen} onClick={() => onPick(i)}
          class={`option ${chosen >= 0 && i === answer ? 'correct' : chosen === i ? 'wrong' : ''}`}
        >{o}</button>
      ))}
    </div>
  )
}
