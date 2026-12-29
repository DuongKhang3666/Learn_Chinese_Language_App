import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import { ChevronRight, Mic, Play, Volume2 } from 'lucide-preact'
import { content, type Extra } from '../data/content'
import { extraFlag, isListen, join, SPEAK_LABEL, speakData, speakPoints, speakScore, speakTimes, type SpeakItem } from '../data/extras'
import { canRecord, playRecording, startRecording, stopRecordingPlayback, type Recording } from '../data/recorder'
import * as R from '../data/repo'
import { afterSpeech, speak, stopSpeaking } from '../data/tts'
import { setFlag } from '../data/user'
import { Card, EmptyState, Page, PinyinText, Segmented, TtsWarning } from '../ui/components'
import { Celebrate, CountUp } from '../ui/feedback'
import { Fold, Step } from '../ui/motion'
import { Pic } from '../ui/pic'
import { nav } from '../ui/router'

// Luyện thi nói HSK 3–6. Port 1:1 từ Android: ui/practice/SpeakExamScreen.kt

const best = (id: number) => Number(localStorage.getItem(`exam.speak.${id}`) ?? -1)
const clock = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`

const PLAN: Record<number, string> = {
  3: '8 câu nhắc lại, 5 tranh, 2 câu hỏi. Khoảng 15 phút.',
  4: '2 đoạn kể lại, 1 chuyện theo 3 tranh, 2 câu hỏi. Khoảng 20 phút.',
  5: '2 đoạn kể lại, 1 chuyện theo 3 tranh, 2 câu hỏi. Khoảng 23 phút.',
  6: '2 đoạn kể lại, 1 chuyện theo 4 tranh, 2 câu hỏi. Khoảng 23 phút.',
}

export function SpeakExams() {
  const groups = useMemo(() => {
    const m = new Map<number, Extra[]>()
    content.extras('sp').forEach((e) => m.set(e.level, [...(m.get(e.level) ?? []), e]))
    return [...m]
  }, [])
  return (
    <Page title="Thi nói">
      <p class="muted">Đề tự soạn theo cấu trúc phần nói của HSK mới. App tính giờ và ghi âm, bạn nghe lại, so với bài mẫu rồi tự chấm.</p>
      <TtsWarning />
      {groups.map(([level, es]) => (
        <section key={level}>
          <h2 class="section-title">{R.levelName(level)}</h2>
          <div class="small muted">{PLAN[level]}</div>
          <Card class="word-group mt8">
            {es.map((e) => (
              <button type="button" class="list-row" key={e.id} onClick={() => nav.go(`/speak-exam/${e.id}`)}>
                <span class="icon-circle plum"><Mic /></span>
                <span class="grow"><span class="title-m block">{e.title}</span><span class="small muted block">{best(e.id) >= 0 ? `Điểm tự chấm cao nhất: ${best(e.id)}/100` : 'Chưa làm'}</span></span>
                <ChevronRight size={20} class="muted" />
              </button>
            ))}
          </Card>
        </section>
      ))}
    </Page>
  )
}

type Phase = 'intro' | 'listen' | 'prep' | 'talk' | 'grade' | 'done'

export function SpeakExam({ id }: { id: number }) {
  const e = useMemo(() => content.extra('sp', id), [id])
  const items = useMemo(() => (e ? speakData(e) : []), [e])
  const [phase, setPhase] = useState<Phase>('intro')
  const [at, setAt] = useState(0)
  const [left, setLeft] = useState(0)
  const [mic, setMic] = useState(canRecord)
  const [takes, setTakes] = useState<(string | null)[]>([])
  const [grades, setGrades] = useState<number[]>([])
  const rec = useRef<Recording | null>(null)
  const alive = useRef(true)
  const urls = useRef<string[]>([])
  useEffect(() => () => {
    alive.current = false
    stopSpeaking(); stopRecordingPlayback()
    void rec.current?.stop()
    urls.current.forEach((u) => URL.revokeObjectURL(u))
  }, [])

  const level = e?.level ?? 3
  const it = items[at] as SpeakItem | undefined

  const begin = (i: number) => {
    setAt(i)
    const next = items[i]
    if (!next) { setPhase('grade'); return }
    if (isListen(next.t)) { setPhase('listen'); return }
    setLeft(speakTimes(level, next.t)[0])
    setPhase('prep')
  }
  const talk = async () => {
    if (!it) return
    if (mic) {
      try {
        const r = await startRecording()
        if (!alive.current) { void r.stop(); return }
        rec.current = r
      } catch { setMic(false) }
    }
    setLeft(speakTimes(level, it.t)[1])
    setPhase('talk')
  }
  const finish = async () => {
    const r = rec.current
    rec.current = null
    const url = r ? await r.stop() : null
    if (!alive.current) return
    if (url) urls.current.push(url)
    setTakes((t) => { const n = [...t]; n[at] = url; return n })
    begin(at + 1)
  }

  // Phần nghe: phát một lần, đọc xong thì tự chuyển sang nói.
  useEffect(() => {
    if (phase !== 'listen' || !it) return
    const zh = join(it.zh)
    speak(zh)
    return afterSpeech(4000 + zh.length * 450, () => { void talk() })
  }, [phase, at])
  useEffect(() => {
    if (phase !== 'prep' && phase !== 'talk') return
    const end = Date.now() + left * 1000
    const go = phase === 'prep' ? talk : finish
    const t = setInterval(() => {
      const s = Math.max(0, Math.ceil((end - Date.now()) / 1000))
      setLeft(s)
      if (s === 0) { clearInterval(t); void go() }
    }, 250)
    return () => clearInterval(t)
  }, [phase, at])

  if (!e) return <Page title="Thi nói"><EmptyState title="Không có đề này" body="Hãy chọn đề khác trong danh sách." /></Page>
  const title = `${R.levelName(level)}, ${e.title.toLowerCase()}`

  if (phase === 'intro') return (
    <Page phase="intro" title={title} footer={<button type="button" class="btn filled block lg" onClick={() => begin(0)}>Bắt đầu</button>}>
      <Card>
        <div class="title-m">Cách làm</div>
        <div>{PLAN[level]}</div>
        <ul class="defs">
          <li>Câu nghe chỉ phát một lần, nghe xong app ghi âm ngay.</li>
          <li>Có đồng hồ chuẩn bị và đồng hồ nói. Xong sớm thì bấm nút để đi tiếp.</li>
          <li>Cuối đề bạn nghe lại bài của mình, xem bài mẫu và tự chấm.</li>
        </ul>
      </Card>
      <TtsWarning />
      <Card tone={mic ? 'muted' : 'tertiary'}>
        <div class="small">{mic ? 'Trình duyệt sẽ hỏi quyền dùng micro. Bản ghi âm chỉ nằm trên máy này và mất khi bạn rời đề.' : 'Trình duyệt không ghi âm được. Bạn vẫn làm đề, nói to và tự chấm theo bài mẫu.'}</div>
      </Card>
    </Page>
  )

  if (phase === 'grade') {
    const graded = items.every((_, i) => grades[i] !== undefined)
    const score = speakScore(level, items, grades)
    return (
      <Page phase="grade" title="Nghe lại và tự chấm" footer={
        <button type="button" class="btn filled block lg" disabled={!graded} onClick={() => {
          localStorage.setItem(`exam.speak.${id}`, String(Math.max(best(id), score)))
          setFlag(extraFlag(e))
          stopRecordingPlayback(); stopSpeaking()
          setPhase('done')
        }}>{graded ? `Lưu điểm: ${score}/100` : `Chấm nốt ${items.filter((_, i) => grades[i] === undefined).length} câu`}</button>
      }>
        {!mic && <Card tone="tertiary"><div class="small">Đề này không có bản ghi âm vì chưa dùng được micro.</div></Card>}
        {items.map((x, i) => (
          <GradeCard key={i} no={i + 1} level={level} it={x} take={takes[i] ?? null} grade={grades[i]} onGrade={(g) => setGrades((a) => { const n = [...a]; n[i] = g; return n })} />
        ))}
      </Page>
    )
  }

  if (phase === 'done' || !it) {
    const score = speakScore(level, items, grades)
    return (
      <Page phase="done" title={title}>
        <div class="result">
          <Celebrate seal={score >= 90 ? '真棒' : '合格'} party={score >= 60} />
          <div class="display"><CountUp value={score} />/100</div>
          <div class="title-m center">{score >= 60 ? 'Đạt mức 60 điểm của kỳ thi.' : 'Chưa tới 60 điểm. Nghe bài mẫu vài lần rồi làm lại nhé.'}</div>
          <div class="small muted center">Điểm này do bạn tự chấm, dùng để so giữa các lần làm.</div>
          <button type="button" class="btn filled block" onClick={() => { setTakes([]); setGrades([]); setPhase('intro') }}>Làm lại đề</button>
          <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
        </div>
      </Page>
    )
  }

  const [name, todo] = SPEAK_LABEL[it.t]
  return (
    <Page phase="run" title={title} step={[at + 1, items.length]} footer={
      phase === 'prep' ? <button type="button" class="btn filled block lg" onClick={() => void talk()}>Nói luôn</button>
        : phase === 'talk' ? <button type="button" class="btn filled block lg" onClick={() => void finish()}>Nói xong</button>
          : <button type="button" class="btn filled block lg" disabled>Đang phát câu…</button>
    }>
      <Step key={at}>
        <Card class="q-prompt">
          <div class="label">{name}</div>
          <div class="center muted small">{todo}</div>
          {it.p && <Pictures p={it.p} />}
          {it.q && <div class="sent-l" lang="zh-CN">{join(it.q)}</div>}
          {phase === 'listen' && <div class="talk-state"><Volume2 size={40} /><div class="title-m">Đang phát, hãy nghe kỹ</div></div>}
        </Card>
        {phase !== 'listen' && (
          <div class={`talk-state ${phase}`} role="timer">
            {phase === 'talk' && <span class="rec-dot" aria-hidden="true" />}
            <div class="display">{clock(left)}</div>
            <div class="title-m">{phase === 'prep' ? 'Thời gian chuẩn bị' : mic ? 'Đang ghi âm, hãy nói' : 'Hãy nói to'}</div>
          </div>
        )}
      </Step>
    </Page>
  )
}

function Pictures({ p }: { p: string[] }) {
  return <div class="talk-pics">{p.map((x, i) => <span key={i}><Pic e={x} size={p.length === 1 ? 240 : 76} />{p.length > 1 && <b>{i + 1}</b>}</span>)}</div>
}

function GradeCard({ no, level, it, take, grade, onGrade }: { no: number; level: number; it: SpeakItem; take: string | null; grade: number | undefined; onGrade: (g: number) => void }) {
  const [open, setOpen] = useState(it.t === 'repeat')
  const zh = join(it.zh)
  return (
    <Card>
      <div class="row gap"><span class="grow title-s">{no}. {SPEAK_LABEL[it.t][0]}</span><span class="small muted">{speakPoints(level, it.t)} điểm</span></div>
      {it.p && <Pictures p={it.p} />}
      {it.q && <><div class="title-m" lang="zh-CN">{join(it.q)}</div><div class="small muted">{it.qvi}</div></>}
      <div class="row gap wrap-row">
        {take && <button type="button" class="btn tonal sm" onClick={() => { stopSpeaking(); playRecording(take) }}><Play size={18} /> Bài của tôi</button>}
        <button type="button" class="btn outlined sm" onClick={() => { stopRecordingPlayback(); speak(zh) }}><Volume2 size={18} /> Bài mẫu</button>
        {it.t !== 'repeat' && <button type="button" class="btn text sm" onClick={() => setOpen(!open)}>{open ? 'Ẩn chữ' : 'Xem chữ'}</button>}
      </div>
      <Fold open={open}>{() => <div><div class="ex-zh" lang="zh-CN">{zh}</div><PinyinText pinyin={it.py} class="small block" /><div class="small muted">{it.vi}</div></div>}</Fold>
      <Segmented value={String(grade ?? '')} options={[{ id: '0', label: 'Chưa được' }, { id: '1', label: 'Tạm được' }, { id: '2', label: 'Tốt' }]} onChange={(g) => onGrade(Number(g))} />
    </Card>
  )
}
