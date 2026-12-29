import { useEffect, useMemo, useState } from 'preact/hooks'
import { Check, ChevronDown } from 'lucide-preact'
import type { CharInfo } from '../data/content'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Chip, EmptyState, Page, PinyinText, Progress, Segmented, SpeakButton, Switch } from '../ui/components'
import { nav, useKept } from '../ui/router'
import { parseStrokes, StrokeAnimation, StrokeQuiz } from './strokes'

/**
 * Luyện viết: /writing/ là mục lục chữ (theo bài HSK, số nét, từ đã học, đã luyện);
 * /writing/<chữ> là phần xem thứ tự nét / tự viết.
 */
export function Writing({ initial }: { initial: string }) {
  return initial.trim() ? <Practice text={initial} /> : <WritingIndex />
}

function SearchForm({ initial = '' }: { initial?: string }) {
  const [input, setInput] = useState(initial)
  return (
    <form class="row gap" onSubmit={(e) => { e.preventDefault(); if (input.trim()) nav.go(`/writing/${input.trim()}`) }}>
      <input class="input grow" lang="zh-CN" value={input} placeholder="Nhập chữ Hán muốn luyện" aria-label="Chữ Hán muốn luyện"
        onInput={(e) => setInput((e.target as HTMLInputElement).value)} />
      <button type="submit" class="btn filled" disabled={!input.trim()}>Luyện</button>
    </form>
  )
}

// ---------------------------------------------------------------- mục lục

const TABS = ['Theo bài HSK', 'HSK viết tay', 'Theo số nét', 'Từ đã học', 'Đã luyện']
const STROKE_BUCKETS: [number, number][] = [[1, 3], [4, 5], [6, 7], [8, 9], [10, 11], [12, 13], [14, 99]]
const bucketName = ([a, b]: [number, number]) => (b >= 99 ? `Từ ${a} nét trở lên` : `${a}–${b} nét`)

function groupBy<T, K>(list: T[], key: (t: T) => K): Map<K, T[]> {
  const m = new Map<K, T[]>()
  for (const x of list) {
    const k = key(x)
    const arr = m.get(k)
    if (arr) arr.push(x)
    else m.set(k, [x])
  }
  return m
}

type IndexState = { tab: number; open: string[] | null; scroll: number }

function WritingIndex() {
  const v = userVersion.value
  const index = useMemo(() => R.writingIndex(), [])
  const practiced = useMemo(() => R.practicedChars(), [v])
  const learned = useMemo(() => R.learnedChars(), [v])
  const firstTodo = index.find((c) => !practiced.has(c.ch))
  const [st, set] = useKept<IndexState>('writing-index', () => ({ tab: 0, open: null, scroll: 0 }))
  // Mặc định mở cấp đang học dở.
  const open = new Set(st.open ?? (firstTodo ? [`L${firstTodo.level}`] : []))
  const toggle = (k: string) => {
    if (open.has(k)) open.delete(k)
    else open.add(k)
    set({ open: [...open] })
  }
  const pick = (ch: string) => { st.scroll = window.scrollY; nav.go(`/writing/${ch}`) }

  // Quay lại từ một chữ: trở về đúng chỗ đang xem.
  useEffect(() => { if (st.scroll) requestAnimationFrame(() => window.scrollTo(0, st.scroll)) }, [])

  const done = index.filter((c) => practiced.has(c.ch)).length

  return (
    <Page title="Luyện viết">
      <SearchForm />
      <Card tone="primary">
        <div class="title-m">Đã luyện {done} / {index.length} chữ</div>
        <Progress value={done / Math.max(1, index.length)} />
        <p class="small">Chữ được xếp theo lần đầu xuất hiện trong lộ trình HSK. Tự viết xong một chữ sẽ được đánh dấu ✓.</p>
        {firstTodo && (
          <button type="button" class="btn filled block" onClick={() => pick(firstTodo.ch)}>
            Luyện tiếp: <span lang="zh-CN">{firstTodo.ch}</span> · {R.levelName(firstTodo.level)} · Bài {firstTodo.lesson}
          </button>
        )}
      </Card>
      <div class="chips scroll-row" role="tablist">
        {TABS.map((t, i) => <Chip key={t} selected={st.tab === i} onClick={() => set({ tab: i })}>{t}</Chip>)}
      </div>
      {st.tab === 0 && [...groupBy(index, (c) => c.level)].map(([level, chars]) => {
        const key = `L${level}`
        return (
          <GroupSection key={key} title={R.levelName(level)} subtitle={`${chars.length} chữ mới · ${new Set(chars.map((c) => c.lesson)).size} bài`}
            chars={chars} practiced={practiced} open={open.has(key)} onToggle={() => toggle(key)}>
            {[...groupBy(chars, (c) => c.lesson)].map(([lesson, list]) => (
              <SubGroup key={lesson} title={`Bài ${lesson} · ${list.length} chữ`} chars={list} practiced={practiced} onPick={pick} />
            ))}
          </GroupSection>
        )
      })}
      {st.tab === 1 && (
        <>
          <p class="small muted">1.200 chữ đề cương HSK mới yêu cầu viết được bằng tay (từ cấp 2). Chữ còn lại chỉ cần đọc và gõ được.</p>
          {[...groupBy(index.filter((c) => c.writeLevel > 0), (c) => c.writeLevel)].sort((a, b) => a[0] - b[0]).map(([level, chars]) => {
            const key = `W${level}`
            return (
              <GroupSection key={key} title={R.levelName(level)} subtitle={`${chars.length} chữ viết tay`}
                chars={chars} practiced={practiced} open={open.has(key)} onToggle={() => toggle(key)}>
                <CharGrid chars={chars} practiced={practiced} onPick={pick} />
              </GroupSection>
            )
          })}
        </>
      )}
      {st.tab === 2 && (
        <>
          <p class="small muted">Chữ ít nét dễ viết hơn — nên bắt đầu từ nhóm đầu. Trong mỗi nhóm, chữ thông dụng (HSK thấp) đứng trước.</p>
          {STROKE_BUCKETS.map((range) => {
            const chars = index.filter((c) => c.strokes >= range[0] && c.strokes <= range[1])
            if (!chars.length) return null
            const key = `S${range[0]}`
            return (
              <GroupSection key={key} title={bucketName(range)} subtitle={`${chars.length} chữ`}
                chars={chars} practiced={practiced} open={open.has(key)} onToggle={() => toggle(key)}>
                {[...groupBy(chars, (c) => c.strokes)].sort((a, b) => a[0] - b[0]).map(([n, list]) => (
                  <SubGroup key={n} title={`${n} nét · ${list.length} chữ`} chars={list} practiced={practiced} onPick={pick} />
                ))}
              </GroupSection>
            )
          })}
        </>
      )}
      {st.tab === 3 && <LearnedTab index={index} learned={learned} practiced={practiced} onPick={pick} />}
      {st.tab === 4 && <PracticedTab index={index} practiced={practiced} onPick={pick} />}
    </Page>
  )
}

function GroupSection({ title, subtitle, chars, practiced, open, onToggle, children }: {
  title: string; subtitle: string; chars: R.WritingChar[]; practiced: Map<string, number>; open: boolean; onToggle: () => void; children: preact.ComponentChildren
}) {
  const done = chars.filter((c) => practiced.has(c.ch)).length
  return (
    <>
      <section class="card level-card">
        <button type="button" class="level-head" aria-expanded={open} onClick={onToggle}>
          <div class="grow">
            <div class="level-name">{title}</div>
            <div class="small muted">{subtitle}</div>
            <Progress value={done / Math.max(1, chars.length)} />
            <div class="label">Đã luyện {done}/{chars.length} chữ</div>
          </div>
          <ChevronDown class="chev" />
        </button>
      </section>
      {open && children}
    </>
  )
}

function SubGroup({ title, chars, practiced, onPick }: { title: string; chars: R.WritingChar[]; practiced: Map<string, number>; onPick: (ch: string) => void }) {
  const done = chars.filter((c) => practiced.has(c.ch)).length
  return (
    <div class="char-group">
      <div class="row between">
        <span class="title-s">{title}</span>
        <span class="label">{done}/{chars.length}</span>
      </div>
      <CharGrid chars={chars} practiced={practiced} onPick={onPick} />
    </div>
  )
}

function CharGrid({ chars, practiced, onPick }: { chars: R.WritingChar[]; practiced: Map<string, number>; onPick: (ch: string) => void }) {
  return (
    <div class="char-grid">
      {chars.map((c) => {
        const done = practiced.has(c.ch)
        return (
          <button type="button" key={c.ch} class={`char-tile ${done ? 'done' : ''}`} onClick={() => onPick(c.ch)}
            aria-label={`${c.ch} ${c.pinyin}${done ? ', đã luyện' : ''}`} title={`${c.hanViet ? c.hanViet.toUpperCase() + ' · ' : ''}${c.meaning}`}>
            {done && <Check class="char-check" size={14} strokeWidth={3} aria-hidden="true" />}
            <span class="char-big" lang="zh-CN">{c.ch}</span>
            <PinyinText pinyin={c.pinyin.split(/[,\s]/)[0]} class="char-py" />
          </button>
        )
      })}
    </div>
  )
}

function LearnedTab({ index, learned, practiced, onPick }: { index: R.WritingChar[]; learned: Set<string>; practiced: Map<string, number>; onPick: (ch: string) => void }) {
  const chars = index.filter((c) => learned.has(c.ch))
  if (!chars.length) return <EmptyState title="Chưa có chữ nào" body="Học xong bài từ vựng đầu tiên, các chữ trong bài sẽ xuất hiện ở đây để bạn luyện viết." />
  return (
    <>
      <p class="small muted">{chars.length} chữ trong các từ bạn đã học. Chữ chưa có dấu ✓ là chữ chưa tự viết lần nào.</p>
      {[...groupBy(chars, (c) => c.level)].map(([level, list]) => (
        <SubGroup key={level} title={R.levelName(level)} chars={list} practiced={practiced} onPick={onPick} />
      ))}
    </>
  )
}

function PracticedTab({ index, practiced, onPick }: { index: R.WritingChar[]; practiced: Map<string, number>; onPick: (ch: string) => void }) {
  const byCh = new Map(index.map((c) => [c.ch, c]))
  const list = [...practiced].sort((a, b) => b[1] - a[1]).flatMap(([ch]) => (byCh.has(ch) ? [byCh.get(ch)!] : []))
  if (!list.length) return <EmptyState title="Chưa luyện chữ nào" body={'Chọn một chữ, bấm "Tự viết" và viết hết các nét — chữ đó sẽ được lưu ở đây.'} />
  const startOfToday = new Date().setHours(0, 0, 0, 0)
  const today = list.filter((c) => practiced.get(c.ch)! >= startOfToday)
  const earlier = list.filter((c) => practiced.get(c.ch)! < startOfToday)
  return (
    <>
      {today.length > 0 && <SubGroup title="Hôm nay" chars={today} practiced={practiced} onPick={onPick} />}
      {earlier.length > 0 && <SubGroup title="Trước đó (mới nhất trước)" chars={earlier} practiced={practiced} onPick={onPick} />}
    </>
  )
}

// ---------------------------------------------------------------- luyện một chữ

function Practice({ text }: { text: string }) {
  const v = userVersion.value
  const [selected, setSelected] = useState(0)
  const chars = useMemo(() => R.chars(text).filter((c) => c.strokes), [text])
  const practiced = useMemo(() => R.practicedChars(), [v])
  const ch = chars[Math.min(selected, chars.length - 1)]

  // Một chữ trong mục lục: có nút sang chữ kế tiếp theo lộ trình.
  const next = useMemo(() => {
    if (chars.length !== 1) return null
    const index = R.writingIndex()
    const i = index.findIndex((c) => c.ch === chars[0].ch)
    return i >= 0 ? index[i + 1] ?? null : null
  }, [chars])

  return (
    <Page title={`Luyện viết · ${text}`}>
      <SearchForm key={text} initial={text} />
      {!ch ? (
        <>
          <p>Chưa có dữ liệu nét cho chữ này (chỉ hỗ trợ ~3.000 chữ trong HSK).</p>
          <button type="button" class="btn outlined block" onClick={() => nav.go('/writing/')}>Xem mục lục chữ</button>
        </>
      ) : (
        <>
          {chars.length > 1 && (
            <div class="chips">
              {chars.map((c, i) => <Chip key={c.ch} selected={i === selected} onClick={() => setSelected(i)}><span class="title-l" lang="zh-CN">{c.ch}</span></Chip>)}
            </div>
          )}
          <CharPractice key={ch.ch} ch={ch} practiced={practiced.has(ch.ch)} />
          {next && (
            <button type="button" class="btn filled block" onClick={() => nav.replace(`/writing/${next.ch}`)}>
              Chữ tiếp theo: <span lang="zh-CN">{next.ch}</span> ›
            </button>
          )}
          {chars.length > 1 && <button type="button" class="btn outlined block" onClick={() => nav.go('/writing/')}>Xem mục lục chữ</button>}
        </>
      )}
    </Page>
  )
}

let outlinePref = true

function CharPractice({ ch, practiced }: { ch: CharInfo; practiced: boolean }) {
  const data = useMemo(() => parseStrokes(ch.strokes), [ch.ch])
  const [mode, setMode] = useState(0)
  const [playKey, setPlayKey] = useState(0)
  const [resetKey, setResetKey] = useState(0)
  const [showOutline, setShowOutline] = useState(outlinePref)
  const [progress, setProgress] = useState({ done: 0, mistakes: 0 })
  if (!data) return null
  const finished = progress.done >= data.strokes.length

  return (
    <>
      <Card>
        <div class="row gap">
          <span class="display-s" lang="zh-CN">{ch.ch}</span>
          <div class="grow">
            <PinyinText pinyin={ch.pinyin} class="pinyin-m" />
            {ch.hanViet && <div class="hanviet left">Hán Việt: {ch.hanViet.toUpperCase()}</div>}
            <div class="small clamp2">{data.strokes.length} nét · {ch.meaningVi}</div>
            {practiced && <div class="label accent">✓ Đã tự viết chữ này</div>}
          </div>
          <SpeakButton text={ch.ch} />
        </div>
      </Card>
      <Segmented value={mode} options={[{ id: 0, label: 'Xem thứ tự nét' }, { id: 1, label: 'Tự viết' }]}
        onChange={(m) => { setMode(m); setResetKey(resetKey + 1); setPlayKey(playKey + 1) }} />
      <Card class={`board ${mode === 1 && finished ? 'finished' : ''}`}>
        {mode === 0
          ? <StrokeAnimation data={data} playKey={playKey} />
          : <StrokeQuiz data={data} resetKey={resetKey} showOutline={showOutline} onProgress={(done, mistakes) => {
            setProgress({ done, mistakes })
            if (done >= data.strokes.length) R.markPracticed(ch.ch)
          }} />}
      </Card>
      {mode === 0 ? (
        <button type="button" class="btn outlined block" onClick={() => setPlayKey(playKey + 1)}>Xem lại</button>
      ) : (
        <>
          <div class="row gap">
            <div class={`title-s grow ${finished ? 'accent' : ''}`}>
              {finished ? `Hoàn thành! Sai ${progress.mistakes} lần` : `Nét ${progress.done + 1}/${data.strokes.length} · Sai ${progress.mistakes}`}
            </div>
          </div>
          <Switch label="Hiện mẫu" checked={showOutline} onChange={(v) => { outlinePref = v; setShowOutline(v) }} />
          <button type="button" class="btn outlined block" onClick={() => setResetKey(resetKey + 1)}>Viết lại</button>
          <p class="small muted">Viết từng nét theo đúng thứ tự: ngang trước sổ sau, trên trước dưới sau, trái trước phải sau. Sai 3 lần, nét đúng sẽ được gợi ý.</p>
        </>
      )}
    </>
  )
}
