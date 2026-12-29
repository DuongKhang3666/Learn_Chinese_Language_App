import { useEffect } from 'preact/hooks'
import { toneVariants } from '../data/pinyinCheck'
import { shuffle, type StudyItem } from '../data/repo'
import { speak } from '../data/tts'
import { Hanzi, PinyinText, PlayIcon } from '../ui/components'
import { answerFeedback } from '../ui/feedback'
import { shortMeaning } from '../ui/pinyin'
import { useStep } from '../ui/motion'

export type QType = 'HANZI_TO_MEANING' | 'MEANING_TO_HANZI' | 'LISTEN_TO_HANZI' | 'HANZI_TO_PINYIN'
export const QTYPES: { id: QType; title: string }[] = [
  { id: 'HANZI_TO_MEANING', title: 'Chọn nghĩa đúng' },
  { id: 'MEANING_TO_HANZI', title: 'Chọn chữ Hán đúng' },
  { id: 'LISTEN_TO_HANZI', title: 'Nghe và chọn chữ Hán' },
  { id: 'HANZI_TO_PINYIN', title: 'Chọn cách đọc đúng' },
]

export interface Question { item: StudyItem; type: QType; options: StudyItem[]; answerIndex: number }

export function buildQuestions(targets: StudyItem[], pool: StudyItem[], types: QType[] = QTYPES.map((t) => t.id)): Question[] {
  return targets.map((item, i) => buildQuestion(item, types[(i + Math.floor(Math.random() * types.length)) % types.length], pool))
}

/**
 * Một câu hỏi. Đáp án nhiễu ưu tiên từ có cùng số chữ (khó đoán hơn); câu chọn cách đọc dùng
 * cùng âm khác thanh để luyện thanh điệu. Port từ Android buildQuestion.
 */
export function buildQuestion(item: StudyItem, type: QType, pool: StudyItem[]): Question {
  const make = (others: StudyItem[]) => {
    const options = shuffle([...others, item])
    return { item, type, options, answerIndex: options.findIndex((o) => o.key === item.key) }
  }
  if (type === 'HANZI_TO_PINYIN') {
    const variants = shuffle(toneVariants(item.pinyin, item.hanzi)).slice(0, 3)
    if (variants.length === 3) return make(variants.map((p, k) => ({ ...item, key: `tone:${k}`, pinyin: p })))
  }
  const seen = new Set<string>()
  const len = [...item.hanzi].length
  const others = shuffle(
    pool.filter((p) =>
      p.hanzi !== item.hanzi && shortMeaning(p.meaning) !== shortMeaning(item.meaning) && p.pinyin !== item.pinyin &&
      !seen.has(p.hanzi) && !!seen.add(p.hanzi)),
  ).sort((a, b) => Math.abs([...a.hanzi].length - len) - Math.abs([...b.hanzi].length - len)).slice(0, 3)
  return make(others)
}

/** Một dòng "chữ, pinyin, nghĩa" trong bảng báo sai. */
export const WordLine = ({ item }: { item: StudyItem }) => (
  <div><b lang="zh-CN">{item.hanzi}</b> <span>{item.pinyin}</span>: {shortMeaning(item.meaning)}</div>
)

/** Một câu hỏi trắc nghiệm. `chosen` = -1 khi chưa chọn. */
export function QuestionView({ q, chosen, onChoose }: { q: Question; chosen: number; onChoose: (i: number) => void }) {
  const step = useStep()
  useEffect(() => { if (q.type === 'LISTEN_TO_HANZI') speak(q.item.hanzi) }, [q])
  const title = QTYPES.find((t) => t.id === q.type)!.title
  return (
    <div class={`question ${step}`}>
      <h2 class="title-m">{title}</h2>
      <div class="q-prompt">
        {(q.type === 'HANZI_TO_MEANING' || q.type === 'HANZI_TO_PINYIN') && (
          <>
            <Hanzi text={q.item.hanzi} />
            {q.type === 'HANZI_TO_MEANING' && chosen >= 0 && <PinyinText pinyin={q.item.pinyin} class="pinyin-m" />}
          </>
        )}
        {q.type === 'MEANING_TO_HANZI' && <div class="title-l center">{shortMeaning(q.item.meaning)}</div>}
        {q.type === 'LISTEN_TO_HANZI' && (
          <PlayIcon class="xl" size={44} label="Nghe lại" onPlay={() => speak(q.item.hanzi)} />
        )}
      </div>
      <div class="options">
        {q.options.map((opt, i) => {
          const state = chosen < 0 ? '' : i === q.answerIndex ? 'correct' : i === chosen ? 'wrong' : ''
          return (
            <button type="button" key={opt.key} class={`option ${state}`} disabled={chosen >= 0 && !state} onClick={() => { if (chosen < 0) { answerFeedback(i === q.answerIndex); onChoose(i) } }}>
              {q.type === 'HANZI_TO_MEANING' && <span class="clamp2">{shortMeaning(opt.meaning)}</span>}
              {q.type === 'HANZI_TO_PINYIN' && <PinyinText pinyin={opt.pinyin} colored={false} class="pinyin-m" />}
              {(q.type === 'MEANING_TO_HANZI' || q.type === 'LISTEN_TO_HANZI') && (
                <span class="opt-hanzi">
                  <span class="title-l" lang="zh-CN">{opt.hanzi}</span>
                  {chosen >= 0 && <PinyinText pinyin={opt.pinyin} class="small" />}
                </span>
              )}
            </button>
          )
        })}
      </div>
    </div>
  )
}
