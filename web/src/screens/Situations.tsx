import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import { Check, ChevronRight, GraduationCap, Mic, Volume2, X } from 'lucide-preact'
import { content, type Extra } from '../data/content'
import { extraFlag, join, situationData, TURN_PASS, turnsOf, WORK_LEVEL, workWordsFlag, type Situation } from '../data/extras'
import { groupInOrder } from '../data/folds'
import { canListen, listen } from '../data/listen'
import { bestMatch } from '../data/match'
import * as R from '../data/repo'
import { flags, setFlag, userVersion } from '../data/user'
import { speak, speakDialogue, spokenLine, stopSpeaking } from '../data/tts'
import { Card, Chip, EmptyState, ExampleRow, Page, PinyinText, Progress, Segmented, TtsWarning } from '../ui/components'
import { Celebrate, CountUp } from '../ui/feedback'
import { FoldCard, useFolds } from '../ui/groups'
import { Fold, Step, Swap, Tick } from '../ui/motion'
import { LevelChips, useLevel } from '../ui/level'
import { Pic } from '../ui/pic'
import { nav, useKept } from '../ui/router'
import { ColoredSentence } from './Skills'
import { ToneButton, ToneSentence } from './Tones'

// Hội thoại theo tình huống (st) và lộ trình Đi làm (wk). Port 1:1 từ Android: ui/practice/SituationScreens.kt

export type TalkKind = 'st' | 'wk'
const PATH: Record<TalkKind, string> = { st: '/situations', wk: '/work' }

const TalkRow = ({ e, sub }: { e: Extra; sub?: string }) => (
  <button type="button" class="list-row" onClick={() => nav.go(`${PATH[e.kind as TalkKind]}/${e.id}`)}>
    <Pic e={situationData(e).icon} size={40} />
    <span class="grow"><span class="title-m block">{e.title}</span><span class="small muted block" lang="zh-CN">{e.sub}</span>{sub && <span class="small muted block">{sub}</span>}</span>
    <Tick id={extraFlag(e)} done={flags.has(extraFlag(e))} label="Đã đóng vai" />
    <ChevronRight size={20} class="muted" />
  </button>
)

export function Situations() {
  userVersion.value
  const all = useMemo(() => content.extras('st'), [])
  const levels = useMemo(() => [...new Set(all.map((e) => e.level))], [])
  const [level, setLevel] = useLevel(levels)
  const rows = all.filter((e) => e.level === level)
  return (
    <Page title="Tình huống giao tiếp">
      <p class="muted">{all.length} hội thoại. Nghe, học mẫu câu, rồi đóng một vai: bạn nói, app nghe, chấm và đáp lại.</p>
      <LevelChips value={level} levels={levels} onChange={setLevel} />
      <div class="small muted">{R.levelName(level)}: đã đóng vai {rows.filter((e) => flags.has(extraFlag(e))).length}/{rows.length} tình huống.</div>
      <Swap on={level}><Card class="word-group">{rows.map((e) => <TalkRow key={e.id} e={e} />)}</Card></Swap>
    </Page>
  )
}

// ====================================================================== lộ trình Đi làm

const learnedWords = (d: Situation) => (d.w ?? []).filter((w) => R.isLearned(R.wordKey(w))).length

export function Work() {
  userVersion.value
  const all = useMemo(() => content.extras('wk').map((e) => ({ e, d: situationData(e) })), [])
  const [st, set] = useKept('work', () => ({ by: 'g' as 'g' | 'l' }))
  const groups = groupInOrder([...all].sort((a, b) => (st.by === 'l' ? a.e.level - b.e.level : 0) || a.e.id - b.e.id), (x) => (st.by === 'g' ? x.d.g! : R.levelName(x.e.level)))
  const isDone = (e: Extra) => flags.has(extraFlag(e))
  const next = all.find((x) => !isDone(x.e))
  const folds = useFolds(`work${st.by}`, () => [(groups.find(([, xs]) => xs.some((x) => x.e.id === next?.e.id)) ?? groups[0])?.[0] ?? ''])
  const words = all.reduce((n, x) => n + x.d.w!.length, 0)
  const known = all.reduce((n, x) => n + learnedWords(x.d), 0)
  const done = all.filter((x) => isDone(x.e)).length
  return (
    <Page title="Tiếng Trung đi làm" footer={next && <button type="button" class="btn filled block lg" onClick={() => nav.go(`/work/${next.e.id}`)}>{done ? 'Học tiếp' : 'Bắt đầu'}: {next.e.title}</button>}>
      <p class="muted">{all.length} hội thoại ở xưởng và văn phòng: nhận ca, báo lỗi máy, kiểm hàng, xin nghỉ, hỏi giá, giục giao hàng. Mỗi bài có khoảng 10 từ.</p>
      <Card>
        <div class="row gap"><span class="grow title-s">Đã đóng vai</span><span class="small">{done}/{all.length} bài</span></div>
        <Progress value={done / all.length} />
        <div class="row gap"><span class="grow title-s">Từ đã học</span><span class="small">{known}/{words} từ</span></div>
        <Progress value={known / words} />
      </Card>
      <Segmented value={st.by} options={[{ id: 'g', label: 'Theo việc' }, { id: 'l', label: 'Theo cấp HSK' }]} onChange={(by) => set({ by })} />
      <Swap on={st.by === 'g' ? 0 : 1}>{groups.map(([name, xs]) => {
        const n = xs.filter((x) => isDone(x.e)).length
        return (
          <FoldCard key={name} title={name} sub={n ? `Đã đóng vai ${n}/${xs.length} bài` : `${xs.length} bài`} done={n === xs.length} mark={<Pic e={xs[0].d.icon} size={40} />} on={folds.has(name)} onToggle={() => folds.toggle(name)}>
            {() => <div class="fold-list">{xs.map(({ e, d }) => <TalkRow key={e.id} e={e} sub={`${st.by === 'g' ? `${R.levelName(e.level)}, ` : ''}đã học ${learnedWords(d)}/${d.w!.length} từ`} />)}</div>}
          </FoldCard>
        )
      })}</Swap>
    </Page>
  )
}

// ====================================================================== một hội thoại

function useTalk(kind: TalkKind, id: number): [Extra, Situation] | null {
  return useMemo(() => { const e = content.extra(kind, id); return e ? [e, situationData(e)] : null }, [kind, id])
}
/** Vai B ghi là "Bạn", "Bạn (người mua)" thì không cần nhắc lại vai. */
const isYou = (d: Situation) => d.b.startsWith('Bạn')
const Missing = () => <Page title="Tình huống"><EmptyState title="Không có tình huống này" body="Hãy chọn tình huống khác trong danh sách." /></Page>

export function SituationPage({ kind, id }: { kind: TalkKind; id: number }) {
  userVersion.value
  const got = useTalk(kind, id)
  const [st, set] = useKept('situation', () => ({ py: true, vi: true }))
  useEffect(() => stopSpeaking, [])
  if (!got) return <Missing />
  const [e, d] = got
  const known = learnedWords(d)
  return (
    <Page title={e.title} footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/roleplay/${kind}/${id}`)}>{isYou(d) ? 'Bắt đầu đóng vai' : `Đóng vai: ${d.b.toLowerCase()}`}</button>}>
      <Card>
        <div class="row gap">
          <Pic e={d.icon} size={56} />
          <div class="grow"><div class="title-l" lang="zh-CN">{e.sub}</div><div class="small muted">{d.scene}</div></div>
        </div>
      </Card>
      <TtsWarning />
      {d.w && (
        <Card class="word-group">
          <button type="button" class="list-row" onClick={() => nav.go(`/lesson/${WORK_LEVEL}/${id}`)}>
            <span class="icon-circle"><GraduationCap size={20} /></span>
            <span class="grow"><span class="title-m block">Học {d.w.length} từ của bài</span><span class="small muted block" lang="zh-CN">{d.w.join('、')}</span>
              {known > 0 && <span class="small muted block">Đã học {known}/{d.w.length} từ</span>}</span>
            <Tick id={workWordsFlag(id)} done={flags.has(workWordsFlag(id))} label="Đã học từ" />
            <ChevronRight size={20} class="muted" />
          </button>
        </Card>
      )}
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

// ====================================================================== đóng vai

const AGAIN = '不好意思，我没听清楚，请你再说一遍。'
interface Said { /** null: tự chấm hoặc bỏ qua. */ score: number | null; flags: number[]; ok: boolean; /** Đã xem câu mẫu trước khi nói được. */ helped: boolean }

/** Đóng vai B: máy nói câu của A, bạn nhìn nghĩa tiếng Việt rồi nói; máy nghe, chấm, và A đáp lại. Không nhận được giọng nói thì tự chấm. */
export function RolePlay({ kind, id }: { kind: TalkKind; id: number }) {
  const got = useTalk(kind, id)
  const turns = useMemo(() => (got ? turnsOf(got[1].l) : []), [got])
  const [at, setAt] = useState(0)
  const [said, setSaid] = useState<Said[]>([])
  const [shown, setShown] = useState(false)
  const [tries, setTries] = useState(0)
  const [busy, setBusy] = useState(false)
  const [last, setLast] = useState<{ flags: number[]; score: number; text: string } | null>(null)
  const [error, setError] = useState('')
  const [self, setSelf] = useState(!canListen)
  const [tones, setTones] = useState(-1)
  const stop = useRef(() => {})
  const timer = useRef(0)
  const quiet = () => { stop.current(); clearTimeout(timer.current); stopSpeaking() }
  useEffect(() => quiet, [])
  const talk = (lines: Situation['l']) => speakDialogue(lines.map(([who, zh]) => [who, join(zh)]))
  useEffect(() => { if (turns[at]?.a.length) talk(turns[at].a) }, [at, turns])
  if (!got) return <Missing />
  const [e, d] = got
  const mine = turns.flatMap((t) => (t.b ? [t.b] : []))

  if (tones >= 0) {
    const [, zh, py, vi] = mine[tones]
    return <ToneSentence zh={join(zh)} vi={vi} chunks={R.sentenceTones(join(zh), zh, py)} onBack={() => setTones(-1)} />
  }
  if (at >= turns.length) {
    const good = said.filter((s) => s.ok && !s.helped).length
    return (
      <Page phase="result" title={e.title}>
        <div class="result">
          <Celebrate seal={good === mine.length ? '满分' : '真棒'} party={good * 10 >= mine.length * 7} />
          <div class="display"><CountUp value={good} />/{mine.length}</div>
          <div class="title-m center">{good === mine.length ? 'Bạn nói được cả vai này.' : 'Số câu bạn tự nói được. Nghe lại các câu còn lại rồi thử lần nữa nhé.'}</div>
          <Card>
            <div class="title-s">Các câu của bạn</div>
            {mine.map(([, zh, , vi], i) => {
              const s = said[i]
              return (
                <div class="said-row" key={i}>
                  {s?.ok && !s.helped ? <Check size={20} class="accent-ok" aria-label="Tự nói được" /> : <X size={20} class="accent-error" aria-label="Chưa tự nói được" />}
                  <div class="grow">
                    <button type="button" class="ex-zh plain-btn" lang="zh-CN" onClick={() => speak(join(zh))}>{join(zh)}</button>
                    <div class="small muted">{vi}</div>
                    <div class="small">{s?.score != null ? `${s.score} điểm${s.ok && s.helped ? ', sau khi xem mẫu' : ''}` : s?.ok ? 'Tự chấm: nói được' : 'Chưa nói được'}</div>
                    <ToneButton onClick={() => { stopSpeaking(); setTones(i) }}>Chấm thanh</ToneButton>
                  </div>
                </div>
              )
            })}
          </Card>
          <button type="button" class="btn filled block" onClick={() => { setSaid([]); setAt(0) }}>Đóng vai lại</button>
          <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
        </div>
      </Page>
    )
  }

  const { a, b } = turns[at]
  const passed = !!last && last.score >= TURN_PASS
  const next = (s?: Said) => {
    quiet()
    if (s) setSaid((all) => [...all, s])
    if (at + 1 === turns.length) setFlag(extraFlag(e))
    setShown(false); setTries(0); setLast(null); setError(''); setBusy(false)
    setAt(at + 1)
  }
  const show = () => { setShown(true); if (b) speak(join(b[1])) }
  const say = () => {
    if (!b || busy) return
    quiet()
    setError(''); setLast(null); setBusy(true)
    stop.current = listen({
      heard: (alts) => {
        const zh = join(b[1])
        const m = bestMatch(zh, b[2], alts, R.readings(zh + alts.join('')))
        setLast(m)
        if (m.score >= TURN_PASS) {
          // Nói được: dừng một nhịp cho kịp nhìn điểm rồi người kia đáp lại.
          timer.current = window.setTimeout(() => next({ score: m.score, flags: m.flags, ok: true, helped: shown }), 1800)
          return
        }
        setTries(tries + 1)
        if (tries + 1 >= 2) show()
        else speak(AGAIN)
      },
      error: (msg, fatal) => { setError(fatal ? `${msg} Bạn tự chấm nhé.` : msg); if (fatal) setSelf(true) },
      end: () => setBusy(false),
    })
  }
  const footer = !b ? <button type="button" class="btn filled block lg" onClick={() => next()}>Xem kết quả</button>
    : passed ? <button type="button" class="btn filled block lg" onClick={() => next({ score: last.score, flags: last.flags, ok: true, helped: shown })}>Tiếp tục</button>
      : !shown ? <button type="button" class={`btn ${self ? 'filled' : 'outlined'} block lg`} disabled={busy} onClick={show}>Xem câu mẫu</button>
        : self ? <div class="row gap"><button type="button" class="btn outlined grow" onClick={() => next({ score: null, flags: [], ok: false, helped: true })}>Chưa nói được</button><button type="button" class="btn filled grow" onClick={() => next({ score: null, flags: [], ok: true, helped: false })}>Nói được</button></div>
          : <button type="button" class="btn outlined block lg" disabled={busy} onClick={() => next({ score: last?.score ?? null, flags: last?.flags ?? [], ok: false, helped: true })}>Bỏ qua câu này</button>
  return (
    <Page phase="run" title={e.title} step={[at + 1, turns.length]} footer={footer}>
      <Step key={at}>
        <div class="chat">
          {a.map(([, zh, py, vi], i) => (
            <button type="button" key={i} class={`bubble A ${spokenLine.value === i ? 'spoken' : ''}`} onClick={() => talk([a[i]])}>
              {i === 0 && <span class="tiny muted block">{d.a}</span>}
              <span class="ex-zh block" lang="zh-CN">{join(zh)}</span>
              <PinyinText pinyin={py} class="small block" />
              <span class="small muted block">{vi}</span>
            </button>
          ))}
        </div>
        {b && (
          <Card class="q-prompt">
            <div class="label center">Đến lượt bạn{isYou(d) ? '' : ` (${d.b.toLowerCase()})`}. Hãy nói bằng tiếng Trung:</div>
            <div class="title-l center">{b[3]}</div>
            {passed && <ColoredSentence text={join(b[1])} flags={last.flags} />}
            <Fold open={shown && !passed} class="col center gap-s">{() => (
              <>
                <div class="sent-l" lang="zh-CN">{join(b[1])}</div>
                <PinyinText pinyin={b[2]} class="center block" />
                <button type="button" class="btn tonal sm" onClick={() => speak(join(b[1]))}><Volume2 size={18} /> Nghe</button>
              </>
            )}</Fold>
          </Card>
        )}
      </Step>
      {b && !self && (
        <div class="center">
          <button type="button" class={`icon-btn tonal xl ${busy ? 'on' : ''}`} aria-label="Bấm để nói" disabled={busy || passed} onClick={say}><Mic size={40} /></button>
          <div class="label" aria-live="polite">{busy ? 'Đang nghe…' : passed ? `${last.score} điểm.${turns[at + 1]?.a.length ? ` ${d.a} đang trả lời…` : ''}` : 'Bấm để nói'}</div>
        </div>
      )}
      {last && !passed && (
        <Card>
          <div class="title-s accent-error">{last.score} điểm. {shown ? 'Nghe câu mẫu rồi nói lại nhé.' : `${d.a} chưa nghe rõ, bạn nói lại nhé.`}</div>
          <div class="small">Máy nghe được: <span lang="zh-CN">{last.text}</span></div>
        </Card>
      )}
      {error && <div class="small accent-error center" role="alert">{error}</div>}
      {b && canListen && !passed && <div class="center"><button type="button" class="btn text sm" onClick={() => { quiet(); setBusy(false); setError(''); setSelf(!self) }}>{self ? 'Dùng micro để app chấm' : 'Không dùng micro, tự chấm'}</button></div>}
    </Page>
  )
}
