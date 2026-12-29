import { useEffect, useMemo, useState } from 'preact/hooks'
import { Check, ChevronDown } from 'lucide-preact'
import type { ComponentChildren } from 'preact'
import { content, type CharInfo } from '../data/content'
import { groupInOrder, splitRound } from '../data/folds'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Chip, EmptyState, Page, PinyinText, Progress, Segmented, SpeakButton, Switch } from '../ui/components'
import { FoldCard, FoldRow, useFolds } from '../ui/groups'
import { Fold } from '../ui/motion'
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

type IndexState = { tab: number; scroll: number }

/** Một phần nhỏ trong nhóm: chặng, vòng hoặc số nét. */
interface Part { key: string; title: string; sub: string; chars: R.WritingChar[]; parts?: Part[]; body?: () => ComponentChildren }

const lessonSpan = (cs: R.WritingChar[]) => (cs[0].lesson === cs[cs.length - 1].lesson ? `Bài ${cs[0].lesson}` : `Bài ${cs[0].lesson}–${cs[cs.length - 1].lesson}`)

function WritingIndex() {
  const v = userVersion.value
  const index = useMemo(() => R.writingIndex(), [])
  const practiced = useMemo(() => R.practicedChars(), [v])
  const learned = useMemo(() => R.learnedChars(), [v])
  const firstTodo = index.find((c) => !practiced.has(c.ch))
  const [st, set] = useKept<IndexState>('writing-index', () => ({ tab: 0, scroll: 0 }))
  /** Chữ của một cấp theo chặng trên lộ trình; từ HSK 4 thì vòng rồi mới tới chặng. */
  const parts = useMemo(() => {
    const units = new Map(content.lessons().map((l) => [`${l.level}:${l.lesson}`, l] as const))
    const unit = (c: R.WritingChar) => units.get(`${c.level}:${c.lesson}`)!.unit
    return new Map(groupInOrder(index, (c) => c.level).map(([level, chars]) => [level, groupInOrder(chars, (c) => splitRound(unit(c))?.[0] ?? unit(c)).map(([name, cs]): Part => {
      const key = `L${level}-${name}`
      const inner = splitRound(unit(cs[0])) ? groupInOrder(cs, unit).map(([u, list]): Part => ({ key: `${key}-${u}`, title: splitRound(u)![1], sub: lessonSpan(list), chars: list })) : undefined
      return { key, title: name, sub: lessonSpan(cs), chars: cs, parts: inner }
    })] as const))
  }, [index])
  // Mặc định mở cấp và chặng đang luyện dở.
  const folds = useFolds('writing', () => (firstTodo ? [`L${firstTodo.level}`, ...parts.get(firstTodo.level)!.flatMap((p) => [p, ...(p.parts ?? [])]).filter((p) => p.chars.includes(firstTodo)).map((p) => p.key)] : []))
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
      {st.tab === 0 && [...parts].map(([level, ps]) => {
        const chars = ps.flatMap((p) => p.chars)
        return (
          <GroupSection key={level} id={`L${level}`} title={R.levelName(level)} subtitle={`${chars.length} chữ mới, ${new Set(chars.map((c) => c.lesson)).size} bài`}
            chars={chars} practiced={practiced} folds={folds} onPick={pick}
            parts={ps.map((p) => (p.parts ? p : { ...p, body: () => groupInOrder(p.chars, (c) => c.lesson).map(([lesson, list]) => (
              <SubGroup key={lesson} title={`Bài ${lesson}`} chars={list} practiced={practiced} onPick={pick} />
            )) }))} />
        )
      })}
      {st.tab === 1 && (
        <>
          <p class="small muted">1.200 chữ đề cương HSK mới yêu cầu viết được bằng tay (từ cấp 2). Chữ còn lại chỉ cần đọc và gõ được.</p>
          {groupInOrder(index.filter((c) => c.writeLevel > 0), (c) => c.writeLevel).sort((a, b) => a[0] - b[0]).map(([level, chars]) => (
            <GroupSection key={level} id={`W${level}`} title={R.levelName(level)} subtitle={`${chars.length} chữ viết tay`} chars={chars} practiced={practiced} folds={folds} onPick={pick}
              parts={STROKE_BUCKETS.map((b) => ({ key: `W${level}-${b[0]}`, title: bucketName(b), sub: '', chars: chars.filter((c) => c.strokes >= b[0] && c.strokes <= b[1]) })).filter((p) => p.chars.length > 0)} />
          ))}
        </>
      )}
      {st.tab === 2 && (
        <>
          <p class="small muted">Chữ ít nét dễ viết hơn — nên bắt đầu từ nhóm đầu. Trong mỗi nhóm, chữ thông dụng (HSK thấp) đứng trước.</p>
          {STROKE_BUCKETS.map((b) => {
            const chars = index.filter((c) => c.strokes >= b[0] && c.strokes <= b[1])
            return chars.length > 0 && (
              <GroupSection key={b[0]} id={`S${b[0]}`} title={bucketName(b)} subtitle={`${chars.length} chữ`} chars={chars} practiced={practiced} folds={folds} onPick={pick}
                parts={groupInOrder(chars, (c) => c.strokes).sort((x, y) => x[0] - y[0]).map(([n, list]) => ({ key: `S${b[0]}-${n}`, title: `${n} nét`, sub: '', chars: list }))} />
            )
          })}
        </>
      )}
      {st.tab === 3 && <LearnedTab index={index} learned={learned} practiced={practiced} onPick={pick} />}
      {st.tab === 4 && <PracticedTab index={index} practiced={practiced} onPick={pick} />}
    </Page>
  )
}

/** Thẻ của một cấp / nhóm số nét: bấm thì xổ ra các phần, mỗi phần xổ tiếp ra lưới chữ. */
function GroupSection({ id, title, subtitle, chars, parts, practiced, folds, onPick }: {
  id: string; title: string; subtitle: string; chars: R.WritingChar[]; parts: Part[]; practiced: Map<string, number>; folds: ReturnType<typeof useFolds>; onPick: (ch: string) => void
}) {
  const count = (cs: R.WritingChar[]) => cs.filter((c) => practiced.has(c.ch)).length
  const done = count(chars)
  const open = folds.has(id)
  // Mở nhóm là thấy chữ ngay: mở luôn phần đầu tiên chưa luyện hết (kể cả phần con của nó), trừ khi đã có phần đang mở.
  const first = (ps?: Part[]): string[] => {
    if (!ps || ps.some((p) => folds.has(p.key))) return []
    const p = ps.find((x) => count(x.chars) < x.chars.length) ?? ps[0]
    return [p.key, ...first(p.parts)]
  }
  const rows = (ps: Part[]) => (
    <div class="fold-list">
      {ps.map((p) => {
        const n = count(p.chars)
        return (
          <FoldRow key={p.key} title={p.title} sub={`${p.sub && `${p.sub}, `}${n ? `đã luyện ${n}/` : ''}${p.chars.length} chữ`.replace(/^đ/, 'Đ')} done={n === p.chars.length} on={folds.has(p.key)} onToggle={() => folds.toggle(p.key, first(p.parts))}>
            {() => (p.parts ? rows(p.parts) : <div class="fold-pad">{p.body?.() ?? <CharGrid chars={p.chars} practiced={practiced} onPick={onPick} />}</div>)}
          </FoldRow>
        )
      })}
    </div>
  )
  return (
    <section class="card level-card">
      <button type="button" class="level-head" aria-expanded={open} onClick={() => folds.toggle(id, first(parts))}>
        <div class="grow">
          <div class="level-name">{title}</div>
          <div class="small muted">{subtitle}</div>
          <Progress value={done / Math.max(1, chars.length)} />
          <div class="label">Đã luyện {done}/{chars.length} chữ</div>
        </div>
        <ChevronDown class="chev" />
      </button>
      <Fold open={open}>{() => rows(parts)}</Fold>
    </section>
  )
}

/** Nhóm chữ gập riêng thành một thẻ (chữ đã học, đã luyện). */
function CharFold({ id, title, chars, practiced, folds, onPick }: { id: string; title: string; chars: R.WritingChar[]; practiced: Map<string, number>; folds: ReturnType<typeof useFolds>; onPick: (ch: string) => void }) {
  const done = chars.filter((c) => practiced.has(c.ch)).length
  return (
    <FoldCard pad title={title} sub={`Đã luyện ${done}/${chars.length} chữ`} done={done === chars.length} on={folds.has(id)} onToggle={() => folds.toggle(id)}>
      {() => <CharGrid chars={chars} practiced={practiced} onPick={onPick} />}
    </FoldCard>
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
  const levels = groupInOrder(chars, (c) => c.level)
  const folds = useFolds('writing-learned', () => levels.slice(0, 1).map(([l]) => `K${l}`))
  if (!chars.length) return <EmptyState title="Chưa có chữ nào" body="Học xong bài từ vựng đầu tiên, các chữ trong bài sẽ xuất hiện ở đây để bạn luyện viết." />
  return (
    <>
      <p class="small muted">{chars.length} chữ trong các từ bạn đã học. Chữ chưa có dấu ✓ là chữ chưa tự viết lần nào.</p>
      {levels.map(([level, list]) => <CharFold key={level} id={`K${level}`} title={R.levelName(level)} chars={list} practiced={practiced} folds={folds} onPick={onPick} />)}
    </>
  )
}

function PracticedTab({ index, practiced, onPick }: { index: R.WritingChar[]; practiced: Map<string, number>; onPick: (ch: string) => void }) {
  const byCh = new Map(index.map((c) => [c.ch, c]))
  const list = [...practiced].sort((a, b) => b[1] - a[1]).flatMap(([ch]) => (byCh.has(ch) ? [byCh.get(ch)!] : []))
  const startOfToday = new Date().setHours(0, 0, 0, 0)
  const today = list.filter((c) => practiced.get(c.ch)! >= startOfToday)
  const earlier = list.filter((c) => practiced.get(c.ch)! < startOfToday)
  const folds = useFolds('writing-done', () => [today.length ? 'today' : 'earlier'])
  if (!list.length) return <EmptyState title="Chưa luyện chữ nào" body={'Chọn một chữ, bấm "Tự viết" và viết hết các nét — chữ đó sẽ được lưu ở đây.'} />
  return (
    <>
      {today.length > 0 && <CharFold id="today" title="Hôm nay" chars={today} practiced={practiced} folds={folds} onPick={onPick} />}
      {earlier.length > 0 && <CharFold id="earlier" title="Trước đó, mới nhất đứng trước" chars={earlier} practiced={practiced} folds={folds} onPick={onPick} />}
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
