import { useEffect, useMemo, useState } from 'preact/hooks'
import { Mic, Volume2 } from 'lucide-preact'
import { content, type SentenceRow } from '../data/content'
import { HAN, hanOnly, M_OK, M_TONE, matchScore, readingsOf, sentencePinyin } from '../data/match'
import { isPunct } from '../data/extras'
import * as R from '../data/repo'
import { speak, stopSpeaking } from '../data/tts'
import { Card, Chip, Page, PinyinText } from '../ui/components'
import { Fold, useStep } from '../ui/motion'
import { WordTiles } from '../ui/tiles'
import { SetResult, type SetRun } from './SentenceSets'

// Port 1:1 từ Android: ui/practice/SkillScreens.kt

export function ColoredSentence({ text, flags }: { text: string; flags: number[] }) {
  let k = 0
  return (
    <div class="title-l center" lang="zh-CN">
      {[...text].map((c, i) => {
        if (!HAN.test(c)) return <span key={i}>{c}</span>
        const f = flags[k++]
        return <span key={i} class={f === M_OK ? 'accent-ok' : f === M_TONE ? 'accent-tone' : 'accent-error'}>{c}</span>
      })}
    </div>
  )
}

const verdict = (s: number) => (s >= 90 ? 'Xuất sắc!' : s >= 75 ? 'Tốt lắm!' : s >= 50 ? 'Khá, thử lại cho chuẩn hơn nhé.' : 'Chưa đúng, nghe mẫu rồi thử lại.')

/** Thẻ câu, trượt vào khi sang câu khác. */
const StepCard = ({ children }: { children: preact.ComponentChildren }) => <Card class={useStep()}>{children}</Card>

/** Đi lần lượt qua các câu của một bài. first: chỉ tính lần đầu (làm lại sau khi xem câu mẫu thì không cộng điểm). */
function useRows(run: SetRun, first = false) {
  const [rows, setRows] = useState<SentenceRow[]>(run.rows)
  const [index, setIndex] = useState(0)
  const [scores, setScores] = useState<Record<number, number>>({})
  const percent = Object.keys(scores).length ? Math.round(rows.reduce((s, _, i) => s + (scores[i] ?? 0), 0) / rows.length) : null
  return {
    row: rows[index] as SentenceRow | undefined, index, total: rows.length, percent,
    score: (v: number) => setScores((s) => ({ ...s, [index]: first && index in s ? s[index] : Math.max(s[index] ?? 0, v) })),
    next: () => { if (index + 1 === rows.length && percent != null) run.finish(percent); setIndex(index + 1) },
    again: () => { setRows(run.rows()); setScores({}); setIndex(0) },
  }
}

// ====================================================================== Luyện nói

type Recognition = { lang: string; interimResults: boolean; maxAlternatives: number; start(): void; abort(): void; onresult: ((e: any) => void) | null; onerror: ((e: any) => void) | null; onend: (() => void) | null }
const RecognitionCtor: (new () => Recognition) | undefined =
  typeof window !== 'undefined' ? ((window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition) : undefined

export function SpeakingRun({ run }: { run: SetRun }) {
  const { row, index, total, percent, score, next, again } = useRows(run)
  const [showPy, setShowPy] = useState(true)
  const [listening, setListening] = useState(false)
  const [heard, setHeard] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [rec, setRec] = useState<Recognition | null>(null)
  useEffect(() => () => { stopSpeaking(); rec?.abort() }, [rec])

  const [result, setResult] = useState<[number[], number] | null>(null)
  useEffect(() => { if (heard == null) setResult(null) }, [heard])

  const listen = () => {
    if (!RecognitionCtor || !row) return
    stopSpeaking()
    const r = new RecognitionCtor()
    r.lang = 'zh-CN'
    r.interimResults = false
    r.maxAlternatives = 5
    r.onresult = (e) => {
      const res = e.results?.[0]
      const alts: string[] = []
      for (let k = 0; k < (res?.length ?? 0); k++) alts.push(String(res[k].transcript ?? ''))
      if (!alts.length) return
      // Chấm từng phương án nhận dạng, lấy phương án điểm cao nhất.
      const rd = readingsOf(content.chars([...new Set(hanOnly(row.zh + alts.join('')))]))
      const first = new Map([...rd].map(([k, v]) => [k, v[0]]))
      const tpy = sentencePinyin(row.zh, row.pinyin, rd)
      const best = alts.map((t) => [t, matchScore(row.zh, t, first, true, tpy)] as const).sort((x, y) => y[1][1] - x[1][1])[0]
      setHeard(best[0])
      setResult(best[1])
      score(best[1][1])
    }
    r.onerror = (e) => setError(e?.error === 'not-allowed' ? 'Chưa cho phép dùng micro. Hãy bật quyền micro cho trang này.' : e?.error === 'no-speech' ? 'Không nghe thấy gì, hãy thử lại.' : e?.error === 'network' || navigator.onLine === false ? 'Nhận giọng nói cần có mạng trên máy này. Bạn vẫn nghe câu mẫu và đọc theo được.' : 'Không nhận được giọng nói, hãy thử lại.')
    r.onend = () => setListening(false)
    setError('')
    setListening(true)
    setRec(r)
    r.start()
  }

  if (!row) return <SetResult run={run} percent={percent} count={total} onAgain={again} />
  return (
    <Page phase="run" title={run.title} step={[index + 1, total]} footer={
      <div class="row gap">
        <button type="button" class="btn outlined grow lg" disabled={!result} onClick={() => setHeard(null)}>Nói lại</button>
        <button type="button" class="btn filled grow lg" onClick={() => { setHeard(null); setError(''); next() }}>{index + 1 < total ? 'Câu tiếp' : 'Xem kết quả'}</button>
      </div>
    }>
      {!RecognitionCtor && <Card tone="error"><div class="small">Trình duyệt này không hỗ trợ nhận giọng nói. Trên iPhone hãy dùng Safari (iOS 14.5 trở lên); trên máy tính dùng Chrome hoặc Edge.</div></Card>}
      <StepCard key={row.zh}>
        {result ? <ColoredSentence text={row.zh} flags={result[0]} /> : <div class="title-l center" lang="zh-CN">{row.zh}</div>}
        {showPy && <PinyinText pinyin={row.pinyin} class="small center block" />}
        <div class="small center">{row.translation}</div>
        <div class="row-c">
          <button type="button" class="btn tonal" onClick={() => speak(row.zh)}><Volume2 size={18} /> Nghe mẫu</button>
          <button type="button" class="btn outlined" onClick={() => speak(row.zh, true)}>Nghe chậm</button>
          <Chip selected={showPy} onClick={() => setShowPy(!showPy)}>Pinyin</Chip>
        </div>
      </StepCard>
      <div class="center">
        <button type="button" class={`icon-btn tonal xl ${listening ? 'on' : ''}`} aria-label="Bấm để nói" disabled={!RecognitionCtor || listening} onClick={listen}><Mic size={40} /></button>
        <div class="label">{listening ? 'Đang nghe…' : 'Bấm để nói'}</div>
      </div>
      {error && <div class="small accent-error center">{error}</div>}
      <Fold open={!!result}>{() => result && (
        <Card>
          <div class={`title-m ${result[1] >= 75 ? 'accent-ok' : 'accent-error'}`}>{result[1]} điểm — {verdict(result[1])}</div>
          <div class="body-l">Máy nghe được: <span lang="zh-CN">{heard}</span></div>
          <div class="small">Xanh: đúng · Cam: đúng âm nhưng sai thanh · Đỏ: chưa nghe ra.</div>
          {result[0].some((x) => x === M_TONE) && (
            <div class="small accent-tone">Có {result[0].filter((x) => x === M_TONE).length} chữ sai thanh — nghe chậm câu mẫu và chú ý cao độ của những chữ màu cam.</div>
          )}
        </Card>
      )}</Fold>
    </Page>
  )
}

// ====================================================================== Viết câu

/** run.mode: hint = ghép từ các từ có sẵn (mỗi từ dùng một lần), translate = tự dịch, compose = đặt câu với từ. */
export function WritingRun({ run }: { run: SetRun }) {
  const { row, index, total, percent, score, next, again } = useRows(run, true)
  const compose = run.mode === 'compose'
  const hints = useMemo(() => (row && run.mode === 'hint' ? R.shuffle(row.seg.split(' ').filter((t) => t && !isPunct(t))) : []), [row])
  const [text, setText] = useState('')
  const [picked, setPicked] = useState<number[]>([])
  const [checked, setChecked] = useState(false)
  const input = run.mode === 'hint' ? picked.map((i) => hints[i]).join('') : text
  const reset = () => { setText(''); setPicked([]); setChecked(false) }

  const result = useMemo(() => (row && checked && !compose ? matchScore(row.zh, input, new Map(), false) : null), [row, checked])
  const samples = useMemo(() => {
    if (!row || !checked || !compose) return []
    const w = content.wordBySimplified(row.word)
    return w ? content.examples(w.id).slice(0, 3).map((e) => `${e.zh} — ${e.translation}`) : []
  }, [row, checked])
  const hasWord = !!row && input.includes(row.word)
  const longEnough = !!row && hanOnly(input).length >= row.word.length + 3

  const check = () => {
    if (!row) return
    setChecked(true)
    score(compose ? (hasWord && longEnough ? 100 : 0) : matchScore(row.zh, input, new Map(), false)[1])
  }

  if (!row) return <SetResult run={run} percent={percent} count={total} onAgain={again} />
  return (
    <Page phase="run" title={run.title} step={[index + 1, total]} footer={checked ? (
      <div class="row gap">
        <button type="button" class="btn outlined grow lg" onClick={reset}>Viết lại</button>
        <button type="button" class="btn filled grow lg" onClick={() => { reset(); next() }}>{index + 1 < total ? 'Câu tiếp' : 'Xem kết quả'}</button>
      </div>
    ) : <button type="button" class="btn filled block lg" disabled={!HAN.test(input)} onClick={check}>Kiểm tra</button>}>
      <StepCard key={row.zh}>
        {!compose ? (
          <>
            <div class="label">Dịch sang tiếng Trung:</div>
            <div class="title-m">{row.translation}</div>
            {run.mode === 'translate' && <div class="small muted">Gợi ý: câu có dùng từ <span lang="zh-CN">{row.word}</span></div>}
          </>
        ) : (
          <>
            <div class="label">Dùng từ sau để đặt một câu:</div>
            <div class="title-l" lang="zh-CN">{row.word}</div>
            <PinyinText pinyin={row.wordPinyin} class="small" />
            <div class="small">{row.wordMeaning.split(';')[0]}</div>
          </>
        )}
      </StepCard>
      {run.mode === 'hint' ? (
        <>
          <WordTiles key={row.zh} tokens={hints} picked={picked} onPicked={setPicked} disabled={checked} showBank={!checked} hint="Chạm hoặc kéo từ vào đây. Chạm lại hoặc kéo ra để bỏ." />
          {!checked && <div class="center"><button type="button" class="btn text" disabled={!picked.length} onClick={() => setPicked([])}>Xoá hết</button></div>}
        </>
      ) : (
        <textarea class="text-input" lang="zh-CN" rows={3} placeholder="Câu tiếng Trung của bạn" value={text} disabled={checked}
          onInput={(e) => setText((e.target as HTMLTextAreaElement).value)} />
      )}
      <Fold open={checked}>{() => (
        <Card>
          {!compose && result ? (
            <>
              <div class={`title-m ${result[1] >= 75 ? 'accent-ok' : 'accent-error'}`}>{result[1]}% giống câu mẫu — {verdict(result[1])}</div>
              <div class="label">Câu mẫu (chữ đỏ là chữ bạn thiếu hoặc viết khác):</div>
              <ColoredSentence text={row.zh} flags={result[0]} />
              <PinyinText pinyin={row.pinyin} class="small" />
              <div class="small">Câu dịch có thể đúng dù khác câu mẫu — hãy tự so sánh.</div>
            </>
          ) : (
            <>
              <div class={`title-m ${hasWord && longEnough ? 'accent-ok' : 'accent-error'}`}>
                {!hasWord ? `Câu chưa dùng từ ${row.word}.` : !longEnough ? 'Câu hơi ngắn, hãy viết đầy đủ hơn (chủ ngữ, vị ngữ…).' : 'Câu đã dùng đúng từ. Hãy so với các câu mẫu bên dưới.'}
              </div>
              <div class="label">Câu mẫu:</div>
              {samples.map((s, i) => <div key={i} class="body-l" lang="zh-CN">{s}</div>)}
            </>
          )}
          <button type="button" class="btn tonal" onClick={() => speak(input)}><Volume2 size={18} /> Nghe câu của bạn</button>
        </Card>
      )}</Fold>
    </Page>
  )
}
