import { useEffect, useMemo, useState } from 'preact/hooks'
import { ChevronRight, Volume2 } from 'lucide-preact'
import { content, type Extra } from '../data/content'
import { extraFlag, join, situationData, type Situation } from '../data/extras'
import * as R from '../data/repo'
import { flags, setFlag, userVersion } from '../data/user'
import { speak, speakDialogue, spokenLine, stopSpeaking } from '../data/tts'
import { Card, Chip, EmptyState, ExampleRow, Page, PinyinText, TtsWarning } from '../ui/components'
import { Celebrate, CountUp } from '../ui/feedback'
import { Fold, Step, Swap, Tick } from '../ui/motion'
import { LevelChips, useLevel } from '../ui/level'
import { Pic } from '../ui/pic'
import { nav, useKept } from '../ui/router'

// Hội thoại theo tình huống. Port 1:1 từ Android: ui/practice/SituationScreens.kt

export function Situations() {
  userVersion.value
  const all = useMemo(() => content.extras('st'), [])
  const levels = useMemo(() => [...new Set(all.map((e) => e.level))], [])
  const [level, setLevel] = useLevel(levels)
  const rows = all.filter((e) => e.level === level)
  return (
    <Page title="Tình huống giao tiếp">
      <p class="muted">{all.length} hội thoại. Nghe, học mẫu câu, rồi đóng một vai để tự nói.</p>
      <LevelChips value={level} levels={levels} onChange={setLevel} />
      <div class="small muted">{R.levelName(level)}: đã đóng vai {rows.filter((e) => flags.has(extraFlag(e))).length}/{rows.length} tình huống.</div>
      <Swap on={level}><Card class="word-group">
        {rows.map((e) => (
          <button type="button" class="list-row" key={e.id} onClick={() => nav.go(`/situations/${e.id}`)}>
            <Pic e={situationData(e).icon} size={40} />
            <span class="grow"><span class="title-m block">{e.title}</span><span class="small muted block" lang="zh-CN">{e.sub}</span></span>
            <Tick id={extraFlag(e)} done={flags.has(extraFlag(e))} label="Đã đóng vai" />
            <ChevronRight size={20} class="muted" />
          </button>
        ))}
      </Card></Swap>
    </Page>
  )
}

function useSituation(id: number): [Extra, Situation] | null {
  return useMemo(() => { const e = content.extra('st', id); return e ? [e, situationData(e)] : null }, [id])
}
const Missing = () => <Page title="Tình huống"><EmptyState title="Không có tình huống này" body="Hãy chọn tình huống khác trong danh sách." /></Page>

export function SituationPage({ id }: { id: number }) {
  const got = useSituation(id)
  const [st, set] = useKept('situation', () => ({ py: true, vi: true }))
  useEffect(() => stopSpeaking, [])
  if (!got) return <Missing />
  const [e, d] = got
  return (
    <Page title={e.title} footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/roleplay/${id}`)}>Đóng vai: {d.b.toLowerCase()}</button>}>
      <Card>
        <div class="row gap">
          <Pic e={d.icon} size={56} />
          <div class="grow"><div class="title-l" lang="zh-CN">{e.sub}</div><div class="small muted">{d.scene}</div></div>
        </div>
      </Card>
      <TtsWarning />
      <div class="row gap wrap-row">
        <Chip selected={st.py} onClick={() => set({ py: !st.py })}>Pinyin</Chip>
        <Chip selected={st.vi} onClick={() => set({ vi: !st.vi })}>Bản dịch</Chip>
        <span class="grow" />
        <button type="button" class="btn tonal sm" onClick={() => speakDialogue(d.l.map(([who, zh]) => [who, join(zh)]))}><Volume2 size={18} /> Nghe cả bài</button>
      </div>
      <div class="chat">
        {d.l.map(([who, zh, py, vi], i) => (
          <button type="button" key={i} class={`bubble ${who} ${spokenLine.value === i ? 'spoken' : ''}`} onClick={() => speak(join(zh))} aria-label={`Nghe câu của ${who === 'A' ? d.a : d.b}`}>
            {(i === 0 || (i === 1)) && <span class="tiny muted block">{who === 'A' ? d.a : d.b}</span>}
            <span class="ex-zh block" lang="zh-CN">{join(zh)}</span>
            <Fold open={st.py}>{() => <PinyinText pinyin={py} class="small block" />}</Fold>
            <Fold open={st.vi}>{() => <span class="small muted block">{vi}</span>}</Fold>
          </button>
        ))}
      </div>
      <Card>
        <div class="title-m">Mẫu câu cần nhớ</div>
        {d.k.map(([zh, py, vi], i) => <ExampleRow key={i} zh={join(zh)} pinyin={py} vi={vi} />)}
      </Card>
    </Page>
  )
}

/** Đóng vai B: máy đọc câu của A, đến lượt B chỉ hiện nghĩa tiếng Việt, tự nói rồi mở câu mẫu. */
export function RolePlay({ id }: { id: number }) {
  const got = useSituation(id)
  const [at, setAt] = useState(0)
  const [shown, setShown] = useState(false)
  const [good, setGood] = useState(0)
  useEffect(() => stopSpeaking, [])
  useEffect(() => { const l = got?.[1].l[at]; if (l && l[0] === 'A') speak(join(l[1])) }, [at])
  if (!got) return <Missing />
  const [e, d] = got
  const mine = d.l.filter((l) => l[0] === 'B').length
  if (at >= d.l.length) {
    return (
      <Page phase="result" title={e.title}>
        <div class="result">
          <Celebrate seal={good === mine ? '满分' : '真棒'} party={good * 10 >= mine * 7} />
          <div class="display"><CountUp value={good} />/{mine}</div>
          <div class="title-m center">{good === mine ? 'Bạn nói được cả vai này.' : 'Nghe lại các câu chưa nói được rồi thử lần nữa nhé.'}</div>
          <button type="button" class="btn filled block" onClick={() => { setGood(0); setShown(false); setAt(0) }}>Đóng vai lại</button>
          <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
        </div>
      </Page>
    )
  }
  const [who, zh, py, vi] = d.l[at]
  const next = (ok = false) => {
    if (ok) setGood(good + 1)
    if (at + 1 === d.l.length) setFlag(extraFlag(e))
    setShown(false)
    setAt(at + 1)
  }
  return (
    <Page phase="run" title={e.title} step={[at + 1, d.l.length]} footer={
      who === 'A' ? <button type="button" class="btn filled block lg" onClick={() => next()}>Đến lượt tôi</button>
        : !shown ? <button type="button" class="btn filled block lg" onClick={() => { setShown(true); speak(join(zh)) }}>Xem câu mẫu</button>
          : <div class="row gap"><button type="button" class="btn outlined grow" onClick={() => next()}>Chưa nói được</button><button type="button" class="btn filled grow" onClick={() => next(true)}>Nói được</button></div>
    }>
      <Step key={at}>
        <Card class="q-prompt">
          <div class="label">{who === 'A' ? `${d.a} nói` : `Đến lượt bạn (${d.b.toLowerCase()}). Hãy nói to câu này:`}</div>
          {who === 'B' && <div class="title-l center">{vi}</div>}
          <Fold open={who === 'A' || shown} class="col center gap-s">{() => (
            <>
              <div class="sent-l" lang="zh-CN">{join(zh)}</div>
              <PinyinText pinyin={py} class="center block" />
              {who === 'A' && <div class="center muted">{vi}</div>}
              <button type="button" class="btn tonal sm" onClick={() => speak(join(zh))}><Volume2 size={18} /> Nghe</button>
            </>
          )}</Fold>
        </Card>
      </Step>
    </Page>
  )
}
