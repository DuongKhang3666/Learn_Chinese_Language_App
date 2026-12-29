import * as R from '../data/repo'
import { PinyinText } from '../ui/components'
import { Drill } from './Drill'
import type { SetRun } from './SentenceSets'
import { buildQuestions, QTYPES, QuestionView, WordLine, type QType, type Question } from './questions'

/** Một bài trắc nghiệm từ vựng; run.mode = 'mix' hoặc một dạng trong QTYPES. Bản Android: ui/quiz/QuizScreen.kt */
export function VocabRun({ run, items }: { run: SetRun; items: () => R.StudyItem[] }) {
  const types: QType[] = run.mode === 'mix' ? QTYPES.map((t) => t.id) : [run.mode as QType]
  const make = () => {
    const words = items()
    const levels = [...new Set(words.map((w) => w.level))].filter((l) => l > 0)
    return buildQuestions(words, [...words, ...(levels.length ? levels : [1]).flatMap((l) => R.levelWords(l, 40))], types)
  }
  return (
    <Drill<Question>
      store={run.store} title={run.title} next={run.next} make={make} silent
      onDone={(correct, total) => run.finish(Math.round((correct * 100) / total))}
      view={(q, chosen, answer) => <QuestionView q={q} chosen={chosen} onChoose={(i) => answer(i, i === q.answerIndex)} />}
      explain={(q, ok) => !ok && <WordLine item={q.item} />}
      review={(q) => <><div class="title-l" lang="zh-CN">{q.item.hanzi}</div><PinyinText pinyin={q.item.pinyin} /><div class="small">{q.item.meaning}</div></>}
    />
  )
}
