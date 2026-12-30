import type { ComponentChildren } from 'preact'
import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import { Check, Mic, Play, Square, TriangleAlert, Volume2, X } from 'lucide-preact'
import raw from '../../../app/src/main/assets/tones.json'
import { canClip, recordClip, type Clip, type ClipRecording } from '../data/clip'
import * as P from '../data/pitch'
import { playRecording, stopRecordingPlayback } from '../data/recorder'
import type { StudyItem } from '../data/repo'
import { speak, stopSpeaking } from '../data/tts'
import { Card, EmptyState, Page, PinyinText } from '../ui/components'
import { Fold, Step } from '../ui/motion'
import { SetResult, type SetRun } from './SentenceSets'

// Chấm thanh điệu bằng cao độ giọng. Port 1:1 từ Android: ui/practice/ToneScreens.kt

const MODEL = raw as unknown as P.ToneModel

// ====================================================================== quãng giọng của người học

const RANGE_KEY = 'tone.range'
const loadRange = (): number[] | null => { try { return JSON.parse(localStorage.getItem(RANGE_KEY) ?? 'null') } catch { return null } }
const saveRange = (h: number[]) => localStorage.setItem(RANGE_KEY, JSON.stringify(h.map((v) => Math.round(v * 1000) / 1000)))

const TIPS = ['', 'Thanh 1: giữ giọng cao và ngang, kéo đều đến hết.', 'Thanh 2: đi từ giữa lên cao, như khi hỏi lại "hả?".', 'Thanh 3: hạ giọng thật thấp, giữ ở dưới, đừng vội lên.', 'Thanh 4: bắt đầu thật cao rồi rơi nhanh, dứt khoát.', 'Thanh nhẹ: đọc ngắn và nhẹ.']
const toneWord = (t: number) => (t === 5 ? 'thanh nhẹ' : `thanh ${t}`)

export interface ToneTarget { zh: string; pinyin: string; meaning: string; tones: number[] }
interface Try { clip: Clip; marks: P.ToneMark[]; line: P.Contour; spans: [number, number][] }

/** Đo một bản ghi. null: không đo được cao độ (nói nhỏ, ồn, hoặc quá ngắn). */
function measure(clip: Clip, t: P.Track, want: number[], hist: number[]): Try | null {
  const line = P.contour(t, P.rangeOf(hist))
  if (!line) return null
  const said = P.spoken(want)
  const g = P.guessTones(line, said.length as 1 | 2, said[1] === 5, MODEL)
  if (!g) return null
  const marks = g.map((x, i) => (said[i] === 5 ? { want: 5, heard: 5, state: P.T_OK } : P.judge(x, said[i])))
  return { clip, marks: said[1] === 5 ? marks.slice(0, 1) : marks, line, spans: g.map((x) => x.span) }
}

/** Nút micro: chạm để ghi, nói xong tự dừng, chạm lần nữa để dừng ngay. */
function useClip(onClip: (c: Clip | null) => void) {
  const [on, setOn] = useState(false)
  const [error, setError] = useState('')
  const rec = useRef<ClipRecording | null>(null)
  const alive = useRef(true)
  const cb = useRef(onClip)
  cb.current = onClip
  useEffect(() => () => { alive.current = false; rec.current?.cancel(); stopRecordingPlayback(); stopSpeaking() }, [])
  const tap = async () => {
    if (on) return rec.current?.stop()
    stopSpeaking()
    stopRecordingPlayback()
    setError('')
    setOn(true)
    try {
      const r = await recordClip()
      if (!alive.current) return r.cancel()
      rec.current = r
      const c = await r.done
      if (alive.current) cb.current(c)
    } catch {
      if (alive.current) setError('Chưa dùng được micro. Hãy bật quyền micro cho trang này.')
    }
    rec.current = null
    if (alive.current) setOn(false)
  }
  return { on, error, setError, tap }
}

function MicButton({ on, onClick, label }: { on: boolean; onClick: () => void; label: string }) {
  return (
    <div class="center">
      <button type="button" class={`icon-btn tonal xl ${on ? 'on' : ''}`} aria-label={on ? 'Dừng ghi' : label} onClick={onClick}>{on ? <Square size={34} /> : <Mic size={40} />}</button>
      <div class="label" aria-live="polite">{on ? 'Đang ghi, nói đi…' : label}</div>
    </div>
  )
}

// ====================================================================== hình vẽ cao độ

const W = 320
const H = 132
const yOf = (v: number) => H / 2 - (Math.max(-1.9, Math.min(1.9, v)) / 1.9) * (H / 2 - 12)
const STATE_COLOR = ['var(--error)', 'var(--ok)', 'var(--hard)']
const smooth = (ps: [number, number][]) => ps.map(([x, y], i) => {
  if (!i) return `M${x.toFixed(1)} ${y.toFixed(1)}`
  const [px, py] = ps[i - 1]
  const m = ((px + x) / 2).toFixed(1)
  return `C${m} ${py.toFixed(1)} ${m} ${y.toFixed(1)} ${x.toFixed(1)} ${y.toFixed(1)}`
}).join('')

/** Dải nhạt là đường mẫu, nét đậm là giọng người học. */
export function ToneChart({ tones, got }: { tones: number[]; got: Try | null }) {
  const said = P.spoken(tones)
  const shapes = P.toneShape(MODEL, said)
  const n = got ? got.line.x.length : 1
  const box = (i: number): [number, number] => got ? [(got.spans[i][0] / n) * (W - 24) + 12, (got.spans[i][1] / n) * (W - 24) + 12] : [12 + (i * (W - 24)) / said.length, 12 + ((i + 1) * (W - 24)) / said.length]
  // Nói cao hay thấp hơn thường lệ một chút không tính là sai, nên khi vẽ cũng dời về ngang đường mẫu.
  let shift = 0
  if (got) {
    const mean = (a: number[]) => a.reduce((s, v) => s + v, 0) / Math.max(1, a.length)
    shift = Math.max(-0.8, Math.min(0.8, mean(shapes.flat()) - mean(got.line.x)))
  }
  return (
    <svg class="tone-chart" viewBox={`0 0 ${W} ${H}`} role="img" aria-label={got ? 'Đường cao độ của bạn trên đường mẫu' : 'Đường cao độ mẫu'}>
      {[-1.4, 0, 1.4].map((v) => <line key={v} x1={8} x2={W - 8} y1={yOf(v)} y2={yOf(v)} class="grid" />)}
      {shapes.map((s, i) => { const [a, b] = box(i); return <path key={i} class="want" d={smooth(s.map((v, k) => [a + (b - a) * (0.08 + k * 0.21), yOf(v)]))} /> })}
      {got && got.spans.map(([a, b], i) => {
        const ps: [number, number][] = []
        for (let k = a; k < b; k++) if (got.line.voiced[k] || (k > a && k < b - 1)) ps.push([12 + (k / n) * (W - 24), yOf(got.line.x[k] + shift)])
        return <path key={`g${i}`} class="got" style={{ stroke: STATE_COLOR[got.marks[i]?.state ?? P.T_OK] }} d={ps.map(([x, y], k) => `${k ? 'L' : 'M'}${x.toFixed(1)} ${y.toFixed(1)}`).join('')} />
      })}
    </svg>
  )
}

/** Hình nhỏ của một cặp thanh, làm dấu đầu dòng. */
export function ToneIcon({ k }: { k: string }) {
  const tones = [...k].map(Number)
  const w = 40 / tones.length
  return (
    <svg class="tone-icon" viewBox="0 0 48 48" width={40} height={40} aria-hidden="true">
      {P.toneShape(MODEL, P.spoken(tones)).map((s, i) => <path key={i} d={smooth(s.map((v, j) => [4 + i * w + w * (0.1 + j * 0.2), 24 - (Math.max(-1.6, Math.min(1.6, v)) / 1.6) * 16]))} />)}
    </svg>
  )
}

// ====================================================================== chỉnh giọng lần đầu

const CALIBRATE: [string, string, string][] = [['妈', 'mā', 'mẹ'], ['麻', 'má', 'cây gai'], ['马', 'mǎ', 'con ngựa'], ['骂', 'mà', 'mắng']]

function Calibrate({ onDone, onBack }: { onDone: (h: number[]) => void; onBack?: () => void }) {
  const [at, setAt] = useState(0)
  const [hist, setHist] = useState<number[]>([])
  const mic = useClip((c) => {
    const next = c ? P.addRange(hist, P.track(c.pcm)) : hist
    if (next === hist) return mic.setError('Chưa nghe rõ. Nói to hơn một chút, gần micro hơn.')
    setHist(next)
    if (at + 1 === CALIBRATE.length) onDone(next)
    else setAt(at + 1)
  })
  const [zh, py, vi] = CALIBRATE[at]
  return (
    <Page phase="calibrate" title="Làm quen với giọng bạn" onBack={onBack} step={[at + 1, CALIBRATE.length]}>
      <p class="muted">Giọng mỗi người cao thấp khác nhau. Đọc bốn tiếng này để app biết quãng giọng của bạn, chỉ cần làm một lần.</p>
      <Step key={at}>
        <Card class="q-prompt">
          <div class="display" lang="zh-CN">{zh}</div>
          <PinyinText pinyin={py} class="title-m" />
          <div class="muted">{vi}</div>
          <button type="button" class="btn tonal sm" onClick={() => speak(zh)}><Volume2 size={18} /> Nghe mẫu</button>
        </Card>
      </Step>
      <MicButton on={mic.on} onClick={() => void mic.tap()} label="Bấm rồi đọc to" />
      {mic.error && <div class="small accent-error center">{mic.error}</div>}
      <div class="small muted center">{TIPS[at + 1]}</div>
    </Page>
  )
}

const NoMic = ({ title, onBack }: { title: string; onBack?: () => void }) => (
  <Page title={title} onBack={onBack}><EmptyState title="Không dùng được micro" body="Trình duyệt này không cho trang ghi âm. Hãy mở bằng Safari, Chrome hoặc Edge bản mới." /></Page>
)

// ====================================================================== chấm một từ

function Verdict({ target, marks }: { target: ToneTarget; marks: P.ToneMark[] }) {
  const syl = target.pinyin.split(/\s+/)
  const said = P.spoken(target.tones)
  const bad = marks.find((m) => m.state !== P.T_OK)
  return (
    <Card>
      {marks.map((m, i) => (
        <div class="row gap" key={i}>
          {m.state === P.T_OK ? <Check size={20} class="accent-ok" /> : m.state === P.T_UNSURE ? <TriangleAlert size={20} class="accent-tone" /> : <X size={20} class="accent-error" />}
          <span class="grow">
            <span class="title-s" lang="zh-CN">{[...target.zh][i]}</span> <PinyinText pinyin={syl[i]} />
            <span class={`small block ${m.state === P.T_OK ? 'accent-ok' : m.state === P.T_UNSURE ? 'accent-tone' : 'accent-error'}`}>
              {m.state === P.T_OK ? `Đúng ${toneWord(m.want)}.` : m.state === P.T_UNSURE ? `Chưa chắc: gần giống ${toneWord(m.want)}, hơi lẫn sang ${toneWord(m.heard)}.` : `Cần ${toneWord(m.want)}, app nghe ra ${toneWord(m.heard)}.`}
            </span>
          </span>
        </div>
      ))}
      {bad && <div class="small">{TIPS[bad.want]}</div>}
      {said !== target.tones && <div class="small muted">Hai thanh 3 đứng liền nhau thì chữ đầu đọc thành thanh 2.</div>}
    </Card>
  )
}

/** Thẻ từ, hình cao độ, micro và lời nhận xét. onScore: điểm của từng lần nói. */
function ToneWord({ target, hist, onHist, onScore }: { target: ToneTarget; hist: number[]; onHist: (h: number[]) => void; onScore: (score: number) => void }) {
  const [got, setGot] = useState<Try | null>(null)
  const mic = useClip((c) => {
    if (!c) return mic.setError('Không nghe thấy gì, hãy thử lại.')
    const t = P.track(c.pcm)
    const h = P.addRange(hist, t)
    const r = measure(c, t, target.tones, h)
    if (!r) return mic.setError('Chưa nghe rõ. Nói to hơn một chút, gần micro hơn.')
    onHist(h)
    setGot(r)
    onScore(P.toneScore(r.marks))
  })
  return (
    <>
      <Card class="tone-card">
        <div class="display" lang="zh-CN">{target.zh}</div>
        <PinyinText pinyin={target.pinyin} class="title-m" />
        {target.meaning && <div class="small muted center">{target.meaning}</div>}
        <ToneChart tones={target.tones} got={got} />
        <div class="tiny muted">{got ? 'Dải nhạt: đường mẫu. Nét đậm: giọng bạn.' : 'Dải nhạt là đường lên xuống cần đọc theo.'}</div>
        <div class="row-c">
          <button type="button" class="btn tonal sm" onClick={() => { stopRecordingPlayback(); speak(target.zh) }}><Volume2 size={18} /> Nghe mẫu</button>
          <button type="button" class="btn outlined sm" disabled={!got} onClick={() => { stopSpeaking(); if (got) playRecording(got.clip.url) }}><Play size={18} /> Nghe giọng mình</button>
        </div>
      </Card>
      <MicButton on={mic.on} onClick={() => void mic.tap()} label={got ? 'Bấm để đọc lại' : 'Bấm rồi đọc to'} />
      {mic.error && <div class="small accent-error center" role="alert">{mic.error}</div>}
      <Fold open={!!got}>{() => got && <Verdict target={target} marks={got.marks} />}</Fold>
    </>
  )
}

function useRange() {
  const [hist, setHist] = useState(loadRange)
  return { hist, set: (h: number[]) => { saveRange(h); setHist(h) }, clear: () => setHist(null) }
}

// ====================================================================== một bài luyện thanh

export function ToneRun({ run, items }: { run: SetRun; items: () => StudyItem[] }) {
  const range = useRange()
  const load = () => items().flatMap((w): ToneTarget[] => { const tones = P.toneItem(w.hanzi, w.pinyin); return tones ? [{ zh: w.hanzi, pinyin: w.pinyin, meaning: w.meaning.split(';')[0], tones }] : [] })
  const [rows, setRows] = useState(load)
  const [index, setIndex] = useState(0)
  const [scores, setScores] = useState<Record<number, number>>({})
  const percent = Object.keys(scores).length ? Math.round(rows.reduce((s, _, i) => s + (scores[i] ?? 0), 0) / rows.length) : null
  if (!canClip) return <NoMic title={run.title} />
  if (index >= rows.length) return (
    <SetResult run={run} percent={percent} count={rows.length} onAgain={() => { setRows(load()); setScores({}); setIndex(0) }}>
      {rows.some((_, i) => (scores[i] ?? 0) < 100) && percent != null && (
        <Card>
          <div class="title-s">Cần đọc thêm</div>
          {rows.map((w, i) => (scores[i] ?? 0) < 100 && (
            <button type="button" class="list-row" key={w.zh} onClick={() => speak(w.zh)}>
              <span class="word-col title-l" lang="zh-CN">{w.zh}</span>
              <span class="grow"><PinyinText pinyin={w.pinyin} /><span class="small muted block">{P.toneGroupName(w.tones.join(''))}</span></span>
              <span class="small">{scores[i] == null ? 'Bỏ qua' : `${scores[i]}%`}</span>
            </button>
          ))}
        </Card>
      )}
    </SetResult>
  )
  if (!range.hist) return <Calibrate onDone={range.set} />
  const next = () => {
    if (index + 1 === rows.length && percent != null) run.finish(percent)
    setIndex(index + 1)
  }
  return (
    <Page phase="run" title={run.title} step={[index + 1, rows.length]} footer={
      <button type="button" class={`btn ${index in scores ? 'filled' : 'outlined'} block lg`} onClick={next}>{index + 1 === rows.length ? 'Xem kết quả' : index in scores ? 'Từ tiếp' : 'Bỏ qua từ này'}</button>
    }>
      <Step key={index}>
        <ToneWord target={rows[index]} hist={range.hist} onHist={range.set} onScore={(s) => setScores((all) => ({ ...all, [index]: Math.max(all[index] ?? 0, s) }))} />
      </Step>
      <div class="center"><button type="button" class="btn text sm" onClick={range.clear}>Chỉnh lại quãng giọng</button></div>
    </Page>
  )
}

// ====================================================================== chấm thanh từng từ của một câu

/** Mở đè lên bài đang làm (Luyện nói, Đóng vai); onBack trả lại đúng chỗ cũ. */
export function ToneSentence({ zh, vi, chunks, onBack }: { zh: string; vi: string; chunks: P.ToneChunk[]; onBack: () => void }) {
  const range = useRange()
  const [at, setAt] = useState(0)
  const [scores, setScores] = useState<Record<number, number>>({})
  const targets = useMemo(() => chunks.map((c): ToneTarget => ({ zh: c.zh, pinyin: c.pinyin, meaning: '', tones: c.tones })), [chunks])
  const title = 'Chấm thanh từng từ'
  if (!canClip) return <NoMic title={title} onBack={onBack} />
  if (!range.hist) return <Calibrate onDone={range.set} onBack={onBack} />
  return (
    <Page phase="tones" title={title} onBack={onBack} footer={
      at + 1 < targets.length ? <button type="button" class={`btn ${at in scores ? 'filled' : 'outlined'} block lg`} onClick={() => setAt(at + 1)}>Từ tiếp</button>
        : <button type="button" class="btn filled block lg" onClick={onBack}>Quay lại bài</button>
    }>
      <div class="center"><span class="title-m" lang="zh-CN">{zh}</span><div class="small muted">{vi}</div></div>
      <div class="chips center-chips" role="group" aria-label="Các từ của câu">
        {targets.map((t, i) => (
          <button type="button" key={t.zh} class={`chip ${i === at ? 'selected' : ''}`} aria-pressed={i === at} onClick={() => setAt(i)}>
            {scores[i] === 100 && <Check size={14} class="accent-ok" />}<span lang="zh-CN">{t.zh}</span>
          </button>
        ))}
      </div>
      <Step key={at}><ToneWord target={targets[at]} hist={range.hist} onHist={range.set} onScore={(s) => setScores((all) => ({ ...all, [at]: Math.max(all[at] ?? 0, s) }))} /></Step>
    </Page>
  )
}

export const ToneButton = ({ onClick, children = 'Chấm thanh từng từ' }: { onClick: () => void; children?: ComponentChildren }) => <button type="button" class="btn tonal sm" onClick={onClick}><Mic size={18} /> {children}</button>
