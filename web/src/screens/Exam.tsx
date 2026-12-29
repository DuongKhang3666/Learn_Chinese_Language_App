import { useEffect, useMemo, useState } from 'preact/hooks'
import { Volume2 } from 'lucide-preact'
import { content } from '../data/content'
import * as X from '../data/exam'
import * as R from '../data/repo'
import { settings } from '../data/settings'
import { speakDialogue, stopSpeaking } from '../data/tts'
import { Card, Chip, Dialog, Page, PinyinText, Progress, TtsWarning } from '../ui/components'
import { answerFeedback, Celebrate, CountUp } from '../ui/feedback'
import { hasPic, isPhoto, picOnly, PicText, tileSize } from '../ui/pic'
import { Step } from '../ui/motion'
import { nav, useKept } from '../ui/router'

// Port 1:1 từ Android: ui/practice/ExamScreen.kt

type Mode = 'exam' | 'practice'
interface EState {
  phase: 'setup' | 'run' | 'grade' | 'result'
  id: number
  mode: Mode
  section: number
  page: number
  answers: X.Answers
  self: X.SelfScores
  /** Số lần đã nghe, theo khoá nhóm / câu. */
  plays: Record<string, number>
  endsAt: number
}

const DRAFT = 'exam.draft'
const MAX_PLAYS = 2
const paperBest = (id: number) => Number(localStorage.getItem(`exam.paper.${id}`) ?? -1)

function saveBest(id: number, level: number, score: number) {
  localStorage.setItem(`exam.paper.${id}`, String(Math.max(paperBest(id), score)))
  localStorage.setItem(`exam.best.${level}`, String(Math.max(Number(localStorage.getItem(`exam.best.${level}`) ?? -1), score)))
}

const pagesOf = (s: X.ExamSection) => s.p.flatMap((p, pi) => p.g.map((g, gi) => ({ p, pi, g, gi })))

/** Thứ tự câu đầu tiên của mỗi nhóm trong một phần thi (đánh số câu như đề in). */
function firstNumber(s: X.ExamSection, page: number) {
  return 1 + pagesOf(s).slice(0, page).reduce((n, x) => n + x.g.i.length, 0)
}

const Text = ({ t, cls = '', size }: { t: X.ExamText; cls?: string; size?: number }) => {
  if (typeof t === 'string' && hasPic(t)) return <PicText t={t} size={size ?? (isPhoto(t) ? 220 : picOnly(t) ? 88 : 48)} />
  if (typeof t === 'string') return <span class={cls} lang="zh-CN">{t.split('\n').map((x, i) => <>{i > 0 && <br />}{x}</>)}</span>
  return (
    <span class={`reading-text ruby exam-ruby ${cls}`} lang="zh-CN">
      {t.map(([zh, py], i) => (
        <span class="tok" key={i}>
          <PinyinText pinyin={py || ' '} class="tok-py" colored={settings.value.toneColors} />
          <span class="tok-zh">{zh}</span>
        </span>
      ))}
    </span>
  )
}

const allPics = (l: X.ExamText[]) => l.every((t) => typeof t === 'string' && picOnly(t))
const letter = (i: number) => String.fromCharCode(65 + i)

function GroupView({ listening, part, group, base, first, st, set, reveal }: {
  listening: boolean; part: X.ExamPart; group: X.ExamGroup; base: string; first: number
  st: EState; set: (p: Partial<EState>) => void; reveal: boolean
}) {
  const limited = st.mode === 'exam' && st.phase === 'run'
  const single = group.i.length === 1 ? group.i[0] : null
  const play = (key: string, lines: [string, string][]) => {
    const n = st.plays[key] ?? 0
    if (limited && n >= MAX_PLAYS) return
    if (limited) set({ plays: { ...st.plays, [key]: n + 1 } })
    speakDialogue(lines)
  }
  const PlayButton = ({ k, lines, label }: { k: string; lines: [string, string][]; label: string }) => {
    const left = MAX_PLAYS - (st.plays[k] ?? 0)
    return (
      <button type="button" class="btn tonal sm-text" disabled={limited && left <= 0} onClick={() => play(k, lines)}>
        <Volume2 size={18} /> {label}{limited && ` (còn ${Math.max(0, left)} lần)`}
      </button>
    )
  }
  const answer = (key: string, v: number | string, it: X.ExamItem) => {
    if (reveal) return
    if (st.mode === 'practice' && typeof v === 'number') {
      if (st.answers[key] !== undefined) return
      answerFeedback(v === it.r)
    }
    set({ answers: { ...st.answers, [key]: v } })
  }
  const bankLong = group.b?.some((b) => (typeof b === 'string' ? b.length : b.length * 2) > 12)

  return (
    <>
      {listening && group.a && (
        <Card>
          <PlayButton k={base} label="Nghe" lines={single?.s ? [...group.a, ['', single.s]] : group.a} />
          {reveal && <div class="mt8">{group.a.map(([sp, t], i) => <p key={i} class="small" lang="zh-CN">{sp && <b>{sp}：</b>}{t}</p>)}</div>}
        </Card>
      )}
      {!listening && group.a && (
        <Card>
          <PlayButton k={base} label="Nghe đoạn văn" lines={group.a} />
          {reveal && group.a.map(([, t], i) => <p key={i} lang="zh-CN">{t}</p>)}
        </Card>
      )}
      {group.t && <Card class="exam-passage">{group.t.map((t, i) => <p key={i}><Text t={t} /></p>)}</Card>}
      {group.b && (
        <Card class={allPics(group.b) ? 'exam-bank pics' : bankLong ? 'exam-bank long' : 'exam-bank'}>
          {group.b.map((b, i) => (
            <div key={i} class="bank-row"><b>{letter(i)}</b> <Text t={b} size={allPics(group.b!) ? tileSize(b as string) : undefined} /></div>
          ))}
        </Card>
      )}
      {group.i.map((it, ii) => {
        const key = `${base}.${ii}`
        const a = st.answers[key]
        const show = reveal || (st.mode === 'practice' && a !== undefined && typeof a === 'number')
        const choices = it.o ?? group.b
        const hideQ = listening && !!it.s && !show
        return (
          <Card key={key} class="exam-item">
            <div class="row gap top">
              <b class="exam-no">{first + ii}</b>
              <div class="grow">
                {it.a && <PlayButton k={key} label="Nghe" lines={it.a} />}
                {it.s && !single && <PlayButton k={key} label="Nghe câu hỏi" lines={[['', it.s]]} />}
                {it.a && show && it.a.map(([sp, t], i) => <p key={i} class="small" lang="zh-CN">{sp && <b>{sp}：</b>}{t}</p>)}
                {it.q && !hideQ && <div class="exam-q"><Text t={it.q} /></div>}
                {it.w && <div class="label mt8">Từ bắt buộc: <b lang="zh-CN">{it.w}</b></div>}
              </div>
            </div>
            {choices && (
              <div class={it.o ? (allPics(it.o) ? 'options pics' : 'options') : 'letter-row'}>
                {choices.map((o, oi) => {
                  const state = show ? (oi === it.r ? 'correct' : oi === a ? 'wrong' : '') : oi === a ? 'picked' : ''
                  return it.o
                    ? <button type="button" key={oi} class={`option left ${state}`} onClick={() => answer(key, oi, it)}><b>{letter(oi)}</b> <Text t={o} size={allPics(it.o) ? tileSize(o as string) : undefined} /></button>
                    : <button type="button" key={oi} class={`option letter ${state}`} aria-label={`Đáp án ${letter(oi)}`} onClick={() => answer(key, oi, it)}>{letter(oi)}</button>
                })}
              </div>
            )}
            {(part.k === 'type' || part.k === 'short') && (
              <input class="input" lang="zh-CN" autocomplete="off" autocapitalize="off" readOnly={reveal} value={(a as string) ?? ''} aria-label={`Trả lời câu ${first + ii}`}
                placeholder={part.k === 'type' ? 'Gõ chữ Hán' : 'Trả lời bằng tiếng Trung'} onInput={(e) => answer(key, e.currentTarget.value, it)} />
            )}
            {part.k === 'write' && (
              <>
                <textarea class="input" rows={it.n ? 8 : 2} lang="zh-CN" readOnly={reveal} value={(a as string) ?? ''} aria-label={`Bài viết câu ${first + ii}`}
                  placeholder="Viết ở đây (hoặc viết ra giấy)" onInput={(e) => answer(key, e.currentTarget.value, it)} />
                {it.n && <div class="label">{X.hanCount((a as string) ?? '')}/{it.n} chữ</div>}
              </>
            )}
            {part.k === 'speak' && !reveal && <p class="small muted">Nói to câu trả lời. Nộp bài xong, bạn nghe bài mẫu và tự chấm.</p>}
            {reveal && it.x && (
              <div class="exam-sample">
                <div class="label">{part.k === 'type' || part.k === 'short' ? 'Đáp án' : 'Bài mẫu'}</div>
                {it.x.split('\n').map((l, i) => <p key={i} lang="zh-CN">{l}</p>)}
                {part.k === 'speak' && <button type="button" class="btn tonal" onClick={() => speakDialogue([['', it.x!]])}><Volume2 size={18} /> Nghe bài mẫu</button>}
              </div>
            )}
            {reveal && X.isSelfGraded(part.k) && <SelfGrade kind={part.k} it={it} a={a} value={st.self[key]} locked={st.phase !== 'grade'} onChange={(v) => set({ self: { ...st.self, [key]: v } })} />}
          </Card>
        )
      })}
    </>
  )
}

function SelfGrade({ kind, it, a, value, locked, onChange }: { locked: boolean; kind: X.PartKind; it: X.ExamItem; a?: number | string; value?: number; onChange: (v: number) => void }) {
  const steps = kind === 'short' ? [[0, 'Sai'], [1, 'Đúng']] as const : [[0, 'Chưa làm được'], [0.5, 'Tạm được'], [0.75, 'Khá'], [1, 'Tốt']] as const
  const now = value ?? X.itemScore(kind, it, a, undefined)
  return (
    <>
      <div class="label mt8">Tự chấm{kind !== 'short' && ': đủ ý, đúng ngữ pháp, dùng từ hợp, đủ số chữ'}</div>
      <div class="chips">{steps.map(([v, l]) => <Chip key={v} disabled={locked} selected={now === v} onClick={() => onChange(v)}>{l}</Chip>)}</div>
    </>
  )
}

export function Exam() {
  const papers = useMemo(() => content.exams().map((e) => ({ ...e, sections: JSON.parse(e.data) as X.ExamSection[] })), [])
  const [st, set] = useKept<EState>('exam', () => {
    try {
      const d = JSON.parse(localStorage.getItem(DRAFT) ?? 'null') as EState | null
      if (d && papers.some((p) => p.id === d.id)) return d
    } catch { /* bản nháp hỏng */ }
    return { phase: 'setup', id: 101, mode: 'exam', section: 0, page: 0, answers: {}, self: {}, plays: {}, endsAt: 0 }
  })
  const [now, setNow] = useState(Date.now())
  /** Vừa bấm Trước: nhóm câu trượt vào từ bên trái. */
  const [back, setBack] = useState(false)
  const [ask, setAsk] = useState<'' | 'leave' | 'next'>('')
  const paper = papers.find((p) => p.id === st.id) ?? papers[0]
  const running = st.phase === 'run'
  const timed = running && st.mode === 'exam'

  // Giữ bài làm dở để không mất khi lỡ đóng app.
  useEffect(() => {
    if (st.phase === 'setup' || st.phase === 'result') localStorage.removeItem(DRAFT)
    else localStorage.setItem(DRAFT, JSON.stringify(st))
  })
  useEffect(() => {
    if (!timed) return
    const t = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(t)
  }, [timed])
  useEffect(() => { if (timed && now >= st.endsAt) nextSection() }, [now])
  useEffect(() => () => stopSpeaking(), [])

  const start = (id: number) => {
    const p = papers.find((x) => x.id === id)!
    setNow(Date.now())
    set({ phase: 'run', id, section: 0, page: 0, answers: {}, self: {}, plays: {}, endsAt: Date.now() + p.sections[0].m * 60000 })
  }
  const finish = (self: X.SelfScores) => {
    stopSpeaking()
    if (st.mode === 'exam') saveBest(paper.id, paper.level, X.average(X.sectionScores(paper.sections, st.answers, self)))
    set({ phase: 'result', self })
    window.scrollTo(0, 0)
  }
  const nextSection = () => {
    stopSpeaking()
    setAsk('')
    setBack(false)
    if (st.section + 1 < paper.sections.length) {
      const s = st.section + 1
      setNow(Date.now())
      set({ section: s, page: 0, endsAt: Date.now() + paper.sections[s].m * 60000 })
    } else if (paper.sections.some((s) => s.p.some((p) => X.isSelfGraded(p.k)))) set({ phase: 'grade' })
    else finish(st.self)
    window.scrollTo(0, 0)
  }

  if (st.phase === 'setup') {
    const levels = [...new Set(papers.map((p) => p.level))]
    return (
      <Page phase="setup" title="Thi thử HSK" onBack={() => nav.back()}>
        <p class="body-l">Đề soạn theo cấu trúc bài thi HSK mới (thi chính thức từ 13/12/2026): đủ số câu, đúng dạng câu và thời gian từng phần. Đạt từ {X.PASS} điểm trở lên là đậu.</p>
        <TtsWarning />
        <div class="chips">
          <Chip selected={st.mode === 'exam'} onClick={() => set({ mode: 'exam' })}>Thi như thật</Chip>
          <Chip selected={st.mode === 'practice'} onClick={() => set({ mode: 'practice' })}>Luyện tập</Chip>
        </div>
        <p class="small muted">{st.mode === 'exam' ? 'Có tính giờ từng phần, mỗi bài nghe tối đa hai lần, nộp bài xong mới hiện đáp án.' : 'Không tính giờ, hiện đáp án ngay, nghe bao nhiêu lần cũng được. Không lưu điểm.'}</p>
        {levels.map((l) => (
          <Card key={l}>
            <div class="title-m">{R.levelName(l)}</div>
            <div class="small">{papers.find((p) => p.level === l)!.sections.map((s) => `${s.n} ${X.countItems(s)} câu, ${s.m} phút`).join(' · ')}</div>
            <div class="row gap mt8 wrap">
              {papers.filter((p) => p.level === l).map((p) => {
                const b = paperBest(p.id)
                return <button type="button" key={p.id} class="btn tonal" onClick={() => start(p.id)}>Đề {p.no}{b >= 0 && <b class={b >= X.PASS ? 'accent-ok' : 'accent-error'}> · {b}đ</b>}</button>
              })}
            </div>
          </Card>
        ))}
        <Card onClick={() => nav.go('/quick-test')}>
          <div class="title-m">Kiểm tra nhanh</div>
          <div class="small">Đề ngắn, câu lấy ngẫu nhiên nên mỗi lần một khác. Hợp để ôn lại từ và câu của một cấp.</div>
        </Card>
      </Page>
    )
  }

  const title = `${R.levelName(paper.level)} · Đề ${paper.no}`

  if (st.phase === 'grade' || st.phase === 'result') {
    const scores = X.sectionScores(paper.sections, st.answers, st.self)
    const total = X.average(scores)
    const grading = st.phase === 'grade'
    return (
      <Page phase={st.phase} title={title} onBack={() => (grading ? setAsk('leave') : set({ phase: 'setup' }))}
        footer={grading && <button type="button" class="btn filled block" onClick={() => finish(st.self)}>Xem kết quả</button>}>
        {grading ? <p class="body-l">So bài của bạn với bài mẫu rồi tự chấm. Phần trắc nghiệm app đã chấm xong.</p> : (
          <div class="result">
            <Celebrate seal="通过" party={total >= X.PASS} />
            <div class="display"><CountUp value={total} /> điểm</div>
            <div class="title-m center">{total >= X.PASS ? `Đậu! Bạn đã sẵn sàng cho ${R.levelName(paper.level)}.` : `Chưa đạt (cần ${X.PASS}). Xem lại câu sai rồi thử lại nhé.`}</div>
            <Card>
              {paper.sections.map((s, i) => <div class="score-row" key={i}><span>{s.n}</span><b class={scores[i] >= X.PASS ? 'accent-ok' : 'accent-error'}>{scores[i]}/100</b></div>)}
            </Card>
            <button type="button" class="btn filled block" onClick={() => set({ phase: 'setup' })}>Chọn đề khác</button>
          </div>
        )}
        {!grading && <h2 class="section-title">Xem lại câu sai</h2>}
        {paper.sections.map((s, si) => pagesOf(s).map(({ p, pi, g, gi }, page) => {
          const base = `${si}.${pi}.${gi}`
          const show = grading ? X.isSelfGraded(p.k) : g.i.some((it, ii) => X.itemScore(p.k, it, st.answers[`${base}.${ii}`], st.self[`${base}.${ii}`]) < 0.75)
          return show && (
            <div key={base} class="column gap">
              <div class="label mt12">{s.n} · Dạng {pi + 1}</div>
              <GroupView listening={s.n === 'Nghe'} part={p} group={g} base={base} first={firstNumber(s, page)} st={st} set={set} reveal />
            </div>
          )
        }))}
        {ask === 'leave' && <Dialog title="Bỏ bài thi?" body="Bài làm sẽ không được chấm điểm." confirm="Bỏ bài" onConfirm={() => { setAsk(''); set({ phase: 'setup' }) }} onCancel={() => setAsk('')} />}
      </Page>
    )
  }

  const s = paper.sections[st.section]
  const pages = pagesOf(s)
  const cur = pages[Math.min(st.page, pages.length - 1)]
  const left = Math.max(0, Math.round((st.endsAt - now) / 1000))
  const lastPage = st.page + 1 >= pages.length
  const lastSection = st.section + 1 >= paper.sections.length
  const blank = pages.reduce((n, x) => n + x.g.i.filter((_, ii) => x.p.k !== 'speak' && (st.answers[`${st.section}.${x.pi}.${x.gi}.${ii}`] ?? '') === '').length, 0)
  const go = (page: number) => { stopSpeaking(); setBack(page < st.page); set({ page }); window.scrollTo(0, 0) }
  return (
    <Page phase="run" title={title} onBack={() => setAsk('leave')}
      right={timed && <span class={`title-m ${left < 60 ? 'accent-error' : ''}`} style={{ paddingRight: '12px' }}>{Math.floor(left / 60)}:{String(left % 60).padStart(2, '0')}</span>}
      footer={(
        <div class="row gap">
          <button type="button" class="btn outlined grow" disabled={st.page === 0} onClick={() => go(st.page - 1)}>Trước</button>
          {!lastPage && <button type="button" class="btn filled grow" onClick={() => go(st.page + 1)}>Tiếp</button>}
          {lastPage && <button type="button" class="btn filled grow" onClick={() => (blank > 0 || !lastSection ? setAsk('next') : nextSection())}>{lastSection ? 'Nộp bài' : `Sang phần ${paper.sections[st.section + 1].n}`}</button>}
        </div>
      )}>
      <div class="exam-head">
        <span class="title-s">Phần {st.section + 1}: {s.n}</span>
        <span class="label">Nhóm {st.page + 1}/{pages.length}</span>
      </div>
      <Progress value={(st.page + 1) / pages.length} />
      <Step key={`${st.section}.${st.page}`} back={back}>
      <p class="body-l">{cur.p.h}</p>
      <GroupView listening={s.n === 'Nghe'} part={cur.p} group={cur.g} base={`${st.section}.${cur.pi}.${cur.gi}`} first={firstNumber(s, st.page)} st={st} set={set} reveal={false} />
      </Step>
      {ask === 'leave' && <Dialog title="Bỏ bài thi?" body="Bài làm sẽ không được chấm điểm." confirm="Bỏ bài" onConfirm={() => { setAsk(''); stopSpeaking(); set({ phase: 'setup' }) }} onCancel={() => setAsk('')} />}
      {ask === 'next' && <Dialog title={lastSection ? 'Nộp bài?' : 'Sang phần tiếp theo?'} body={`${blank > 0 ? `Còn ${blank} câu chưa làm. ` : ''}${lastSection ? 'Nộp rồi thì không sửa được nữa.' : 'Bạn sẽ không quay lại được phần này.'}`} confirm={lastSection ? 'Nộp bài' : 'Sang phần tiếp'} onConfirm={nextSection} onCancel={() => setAsk('')} />}
    </Page>
  )
}
