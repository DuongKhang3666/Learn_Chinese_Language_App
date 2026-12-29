import { useMemo } from 'preact/hooks'
import { ChevronRight, Lightbulb } from 'lucide-preact'
import { content, type Extra } from '../data/content'
import { confuseData, extraFlag, fillQuestions, isPunct, join, mistakeData, type FillQuestion, type Mistake } from '../data/extras'
import * as R from '../data/repo'
import { flags, setFlag, userVersion } from '../data/user'
import { evenRanges, FOLD_FROM } from '../data/folds'
import { Card, EmptyState, ExampleRow, Page, PinyinText, SpeakButton } from '../ui/components'
import { FoldCard, useFolds } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Cloze, Fold, Swap, Tick } from '../ui/motion'
import { nav } from '../ui/router'
import { Drill, Options } from './Drill'

// Từ dễ nhầm và Tìm chỗ sai. Port 1:1 từ Android: ui/practice/TrapScreens.kt

const done = (e: Extra) => flags.has(extraFlag(e))
/** Câu / nhóm chưa làm đúng lần nào đứng trước, trong mỗi nửa thì trộn. */
const freshFirst = (es: Extra[]) => R.shuffle(es).sort((a, b) => Number(done(a)) - Number(done(b)))
const QUIZ_SIZE = 10

const LEVELS = [1, 2, 3, 4, 5, 6, 7]

// ====================================================================== từ dễ nhầm

export function ConfuseList() {
  userVersion.value
  const [level, setLevel] = useLevel(LEVELS)
  const all = useMemo(() => content.extras('cf'), [])
  const rows = all.filter((e) => e.level === level)
  const parts = evenRanges(rows.length, rows.length > FOLD_FROM ? 10 : FOLD_FROM).map(([a, b]) => ({ name: `Nhóm ${a + 1}–${b}`, rows: rows.slice(a, b) }))
  // Mở sẵn phần có nhóm chưa làm đúng đầu tiên.
  const folds = useFolds(`confuse${level}`, () => [(parts.find((p) => !p.rows.every(done)) ?? parts[0]).name])
  const row = (e: Extra) => (
    <button type="button" class="list-row" key={e.id} onClick={() => nav.go(`/confuse/${e.id}`)}>
      <span class="grow"><span class="title-l block" lang="zh-CN">{e.title}</span><span class="small muted block">{confuseData(e).tip}</span></span>
      <Tick id={extraFlag(e)} done={done(e)} label="Đã làm đúng" />
      <ChevronRight size={20} class="muted" />
    </button>
  )
  return (
    <Page title="Từ dễ nhầm" footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/confuse-quiz/l${level}`)}>Luyện 10 câu {R.levelName(level)}</button>}>
      <p class="muted">{all.length} nhóm từ gần nghĩa hay dùng lẫn. Mỗi nhóm có cách phân biệt, ví dụ và câu điền từ.</p>
      <LevelChips value={level} levels={LEVELS} onChange={setLevel} />
      <Swap on={level}>{parts.length === 1 ? <Card class="word-group">{rows.map(row)}</Card> : parts.map((p) => (
        <FoldCard key={p.name} title={p.name} sub={<span lang="zh-CN">{p.rows.map((e) => e.title).join('，')}</span>} done={p.rows.every(done)} on={folds.has(p.name)} onToggle={() => folds.toggle(p.name)}>
          {() => <div class="fold-list">{p.rows.map(row)}</div>}
        </FoldCard>
      ))}</Swap>
    </Page>
  )
}

export function ConfusePage({ id }: { id: number }) {
  const e = useMemo(() => content.extra('cf', id), [id])
  if (!e) return <Page title="Từ dễ nhầm"><EmptyState title="Không có nhóm này" body="Hãy chọn nhóm khác trong danh sách." /></Page>
  const d = confuseData(e)
  const lessons = d.g.map((g) => content.grammar(g)).filter((g) => g != null)
  return (
    <Page title={e.title} footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/confuse-quiz/${id}`)}>Làm {d.q.length} câu điền từ</button>}>
      <Card tone="tertiary"><div class="row gap align-top"><Lightbulb size={20} /><div class="grow">{d.tip}</div></div></Card>
      {d.w.map((w) => (
        <Card key={w.w}>
          <div class="row gap">
            <div class="grow"><span class="headline" lang="zh-CN">{w.w}</span> <PinyinText pinyin={w.py} class="pinyin-m" /></div>
            <SpeakButton text={w.w} small />
          </div>
          <div>{w.d}</div>
          {w.ex.map(([zh, py, vi], i) => <ExampleRow key={i} zh={join(zh)} pinyin={py} vi={vi} />)}
        </Card>
      ))}
      {d.n.map((n, i) => <Card key={i} tone="tertiary">{n}</Card>)}
      {lessons.length > 0 && (
        <Card class="word-group">
          <div class="title-m pad">Bài ngữ pháp liên quan</div>
          {lessons.map((g) => (
            <button type="button" class="list-row" key={g.id} onClick={() => nav.go(`/grammar/${g.id}`)}><span class="grow">{g.title}</span><ChevronRight size={20} class="muted" /></button>
          ))}
        </Card>
      )}
    </Page>
  )
}

/** mode: "l3" = trộn các nhóm của HSK 3, "28" = một nhóm. */
export function ConfuseQuiz({ mode }: { mode: string }) {
  const one = !mode.startsWith('l')
  const make = () => one
    ? R.shuffle(fillQuestions([content.extra('cf', Number(mode))].filter((e) => e != null), R.shuffle))
    : freshFirst(content.extras('cf').filter((e) => e.level === Number(mode.slice(1)))).slice(0, QUIZ_SIZE).map((e) => R.shuffle(fillQuestions([e], R.shuffle))[0])
  return (
    <Drill<FillQuestion>
      store={`confuseQuiz${mode}`} title="Từ dễ nhầm" make={make}
      onAnswer={(q, ok) => { if (ok) setFlag(extraFlag(q.group)) }}
      view={(q, chosen, answer) => (
        <>
          <Card class="q-prompt">
            <div class="label">Chọn từ đúng cho chỗ trống</div>
            <div class="sent-l" lang="zh-CN"><Cloze text={q.before} full={chosen < 0 ? undefined : q.zh} /></div>
            <div class="center muted">{q.vi}</div>
          </Card>
          <Options wide answer={q.answer} chosen={chosen} onPick={(i) => answer(i, i === q.answer)} items={q.options.map((o) => <span class="title-l" lang="zh-CN">{o}</span>)} />
        </>
      )}
      explain={(q) => <><PinyinText pinyin={q.pinyin} class="small block" />{q.tip}.</>}
      review={(q) => <><span class="title-m" lang="zh-CN">{q.zh}</span><div class="small">{q.vi}</div><div class="small muted"><span lang="zh-CN">{q.group.title}</span>: {q.tip}</div></>}
    />
  )
}

// ====================================================================== tìm chỗ sai

export function MistakeTopics() {
  userVersion.value
  const [level, setLevel] = useLevel(LEVELS)
  const all = useMemo(() => content.extras('er'), [])
  const topics = useMemo(() => {
    const m = new Map<string, Extra[]>()
    all.filter((e) => e.level === level).forEach((e) => m.set(e.sub, [...(m.get(e.sub) ?? []), e]))
    return [...m]
  }, [level])
  const total = topics.reduce((n, [, es]) => n + es.length, 0)
  return (
    <Page title="Tìm chỗ sai" footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/mistakes/l${level}`)}>Làm {Math.min(QUIZ_SIZE, total)} câu {R.levelName(level)}</button>}>
      <p class="muted">Mỗi câu có một lỗi người học hay mắc. Chạm vào chỗ sai, app hiện câu đúng và lý do.</p>
      <LevelChips value={level} levels={LEVELS} onChange={setLevel} />
      <Swap on={level}><Card class="word-group">
        {topics.map(([code, es]) => (
          <button type="button" class="list-row" key={code} onClick={() => nav.go(`/mistakes/${code}-${level}`)}>
            <span class="grow"><span class="title-m block">{es[0].title}</span><span class="small muted block">Đã tìm đúng {es.filter(done).length}/{es.length} câu</span></span>
            <Tick id={`${code}-${level}`} done={es.every(done)} label="Đã xong" />
            <ChevronRight size={20} class="muted" />
          </button>
        ))}
      </Card></Swap>
      <button type="button" class="btn outlined block" onClick={() => nav.go('/mistakes/all')}>Trộn mọi cấp đã học</button>
    </Page>
  )
}

interface MQ { e: Extra; d: Mistake }

/** code: all = trộn các cấp vừa sức, l3 = mọi lỗi của HSK 3, <chủ đề>-3 = một loại lỗi của HSK 3. */
export function MistakeDrill({ code }: { code: string }) {
  const make = (): MQ[] => {
    const all = content.extras('er')
    // Trộn: chỉ lấy câu không vượt quá cấp đang học một bậc, để từ trong câu không quá lạ.
    const pool = code === 'all' ? all.filter((e) => e.level <= Math.max(3, R.currentLevel() + 1))
      : /^l\d$/.test(code) ? all.filter((e) => e.level === Number(code[1])) : all.filter((e) => `${e.sub}-${e.level}` === code)
    return freshFirst(pool).slice(0, /-/.test(code) ? 15 : QUIZ_SIZE).map((e) => ({ e, d: mistakeData(e) }))
  }
  return (
    <Drill<MQ>
      store={`mistakes${code}`} title="Tìm chỗ sai" make={make}
      onAnswer={(q, ok) => { if (ok) setFlag(extraFlag(q.e)) }}
      view={({ d }, chosen, answer) => (
        <>
          <Card class="q-prompt">
            <div class="label">Chạm vào chỗ sai trong câu</div>
            <div class="wrong-sent" lang="zh-CN">
              {d.w.map((t, i) => (isPunct(t) ? <span key={i} class="title-l">{t}</span> : (
                <button type="button" key={i} disabled={chosen >= 0} onClick={() => answer(i, d.b.includes(i))}
                  class={`wtoken ${chosen >= 0 && d.b.includes(i) ? 'bad' : chosen === i ? 'missed' : ''}`}>{t}</button>
              )))}
            </div>
            <div class="center muted">{d.vi}</div>
          </Card>
          <Fold open={chosen >= 0}>{() => (
            <Card tone="secondary">
              <div class="label">Câu đúng</div>
              <ExampleRow zh={join(d.zh)} pinyin={d.py} vi={d.vi} />
            </Card>
          )}</Fold>
        </>
      )}
      explain={({ d }) => d.n}
      review={({ d }) => <><s class="muted" lang="zh-CN">{d.w.join('')}</s><div class="title-m" lang="zh-CN">{join(d.zh)}</div><div class="small muted">{d.n}</div></>}
    />
  )
}
