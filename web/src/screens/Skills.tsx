import { useEffect, useMemo, useState } from 'preact/hooks'
import { Mic, Volume2 } from 'lucide-preact'
import { content, type SentenceRow } from '../data/content'
import * as R from '../data/repo'
import { speak, stopSpeaking } from '../data/tts'
import { Card, Chip, Page, PinyinText } from '../ui/components'
import { Fold, useStep } from '../ui/motion'
import { nav } from '../ui/router'

// Port 1:1 từ Android: ui/practice/SkillScreens.kt

const HAN = /\p{Script=Han}/u
const hanOnly = (s: string) => [...s].filter((c) => HAN.test(c))
const plain = (py: string) => [...py.toLowerCase().replace(/ü/g, 'v').normalize('NFD')].filter((c) => c >= 'a' && c <= 'z').join('')
const MARKS: Record<string, number> = { '̄': 1, '́': 2, '̌': 3, '̀': 4 }

/** Thanh điệu của một âm tiết pinyin (có dấu, hoặc dạng "hao3"): 1–4, 5 = thanh nhẹ. */
export function toneOf(py: string): number {
  const last = Number(py.slice(-1))
  if (!Number.isNaN(last) && py.length > 1) return last >= 1 && last <= 4 ? last : 5
  for (const c of py.normalize('NFD')) if (MARKS[c]) return MARKS[c]
  return 5
}

/** Trạng thái từng chữ của câu mẫu sau khi chấm. */
export const M_MISS = 0
export const M_OK = 1
export const M_TONE = 2

/** Các cách đọc của từng chữ (cột pinyin của bảng chữ). */
export const readingsOf = (rows: { ch: string; pinyin: string }[]) =>
  new Map(rows.map((r) => [r.ch, r.pinyin.split(/[ ,;]/).filter(Boolean)]))

/**
 * Pinyin theo ngữ cảnh cho từng chữ Hán của câu mẫu ("hao3"…), dò theo pinyin của cả câu nên đúng
 * cả chữ đa âm. Không dò được thì trả về rỗng. Port từ Android sentencePinyin.
 */
export function sentencePinyin(zh: string, pinyin: string, readings: Map<string, string[]>): string[] {
  const letters: string[] = []
  const tones: number[] = []
  for (const c of pinyin.toLowerCase().normalize('NFD')) {
    if (MARKS[c]) { if (tones.length) tones[tones.length - 1] = MARKS[c] }
    else if (c === '̈') { if (letters.length) letters[letters.length - 1] = 'v' }
    else if (c >= 'a' && c <= 'z') { letters.push(c); tones.push(0) }
  }
  const text = letters.join('')
  const out: string[] = []
  let pos = 0
  for (const ch of zh) {
    if (!HAN.test(ch)) continue
    const cands = [...new Set((readings.get(ch) ?? []).map(plain).filter(Boolean))].sort((a, b) => b.length - a.length)
    const hit = cands.find((c) => text.startsWith(c, pos))
    if (!hit) return []
    let t = 5
    for (let i = pos; i < pos + hit.length; i++) if (tones[i]) { t = tones[i]; break }
    out.push(hit + t)
    pos += hit.length
  }
  return out
}

/**
 * So khớp từng chữ bằng LCS. byPinyin = chấp nhận chữ đồng âm; cùng âm khác thanh → M_TONE (nửa điểm).
 * targetPy = pinyin theo ngữ cảnh của câu mẫu (có thể rỗng), pinyin = bảng pinyin chữ.
 */
export function matchScore(target: string, got: string, pinyin: Map<string, string>, byPinyin: boolean, targetPy: string[] = []): [number[], number] {
  const a = hanOnly(target)
  const b = hanOnly(got)
  if (!a.length) return [[], 0]
  const pyA = (i: number) => targetPy[i] ?? pinyin.get(a[i])
  const same = (i: number, y: string) => {
    if (a[i] === y) return true
    if (!byPinyin) return false
    const pa = pyA(i)
    const pb = pinyin.get(y)
    return !!pa && !!pb && plain(pa) === plain(pb)
  }
  const dp = Array.from({ length: a.length + 1 }, () => new Array<number>(b.length + 1).fill(0))
  for (let i = a.length - 1; i >= 0; i--) for (let j = b.length - 1; j >= 0; j--) {
    dp[i][j] = same(i, b[j]) ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1])
  }
  const st = new Array<number>(a.length).fill(M_MISS)
  let i = 0
  let j = 0
  while (i < a.length && j < b.length) {
    if (same(i, b[j])) {
      const pa = pyA(i)
      const pb = pinyin.get(b[j])
      st[i] = a[i] === b[j] || !pa || !pb || toneOf(pa) === toneOf(pb) || toneOf(pa) === 5 ? M_OK : M_TONE
      i++; j++
    } else if (dp[i + 1][j] >= dp[i][j + 1]) i++
    else j++
  }
  const points = st.filter((x) => x === M_OK).length * 2 + st.filter((x) => x === M_TONE).length
  return [st, Math.floor((points * 50) / Math.max(a.length, b.length))]
}

function ColoredSentence({ text, flags }: { text: string; flags: number[] }) {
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

function LevelPicker({ level, onPick }: { level: number; onPick: (l: number) => void }) {
  return (
    <div class="chips">
      <Chip selected={level === 0} onClick={() => onPick(0)}>Từ đã học</Chip>
      {[1, 2, 3, 4, 5, 6, 7].map((l) => <Chip key={l} selected={level === l} onClick={() => onPick(l)}>{R.levelName(l)}</Chip>)}
    </div>
  )
}

/** Thẻ câu, trượt vào khi sang câu khác. */
const StepCard = ({ children }: { children: preact.ComponentChildren }) => <Card class={useStep()}>{children}</Card>

const loadRows = (level: number): SentenceRow[] => (level === 0 ? R.learnedSentences(20) : R.sentences(level, 20))

function useRows(level: number) {
  const [rows, setRows] = useState<SentenceRow[]>(() => loadRows(level))
  const [index, setIndex] = useState(0)
  const reload = (l = level) => { setRows(loadRows(l)); setIndex(0) }
  const next = () => { if (index + 1 < rows.length) setIndex(index + 1); else reload() }
  return { row: rows[index] as SentenceRow | undefined, reload, next }
}

// ====================================================================== Luyện nói

type Recognition = { lang: string; interimResults: boolean; maxAlternatives: number; start(): void; abort(): void; onresult: ((e: any) => void) | null; onerror: ((e: any) => void) | null; onend: (() => void) | null }
const RecognitionCtor: (new () => Recognition) | undefined =
  typeof window !== 'undefined' ? ((window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition) : undefined

export function Speaking() {
  const [level, setLevel] = useState(0)
  const { row, reload, next } = useRows(level)
  const [showPy, setShowPy] = useState(true)
  const [listening, setListening] = useState(false)
  const [heard, setHeard] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [stats, setStats] = useState({ done: 0, total: 0 })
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
      setStats((s) => ({ done: s.done + 1, total: s.total + best[1][1] }))
    }
    r.onerror = (e) => setError(e?.error === 'not-allowed' ? 'Chưa cho phép dùng micro. Hãy bật quyền micro cho trang này.' : e?.error === 'no-speech' ? 'Không nghe thấy gì, hãy thử lại.' : e?.error === 'network' || navigator.onLine === false ? 'Nhận giọng nói cần có mạng trên máy này. Bạn vẫn nghe câu mẫu và đọc theo được.' : 'Không nhận được giọng nói, hãy thử lại.')
    r.onend = () => setListening(false)
    setError('')
    setListening(true)
    setRec(r)
    r.start()
  }

  return (
    <Page title="Luyện nói" onBack={() => nav.back()}>
      <p class="body-l">Nghe câu mẫu, bấm micro và đọc to. App nhận giọng nói rồi chấm từng chữ và thanh điệu.</p>
      <LevelPicker level={level} onPick={(l) => { setLevel(l); reload(l); setHeard(null) }} />
      {stats.done > 0 && <div class="label accent-primary">Đã luyện {stats.done} câu · điểm trung bình {Math.floor(stats.total / stats.done)}</div>}
      {!RecognitionCtor && <Card tone="error"><div class="small">Trình duyệt này không hỗ trợ nhận giọng nói. Trên iPhone hãy dùng Safari (iOS 14.5 trở lên); trên máy tính dùng Chrome hoặc Edge.</div></Card>}
      {!row ? <p>Chưa có câu phù hợp — hãy chọn cấp khác.</p> : (
        <>
          <StepCard key={row.zh}>
            {result ? <ColoredSentence text={row.zh} flags={result[0]} /> : <div class="title-l center" lang="zh-CN">{row.zh}</div>}
            {showPy && <PinyinText pinyin={row.pinyin} class="small" />}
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
          <div class="row-c">
            <button type="button" class="btn outlined" disabled={!result} onClick={() => setHeard(null)}>Thử lại</button>
            <button type="button" class="btn filled" onClick={() => { setHeard(null); setError(''); next() }}>Câu tiếp</button>
          </div>
        </>
      )}
    </Page>
  )
}

// ====================================================================== Viết câu

export function SentenceWriting() {
  const [level, setLevel] = useState(0)
  const [mode, setMode] = useState<0 | 1>(0)
  const { row, reload, next } = useRows(level)
  const [input, setInput] = useState('')
  const [checked, setChecked] = useState(false)
  const [stats, setStats] = useState({ done: 0, good: 0 })
  const reset = () => { setInput(''); setChecked(false) }

  const result = useMemo(() => (row && checked && mode === 0 ? matchScore(row.zh, input, new Map(), false) : null), [row, checked, mode])
  const samples = useMemo(() => {
    if (!row || !checked || mode !== 1) return []
    const w = content.wordBySimplified(row.word)
    return w ? content.examples(w.id).slice(0, 3).map((e) => `${e.zh} — ${e.translation}`) : []
  }, [row, checked, mode])
  const hasWord = !!row && input.includes(row.word)
  const longEnough = !!row && hanOnly(input).length >= row.word.length + 3

  const check = () => {
    if (!row) return
    setChecked(true)
    const ok = mode === 0 ? matchScore(row.zh, input, new Map(), false)[1] >= 75 : hasWord && longEnough
    setStats((s) => ({ done: s.done + 1, good: s.good + (ok ? 1 : 0) }))
  }

  return (
    <Page title="Viết câu" onBack={() => nav.back()}>
      <div class="chips">
        <Chip selected={mode === 0} onClick={() => { setMode(0); reset() }}>Dịch Việt → Trung</Chip>
        <Chip selected={mode === 1} onClick={() => { setMode(1); reset() }}>Đặt câu với từ</Chip>
      </div>
      <LevelPicker level={level} onPick={(l) => { setLevel(l); reload(l); reset() }} />
      {stats.done > 0 && <div class="label accent-primary">Đã làm {stats.done} câu · đạt {stats.good}</div>}
      {!row ? <p>Chưa có câu phù hợp — hãy chọn cấp khác.</p> : (
        <>
          <StepCard key={`${mode}${row.zh}`}>
            {mode === 0 ? (
              <>
                <div class="label">Dịch sang tiếng Trung:</div>
                <div class="title-m">{row.translation}</div>
                <div class="small muted">Gợi ý: câu có dùng từ <span lang="zh-CN">{row.word}</span></div>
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
          <textarea class="text-input" lang="zh-CN" rows={3} placeholder="Câu tiếng Trung của bạn" value={input} disabled={checked}
            onInput={(e) => setInput((e.target as HTMLTextAreaElement).value)} />
          <button type="button" class="btn filled block" disabled={checked || !HAN.test(input)} onClick={check}>Kiểm tra</button>
          <Fold open={checked}>{() => (
            <Card>
              {mode === 0 && result ? (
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
          <div class="row-c">
            <button type="button" class="btn outlined" disabled={!checked} onClick={reset}>Làm lại</button>
            <button type="button" class="btn filled" onClick={() => { reset(); next() }}>Câu tiếp</button>
          </div>
        </>
      )}
    </Page>
  )
}
