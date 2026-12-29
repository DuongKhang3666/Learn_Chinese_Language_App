import { useEffect, useMemo, useState } from 'preact/hooks'
import type { Reading, SentenceRow } from '../data/content'
import * as R from '../data/repo'
import { speak, speakDialogue } from '../data/tts'
import { PinyinText, PlayIcon } from '../ui/components'
import { useStep } from '../ui/motion'

// Port 1:1 từ Android: ui/practice/SentenceQuestions.kt

export type SKind = 'ORDER' | 'FILL' | 'LISTEN' | 'MEANING' | 'LISTEN_FILL' | 'PASSAGE_LISTEN' | 'PASSAGE_READ'
export const SKINDS: { id: SKind; title: string; short: string }[] = [
  { id: 'ORDER', title: 'Sắp xếp các từ thành câu đúng', short: 'Sắp xếp câu' },
  { id: 'FILL', title: 'Chọn từ thích hợp điền vào chỗ trống', short: 'Điền từ' },
  { id: 'LISTEN', title: 'Nghe câu và chọn nghĩa đúng', short: 'Nghe hiểu' },
  { id: 'MEANING', title: 'Đọc câu và chọn nghĩa đúng', short: 'Đọc hiểu' },
  { id: 'LISTEN_FILL', title: 'Nghe câu và chọn từ bạn nghe thấy', short: 'Nghe từ' },
]
const PASSAGE_KINDS: { id: SKind; title: string; short: string }[] = [
  { id: 'PASSAGE_LISTEN', title: 'Nghe đoạn hội thoại/đoạn văn và trả lời', short: 'Nghe đoạn' },
  { id: 'PASSAGE_READ', title: 'Đọc đoạn văn và trả lời', short: 'Đọc đoạn' },
]
export const kindInfo = (k: SKind) => [...SKINDS, ...PASSAGE_KINDS].find((x) => x.id === k)!

export interface SQuestion {
  kind: SKind
  row: SentenceRow
  tokens: string[]
  tail: string
  options: string[]
  answer: number
  blanked: string
  /** Bài nghe/đọc đoạn: [người nói, câu], câu hỏi, id bài. */
  passage?: [string, string][]
  prompt?: string
  passageId?: number
  /** Pinyin của từng câu trong đoạn. */
  lines?: string[]
  /** Chưa hiện chữ của đoạn sau khi trả lời, vì còn câu hỏi khác về đoạn này. */
  hidden?: boolean
}

type Tok = [string, string]
function parseJson<T>(json: string): T[] { try { return JSON.parse(json) as T[] } catch { return [] } }

/** Câu hỏi nghe/đọc đoạn từ một bài đọc (port từ Android passageQuestions). */
export function passageQuestions(r: Reading, kind: SKind): SQuestion[] {
  const paras = parseJson<{ t: Tok[]; vi: string; sp?: Tok[] }>(r.body)
  const lines = paras.map((p) => [(p.sp ?? []).map((x) => x[0]).join(''), p.t.map((x) => x[0]).join('')] as [string, string])
  const row: SentenceRow = {
    id: -r.id, zh: lines.map(([s, t]) => (s ? `${s}：` : '') + t).join('\n'), pinyin: '', translation: paras.map((p) => p.vi).join('\n'),
    seg: '', word: r.titleZh.replace(/ /g, ''), wordPinyin: '', wordMeaning: r.title, level: r.level,
  }
  const py = paras.map((p) => p.t.map((x) => x[1]).filter(Boolean).join(' '))
  return parseJson<{ q: string; o: string[]; a: number }>(r.questions).map((q) => ({
    kind, row, tokens: [], tail: '', options: q.o, answer: q.a, blanked: '', passage: lines, prompt: q.q, passageId: r.id, lines: py,
  }))
}

const isPunct = (t: string) => !/[\p{L}\p{N}]/u.test(t)
const tokensOf = (r: SentenceRow) => r.seg.split(' ').filter((t) => t.trim())

function mergePieces(tokens: string[], max: number): string[] {
  const out = [...tokens]
  while (out.length > max) {
    let best = 0
    let bestLen = Infinity
    for (let i = 0; i < out.length - 1; i++) {
      const l = out[i].length + out[i + 1].length
      if (l < bestLen) { bestLen = l; best = i }
    }
    out.splice(best, 2, out[best] + out[best + 1])
  }
  return out
}

/** avoid: từ không được dùng làm đáp án nhiễu của câu, vì cũng có thể đúng. */
export function buildSentenceQuestions(rows: SentenceRow[], kinds: SKind[], wordPool: string[], avoid: (r: SentenceRow) => string[] = () => []): SQuestion[] {
  const allTr = [...new Set(rows.map((r) => r.translation))]
  const out: SQuestion[] = []
  rows.forEach((r, i) => {
    const toks = tokensOf(r)
    const first = i + Math.floor(Math.random() * kinds.length)
    // Câu không hợp với dạng vừa chọn (quá ngắn để sắp xếp…) thì thử dạng kế tiếp.
    for (let t = 0; t < kinds.length; t++) {
      const q = make(r, toks, kinds[(first + t) % kinds.length])
      if (q) { out.push(q); return }
    }
  })
  return out

  function make(r: SentenceRow, toks: string[], kind: SKind): SQuestion | null {
    const base = { kind, row: r, tokens: [] as string[], tail: '', options: [] as string[], answer: -1, blanked: '' }
    if (kind === 'ORDER') {
      let k = toks.length
      while (k > 0 && isPunct(toks[k - 1])) k--
      const pieces = mergePieces(toks.slice(0, k), 8)
      if (pieces.length < 3 || new Set(pieces).size < 2) return null
      return { ...base, tokens: pieces, tail: toks.slice(k).join('') }
    } else if (kind === 'FILL' || kind === 'LISTEN_FILL') {
      const idx = toks.indexOf(r.word)
      if (idx < 0) return null
      const no = [...toks, ...avoid(r)]
      let others = R.shuffle([...new Set(wordPool.filter((w) => w !== r.word && !no.includes(w) && w.length === r.word.length))]).slice(0, 3)
      if (others.length < 3) others = [...others, ...R.shuffle([...new Set(wordPool.filter((w) => w !== r.word && !no.includes(w) && !others.includes(w)))])].slice(0, 3)
      if (others.length < 3) return null
      const options = R.shuffle([...others, r.word])
      return { ...base, options, answer: options.indexOf(r.word), blanked: toks.map((t, j) => (j === idx ? '＿＿' : t)).join('') }
    } else {
      const others = R.shuffle(allTr.filter((t) => t !== r.translation)).slice(0, 3)
      if (others.length < 3) return null
      const options = R.shuffle([...others, r.translation])
      return { ...base, options, answer: options.indexOf(r.translation) }
    }
  }
}

export function loadSentenceQuestions(rows: SentenceRow[], kinds: SKind[]): SQuestion[] {
  const levels = [...new Set(rows.map((r) => r.level))]
  const pool = levels.flatMap((l) => R.levelWords(l, 120)).map((w) => w.hanzi)
  return buildSentenceQuestions(rows, kinds, pool)
}

export const orderCorrect = (q: SQuestion, picked: string[]) => picked.join('') === q.tokens.join('')

/** Một câu hỏi mức câu. reveal = hiện đáp án sau khi trả lời (luyện tập); false = chế độ thi. */
export function SentenceQuestionView({ q, answered, chosen, reveal, onAnswer }: {
  q: SQuestion; answered: boolean; chosen: number; reveal: boolean; onAnswer: (choice: number, ok: boolean) => void
}) {
  const step = useStep()
  const passage = q.kind === 'PASSAGE_LISTEN' || q.kind === 'PASSAGE_READ'
  const listen = q.kind === 'LISTEN' || q.kind === 'LISTEN_FILL'
  useEffect(() => { if (listen) speak(q.row.zh) }, [q])
  useEffect(() => { if (q.kind === 'PASSAGE_LISTEN' && q.passage) speakDialogue(q.passage) }, [q.passageId, q.kind])
  const show = answered && reveal && !q.hidden
  const chinese = q.kind === 'FILL' || q.kind === 'LISTEN_FILL'
  return (
    <div class={`question ${reveal ? '' : step}`}>
      <h2 class="title-m">{kindInfo(q.kind).title}</h2>
      {q.kind === 'ORDER' ? <OrderView q={q} answered={answered} reveal={reveal} onAnswer={onAnswer} /> : (
        <>
          <div class="q-prompt">
            {passage && (
              <>
                {q.kind === 'PASSAGE_LISTEN' && (
                  <div class="row-c">
                    <PlayIcon class="xl" size={40} label="Nghe lại" onPlay={() => q.passage && speakDialogue(q.passage)} />
                  </div>
                )}
                {(q.kind === 'PASSAGE_READ' || show) && (
                  <div class="passage" lang="zh-CN">{q.row.zh.split('\n').map((l, i) => <div key={i}>{l}</div>)}</div>
                )}
                {show && <div class="small muted">{q.row.translation.split('\n').map((l, i) => <div key={i}>{l}</div>)}</div>}
                <div class="title-m center" lang="zh-CN">{q.prompt}</div>
              </>
            )}
            {listen && (
              <div class="row-c">
                <PlayIcon class="xl" size={40} label="Nghe lại" onPlay={() => speak(q.row.zh)} />
                <button type="button" class="btn text" onClick={() => speak(q.row.zh, true)}>Nghe chậm</button>
              </div>
            )}
            {q.kind === 'LISTEN_FILL' && <div class="sent-l" lang="zh-CN">{q.blanked}</div>}
            {q.kind === 'MEANING' && <div class="sent-l" lang="zh-CN">{q.row.zh}</div>}
            {q.kind === 'FILL' && (
              <>
                <div class="sent-l" lang="zh-CN">{q.blanked}</div>
                {(reveal || answered) && <div class="small muted center">{q.row.translation}</div>}
              </>
            )}
            {show && !passage && (
              <>
                {listen && <div class="title-l center" lang="zh-CN">{q.row.zh}</div>}
                <PinyinText pinyin={q.row.pinyin} class="small" />
                {q.kind === 'LISTEN_FILL' && <div class="small center">{q.row.translation}</div>}
              </>
            )}
          </div>
          <div class="options">
            {q.options.map((opt, i) => {
              const state = !answered ? '' : !reveal ? (i === chosen ? 'picked' : '') : i === q.answer ? 'correct' : i === chosen ? 'wrong' : ''
              return (
                <button type="button" key={i} class={`option ${state}`} disabled={answered && !state} onClick={() => { if (!answered) onAnswer(i, i === q.answer) }}>
                  {chinese ? <span class="title-l" lang="zh-CN">{opt}</span> : <span>{opt}</span>}
                </button>
              )
            })}
          </div>
        </>
      )}
    </div>
  )
}

function OrderView({ q, answered, reveal, onAnswer }: { q: SQuestion; answered: boolean; reveal: boolean; onAnswer: (c: number, ok: boolean) => void }) {
  const shuffled = useMemo(() => {
    const idx = q.tokens.map((_, i) => i)
    let s = R.shuffle(idx)
    for (let t = 0; t < 10 && s.map((i) => q.tokens[i]).join('') === q.tokens.join(''); t++) s = R.shuffle(idx)
    return s
  }, [q])
  const [picked, setPicked] = useState<number[]>([])
  useEffect(() => setPicked([]), [q])
  const ok = orderCorrect(q, picked.map((i) => q.tokens[i]))
  return (
    <>
      <div class="body-l center">{q.row.translation}</div>
      <div class="order-answer">
        {picked.map((i) => (
          <button type="button" key={i} class="order-tok" lang="zh-CN" disabled={answered} onClick={() => setPicked(picked.filter((x) => x !== i))}>{q.tokens[i]}</button>
        ))}
        {picked.length === q.tokens.length && q.tail && <span class="title-l" lang="zh-CN">{q.tail}</span>}
      </div>
      <div class="order-bank">
        {shuffled.map((i) => {
          const used = picked.includes(i)
          return (
            <button type="button" key={i} class={`order-tok ${used ? 'used' : ''}`} lang="zh-CN" disabled={answered || used} onClick={() => setPicked([...picked, i])}>{q.tokens[i]}</button>
          )
        })}
      </div>
      {!answered ? (
        <div class="row-c">
          <button type="button" class="btn outlined" disabled={!picked.length} onClick={() => setPicked([])}>Xếp lại</button>
          <button type="button" class="btn filled" disabled={picked.length !== q.tokens.length} onClick={() => onAnswer(0, ok)}>Kiểm tra</button>
        </div>
      ) : reveal && (
        <div class="center">
          <div class={`title-m ${ok ? 'accent-ok' : 'accent-error'}`}>{ok ? 'Chính xác!' : 'Chưa đúng. Câu đúng:'}</div>
          <div class="title-l" lang="zh-CN">{q.row.zh}</div>
          <PinyinText pinyin={q.row.pinyin} class="small" />
        </div>
      )}
    </>
  )
}

/** Danh sách câu làm sai ở màn kết quả. */
export function WrongList({ items }: { items: SQuestion[] }) {
  if (!items.length) return null
  return (
    <div class="card left">
      <div class="title-s">Câu làm sai</div>
      {items.map((q, i) => <div class="mt8" key={i}><WrongItem q={q} /></div>)}
    </div>
  )
}

export function WrongItem({ q }: { q: SQuestion }) {
  return (
    <>
      <div class="label accent-primary">{kindInfo(q.kind).short}</div>
      {q.prompt && <div class="small"><span lang="zh-CN">{q.prompt}</span> — <b>Đáp án: {q.options[q.answer]}</b></div>}
      {/* Cả đoạn chỉ ghi lại một lần, ở câu cuối của đoạn */}
      {!q.hidden && <>
        <button type="button" class="link title-m" lang="zh-CN" onClick={() => speak(q.row.zh)}>{q.row.zh}</button>
        <PinyinText pinyin={q.row.pinyin} class="small" />
        <div class="small">{q.row.translation}</div>
      </>}
      {(q.kind === 'FILL' || q.kind === 'LISTEN_FILL') && <div class="small"><b>Đáp án: {q.row.word}</b> — {q.row.wordMeaning.split(';')[0]}</div>}
    </>
  )
}
