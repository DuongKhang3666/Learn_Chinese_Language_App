import { useEffect, useMemo, useState } from 'preact/hooks'
import type { ComponentChildren } from 'preact'
import { Check, ChevronRight, History, Shuffle } from 'lucide-preact'
import { WORD_CLASSES } from '../data/browse'
import { content, type SentenceRow } from '../data/content'
import * as R from '../data/repo'
import * as S from '../data/sets'
import type { SetBy, Tool } from '../data/sets'
import { toneGroupName } from '../data/pitch'
import { groupInOrder, splitRound, topicFamily } from '../data/folds'
import { flags, userVersion } from '../data/user'
import { stopSpeaking } from '../data/tts'
import { Card, Chip, EmptyState, Page, Progress, Segmented, TtsWarning } from '../ui/components'
import { Celebrate, CountUp } from '../ui/feedback'
import { FoldCard, useFolds } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Swap, Tick, useJust } from '../ui/motion'
import { Pic } from '../ui/pic'
import { nav, useKept } from '../ui/router'
import { DictationRun } from './Dictation'
import { GrammarRun, SentenceRun } from './Practice'
import { VocabRun } from './Quiz'
import { SpeakingRun, WritingRun } from './Skills'
import { ToneIcon, ToneRun } from './Tones'
import { topicIcon } from './Topics'

// Khung chung của Luyện câu, Viết câu, Nghe chép, Luyện nói, Luyện thanh điệu, Trắc nghiệm từ, Bài tập ngữ pháp: cấp HSK → nhóm câu → từng bài.
// Bản Android: ui/practice/SetScreens.kt (giữ 1:1).

interface ToolInfo { title: string; intro: string; modes: [id: string, name: string, hint: string][] }
export const TOOLS: Record<Tool, ToolInfo> = {
  lc: { title: 'Luyện câu', intro: 'Chọn cấp, dạng bài rồi chọn một nhóm câu. Mỗi bài khoảng 10 câu, app nhớ điểm cao nhất của từng bài.', modes: [
    ['mix', 'Trộn các dạng', 'Mỗi câu một dạng khác nhau.'],
    ['ORDER', 'Sắp xếp câu', 'Xếp các từ thành câu đúng.'],
    ['FILL', 'Điền từ', 'Chọn từ hợp với chỗ trống.'],
    ['MEANING', 'Đọc hiểu', 'Đọc câu rồi chọn nghĩa đúng.'],
    ['LISTEN', 'Nghe hiểu', 'Nghe câu rồi chọn nghĩa đúng.'],
    ['LISTEN_FILL', 'Nghe từ', 'Nghe câu rồi chọn từ nghe thấy.'],
  ] },
  vc: { title: 'Viết câu', intro: 'Chọn cấp, cách viết rồi chọn một nhóm câu. App chấm từng câu và nhớ điểm cao nhất của từng bài.', modes: [
    ['hint', 'Dịch có gợi ý', 'Có sẵn các từ của câu, chạm từng từ để ghép.'],
    ['translate', 'Dịch Việt → Trung', 'Tự viết cả câu, chỉ được gợi ý một từ.'],
    ['compose', 'Đặt câu với từ', 'Tự nghĩ một câu có dùng từ cho sẵn.'],
  ] },
  nc: { title: 'Nghe chép', intro: 'Nghe câu tiếng Trung rồi viết lại đúng từng chữ. App đánh dấu chữ nào sai, chữ nào thiếu.', modes: [
    ['tiles', 'Ghép từ', 'Chạm các từ theo thứ tự nghe được, có vài từ thừa.'],
    ['type', 'Gõ cả câu', 'Gõ bằng bàn phím tiếng Trung của máy. Gõ dấu câu hay không đều được.'],
  ] },
  ln: { title: 'Luyện nói', intro: 'Nghe câu mẫu, bấm micro và đọc to. App nhận giọng nói rồi chấm từng chữ, sau đó bạn có thể chấm riêng thanh điệu của từng từ.', modes: [] },
  td: { title: 'Luyện thanh điệu', intro: 'Đọc to từng từ, app đo cao độ giọng bạn rồi vẽ cạnh đường mẫu. Đọc sai thanh nào là thấy ngay, không cần mạng.', modes: [] },
  tv: { title: 'Trắc nghiệm', intro: 'Mọi từ của từng cấp, chia thành các bài khoảng 10 từ. App nhớ điểm cao nhất của từng bài.', modes: [
    ['mix', 'Trộn các dạng', 'Mỗi từ một dạng khác nhau.'],
    ['HANZI_TO_MEANING', 'Chọn nghĩa', 'Nhìn chữ Hán, chọn nghĩa đúng.'],
    ['MEANING_TO_HANZI', 'Chọn chữ Hán', 'Đọc nghĩa, chọn chữ Hán đúng.'],
    ['LISTEN_TO_HANZI', 'Nghe chọn chữ', 'Nghe từ, chọn chữ Hán đúng.'],
    ['HANZI_TO_PINYIN', 'Chọn cách đọc', 'Nhìn chữ Hán, chọn pinyin đúng thanh điệu.'],
  ] },
  np: { title: 'Bài tập ngữ pháp', intro: 'Câu luyện của mọi bài ngữ pháp trong cấp, xếp theo chặng trên lộ trình. App nhớ điểm cao nhất của từng bài.', modes: [
    ['mix', 'Trộn các dạng', 'Mỗi câu một dạng khác nhau.'],
    ['FILL', 'Điền từ', 'Chọn từ đúng của mẫu câu cho chỗ trống.'],
    ['ORDER', 'Sắp xếp câu', 'Xếp các từ thành câu đúng.'],
    ['MEANING', 'Đọc hiểu', 'Đọc câu rồi chọn nghĩa đúng.'],
    ['LISTEN', 'Nghe hiểu', 'Nghe câu rồi chọn nghĩa đúng.'],
  ] },
}

/** Câu (hoặc từ) của một cấp theo từng mục, và các cách chia nhóm. */
const refsOf = (tool: Tool, level: number) => (tool === 'tv' ? R.wordRefs(level) : tool === 'td' ? R.toneRefs(level) : tool === 'np' ? R.grammarRefs(level) : R.sentenceRefs(level))
const byOptions = (tool: Tool, refs: S.SentenceRef[]): SetBy[] => (tool === 'np' ? ['U'] : tool === 'td' ? ['P', ...S.setByOptions(refs).filter((b) => b !== 'C')] : S.setByOptions(refs))
const split = (tool: Tool, ids: number[]) => S.splitSets(ids, tool === 'tv' || tool === 'td' ? S.MAX_WORD_SETS : undefined)
const unitOf = (tool: Tool) => (tool === 'tv' || tool === 'td' ? 'từ' : 'câu')

const modeOf = (tool: Tool) => {
  const ms = TOOLS[tool].modes
  const m = localStorage.getItem(`pick.${tool}`)
  return ms.some(([id]) => id === m) ? m! : ms[0]?.[0] ?? ''
}

export const setsPath = (tool: Tool, level: number, by: string, key: string, no?: number) => `/sets/${tool}/${level}/${by}/${key}${no == null ? '' : `/${no}`}`

const scoreOf = (tool: Tool, level: number, by: SetBy, key: string, no: number) => flags.get(S.setFlagKey(tool, level, by, key, no)) ?? -1

/** Tên và hình của một nhóm câu. */
function groupLabel(tool: Tool, level: number, by: SetBy, key: string): string {
  if (tool === 'np' && level >= S.GRAMMAR_ROUNDS_FROM) return `Vòng ${key}`
  if (by === 'P') return toneGroupName(key)
  if (by === 'C') return WORD_CLASSES.find((c) => c.code === key)?.label ?? key
  if (by === 'T') return content.topics().find((t) => t.id === Number(key))?.name ?? key
  return content.lessons().find((l) => l.level === level && l.unitNo === Number(key))?.unit ?? key
}
function GroupMark({ by, k }: { by: SetBy; k: string }) {
  if (by === 'T') return <Pic e={topicIcon(Number(k))} size={40} />
  if (by === 'P') return <ToneIcon k={k} />
  return <span class="icon-circle" lang={by === 'C' ? 'zh-CN' : undefined}>{by === 'C' ? WORD_CLASSES.find((c) => c.code === k)?.sample.split(' ')[0].slice(0, 2) : k}</span>
}

// ====================================================================== chọn cấp, dạng bài, nhóm câu

const passedLabel = (passed: number, sets: number) => (passed > 0 ? `Đạt ${passed}/${sets} bài` : `${sets} bài`)

export function SetHub({ tool }: { tool: Tool }) {
  userVersion.value
  const info = TOOLS[tool]
  const [level, setLevel] = useLevel()
  const [mode, setMode] = useState(() => modeOf(tool))
  const [st, set] = useKept(`sets${tool}`, () => ({ by: (tool === 'td' ? 'P' : 'T') as SetBy }))
  const refs = refsOf(tool, level)
  const options = byOptions(tool, refs)
  const by = options.includes(st.by) ? st.by : options[0]
  const groups = useMemo(() => S.groupRefs(refs, by).map((g) => ({ ...g, name: groupLabel(tool, level, by, g.key), sets: split(tool, g.ids).length })), [refs, by])
  const rows = groups.map((g) => {
    const passed = Array.from({ length: g.sets }, (_, i) => scoreOf(tool, level, by, g.key, i + 1)).filter((s) => s >= S.PASS).length
    const round = by === 'U' ? splitRound(g.name) : null
    return { ...g, passed, name: round ? round[1] : g.name, family: by === 'T' ? topicFamily(Number(g.key)) : by === 'P' ? (g.key.length === 1 ? 'Một âm tiết' : `Bắt đầu bằng thanh ${g.key[0]}`) : round ? round[0] : '' }
  })
  type Row = (typeof rows)[number]
  // Danh sách theo chủ đề, và theo chặng từ HSK 4, dài tới 28 dòng nên gom thành nhóm lớn.
  const families = groupInOrder(rows, (g) => g.family)
  const folds = useFolds(`sets${tool}${level}${by}`, () => [(families.find(([, gs]) => gs.some((g) => g.passed < g.sets)) ?? families[0])?.[0] ?? ''])
  const row = (g: Row) => (
    <button type="button" class="list-row" key={by + g.key} onClick={() => nav.go(setsPath(tool, level, by, g.key))}>
      <GroupMark by={by} k={g.key} />
      <span class="grow">
        <span class="title-m block">{g.name}</span>
        <span class="small muted block">{passedLabel(g.passed, g.sets)}</span>
        {g.passed > 0 && <Progress value={g.passed / g.sets} />}
      </span>
      <Tick id={`${tool}${level}${by}${g.key}`} done={g.passed === g.sets} label="Đã đạt hết" />
      {g.passed < g.sets && <ChevronRight size={20} class="muted" />}
    </button>
  )
  return (
    <Page title={info.title}>
      <p class="muted">{info.intro}</p>
      {(tool === 'nc' || tool === 'tv') && <TtsWarning />}
      <LevelChips value={level} onChange={setLevel} />
      {info.modes.length > 0 && (
        <Card>
          <div class="title-s">{tool === 'vc' || tool === 'nc' ? 'Cách làm' : 'Dạng bài'}</div>
          <div class="chips">
            {info.modes.map(([id, name]) => <Chip key={id} selected={mode === id} onClick={() => { localStorage.setItem(`pick.${tool}`, id); setMode(id) }}>{name}</Chip>)}
          </div>
          <Swap fade on={info.modes.findIndex(([id]) => id === mode)}><div class="small muted">{info.modes.find(([id]) => id === mode)?.[2]}</div></Swap>
        </Card>
      )}
      <Card class="word-group">
        <button type="button" class="list-row" onClick={() => nav.go(setsPath(tool, level, 'q', 'mix', 1))}>
          <span class="icon-circle"><Shuffle size={20} /></span>
          <span class="grow"><span class="title-m block">Làm nhanh 10 {unitOf(tool)}</span><span class="small muted block">Trộn mọi {tool === 'np' ? 'bài ngữ pháp' : 'chủ đề'} của {R.levelName(level)}</span></span>
          <ChevronRight size={20} class="muted" />
        </button>
        <button type="button" class="list-row" onClick={() => nav.go(setsPath(tool, 0, 'q', 'learned', 1))}>
          <span class="icon-circle tertiary"><History size={20} /></span>
          <span class="grow"><span class="title-m block">{tool === 'np' ? 'Ngữ pháp đã học' : tool === 'tv' || tool === 'td' ? 'Từ đã học' : 'Câu của từ đã học'}</span><span class="small muted block">{tool === 'np' ? 'Câu của những bài đã xong trên lộ trình' : 'Lấy từ những từ có trong ôn tập'}</span></span>
          <ChevronRight size={20} class="muted" />
        </button>
      </Card>
      <h2 class="section-title">Bài theo nhóm, {R.levelName(level)}</h2>
      {options.length > 1 && <Segmented value={by} options={options.map((id) => ({ id, label: S.SET_BY_LABEL[id] }))} onChange={(b) => set({ by: b })} />}
      <Swap on={level * 10 + options.indexOf(by)}>{families.length < 2 ? <Card class="word-group">{rows.map(row)}</Card> : families.map(([name, gs]) => {
        const passed = gs.reduce((n, g) => n + g.passed, 0)
        const sets = gs.reduce((n, g) => n + g.sets, 0)
        return (
          <FoldCard
            key={name} title={name} sub={`${gs.length} ${by === 'T' ? 'chủ đề' : by === 'P' ? 'nhóm' : 'chặng'}, ${passedLabel(passed, sets).toLowerCase()}`} done={passed === sets}
            mark={by === 'T' ? <GroupMark by="T" k={gs[0].key} /> : by === 'P' ? <ToneIcon k={gs[0].key[0]} /> : undefined} on={folds.has(name)} onToggle={() => folds.toggle(name)}
          >{() => <div class="fold-list">{gs.map(row)}</div>}</FoldCard>
        )
      })}</Swap>
    </Page>
  )
}

// ====================================================================== các bài của một nhóm

const setsOf = (tool: Tool, level: number, by: SetBy, key: string) => {
  const g = S.groupRefs(refsOf(tool, level), by).find((x) => x.key === key)
  return g ? split(tool, g.ids) : []
}

function SetTile({ id, no, state, score, count, onClick }: { id: string; no: number; state: string; score: number; count: string; onClick: () => void }) {
  const done = score >= S.PASS
  const just = useJust(id, done)
  return (
    <button type="button" class={`set-tile ${state} ${just ? 'just' : ''}`} onClick={onClick} aria-label={`Bài ${no}, ${count}${score < 0 ? ', chưa làm' : `, cao nhất ${score}%${done ? ', đã đạt' : ''}`}`}>
      {done && <Check size={14} class="tile-check" />}
      <span class="title-m">{no}</span>
      <span class="tiny">{score < 0 ? count : `${score}%`}</span>
    </button>
  )
}

export function SetList({ tool, level, by, k }: { tool: Tool; level: number; by: SetBy; k: string }) {
  userVersion.value
  const sets = useMemo(() => setsOf(tool, level, by, k), [tool, level, by, k])
  if (!sets.length) return <Page title={TOOLS[tool].title}><EmptyState title="Không có nhóm câu này" body="Hãy chọn nhóm khác trong danh sách." /></Page>
  const scores = sets.map((_, i) => scoreOf(tool, level, by, k, i + 1))
  // Bài nên làm: bài đầu tiên chưa đạt; đạt hết rồi thì bài điểm thấp nhất.
  const todo = scores.findIndex((s) => s < S.PASS)
  const next = (todo >= 0 ? todo : scores.indexOf(Math.min(...scores))) + 1
  const mode = TOOLS[tool].modes.find(([id]) => id === modeOf(tool))
  return (
    <Page title={groupLabel(tool, level, by, k)} footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(setsPath(tool, level, by, k, next))}>Làm bài {next}</button>}>
      <Card>
        <div class="row gap">
          <GroupMark by={by} k={k} />
          <div class="grow">
            <div class="title-m">{TOOLS[tool].title}, {R.levelName(level)}</div>
            <div class="small muted">{mode ? `${mode[1]}. ` : ''}Đạt {scores.filter((s) => s >= S.PASS).length}/{sets.length} bài.</div>
          </div>
        </div>
      </Card>
      <div class="set-grid">
        {sets.map((ids, i) => {
          const s = scores[i]
          const state = s >= S.PASS ? 'done' : i + 1 === next ? 'next' : ''
          return <SetTile key={i} id={S.setFlagKey(tool, level, by, k, i + 1)} no={i + 1} state={state} score={s} count={`${ids.length} ${unitOf(tool)}`} onClick={() => nav.go(setsPath(tool, level, by, k, i + 1))} />
        })}
      </div>
      <p class="small muted">Từ {S.PASS}% là đạt. Các bài đầu gặp trước trên lộ trình.</p>
    </Page>
  )
}

// ====================================================================== làm bài

/** Phần chung của một lượt làm: lấy câu, lưu điểm, mở bài sau. */
export interface SetRun {
  store: string
  title: string
  mode: string
  rows: () => SentenceRow[]
  finish: (percent: number) => void
  /** Nút sang bài sau, chỉ có khi nhóm còn bài. */
  next?: { label: string; go: () => void }
}

export function SetRunner({ tool, level, by, k, no }: { tool: Tool; level: number; by: string; k: string; no: number }) {
  useEffect(() => stopSpeaking, [])
  const quick = by === 'q'
  const sets = useMemo(() => (quick ? [] : setsOf(tool, level, by as SetBy, k)), [])
  const mode = modeOf(tool)
  const run: SetRun = {
    store: `run${tool}${level}${by}${k}${no}${mode}`,
    title: quick ? TOOLS[tool].title : `${TOOLS[tool].title}, bài ${no}`,
    mode,
    rows: () => (quick ? (level === 0 ? R.learnedSentences(S.SET_SIZE) : R.sentences(level, S.SET_SIZE)) : R.shuffle(content.sentencesById(sets[no - 1] ?? []))),
    finish: (percent) => { if (!quick) R.saveSetScore(S.setFlagKey(tool, level, by as SetBy, k, no), percent) },
    next: no < sets.length ? { label: `Bài ${no + 1}`, go: () => nav.replace(setsPath(tool, level, by, k, no + 1)) } : undefined,
  }
  const ids = sets[no - 1] ?? []
  if (tool === 'tv') return <VocabRun run={run} items={() => (!quick ? R.shuffle(R.wordsById(ids)) : level === 0 ? R.practicePool(S.SET_SIZE) : R.levelWords(level, S.SET_SIZE))} />
  if (tool === 'td') return <ToneRun run={run} items={() => (!quick ? R.shuffle(R.wordsById(ids)) : level === 0 ? R.practicePool(200).filter(R.isToneWord).slice(0, S.SET_SIZE) : R.wordsById(R.shuffle(R.toneRefs(level)).slice(0, S.SET_SIZE).map((r) => r.id)))} />
  if (tool === 'np') return <GrammarRun run={run} items={() => (!quick ? R.shuffle(R.grammarSentences().filter((x) => ids.includes(x.row.id))) : level === 0 ? R.learnedGrammar(S.SET_SIZE) : R.shuffle(R.grammarSentences().filter((x) => x.row.level === level)).slice(0, S.SET_SIZE))} />
  if (tool === 'lc') return <SentenceRun run={run} />
  if (tool === 'vc') return <WritingRun run={run} />
  if (tool === 'nc') return <DictationRun run={run} />
  return <SpeakingRun run={run} />
}

/** Kết quả của bài viết câu, luyện nói: điểm trung bình theo phần trăm. percent = null: lượt này không chấm được. */
export function SetResult({ run, percent, count, onAgain, children }: { run: SetRun; percent: number | null; count: number; onAgain: () => void; children?: ComponentChildren }) {
  return (
    <Page phase="result" title={run.title}>
      <div class="result">
        {count > 0 && <Celebrate seal={percent === 100 ? '满分' : '真棒'} party={(percent ?? 0) >= S.PASS} />}
        {percent != null && <div class="display"><CountUp value={percent} />%</div>}
        <div class="title-m center">
          {count === 0 ? 'Chưa có câu nào ở phần này.' : percent == null ? `Đã luyện ${count} câu.` : percent >= S.PASS ? 'Đạt! Tiếp tục phát huy.' : `Cần ${S.PASS}% để đạt, thử lại nhé.`}
        </div>
        {children}
        {run.next && <button type="button" class="btn filled block" onClick={run.next.go}>{run.next.label}</button>}
        <button type="button" class={`btn ${run.next ? 'outlined' : 'filled'} block`} onClick={onAgain}>Làm lại</button>
        <button type="button" class="btn outlined block" onClick={() => nav.back()}>Xong</button>
      </div>
    </Page>
  )
}
