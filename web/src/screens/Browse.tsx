import { useMemo } from 'preact/hooks'
import { Check, ChevronDown, ChevronRight, Tags } from 'lucide-preact'
import * as B from '../data/browse'
import { content, type WordBrief } from '../data/content'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Chip, EmptyState, LevelBadge, Page, PinyinText, Progress } from '../ui/components'
import { Fold } from '../ui/motion'
import { Pic } from '../ui/pic'
import { forget, nav, useKept } from '../ui/router'
import { topicIcon } from './Topics'

// Port 1:1 từ Android: ui/dict/BrowseScreen.kt

/** 5562 → "5.562". */
export const count = (n: number) => String(n).replace(/\B(?=(\d{3})+$)/g, '.')

let briefs: WordBrief[] | null = null
/** Mọi từ vựng, theo cấp rồi theo thứ tự lộ trình; nội dung không đổi nên chỉ đọc một lần. */
const allWords = () => (briefs ??= content.wordBriefs())
const isLearned = (w: WordBrief) => R.isLearned(R.wordKey(w.simplified))

/** Mở kho từ vựng theo bộ lọc, bắt đầu mới (chỉ nút quay lại mới giữ trạng thái cũ). */
export function openWords(f: Partial<B.WordFilter>) {
  forget(`words${B.wordsPath(f)}`)
  nav.go(B.wordsPath(f))
}

const STATUS = ['Mọi từ', 'Chưa học', 'Đã học']

/** Từ vựng theo bộ lọc cấp / từ loại / chủ đề, luôn chia nhóm; nhóm lớn mở thành màn riêng để chia nhỏ tiếp. */
export function Browse({ start }: { start: B.WordFilter }) {
  const version = userVersion.value
  const [st, set] = useKept(`words${B.wordsPath(start)}`, () => ({
    ...start, status: 0, chosen: null as B.GroupBy | null,
    toggled: {} as Record<string, boolean>, shown: {} as Record<string, number>,
  }))
  const f: B.WordFilter = { level: st.level, cls: st.cls, topic: st.topic }
  const options = B.groupOptions(f)
  const by = st.chosen && options.includes(st.chosen) ? st.chosen : options[0]
  const topics = useMemo(() => new Map(content.topics().map((t) => [t.id, t.name])), [])
  const topicName = (id: number) => topics.get(id) ?? 'Chủ đề'
  const matching = (g: B.WordFilter) => allWords().filter((w) => B.matches(g, w) && (!st.status || isLearned(w) === (st.status === 2)))
  const words = useMemo(() => matching(f), [st.level, st.cls, st.topic, st.status, version])
  const groups = useMemo(() => B.groupWords(words, by), [words, by])
  const change = (p: Partial<typeof st>) => { set({ ...p, toggled: {}, shown: {} }); window.scrollTo(0, 0) }
  const autoOpen = words.length <= B.GROUP_LIMIT || groups.length === 1
  const title = [f.level && R.levelName(f.level), f.cls && B.classLabel(f.cls), f.topic && topicName(f.topic)].filter(Boolean).join(' · ') || 'Kho từ vựng'
  // Chỉ liệt kê lựa chọn còn từ với các bộ lọc khác đang bật.
  const levels = useMemo(() => B.groupWords(matching({ ...f, level: 0 }), 'LEVEL'), [words])
  const classes = useMemo(() => B.groupWords(matching({ ...f, cls: '' }), 'CLASS'), [words])
  const topicOpts = useMemo(() => B.groupWords(matching({ ...f, topic: 0 }), 'TOPIC'), [words])
  const names: Record<B.GroupBy, (k: string) => string> = { LEVEL: (k) => R.levelName(Number(k)), CLASS: B.classLabel, TOPIC: (k) => topicName(Number(k)), LETTER: (k) => k }
  const learnedNote = (ws: WordBrief[]) => { const n = ws.filter(isLearned).length; return n ? `, đã học ${count(n)}` : '' }

  return (
    <Page title={title} onBack={() => nav.back()}>
      <div class="chips scroll-row">
        <Select label="Cấp" all="Mọi cấp" value={f.level ? String(f.level) : ''} options={levels} name={names.LEVEL} onPick={(k) => change({ level: Number(k) })} />
        <Select label="Từ loại" all="Mọi từ loại" value={f.cls} options={classes} name={names.CLASS} onPick={(k) => change({ cls: k })} />
        <Select label="Chủ đề" all="Mọi chủ đề" value={f.topic ? String(f.topic) : ''} options={topicOpts} name={names.TOPIC} onPick={(k) => change({ topic: Number(k) })} />
      </div>
      <div class="chips scroll-row">
        {STATUS.map((s, i) => <Chip key={s} selected={st.status === i} onClick={() => change({ status: i })}>{s}</Chip>)}
      </div>
      <div class="row gap">
        <span class="grow small muted">{count(words.length)} từ{st.status === 0 && learnedNote(words)}</span>
        {options.length > 1 && (
          <label class="chip select plain">
            <span>Nhóm: {B.GROUP_LABEL[by]}</span><ChevronDown size={16} />
            <select aria-label="Nhóm theo" value={by} onChange={(e) => change({ chosen: (e.target as HTMLSelectElement).value as B.GroupBy })}>
              {options.map((o) => <option key={o} value={o}>{B.GROUP_LABEL[o]}</option>)}
            </select>
          </label>
        )}
      </div>
      {words.length === 0 && <EmptyState title="Không có từ nào" body={st.status === 2 ? 'Bạn chưa học từ nào trong phần này.' : 'Thử bỏ bớt một bộ lọc.'} />}
      <div class="column gap fade-in" key={`${B.wordsPath(f)}${st.status}${by}`}>
        {groups.map((g) => {
          const drill = by !== 'LETTER' && g.words.length > B.GROUP_LIMIT && groups.length > 1
          const open = !drill && autoOpen !== !!st.toggled[g.key]
          const n = st.shown[g.key] ?? B.GROUP_LIMIT
          return (
            <Card key={g.key} class="word-group">
              <button
                type="button" class="unit-head" aria-expanded={drill ? undefined : open}
                onClick={() => (drill ? openWords(B.narrow(f, g)) : set({ toggled: { ...st.toggled, [g.key]: !st.toggled[g.key] } }))}
              >
                {by === 'TOPIC' && <Pic e={topicIcon(Number(g.key))} size={32} />}
                <span class="grow">
                  <span class="title-m block">{names[by](g.key)}</span>
                  <span class="small muted block">{count(g.words.length)} từ{st.status === 0 && learnedNote(g.words)}</span>
                </span>
                {drill ? <ChevronRight size={20} class="muted" /> : <ChevronDown size={20} class="chev" />}
              </button>
              <Fold open={open}>{() => (
                <>
                  {g.words.slice(0, n).map((w) => (
                    <WordRow
                      key={w.id} hanzi={w.simplified} pinyin={w.pinyin} meaning={w.meaningVi} learned={isLearned(w)}
                      level={!f.level && by !== 'LEVEL' ? w.level : null} cls={!f.cls && by !== 'CLASS' ? B.classLabel(w.pos) : ''}
                    />
                  ))}
                  {g.words.length > n && (
                    <button type="button" class="btn text block" onClick={() => set({ shown: { ...st.shown, [g.key]: n + B.GROUP_LIMIT } })}>
                      Xem thêm (còn {count(g.words.length - n)} từ)
                    </button>
                  )}
                </>
              )}</Fold>
            </Card>
          )
        })}
      </div>
    </Page>
  )
}

/** Chip mở bảng chọn có sẵn của máy; đang lọc thì tô màu. */
function Select({ label, all, value, options, name, onPick }: { label: string; all: string; value: string; options: B.WordGroup[]; name: (k: string) => string; onPick: (k: string) => void }) {
  return (
    <label class={`chip select ${value ? 'selected' : ''}`}>
      <span>{value ? name(value) : all}</span><ChevronDown size={16} />
      <select aria-label={label} value={value} onChange={(e) => onPick((e.target as HTMLSelectElement).value)}>
        <option value="">{all}</option>
        {options.map((g) => <option key={g.key} value={g.key}>{name(g.key)} ({count(g.words.length)})</option>)}
      </select>
    </label>
  )
}

/** Một dòng từ, dùng cho cả kết quả tra lẫn kho từ vựng. */
export function WordRow({ hanzi, pinyin, meaning, level, cls, learned }: { hanzi: string; pinyin: string; meaning: string; level?: number | null; cls?: string; learned?: boolean }) {
  return (
    <button type="button" class="list-row word-row" onClick={() => nav.go(`/word/${hanzi}`)}>
      <span class="title-l topic-zh" lang="zh-CN">{hanzi}</span>
      <span class="grow">
        <span class="row gap"><PinyinText pinyin={pinyin} /> <LevelBadge level={level} /></span>
        <span class="small clamp2 block">{meaning}</span>
        {cls && <span class="tiny muted block">{cls}</span>}
      </span>
      {learned && <Check class="accent" size={20} aria-label="Đã học" />}
    </button>
  )
}

/** Mục lục hiện ở Tra từ khi chưa gõ gì: chọn cấp, chủ đề hoặc từ loại. */
export function Catalog() {
  const version = userVersion.value
  const levels = useMemo(() => B.groupWords(allWords(), 'LEVEL').map((g) => ({ level: Number(g.key), total: g.words.length, done: g.words.filter(isLearned).length })), [version])
  const classes = useMemo(() => new Map(B.groupWords(allWords(), 'CLASS').map((g) => [g.key, g.words.length])), [])
  return (
    <div class="catalog">
      <h2 class="section-title">Theo cấp HSK</h2>
      <div class="level-grid">
        {levels.map((l) => (
          <Card key={l.level} class="mini-tile" onClick={() => openWords({ level: l.level })}>
            <span class="title-s">{R.levelName(l.level)}</span>
            <span class="tiny muted">{count(l.total)} từ</span>
            <Progress value={l.done / l.total} />
          </Card>
        ))}
      </div>
      <h2 class="section-title">Theo chủ đề</h2>
      <Card onClick={() => nav.go('/topics')}>
        <div class="row gap">
          <span class="icon-circle"><Tags size={20} /></span>
          <div class="grow">
            <div class="title-m">28 chủ đề</div>
            <div class="small">Ăn uống, công việc, cảm xúc, du lịch…</div>
          </div>
          <ChevronRight size={20} class="muted" />
        </div>
      </Card>
      <h2 class="section-title">Theo từ loại</h2>
      <div class="class-grid">
        {B.WORD_CLASSES.map((c) => (
          <Card key={c.code} class="mini-tile" onClick={() => openWords({ cls: c.code })}>
            <span class="title-s">{c.label}</span>
            <span class="body-l accent-primary" lang="zh-CN">{c.sample}</span>
            <span class="tiny muted">{count(classes.get(c.code) ?? 0)} từ</span>
          </Card>
        ))}
      </div>
      <p class="muted">Gõ ở trên để tra cả từ điển hơn 120.000 mục từ, bằng chữ Hán, pinyin hoặc tiếng Việt, có dấu hay không dấu đều được.</p>
    </div>
  )
}
