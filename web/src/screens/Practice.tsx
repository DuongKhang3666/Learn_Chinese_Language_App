import { useEffect, useState } from 'preact/hooks'
import { content, type SentenceRow } from '../data/content'
import * as R from '../data/repo'
import { Card, Dialog, Page, Progress } from '../ui/components'
import { Celebrate } from '../ui/feedback'
import { nav, useKept } from '../ui/router'
import { Drill } from './Drill'
import { nearWords, type GrammarSentence } from '../data/sets'
import type { SetRun } from './SentenceSets'
import { buildSentenceQuestions, passageQuestions, loadSentenceQuestions, SentenceQuestionView, SKINDS, WrongItem, WrongList, type SKind, type SQuestion } from './sentences'

// Port 1:1 từ Android: ui/practice/PracticeScreens.kt

// ====================================================================== Luyện câu

/** Một bài luyện câu; run.mode = 'mix' hoặc một dạng trong SKINDS. */
export function SentenceRun({ run, make }: { run: SetRun; make?: (kinds: SKind[]) => SQuestion[] }) {
  const kinds: SKind[] = run.mode === 'mix' ? SKINDS.map((k) => k.id) : [run.mode as SKind]
  return (
    <Drill<SQuestion>
      store={run.store} title={run.title} next={run.next} make={() => (make ? make(kinds) : loadSentenceQuestions(run.rows(), kinds))}
      onDone={(correct, total) => run.finish(Math.round((correct * 100) / total))}
      view={(q, chosen, answer) => <SentenceQuestionView q={q} answered={chosen >= 0} chosen={chosen} reveal onAnswer={answer} />}
      explain={() => null}
      review={(q) => <WrongItem q={q} />}
    />
  )
}

/** Bài tập ngữ pháp: từ bị khoét là từ khoá của mẫu câu, đáp án nhiễu là từ khoá của bài khác cùng cấp. */
export function GrammarRun({ run, items }: { run: SetRun; items: () => GrammarSentence[] }) {
  const make = (kinds: SKind[]) => {
    const list = items()
    const levels = new Set(list.map((x) => x.row.level))
    const pool = [...new Set(R.grammarSentences().filter((x) => levels.has(x.row.level)).map((x) => x.row.word).filter(Boolean))]
    const keys = new Map(list.map((x) => [x.row.id, x.keys]))
    const avoid = (r: SentenceRow) => [...(keys.get(r.id) ?? []), ...nearWords(r.word)]
    const rows = list.map((x) => x.row)
    const qs = buildSentenceQuestions(rows, kinds.filter((k) => k !== 'LISTEN_FILL'), pool, avoid)
    // Mẫu câu không có từ khoá cố định (vd "Số + Lượng từ") thì không điền từ được, chuyển sang sắp xếp.
    const rest = rows.filter((r) => !qs.some((q) => q.row.id === r.id))
    return [...qs, ...buildSentenceQuestions(rest, ['ORDER'], [])]
  }
  return <SentenceRun run={run} make={make} />
}

// ====================================================================== Kiểm tra nhanh (đề ngẫu nhiên)

/** Cấu trúc đề theo cấp: (nghe từ, nghe câu, điền từ, đọc hiểu, sắp xếp câu, số đoạn nghe, số đoạn đọc). */
const examPlan = (level: number) => (level <= 2 ? [5, 5, 5, 5, 3, 1, 1] : level <= 4 ? [5, 8, 10, 5, 5, 2, 2] : [4, 10, 10, 6, 8, 3, 3])
/** Số câu ước tính: mỗi đoạn trung bình 3 câu hỏi. */
const examCount = (p: number[]) => p.slice(0, 5).reduce((a, b) => a + b, 0) + (p[5] + p[6]) * 3
export const examMinutes = (level: number) => [0, 15, 18, 30, 35, 50, 55][level] ?? 60

interface Section { name: string; questions: SQuestion[] }
interface EState { phase: 'setup' | 'run' | 'result'; level: number; sections: Section[]; flat: [number, SQuestion][]; index: number; answered: boolean; chosen: number; results: boolean[]; endsAt: number }

const best = (l: number) => Number(localStorage.getItem(`exam.quick.${l}`) ?? -1)

function sectionScores(st: EState) {
  let k = 0
  return st.sections.map((s) => {
    const r = st.results.slice(k, k + s.questions.length); k += s.questions.length
    return s.questions.length ? Math.floor((r.filter(Boolean).length * 100) / s.questions.length) : 0
  })
}
const totalScore = (st: EState) => { const s = sectionScores(st); return s.length ? Math.floor(s.reduce((a, b) => a + b, 0) / s.length) : 0 }

export function QuickTest() {
  const [st, set] = useKept<EState>('quickTest', () => ({
    phase: 'setup', level: R.currentLevel(), sections: [], flat: [], index: 0, answered: false, chosen: -1, results: [], endsAt: 0,
  }))
  const [now, setNow] = useState(Date.now())
  const [confirm, setConfirm] = useState(false)

  const finish = () => {
    if (st.phase !== 'run') return
    const results = [...st.results]
    while (results.length < st.flat.length) results.push(false)
    const next = { ...st, results, phase: 'result' as const }
    const sc = totalScore(next)
    localStorage.setItem(`exam.quick.${st.level}`, String(Math.max(best(st.level), sc)))
    set({ results, phase: 'result' })
  }

  useEffect(() => {
    if (st.phase !== 'run') return
    const t = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(t)
  }, [st.phase])
  useEffect(() => { if (st.phase === 'run' && now >= st.endsAt) finish() }, [now])

  const start = () => {
    const p = examPlan(st.level)
    const rows = R.sentences(st.level, p.slice(0, 5).reduce((a, b) => a + b, 0) + 30)
    const pool = R.levelWords(st.level, 200).map((w) => w.hanzi)
    const take = (kind: SKind, n: number) => {
      const out: SQuestion[] = []
      while (out.length < n && rows.length) {
        const batch = rows.splice(0, n - out.length + 3)
        out.push(...buildSentenceQuestions(batch, [kind], pool).slice(0, n - out.length))
      }
      return out
    }
    const all = content.readingsAll().map((r) => [Math.abs(r.level - st.level) * 1000 + Math.random() * 1000, r] as const).sort((a, b) => a[0] - b[0]).map(([, r]) => r)
    const passL = all.slice(0, p[5])
    const passR = all.slice(p[5], p[5] + p[6])
    const listen = [...take('LISTEN_FILL', p[0]), ...take('LISTEN', p[1]), ...passL.flatMap((r) => passageQuestions(r, 'PASSAGE_LISTEN'))]
    const read = [...take('FILL', p[2]), ...take('MEANING', p[3]), ...passR.flatMap((r) => passageQuestions(r, 'PASSAGE_READ'))]
    const write = take('ORDER', p[4])
    const sections = [
      { name: 'Nghe', questions: listen },
      { name: 'Đọc', questions: read },
      { name: 'Viết · sắp xếp câu', questions: write },
    ].filter((s) => s.questions.length)
    const flat = sections.flatMap((s, si) => s.questions.map((q) => [si, q] as [number, SQuestion]))
    setNow(Date.now())
    set({ phase: 'run', sections, flat, index: 0, answered: false, chosen: -1, results: [], endsAt: Date.now() + examMinutes(st.level) * 60000 })
  }

  const answer = (c: number, ok: boolean) => {
    if (st.answered) return
    set({ answered: true, chosen: c, results: [...st.results, ok] })
    setTimeout(() => {
      if (st.index + 1 < st.flat.length) set({ index: st.index + 1, answered: false, chosen: -1 })
      else finish()
    }, 350)
  }

  if (st.phase === 'setup') {
    return (
      <Page phase="setup" title="Kiểm tra nhanh" onBack={() => nav.back()} footer={<button type="button" class="btn filled block lg" onClick={start}>Bắt đầu kiểm tra {R.levelName(st.level)}</button>}>
        <p class="body-l">Đề ngắn gồm Nghe, Đọc và sắp xếp câu, câu lấy ngẫu nhiên nên mỗi lần một khác. Có tính giờ, nộp bài xong mới hiện đáp án.</p>
        {[1, 2, 3, 4, 5, 6, 7].map((l) => {
          const p = examPlan(l)
          const b = best(l)
          return (
            <Card key={l} class={`exam-level ${st.level === l ? 'on' : ''}`} onClick={() => set({ level: l })}>
              <div style={{ flex: 1 }}>
                <div class="title-m">{R.levelName(l)}</div>
                <div class="small">~{examCount(p)} câu · {examMinutes(l)} phút · Nghe {p[0] + p[1]} câu + {p[5]} đoạn, Đọc {p[2] + p[3]} câu + {p[6]} đoạn, Viết {p[4]}</div>
              </div>
              {b >= 0 && <div class={`label center ${b >= 60 ? 'accent-ok' : 'accent-error'}`}>Cao nhất<br />{b}</div>}
            </Card>
          )
        })}
      </Page>
    )
  }

  if (st.phase === 'result') {
    const sc = totalScore(st)
    const wrong = st.flat.filter((_, i) => st.results[i] === false).map(([, q]) => q)
    return (
      <Page phase="result" title={`Kiểm tra ${R.levelName(st.level)}`} onBack={() => set({ phase: 'setup' })}>
        <div class="result">
          <Celebrate seal="通过" party={sc >= 60} />
          <div class="display accent-primary">{sc} điểm</div>
          <div class="title-m center">{sc >= 60 ? 'Tốt lắm! Bạn nắm chắc từ và câu của cấp này.' : 'Chưa đạt (cần 60). Ôn thêm rồi thử lại nhé.'}</div>
          <Card>
            {st.sections.map((s, i) => {
              const v = sectionScores(st)[i]
              return <div class="score-row" key={i}><span>{s.name}</span><b class={v >= 60 ? 'accent-ok' : 'accent-error'}>{v}/100</b></div>
            })}
          </Card>
          <WrongList items={wrong} />
          <button type="button" class="btn filled block" onClick={start}>Làm đề mới</button>
          <button type="button" class="btn outlined block" onClick={() => set({ phase: 'setup' })}>Xong</button>
        </div>
      </Page>
    )
  }

  const left = Math.max(0, Math.round((st.endsAt - now) / 1000))
  const [si, q] = st.flat[st.index]
  return (
    <Page
      phase="run" title={`Kiểm tra ${R.levelName(st.level)}`}
      onBack={() => setConfirm(true)}
      right={<span class={`title-m ${left < 60 ? 'accent-error' : ''}`} style={{ paddingRight: '12px' }}>{Math.floor(left / 60)}:{String(left % 60).padStart(2, '0')}</span>}
      footer={<button type="button" class="btn text block" onClick={() => setConfirm(true)}>Nộp bài</button>}
    >
      <div class="exam-head">
        <span class="title-s">Phần {si + 1}: {st.sections[si].name}</span>
        <span class="label">Câu {st.index + 1}/{st.flat.length}</span>
      </div>
      <Progress value={(st.index + 1) / st.flat.length} />
      <SentenceQuestionView key={st.index} q={q} answered={st.answered} chosen={st.chosen} reveal={false} onAnswer={answer} />
      {confirm && (
        <Dialog title="Nộp bài?" body="Các câu chưa làm sẽ tính là sai." confirm="Nộp bài"
          onConfirm={() => { setConfirm(false); finish() }} onCancel={() => setConfirm(false)} />
      )}
    </Page>
  )
}
