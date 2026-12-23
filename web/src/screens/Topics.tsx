import { useMemo } from 'preact/hooks'
import { content } from '../data/content'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Page, Progress } from '../ui/components'
import { Pic } from '../ui/pic'
import { nav } from '../ui/router'
import { openWords } from './Browse'

// Port 1:1 từ Android: ui/dict/TopicScreen.kt

/** Hình nhận diện theo id chủ đề (giống Android TOPIC_ICONS). */
const TOPIC_ICONS = ['👶', '🩺', '😊', '🎭', '🏠', '🍜', '👕', '✈️', '🌳', '🎓', '💼', '💰', '🔬', '📰', '🎨', '⚽', '🏙️', '⚖️', '💬', '💡', '🏃', '📈', '📏', '⏰', '🧭', '🔗', '📦', '🀄']
export const topicIcon = (id: number) => TOPIC_ICONS[id - 1] ?? '📘'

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
          <Card key={t.id} class="topic-tile" onClick={() => openWords({ topic: t.id })}>
            <Pic e={topicIcon(t.id)} size={44} />
            <span class="title-s">{t.name}</span>
            <span class="small muted">{t.learned}/{t.total} từ</span>
            <Progress value={t.total ? t.learned / t.total : 0} />
          </Card>
        ))}
      </div>
    </Page>
  )
}
