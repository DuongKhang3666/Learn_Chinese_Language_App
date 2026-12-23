import { useEffect, useState } from 'preact/hooks'
import { Check, ChevronDown, Undo2 } from 'lucide-preact'
import { checkPinyin, effectiveMode, type PinyinVerdict } from '../data/pinyinCheck'
import { formatInterval, type Card as SrsCard } from '../data/fsrs'
import * as R from '../data/repo'
import { REVIEW_MODES, settings, updateSettings, type ReviewMode } from '../data/settings'
import { speak } from '../data/tts'
import { Card, Hanzi, PlayIcon, Progress, TtsWarning, WordDetails } from '../ui/components'
import { Celebrate, CountUp } from '../ui/feedback'
import { shortMeaning } from '../ui/pinyin'
import { ghost } from '../ui/motion'
import { nav, useKept } from '../ui/router'

interface Entry { card: SrsCard; item: R.StudyItem }
interface ReviewState {
  queue: Entry[]; current: Entry | null; revealed: boolean; done: number; previews: number[]; loaded: boolean
  /** Lần đánh giá gần nhất (thẻ trước khi đánh giá) để Hoàn tác. */
  last: Entry | null
  /** Kết quả gõ pinyin của thẻ hiện tại. */
  typed: { input: string; verdict: PinyinVerdict } | null
  hint: boolean
}

const RATINGS = [
  { label: 'Quên', cls: 'again' },
  { label: 'Khó', cls: 'hard' },
  { label: 'Được', cls: 'good' },
  { label: 'Dễ', cls: 'easy' },
]

export function Review() {
  const [st, set] = useKept<ReviewState>('review', () => ({ queue: [], current: null, revealed: false, done: 0, previews: [], loaded: false, last: null, typed: null, hint: false }))
  const [menu, setMenu] = useState(false)
  /** Vừa Hoàn tác: thẻ quay về từ bên trái thay vì nhô lên từ xấp. */
  const [undone, setUndone] = useState(false)
  const mode = settings.value.reviewMode
  const typing = settings.value.typePinyin

  /** Thẻ đang hiện rời đi, thẻ sau bắt đầu ở đầu trang. */
  const leave = (how: string) => { ghost(document.querySelector<HTMLElement>('.review-card'), how); window.scrollTo(0, 0) }

  const advance = (queue: Entry[], extra: Partial<ReviewState> = {}) => {
    const [current = null, ...rest] = queue
    set({ ...extra, queue: rest, current, revealed: false, typed: null, hint: false, previews: current ? R.fsrs().preview(current.card, Date.now()) : [] })
  }
  const reload = () => advance(R.dueQueue(), { loaded: true, last: null })

  // Quay lại tab sau khi học bài mới: nạp lại hàng đợi nếu đang trống.
  useEffect(() => { if (!st.current) reload() }, [])

  const rate = (rating: number) => {
    const cur = st.current
    if (!cur) return
    leave('leave-left')
    setUndone(false)
    const updated = R.rate(cur.card, rating)
    const queue = [...st.queue]
    // Thẻ còn trong bước học (vài phút) được hỏi lại ngay trong phiên này.
    if (R.isShortStep(updated)) queue.splice(Math.min(queue.length, 3 + Math.floor(queue.length / 3)), 0, { card: updated, item: cur.item })
    advance(queue, { done: st.done + 1, last: cur })
  }

  /** Hoàn tác: trả thẻ về như trước khi đánh giá và hỏi lại thẻ đó. */
  const undo = () => {
    const last = st.last
    if (!last) return
    leave('leave-down')
    setUndone(true)
    R.undo(last.card)
    const queue = st.queue.filter((e) => e.card.key !== last.card.key)
    if (st.current) queue.unshift(st.current)
    advance([last, ...queue], { done: Math.max(0, st.done - 1), last: null })
  }

  const submitTyped = (input: string) =>
    set({ revealed: true, typed: input.trim() ? { input: input.trim(), verdict: checkPinyin(input, st.current!.item.pinyin) } : null })

  const cur = st.current
  const curMode = cur ? effectiveMode(mode, cur.item.key, cur.card.reps) : mode
  const remaining = st.queue.length + (cur ? 1 : 0)

  useEffect(() => {
    if (!cur) return
    const front = !st.revealed
    if (curMode === 'LISTEN' ? front : !front && settings.value.autoPlayAudio) speak(cur.item.hanzi)
  }, [cur?.item.key, cur?.card.reps, st.revealed])

  // Phím tắt trên máy tính: Space = hiện đáp án, 1–4 = đánh giá.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!st.current || (e.target as HTMLElement).tagName === 'INPUT') return
      if (!st.revealed && typing) return
      if (!st.revealed && (e.key === ' ' || e.key === 'Enter')) { e.preventDefault(); set({ revealed: true }) }
      else if (st.revealed && ['1', '2', '3', '4'].includes(e.key)) rate(Number(e.key))
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  })

  return (
    <div class="page tab-page-full">
      <header class="tab-header">
        <div class="grow">
          <h1 class="headline">Ôn tập</h1>
          {st.loaded && <div class="small muted">Còn {remaining}, đã ôn {st.done}</div>}
        </div>
        {st.last && <button type="button" class="icon-btn" aria-label="Hoàn tác" title="Hoàn tác" onClick={undo}><Undo2 size={22} /></button>}
        <div class="menu-wrap">
          <button type="button" class="btn text" aria-haspopup="menu" aria-expanded={menu} onClick={() => setMenu(!menu)}>
            {REVIEW_MODES.find((m) => m.id === mode)!.label} <ChevronDown size={18} class="chev" />
          </button>
          {menu && (
            <div class="menu" role="menu">
              {REVIEW_MODES.map((m) => (
                <button type="button" role="menuitemradio" aria-checked={m.id === mode} class={m.id === mode ? 'on' : ''}
                  onClick={() => { setMenu(false); updateSettings({ reviewMode: m.id }) }}>{m.label}</button>
              ))}
              <hr />
              <button type="button" role="menuitemcheckbox" aria-checked={typing} class={typing ? 'on' : ''}
                onClick={() => { setMenu(false); updateSettings({ typePinyin: !typing }) }}>
                {typing ? <Check size={16} /> : null} Gõ pinyin trước khi xem đáp án
              </button>
            </div>
          )}
        </div>
      </header>

      {cur && st.done > 0 && <div class="review-progress"><Progress value={st.done / (st.done + remaining)} /></div>}
      {!cur ? <Finished done={st.done} onReload={reload} /> : (
        <>
          <main class="page-body">
            <TtsWarning />
            <div class={`deck ${remaining === 1 ? 'last' : remaining === 2 ? 'two' : ''}`}>
            <Card key={`${cur.item.key}-${cur.card.reps}-${st.revealed}`} class={`review-card ${st.revealed ? 'back' : undone ? 'front undone' : 'front'}`} onClick={st.revealed || typing ? undefined : () => set({ revealed: true })}>
              {!st.revealed ? (
                <>
                  <Front item={cur.item} mode={curMode} hint={st.hint} onHint={() => set({ hint: true })} />
                  {!typing && <div class="label muted">Chạm để xem đáp án</div>}
                </>
              ) : (
                <>
                  {st.typed && <TypedResult {...st.typed} target={cur.item.pinyin} />}
                  <WordDetails item={cur.item} />
                </>
              )}
            </Card>
            </div>
          </main>
          <div class="page-footer above-nav">
            {!st.revealed && typing ? <PinyinInput key={cur.item.key + cur.card.reps} onSubmit={submitTyped} /> : !st.revealed ? (
              <button type="button" class="btn filled block lg" onClick={() => set({ revealed: true })}>Hiện đáp án</button>
            ) : (
              <div class="ratings">
                {RATINGS.map((r, i) => (
                  <button type="button" key={r.cls} class={`rating ${r.cls}`} onClick={() => rate(i + 1)}>
                    <span class="title-s">{r.label}</span>
                    {st.previews[i] !== undefined && <span class="tiny">{formatInterval(st.previews[i])}</span>}
                  </button>
                ))}
              </div>
            )}
          </div>
        </>
      )}
    </div>
  )
}

function Front({ item, mode, hint, onHint }: { item: R.StudyItem; mode: ReviewMode; hint: boolean; onHint: () => void }) {
  if (mode === 'ZH_TO_VI' || mode === 'MIXED') return <Hanzi text={item.hanzi} />
  if (mode === 'VI_TO_ZH') return (
    <div class="col center gap-s">
      <div class="title-l center">{shortMeaning(item.meaning)}</div>
      <div class="label muted">{[...item.hanzi].length} chữ</div>
      {hint
        ? <div class="title-s accent-tertiary">{item.hanViet ? `Hán Việt: ${item.hanViet.toUpperCase()}` : `Bắt đầu bằng: ${item.pinyin.slice(0, 1)}…`}</div>
        : <button type="button" class="btn text" onClick={(e) => { e.stopPropagation(); onHint() }}>Gợi ý</button>}
    </div>
  )
  return (
    <PlayIcon class="xl" size={48} label="Nghe lại" onPlay={() => speak(item.hanzi)} />
  )
}

function PinyinInput({ onSubmit }: { onSubmit: (s: string) => void }) {
  const [text, setText] = useState('')
  return (
    <form class="col gap-s" onSubmit={(e) => { e.preventDefault(); onSubmit(text) }}>
      <input class="input" value={text} onInput={(e) => setText((e.target as HTMLInputElement).value)} autoFocus
        placeholder="Gõ pinyin (vd: hao3 hoặc hao)" autocomplete="off" autocapitalize="off" spellcheck={false} aria-label="Gõ pinyin" />
      <div class="row gap">
        <button type="button" class="btn outlined grow" onClick={() => onSubmit('')}>Không nhớ</button>
        <button type="submit" class="btn filled grow">Kiểm tra</button>
      </div>
    </form>
  )
}

function TypedResult({ input, verdict, target }: { input: string; verdict: PinyinVerdict; target: string }) {
  if (verdict === 'OK') return <div class="title-s center accent-ok typed-result">✓ Đúng: {input}</div>
  if (verdict === 'TONE') return <div class="title-s center accent-tone typed-result">Đúng âm, sai thanh: {input} → {target} · nên chọn Khó hoặc Quên</div>
  return <div class="title-s center accent-error typed-result">✗ Bạn gõ: {input} → {target} · nên chọn Quên</div>
}

function Finished({ done, onReload }: { done: number; onReload: () => void }) {
  const next = R.nextItem()
  return (
    <main class="page-body result">
      {done > 0 ? <Celebrate seal="完成" /> : <Hanzi text="休息" />}
      <div class="title-l center">{done > 0 ? <>Xong! Bạn đã ôn <CountUp value={done} /> lượt.</> : 'Chưa có từ nào cần ôn'}</div>
      <p class="muted center">Từ sắp quên sẽ tự xuất hiện ở đây đúng lúc. Trong lúc chờ, hãy học thêm từ mới hoặc luyện tập.</p>
      {next && (
        <button type="button" class="btn filled block" onClick={() => nav.go(R.itemRoute(next))}>
          Học tiếp: {R.itemLabel(next)}
        </button>
      )}
      <button type="button" class="btn outlined block" onClick={() => nav.go('/quiz')}>Làm trắc nghiệm</button>
      <button type="button" class="btn text" onClick={onReload}>Kiểm tra lại</button>
    </main>
  )
}
