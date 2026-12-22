import { useMemo, useState } from 'preact/hooks'
import { Check } from 'lucide-preact'
import { content } from '../data/content'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Chip, Page, PinyinText, Progress } from '../ui/components'
import { Pic } from '../ui/pic'
import { nav, useKept } from '../ui/router'

// Port 1:1 từ Android: ui/dict/TopicScreen.kt

/** Hình nhận diện theo id chủ đề (giống Android TOPIC_ICONS). */
const TOPIC_ICONS = ['👶', '🩺', '😊', '🎭', '🏠', '🍜', '👕', '✈️', '🌳', '🎓', '💼', '💰', '🔬', '📰', '🎨', '⚽', '🏙️', '⚖️', '💬', '💡', '🏃', '📈', '📏', '⏰', '🧭', '🔗', '📦', '🀄']

/** Danh sách chủ đề: số từ và số từ đã học. */
export function Topics() {
  const version = userVersion.value
  const rows = useMemo(() => {
    const stat = new Map<number, { total: number; learned: number }>()
    content.wordTopics().forEach((w) => {
      const s = stat.get(w.topic) ?? { total: 0, learned: 0 }
      s.total++
      if (R.isLearned(R.wordKey(w.simplified))) s.learned++
      stat.set(w.topic, s)
    })
    return content.topics().map((t) => ({ ...t, ...(stat.get(t.id) ?? { total: 0, learned: 0 }) }))
  }, [version])
  return (
    <Page title="Từ vựng theo chủ đề" onBack={() => nav.back()}>
      <p class="body-l">Toàn bộ từ của mọi cấp HSK chia theo {rows.length} chủ đề. Chọn một chủ đề để xem từ của từng cấp.</p>
      <div class="topic-grid">
        {rows.map((t) => (
          <Card key={t.id} class="topic-tile" onClick={() => nav.go(`/topic/${t.id}`)}>
            <Pic e={TOPIC_ICONS[t.id - 1] ?? '📘'} size={44} />
            <span class="title-s">{t.name}</span>
            <span class="small muted">{t.learned}/{t.total} từ</span>
            <Progress value={t.total ? t.learned / t.total : 0} />
          </Card>
        ))}
      </div>
    </Page>
  )
}

/** Từ của một chủ đề, lọc theo cấp. */
export function TopicWords({ id }: { id: number }) {
  const version = userVersion.value
  const topic = useMemo(() => content.topics().find((t) => t.id === id), [id])
  const words = useMemo(() => content.topicWords(id), [id])
  const levels = useMemo(() => [...new Set(words.map((w) => w.level))].sort((a, b) => a - b), [words])
  const [st, set] = useKept(`topic${id}`, () => ({ level: levels[0] ?? 1 }))
  const [hide, setHide] = useState(false)
  const all = words.filter((w) => w.level === st.level)
  const learned = useMemo(() => new Set(words.filter((w) => R.isLearned(R.wordKey(w.simplified))).map((w) => w.id)), [words, version])
  const shown = hide ? all.filter((w) => !learned.has(w.id)) : all
  return (
    <Page title={topic?.name ?? 'Chủ đề'} onBack={() => nav.back()}>
      <div class="chips">
        {levels.map((l) => <Chip key={l} selected={st.level === l} onClick={() => set({ level: l })}>{R.levelName(l)}</Chip>)}
      </div>
      <div class="row gap">
        <span class="grow small muted">{all.length} từ, đã học {all.filter((w) => learned.has(w.id)).length}</span>
        <Chip selected={hide} onClick={() => setHide(!hide)}>Ẩn từ đã học</Chip>
      </div>
      <Card class="list-card">
        {shown.length === 0 && <p class="muted">Bạn đã học hết từ của chủ đề này ở cấp {R.levelName(st.level)}.</p>}
        {shown.map((w) => (
          <button type="button" class="list-row" key={w.id} onClick={() => nav.go(`/word/${w.simplified}`)}>
            <span class="title-l topic-zh" lang="zh-CN">{w.simplified}</span>
            <span class="grow">
              <PinyinText pinyin={w.pinyin} />
              <span class="small block-text">{w.meaningVi}</span>
            </span>
            {learned.has(w.id) && <Check class="accent" size={20} aria-label="Đã học" />}
          </button>
        ))}
      </Card>
    </Page>
  )
}
