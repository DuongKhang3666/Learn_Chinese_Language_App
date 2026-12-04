import { useMemo, useState } from 'preact/hooks'
import type { CharInfo } from '../data/content'
import * as R from '../data/repo'
import { Card, Chip, Page, PinyinText, Segmented, SpeakButton, Switch } from '../ui/components'
import { parseStrokes, StrokeAnimation, StrokeQuiz } from './strokes'

export function Writing({ initial }: { initial: string }) {
  const [input, setInput] = useState(initial)
  const [text, setText] = useState(initial)
  const [selected, setSelected] = useState(0)
  const chars = useMemo(() => R.chars(text).filter((c) => c.strokes), [text])
  const suggestions = useMemo(() => R.practicePool(12), [])
  const pick = (t: string) => { setInput(t); setText(t); setSelected(0) }

  return (
    <Page title="Luyện viết">
      <form class="row gap" onSubmit={(e) => { e.preventDefault(); pick(input) }}>
        <input class="input grow" lang="zh-CN" value={input} placeholder="Nhập chữ Hán muốn luyện" aria-label="Chữ Hán muốn luyện"
          onInput={(e) => setInput((e.target as HTMLInputElement).value)} />
        <button type="submit" class="btn filled">Luyện</button>
      </form>
      {chars.length === 0 ? (
        <>
          {text.trim() && <p>Chưa có dữ liệu nét cho chữ này (chỉ hỗ trợ ~3.000 chữ trong HSK).</p>}
          {suggestions.length > 0 && (
            <>
              <div class="title-s">Gợi ý từ đã học</div>
              <div class="chips">{suggestions.map((s) => <Chip key={s.key} onClick={() => pick(s.hanzi)}><span class="title-m" lang="zh-CN">{s.hanzi}</span></Chip>)}</div>
            </>
          )}
        </>
      ) : (
        <>
          {chars.length > 1 && (
            <div class="chips">
              {chars.map((c, i) => <Chip key={c.ch} selected={i === selected} onClick={() => setSelected(i)}><span class="title-l" lang="zh-CN">{c.ch}</span></Chip>)}
            </div>
          )}
          <CharPractice key={chars[Math.min(selected, chars.length - 1)].ch} ch={chars[Math.min(selected, chars.length - 1)]} />
        </>
      )}
    </Page>
  )
}

let outlinePref = true

function CharPractice({ ch }: { ch: CharInfo }) {
  const data = useMemo(() => parseStrokes(ch.strokes), [ch.ch])
  const [mode, setMode] = useState(0)
  const [playKey, setPlayKey] = useState(0)
  const [resetKey, setResetKey] = useState(0)
  const [showOutline, setShowOutline] = useState(outlinePref)
  const [progress, setProgress] = useState({ done: 0, mistakes: 0 })
  if (!data) return null
  const finished = progress.done >= data.strokes.length

  return (
    <>
      <Card>
        <div class="row gap">
          <span class="display-s" lang="zh-CN">{ch.ch}</span>
          <div class="grow">
            <PinyinText pinyin={ch.pinyin} class="pinyin-m" />
            {ch.hanViet && <div class="hanviet left">Hán Việt: {ch.hanViet.toUpperCase()}</div>}
            <div class="small clamp2">{data.strokes.length} nét · {ch.meaningVi}</div>
          </div>
          <SpeakButton text={ch.ch} />
        </div>
      </Card>
      <Segmented value={mode} options={[{ id: 0, label: 'Xem thứ tự nét' }, { id: 1, label: 'Tự viết' }]}
        onChange={(m) => { setMode(m); setResetKey(resetKey + 1); setPlayKey(playKey + 1) }} />
      <Card class="board">
        {mode === 0
          ? <StrokeAnimation data={data} playKey={playKey} />
          : <StrokeQuiz data={data} resetKey={resetKey} showOutline={showOutline} onProgress={(done, mistakes) => setProgress({ done, mistakes })} />}
      </Card>
      {mode === 0 ? (
        <button type="button" class="btn outlined block" onClick={() => setPlayKey(playKey + 1)}>Xem lại</button>
      ) : (
        <>
          <div class="row gap">
            <div class={`title-s grow ${finished ? 'accent' : ''}`}>
              {finished ? `Hoàn thành! Sai ${progress.mistakes} lần 🎉` : `Nét ${progress.done + 1}/${data.strokes.length} · Sai ${progress.mistakes}`}
            </div>
          </div>
          <Switch label="Hiện mẫu" checked={showOutline} onChange={(v) => { outlinePref = v; setShowOutline(v) }} />
          <button type="button" class="btn outlined block" onClick={() => setResetKey(resetKey + 1)}>Viết lại</button>
          <p class="small muted">Viết từng nét theo đúng thứ tự: ngang trước sổ sau, trên trước dưới sau, trái trước phải sau. Sai 3 lần, nét đúng sẽ được gợi ý.</p>
        </>
      )}
    </>
  )
}
