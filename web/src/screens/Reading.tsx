import { useEffect, useMemo, useState } from 'preact/hooks'
import { Volume2 } from 'lucide-preact'
import { content, type Reading as ReadingRow } from '../data/content'
import { readingGroups } from '../data/readings'
import * as R from '../data/repo'
import { settings } from '../data/settings'
import { speak, speakDialogue, spokenLine, stopSpeaking } from '../data/tts'
import { flags, userVersion } from '../data/user'
import { Card, Chip, Hanzi, LevelBadge, Page, PinyinText, Progress, SpeakButton, TtsWarning } from '../ui/components'
import { answerFeedback, Celebrate } from '../ui/feedback'
import { Fold, Swap, Tick, useLeave } from '../ui/motion'
import { FoldGroups } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Pic } from '../ui/pic'
import { nav } from '../ui/router'

type Tok = [string, string]
interface Para { t: Tok[]; vi: string; sp?: Tok[] }
interface Question { q: string; o: string[]; a: number }

const HAN = /\p{Script=Han}/u
const paraText = (p: Para) => p.t.map((x) => x[0]).join('')

function parse<T>(json: string): T[] {
  try { return JSON.parse(json) as T[] } catch { return [] }
}

export function Reading({ id }: { id: number }) {
  const r = useMemo(() => content.reading(id), [id])
  const paras = useMemo(() => (r ? parse<Para>(r.body) : []), [r])
  const questions = useMemo(() => (r ? parse<Question>(r.questions) : []), [r])
  const [showPy, setShowPy] = useState(() => (r?.level ?? 1) <= 3)
  const [showVi, setShowVi] = useState(false)
  const [answers, setAnswers] = useState<Record<number, number>>({})
  const [done, setDone] = useState(false)
  const [next, setNext] = useState<R.PathItem | null>(null)
  const [lookup, setLookup] = useState<Tok | null>(null)
  useEffect(() => () => stopSpeaking(), [])

  if (!r) return <Page title="Bài đọc"><p>Không tìm thấy bài đọc.</p></Page>
  const title = `Bài đọc · ${R.levelName(r.level)}`

  if (done) {
    const correct = questions.filter((q, i) => answers[i] === q.a).length
    return (
      <Page phase="done" title={title}>
        <div class="result">
          <Celebrate />
          <div class="title-l center">Hoàn thành: {r.title}</div>
          {questions.length > 0 && <div class="title-m">Trả lời đúng {correct}/{questions.length} câu</div>}
          {next && <button type="button" class="btn filled block" onClick={() => nav.replace(R.itemRoute(next))}>Tiếp theo: {R.itemLabel(next)}</button>}
          <button type="button" class="btn outlined block" onClick={() => { setAnswers({}); setDone(false) }}>Đọc lại bài</button>
          <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
        </div>
      </Page>
    )
  }

  const allAnswered = questions.every((_, i) => i in answers)
  const chars = paras.reduce((n, p) => n + [...paraText(p)].filter((c) => HAN.test(c)).length, 0)

  return (
    <Page phase="read" title={title} footer={
      <button
        type="button" class="btn filled block lg" disabled={!allAnswered}
        onClick={() => { R.completeReading(r.id); setNext(R.nextItem()); setDone(true) }}
      >
        {allAnswered ? 'Hoàn thành bài đọc' : 'Trả lời hết câu hỏi để hoàn thành'}
      </button>
    }>
      <TtsWarning />
      <div class="row gap">
        <div class="grow">
          <h2 class="headline" lang="zh-CN">{r.titleZh}</h2>
          <div class="title-m muted">{r.title}</div>
        </div>
        <LevelBadge level={r.level} />
      </div>
      <div class="small muted">{chars} chữ · chạm vào một từ để xem nghĩa</div>
      <div class="row gap wrap-row">
        <Chip selected={showPy} onClick={() => setShowPy(!showPy)}>Pinyin</Chip>
        <Chip selected={showVi} onClick={() => setShowVi(!showVi)}>Bản dịch</Chip>
        <span class="grow" />
        <button type="button" class="btn tonal sm" onClick={() => speakDialogue(paras.map((p) => [(p.sp ?? []).map((x) => x[0]).join(""), paraText(p)] as [string, string]))}><Volume2 size={18} /> Nghe cả bài</button>
      </div>

      <Card>
        <Swap fade on={Number(showPy)}><div class="reading">
          {paras.map((p, i) => (
            <div class={`reading-para ${spokenLine.value === i ? 'spoken' : ''}`} key={i}>
              <div class="row gap align-top">
                <div class={`reading-text ${showPy ? 'ruby' : ''}`} lang="zh-CN">
                  {p.sp && <TokenView tok={[p.sp.map((x) => x[0]).join('') + '：', p.sp.map((x) => x[1]).join(' ')]} showPy={showPy} bold />}
                  {groupTokens(p.t).map((g, j) => (
                    <span class="tok-group" key={j}>
                      {g.map((t, k) => <TokenView key={k} tok={t} showPy={showPy} onClick={t[1] ? () => { setLookup(t); speak(t[0]) } : undefined} />)}
                    </span>
                  ))}
                </div>
                <button type="button" class="icon-btn" aria-label="Nghe đoạn này" onClick={() => speak(paraText(p))}><Volume2 size={20} /></button>
              </div>
              {p.vi && <Fold open={showVi}>{() => <div class="reading-vi">{p.vi}</div>}</Fold>}
            </div>
          ))}
        </div></Swap>
      </Card>

      {questions.length > 0 && <h3 class="section-title">Câu hỏi đọc hiểu</h3>}
      {questions.map((q, qi) => {
        const chosen = answers[qi]
        return (
          <Card key={qi}>
            <div class="title-s">{qi + 1}. {q.q}</div>
            <div class="reading-options">
              {q.o.map((opt, oi) => {
                const state = chosen === undefined ? '' : oi === q.a ? 'correct' : oi === chosen ? 'wrong' : ''
                return (
                  <button
                    type="button" key={oi} class={`option left ${state}`} disabled={chosen !== undefined && !state}
                    onClick={() => { if (chosen === undefined) { answerFeedback(oi === q.a); setAnswers({ ...answers, [qi]: oi }) } }}
                  >
                    <span class="grow">{String.fromCharCode(65 + oi)}. {opt}</span>
                  </button>
                )
              })}
            </div>
          </Card>
        )
      })}

      {lookup && <WordLookup tok={lookup} onClose={() => setLookup(null)} />}
    </Page>
  )
}

/** Gộp dấu câu với từ đứng cạnh (ngoặc mở với từ sau) để dấu câu không rơi xuống đầu dòng. */
export function groupTokens(tokens: Tok[]): Tok[][] {
  const out: Tok[][] = []
  let open = false
  for (const t of tokens) {
    const opening = !t[1] && /^[“‘《（【]/.test(t[0])
    if (out.length > 0 && (open || (!t[1] && !opening))) out[out.length - 1].push(t)
    else out.push([t])
    open = opening
  }
  return out
}

function TokenView({ tok, showPy, bold = false, onClick }: { tok: Tok; showPy: boolean; bold?: boolean; onClick?: () => void }) {
  const body = (
    <>
      {showPy && <PinyinText pinyin={tok[1] || ' '} class="tok-py" colored={settings.value.toneColors} />}
      <span class="tok-zh">{tok[0]}</span>
    </>
  )
  if (!onClick) return <span class={`tok ${bold ? 'bold' : ''}`}>{body}</span>
  return <button type="button" class="tok word" onClick={onClick}>{body}</button>
}

function WordLookup({ tok, onClose }: { tok: Tok; onClose: () => void }) {
  const hit = useMemo(() => R.suggest(tok[0]), [tok[0]])
  const word = useMemo(() => content.wordBySimplified(tok[0]), [tok[0]])
  const s = settings.value
  const ref = useLeave<HTMLDivElement>('leave-fade')
  return (
    <div ref={ref} class="scrim bottom" onClick={onClose}>
      <div class="dialog" role="dialog" aria-modal="true" aria-label={tok[0]} onClick={(e) => e.stopPropagation()}>
        <div class="row gap between">
          <Hanzi text={tok[0]} small />
          <SpeakButton text={tok[0]} />
        </div>
        <PinyinText pinyin={hit?.pinyin || tok[1]} class="pinyin-m" colored={s.toneColors} />
        {hit?.level ? <div><LevelBadge level={hit.level} /></div> : null}
        {s.showHanViet && word?.hanViet && <div class="hanviet left">Hán Việt: {word.hanViet.toUpperCase()}</div>}
        <p>{hit ? hit.meaning : 'Không tìm thấy trong từ điển.'}</p>
        <div class="row end gap">
          <button type="button" class="btn text" onClick={() => { onClose(); nav.go(`/word/${tok[0]}`) }}>Chi tiết</button>
          <button type="button" class="btn text" onClick={onClose}>Đóng</button>
        </div>
      </div>
    </div>
  )
}

/** Bài đọc của một cấp, chia theo thể loại. */
export function ReadingList() {
  userVersion.value
  const all = useMemo<ReadingRow[]>(() => content.readingsAll(), [])
  const [level, setLevel] = useLevel()
  const rows = useMemo(() => all.filter((r) => r.level === level), [level])
  const isRead = (r: ReadingRow) => flags.has(R.readingFlag(r.id))
  const done = rows.filter(isRead).length
  const next = rows.find((r) => !isRead(r))
  return (
    <Page title="Bài đọc">
      <LevelChips value={level} onChange={setLevel} />
      <Card>
        <div class="row gap">
          <div class="grow">
            <div class="title-m">{R.levelName(level)}: đã đọc {done}/{rows.length} bài</div>
            <div class="small muted">Mỗi bài chỉ dùng từ đã học đến vị trí đó trên lộ trình.</div>
          </div>
        </div>
        <Progress value={done / rows.length} />
        {next && <button type="button" class="btn filled block" onClick={() => nav.go(`/reading/${next.id}`)}>Đọc tiếp: {next.title}</button>}
      </Card>
      <Swap on={level}><FoldGroups store="readings" level={level} open={next?.kind} groups={readingGroups(rows).map((g) => ({
        key: g.code, title: g.label, mark: <Pic e={g.icon} size={40} />, total: g.rows.length, done: g.rows.filter(isRead).length,
        body: () => g.rows.map((r) => (
          <button type="button" class="list-row" key={r.id} onClick={() => nav.go(`/reading/${r.id}`)}>
            <span class="grow"><span class="title-m block" lang="zh-CN">{r.titleZh}</span><span class="small muted block">{r.title}, sau bài {r.afterLesson}</span></span>
            <Tick id={R.readingFlag(r.id)} done={isRead(r)} label="Đã đọc" />
          </button>
        )),
      }))} /></Swap>
    </Page>
  )
}
