import { useMemo, useState } from 'preact/hooks'
import { Check } from 'lucide-preact'
import { content } from '../data/content'
import * as R from '../data/repo'
import { speak } from '../data/tts'
import { flags, userVersion } from '../data/user'
import { Card, ExampleRow, Page, Progress, TtsWarning } from '../ui/components'
import { AnswerSheet, answerFeedback, Celebrate } from '../ui/feedback'
import { FoldGroups } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Step } from '../ui/motion'
import { nav } from '../ui/router'

interface GrammarExample { zh: string; tokens: string[]; pinyin: string; vi: string }

const PUNCT_ONLY = /^[\p{P}\p{S}]+$/u

function parseExamples(json: string): GrammarExample[] {
  try {
    return (JSON.parse(json) as { zh: string; py?: string; vi?: string }[]).map((o) => {
      const parts = o.zh.trim().split(/\s+/)
      // Dấu câu không đưa vào bài sắp xếp, chỉ các từ.
      return { zh: parts.join(''), tokens: parts.filter((p) => !PUNCT_ONLY.test(p)), pinyin: o.py ?? '', vi: o.vi ?? '' }
    })
  } catch {
    return []
  }
}

/** Văn bản có **in đậm**. */
function RichText({ text }: { text: string }) {
  return <p class="body-l">{text.split('**').map((p, i) => (i % 2 ? <b key={i}>{p}</b> : p))}</p>
}

export function Grammar({ id }: { id: number }) {
  const g = useMemo(() => content.grammar(id), [id])
  const examples = useMemo(() => (g ? parseExamples(g.examples) : []), [g])
  const [mode, setMode] = useState<'read' | 'practice' | 'done'>('read')
  const [next, setNext] = useState<R.PathItem | null>(null)

  if (!g) return <Page title="Ngữ pháp"><p>Không tìm thấy bài ngữ pháp.</p></Page>
  const title = `Ngữ pháp · ${R.levelName(g.level)}`

  if (mode === 'done') {
    return (
      <Page phase="done" title={title}>
        <div class="result">
          <Celebrate />
          <div class="title-l center">Hoàn thành: {g.title}</div>
          <Card tone="secondary">
            <div class="label">Ghi nhớ</div>
            <div class="title-m">{g.pattern}</div>
          </Card>
          {next && <button type="button" class="btn filled block" onClick={() => nav.replace(R.itemRoute(next))}>Tiếp theo: {R.itemLabel(next)}</button>}
          <button type="button" class="btn outlined block" onClick={() => setMode('read')}>Xem lại bài</button>
          <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
        </div>
      </Page>
    )
  }

  if (mode === 'practice') {
    return (
      <OrderingPractice title={title} onBack={() => setMode('read')} examples={examples} onDone={() => { R.completeGrammar(g.id); setNext(R.nextItem()); setMode('done') }} />
    )
  }

  return (
    <Page phase="read" title={title} footer={
      <button type="button" class="btn filled block lg" disabled={examples.length === 0} onClick={() => setMode('practice')}>Luyện tập: sắp xếp câu</button>
    }>
      <TtsWarning />
      <h2 class="headline" lang="vi">{g.title}</h2>
      <div class="pattern" lang="zh-CN">{g.pattern}</div>
      {g.body.split('\n').filter((l) => l.trim()).map((l, i) => <RichText key={i} text={l.trim()} />)}
      <h3 class="section-title">Ví dụ</h3>
      <Card>
        <div class="examples flush">
          {examples.map((ex, i) => <ExampleRow key={i} zh={ex.zh} pinyin={ex.pinyin} vi={ex.vi} />)}
        </div>
      </Card>
    </Page>
  )
}

/** Bài tập: chạm các từ theo đúng thứ tự để tạo thành câu. */
function OrderingPractice({ title, onBack, examples, onDone }: { title: string; onBack: () => void; examples: GrammarExample[]; onDone: () => void }) {
  // Chỉ dùng câu có từ 3 phần trở lên cho bài sắp xếp.
  const items = useMemo(() => {
    const long = examples.filter((e) => e.tokens.length >= 3)
    return long.length ? long : examples
  }, [examples])
  const [index, setIndex] = useState(0)
  const [chosen, setChosen] = useState<number[]>([])
  const [checked, setChecked] = useState<boolean | null>(null)
  const ex = items[index]
  const pool = useMemo(() => {
    const idx = ex.tokens.map((_, i) => i)
    let s = R.shuffle(idx)
    for (let t = 0; t < 5 && ex.tokens.length > 1 && s.every((v, i) => v === i); t++) s = R.shuffle(idx)
    return s
  }, [index])

  const nextSentence = () => {
    if (index + 1 >= items.length) return onDone()
    setIndex(index + 1); setChosen([]); setChecked(null)
  }
  const check = () => {
    const ok = chosen.map((i) => ex.tokens[i]).join('') === ex.tokens.join('')
    setChecked(ok)
    answerFeedback(ok)
    speak(ex.zh)
  }

  return (
    <Page title={title} onBack={onBack} step={[index + 1, items.length]} footer={checked === null ? (
      <button type="button" class="btn filled block lg" disabled={chosen.length !== ex.tokens.length} onClick={check}>Kiểm tra</button>
    ) : (
      <AnswerSheet ok={checked} next={index + 1 < items.length ? 'Câu tiếp' : 'Hoàn thành'} onNext={nextSentence}>
        <div class="title-m" lang="zh-CN">{ex.zh}</div>
        <div>{ex.pinyin}</div>
        {!checked && <button type="button" class="link-like small" onClick={() => { setChosen([]); setChecked(null) }}><u>Xếp lại câu này</u></button>}
      </AnswerSheet>
    )}>
      <h2 class="title-m">Sắp xếp thành câu đúng</h2>
      <Step key={index}>
      <Card><div class="title-m">{ex.vi}</div></Card>
      <div class="answer-box" aria-label="Câu đang ghép">
        {chosen.map((i) => (
          <button type="button" key={i} class="token outlined" lang="zh-CN" onClick={() => checked === null && setChosen(chosen.filter((x) => x !== i))}>{ex.tokens[i]}</button>
        ))}
      </div>
      <div class="token-pool">
        {pool.filter((i) => !chosen.includes(i)).map((i) => (
          <button type="button" key={i} class="token filled" lang="zh-CN" onClick={() => { if (checked === null) { setChosen([...chosen, i]); speak(ex.tokens[i]) } }}>{ex.tokens[i]}</button>
        ))}
      </div>
      </Step>
    </Page>
  )
}

/** Mục lục ngữ pháp của một cấp, chia theo chặng trên lộ trình. */
export function GrammarList() {
  userVersion.value
  const all = useMemo(() => content.grammarAll(), [])
  const [level, setLevel] = useLevel()
  const rows = useMemo(() => all.filter((g) => g.level === level), [level])
  const groups = useMemo(() => {
    const units = new Map(content.lessons().filter((l) => l.level === level).map((l) => [l.lesson, l] as const))
    const m = new Map<number, { title: string; rows: typeof rows }>()
    rows.forEach((g) => {
      const u = units.get(g.afterLesson) ?? units.get(1)!
      const e = m.get(u.unitNo)
      if (e) e.rows.push(g); else m.set(u.unitNo, { title: u.unit, rows: [g] })
    })
    return [...m]
  }, [rows])
  const isDone = (g: { id: number }) => flags.has(R.grammarFlag(g.id))
  const done = rows.filter(isDone).length
  const next = rows.find((g) => !isDone(g))
  return (
    <Page title="Ngữ pháp">
      <LevelChips value={level} onChange={setLevel} />
      <Card>
        <div class="title-m">{R.levelName(level)}: đã học {done}/{rows.length} bài</div>
        <Progress value={done / rows.length} />
        {next && <button type="button" class="btn filled block" onClick={() => nav.go(`/grammar/${next.id}`)}>Học tiếp: {next.title}</button>}
      </Card>
      <FoldGroups store="grammar" level={level} open={groups.find(([, g]) => next && g.rows.includes(next))?.[0].toString()} groups={groups.map(([no, g]) => ({
        key: String(no), title: g.title, mark: <span class="icon-circle">{no}</span>, total: g.rows.length, done: g.rows.filter(isDone).length,
        body: () => g.rows.map((r) => (
          <button type="button" class="list-row" key={r.id} onClick={() => nav.go(`/grammar/${r.id}`)}>
            <span class="grow"><span class="title-m block">{r.title}</span><span class="small muted block">{r.pattern}</span></span>
            {isDone(r) && <Check size={20} class="ok-text" aria-label="Đã học" />}
          </button>
        )),
      }))} />
    </Page>
  )
}
