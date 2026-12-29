import { useEffect, useState } from 'preact/hooks'
import { Volume2 } from 'lucide-preact'
import { dictations, sameSound, type Dictation } from '../data/extras'
import { M_OK, matchScore } from '../data/match'
import * as R from '../data/repo'
import { speak } from '../data/tts'
import { Card, PinyinText } from '../ui/components'
import { Drill } from './Drill'
import type { SetRun } from './SentenceSets'
import { ColoredSentence } from './Skills'

// Nghe chép chính tả. Port 1:1 từ Android: ui/practice/DictationScreen.kt

type DictMode = 'tiles' | 'type'

export function DictationRun({ run }: { run: SetRun }) {
  return (
    <Drill<Dictation>
      store={run.store} title={run.title} next={run.next} make={() => dictations(run.rows(), R.shuffle)}
      onDone={(correct, total) => run.finish(Math.round((correct * 100) / total))}
      view={(q, chosen, answer) => <DictationView key={q.zh} q={q} mode={run.mode as DictMode} answered={chosen >= 0} onAnswer={(ok) => answer(0, ok)} />}
      explain={(q) => q.vi}
      review={(q) => <><span class="title-m" lang="zh-CN">{q.zh}</span><PinyinText pinyin={q.pinyin} class="small block" /><div class="small muted">{q.vi}</div></>}
    />
  )
}

function DictationView({ q, mode, answered, onAnswer }: { q: Dictation; mode: DictMode; answered: boolean; onAnswer: (ok: boolean) => void }) {
  const [picked, setPicked] = useState<number[]>([])
  const [text, setText] = useState('')
  useEffect(() => { if (!answered) speak(q.zh) }, [q])
  const got = mode === 'tiles' ? picked.map((i) => q.tiles[i]).join('') : text
  const [flags, score] = matchScore(sameSound(q.zh), sameSound(got), new Map(), false)
  return (
    <>
      <Card class="q-prompt">
        <div class="label">Nghe và viết lại câu</div>
        <div class="row-c">
          <button type="button" class="icon-btn tonal xl" aria-label="Nghe câu" onClick={() => speak(q.zh)}><Volume2 size={40} /></button>
        </div>
        <button type="button" class="btn outlined sm" onClick={() => speak(q.zh, true)}>Nghe chậm</button>
      </Card>
      {answered ? (
        <Card>
          <div class="label">Câu đúng, chữ đỏ là chữ bạn thiếu hoặc viết khác</div>
          <ColoredSentence text={q.zh} flags={flags} />
          <PinyinText pinyin={q.pinyin} class="center block" />
          {got && score < 100 && flags.every((f) => f === M_OK) && <div class="small accent-error center">Đủ chữ của câu, nhưng bạn viết thừa chữ khác.</div>}
          <div class="small muted center">Bạn viết: <span lang="zh-CN">{got || 'chưa viết gì'}</span></div>
        </Card>
      ) : mode === 'tiles' ? (
        <>
          <div class="order-answer" lang="zh-CN">
            {picked.length === 0 && <span class="muted small">Chạm các từ bên dưới</span>}
            {picked.map((i) => <button type="button" key={i} class="order-tok" onClick={() => setPicked(picked.filter((x) => x !== i))}>{q.tiles[i]}</button>)}
          </div>
          <div class="order-bank" lang="zh-CN">
            {q.tiles.map((t, i) => {
              const used = picked.includes(i)
              return <button type="button" key={i} class={`order-tok ${used ? 'used' : ''}`} disabled={used} onClick={() => setPicked([...picked, i])}>{t}</button>
            })}
          </div>
        </>
      ) : (
        <textarea class="text-input" lang="zh-CN" rows={2} placeholder="Gõ câu bạn nghe được" value={text} onInput={(e) => setText((e.target as HTMLTextAreaElement).value)} />
      )}
      {!answered && <button type="button" class="btn filled block lg" disabled={!got.trim()} onClick={() => onAnswer(score === 100)}>Kiểm tra</button>}
    </>
  )
}
