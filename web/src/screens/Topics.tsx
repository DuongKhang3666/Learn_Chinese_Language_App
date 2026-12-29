import { useMemo } from 'preact/hooks'
import { content } from '../data/content'
import * as R from '../data/repo'
import { groupInOrder, topicFamily } from '../data/folds'
import { userVersion } from '../data/user'
import { Card, Page, Progress } from '../ui/components'
import { Pic } from '../ui/pic'
import { FoldCard, useFolds } from '../ui/groups'
import { ALL_LEVELS, LevelChips } from '../ui/level'
import { Swap } from '../ui/motion'
import { nav, useKept } from '../ui/router'
import { openWords } from './Browse'

// Port 1:1 từ Android: ui/dict/TopicScreen.kt

/** Hình nhận diện theo id chủ đề (giống Android TOPIC_ICONS). */
const TOPIC_ICONS = ['👶', '🩺', '😊', '🎭', '🏠', '🍜', '👕', '✈️', '🌳', '🎓', '💼', '💰', '🔬', '📰', '🎨', '⚽', '🏙️', '⚖️', '💬', '💡', '🏃', '📈', '📏', '⏰', '🧭', '🔗', '📦', '🀄']
export const topicIcon = (id: number) => TOPIC_ICONS[id - 1] ?? '📘'

/** Danh sách chủ đề: số từ và số từ đã học. */
export function Topics() {
  const version = userVersion.value
  const [st, set] = useKept('topics', () => ({ level: 0 }))
  const folds = useFolds('topics', () => [topicFamily(1)])
  const rows = useMemo(() => {
    const stat = new Map<number, { total: number; learned: number }>()
    content.wordTopics().filter((w) => !st.level || w.level === st.level).forEach((w) => {
      const s = stat.get(w.topic) ?? { total: 0, learned: 0 }
      s.total++
      if (R.isLearned(R.wordKey(w.simplified))) s.learned++
      stat.set(w.topic, s)
    })
    return content.topics().map((t) => ({ ...t, ...(stat.get(t.id) ?? { total: 0, learned: 0 }) })).filter((t) => t.total > 0)
  }, [version, st.level])
  return (
    <Page title="Từ vựng theo chủ đề" onBack={() => nav.back()}>
      <p class="body-l">Chọn cấp HSK rồi chọn chủ đề để xem các từ của chủ đề đó.</p>
      <LevelChips value={st.level} levels={[0, ...ALL_LEVELS]} onChange={(level) => set({ level })} />
      <Swap on={st.level}>{groupInOrder(rows, (t) => topicFamily(t.id)).map(([name, ts]) => (
        <FoldCard key={name} pad title={name} sub={ts.map((t) => t.name).join('; ')} mark={<Pic e={topicIcon(ts[0].id)} size={40} />} on={folds.has(name)} onToggle={() => folds.toggle(name)}>{() => (
          <div class="topic-grid">
            {ts.map((t) => (
              <Card key={t.id} class="topic-tile" onClick={() => openWords({ topic: t.id, level: st.level })}>
                <Pic e={topicIcon(t.id)} size={44} />
                <span class="title-s">{t.name}</span>
                <span class="small muted">{t.learned}/{t.total} từ</span>
                <Progress value={t.total ? t.learned / t.total : 0} />
              </Card>
            ))}
          </div>
        )}</FoldCard>
      ))}</Swap>
    </Page>
  )
}
