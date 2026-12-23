import * as R from '../data/repo'
import { Card, Chip, Page, PinyinText } from '../ui/components'
import { AnswerSheet, Celebrate, CountUp } from '../ui/feedback'
import { nav, useKept } from '../ui/router'
import { buildQuestions, QTYPES, QuestionView, WordLine, type QType, type Question } from './questions'

interface QuizState { started: boolean; questions: Question[]; index: number; chosen: number; correct: number; wrong: R.StudyItem[]; types: QType[]; count: number }

export function Quiz() {
  const [st, set] = useKept<QuizState>('quiz', () => ({
    started: false, questions: [], index: 0, chosen: -1, correct: 0, wrong: [], types: QTYPES.map((t) => t.id), count: 10,
  }))

  const start = () => {
    const pool = R.practicePool(st.count)
    const maxLevel = Math.max(1, ...pool.map((p) => p.level))
    const questions = buildQuestions(pool.slice(0, st.count), [...pool, ...R.distractors(maxLevel, 40)], st.types)
    set({ questions, index: 0, chosen: -1, correct: 0, wrong: [], started: true })
  }

  const toggleType = (t: QType) => {
    if (st.types.includes(t)) { if (st.types.length > 1) set({ types: st.types.filter((x) => x !== t) }) }
    else set({ types: [...st.types, t] })
  }

  if (!st.started) {
    return (
      <Page phase="setup" title="Trắc nghiệm" onBack={() => { set({ started: false }); nav.back() }} footer={<button type="button" class="btn filled block lg" onClick={start}>Bắt đầu</button>}>
        <p class="body-l">Ôn nhanh bằng câu hỏi ngẫu nhiên từ những từ bạn đã học.</p>
        <Card>
          <div class="title-s">Dạng câu hỏi</div>
          <div class="chips">{QTYPES.map((t) => <Chip key={t.id} selected={st.types.includes(t.id)} onClick={() => toggleType(t.id)}>{t.title}</Chip>)}</div>
        </Card>
        <Card>
          <div class="title-s">Số câu</div>
          <div class="chips">{[10, 20, 30].map((n) => <Chip key={n} selected={st.count === n} onClick={() => set({ count: n })}>{n} câu</Chip>)}</div>
        </Card>
      </Page>
    )
  }

  const leave = () => { set({ started: false }); nav.back() }

  if (st.index >= st.questions.length) {
    const total = st.questions.length
    const wrong = st.wrong.filter((w, i, a) => a.findIndex((x) => x.key === w.key) === i)
    return (
      <Page phase="result" title="Trắc nghiệm" onBack={leave}>
        <div class="result">
          <Celebrate seal={st.correct === total ? '满分' : '真棒'} party={st.correct * 10 >= total * 7} />
          <div class="display"><CountUp value={st.correct} />/{total}</div>
          <div class="title-m center">
            {st.correct === total ? 'Tuyệt vời! Không sai câu nào.' : st.correct * 10 >= total * 7 ? 'Tốt lắm! Tiếp tục phát huy.' : 'Cần ôn thêm một chút nhé.'}
          </div>
          {wrong.length > 0 && (
            <Card>
              <div class="title-s">Từ trả lời sai</div>
              {wrong.map((w) => (
                <div class="mt8" key={w.key}>
                  <div class="title-l" lang="zh-CN">{w.hanzi}</div>
                  <PinyinText pinyin={w.pinyin} />
                  <div class="small">{w.meaning}</div>
                </div>
              ))}
            </Card>
          )}
          <button type="button" class="btn filled block" onClick={start}>Làm lượt mới</button>
          <button type="button" class="btn outlined block" onClick={leave}>Xong</button>
        </div>
      </Page>
    )
  }

  const q = st.questions[st.index]
  return (
    <Page phase="run" title="Trắc nghiệm" onBack={leave} step={[st.index + 1, st.questions.length]} footer={st.chosen >= 0 && (
      <AnswerSheet ok={st.chosen === q.answerIndex} next={st.index + 1 < st.questions.length ? 'Câu tiếp' : 'Xem kết quả'} onNext={() => set({ index: st.index + 1, chosen: -1 })}>
        {st.chosen !== q.answerIndex && <WordLine item={q.item} />}
      </AnswerSheet>
    )}>
      <QuestionView key={st.index} q={q} chosen={st.chosen} onChoose={(i) => set({
        chosen: i,
        correct: st.correct + (i === q.answerIndex ? 1 : 0),
        wrong: i === q.answerIndex ? st.wrong : [...st.wrong, q.item],
      })} />
    </Page>
  )
}
