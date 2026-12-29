import { useEffect, useMemo } from 'preact/hooks'
import { content, type Reading, type SentenceRow } from '../data/content'
import { readingGroups } from '../data/readings'
import * as R from '../data/repo'
import { PASS } from '../data/sets'
import { stopSpeaking } from '../data/tts'
import { flags, userVersion } from '../data/user'
import { Card, EmptyState, Page, Progress, TtsWarning } from '../ui/components'
import { FoldGroups } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Swap, Tick } from '../ui/motion'
import { Pic } from '../ui/pic'
import { nav } from '../ui/router'
import { Drill } from './Drill'
import { buildSentenceQuestions, passageQuestions, SentenceQuestionView, WrongItem, type SQuestion } from './sentences'

// Nghe đoạn văn: nghe cả bài đọc khi chưa thấy chữ rồi trả lời. Bản Android: ui/practice/ListenScreens.kt (giữ 1:1).

const listenFlag = (id: number) => `nd:${id}`
const passed = (r: { id: number }) => (flags.get(listenFlag(r.id)) ?? -1) >= PASS

export function ListenList() {
  userVersion.value
  const all = useMemo(() => content.readingsAll(), [])
  const [level, setLevel] = useLevel()
  const rows = useMemo(() => all.filter((r) => r.level === level), [level])
  const done = rows.filter(passed).length
  const next = rows.find((r) => !passed(r))
  return (
    <Page title="Nghe đoạn văn">
      <TtsWarning />
      <LevelChips value={level} onChange={setLevel} />
      <Card>
        <div class="title-m">{R.levelName(level)}: đã đạt {done}/{rows.length} bài</div>
        <div class="small muted">Nghe cả đoạn khi chưa thấy chữ, trả lời câu hỏi, rồi nghe lại từng câu. Từ {PASS}% là đạt.</div>
        <Progress value={done / rows.length} />
        {next && <button type="button" class="btn filled block" onClick={() => nav.go(`/listen/${next.id}`)}>Nghe bài tiếp theo</button>}
      </Card>
      <Swap on={level}><FoldGroups store="listen" level={level} open={next?.kind} groups={readingGroups(rows).map((g) => ({
        key: g.code, title: g.label, mark: <Pic e={g.icon} size={40} />, total: g.rows.length, done: g.rows.filter(passed).length,
        body: () => g.rows.map((r) => {
          const best = flags.get(listenFlag(r.id))
          return (
            <button type="button" class="list-row" key={r.id} onClick={() => nav.go(`/listen/${r.id}`)}>
              <span class="grow"><span class="title-m block">{r.title}</span><span class="small muted block">{best == null ? 'Chưa nghe' : `Cao nhất ${best}%`}</span></span>
              <Tick id={listenFlag(r.id)} done={passed(r)} label="Đã đạt" />
            </button>
          )
        }),
      }))} /></Swap>
    </Page>
  )
}

/** Câu hỏi về cả đoạn (chỉ câu cuối mới hiện chữ), sau đó nghe riêng tối đa 4 câu của đoạn. */
function listenQuestions(r: Reading): SQuestion[] {
  const whole = passageQuestions(r, 'PASSAGE_LISTEN')
  const lines: SentenceRow[] = whole.length ? whole[0].passage!.map(([, zh], i) => ({
    id: -r.id * 100 - i, zh, pinyin: whole[0].lines![i], translation: whole[0].row.translation.split('\n')[i], seg: '', word: '', wordPinyin: '', wordMeaning: '', level: r.level,
  })) : []
  return [...whole.map((q, i) => ({ ...q, hidden: i + 1 < whole.length })), ...R.shuffle(buildSentenceQuestions(lines, ['LISTEN'], [])).slice(0, 4)]
}

export function ListenRun({ id }: { id: number }) {
  useEffect(() => stopSpeaking, [])
  const r = useMemo(() => content.reading(id), [id])
  const next = useMemo(() => { const rs = r ? content.readingsAll().filter((x) => x.level === r.level) : []; return rs[rs.findIndex((x) => x.id === id) + 1] }, [id])
  if (!r) return <Page title="Nghe đoạn văn"><EmptyState title="Không có bài này" body="Hãy chọn bài khác trong danh sách." /></Page>
  return (
    <Drill<SQuestion>
      store={`listen${id}`} title="Nghe đoạn văn" make={() => listenQuestions(r)}
      next={next && { label: 'Bài tiếp theo', go: () => nav.replace(`/listen/${next.id}`) }}
      onDone={(correct, total) => R.saveSetScore(listenFlag(id), Math.round((correct * 100) / total))}
      view={(q, chosen, answer) => <SentenceQuestionView q={q} answered={chosen >= 0} chosen={chosen} reveal onAnswer={answer} />}
      explain={() => null}
      review={(q) => <WrongItem q={q} />}
    />
  )
}
