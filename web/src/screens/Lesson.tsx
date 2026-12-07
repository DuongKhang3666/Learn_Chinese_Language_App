import { useEffect } from 'preact/hooks'
import * as R from '../data/repo'
import { settings } from '../data/settings'
import { speak } from '../data/tts'
import { userVersion } from '../data/user'
import { Card, Page, PinyinText, Progress, TopBar, TtsWarning, WordDetails } from '../ui/components'
import { forget, nav, useKept } from '../ui/router'
import { buildQuestion, buildQuestions, QuestionView, type Question } from './questions'

type Phase = 'overview' | 'learn' | 'quiz' | 'result'

interface LessonState {
  words: R.StudyItem[]
  alreadyDone: boolean
  phase: Phase
  learnIndex: number
  questions: Question[]
  qIndex: number
  chosen: number
  results: Map<string, boolean>
  wrong: R.StudyItem[]
  next: R.PathItem | null
}

export function Lesson({ level, lesson }: { level: number; lesson: number }) {
  userVersion.value
  const key = `lesson-${level}-${lesson}`
  const [st, set] = useKept<LessonState>(key, () => ({
    words: R.lessonWords(level, lesson),
    alreadyDone: R.isDone({ kind: 'vocab', level, lesson, wordCount: 0 }),
    phase: 'overview', learnIndex: 0, questions: [], qIndex: 0, chosen: -1,
    results: new Map(), wrong: [], next: null,
  }))
  const title = `${R.levelName(level)} · Bài ${lesson}`
  const leave = () => { forget(key); nav.back() }

  const startQuiz = () => {
    const pool = [...st.words, ...R.distractors(level, 30)]
    set({ questions: buildQuestions(R.shuffle(st.words), pool), qIndex: 0, chosen: -1, results: new Map(), wrong: [], phase: 'quiz' })
  }

  const choose = (i: number) => {
    const q = st.questions[st.qIndex]
    const ok = i === q.answerIndex
    // Chỉ tính lần trả lời đầu tiên cho mỗi từ.
    if (!st.results.has(q.item.key)) st.results.set(q.item.key, ok)
    if (ok) return set({ chosen: i })
    // Câu sai được hỏi lại một lần ở cuối bài (đáp án xáo lại).
    const again = st.wrong.some((w) => w.key === q.item.key)
      ? st.questions
      : [...st.questions, buildQuestion(q.item, q.type, [...st.words, ...R.distractors(level, 30)])]
    set({ chosen: i, wrong: [...st.wrong, q.item], questions: again })
  }

  const nextQuestion = () => {
    if (st.qIndex + 1 < st.questions.length) return set({ qIndex: st.qIndex + 1, chosen: -1 })
    const correct = [...st.results.values()].filter(Boolean).length
    const score = st.words.length ? Math.floor((correct * 100) / st.words.length) : 0
    R.completeLesson(level, lesson, st.results, score)
    set({ phase: 'result', next: R.nextItem() })
  }

  if (st.phase === 'overview') return <Overview st={st} title={title} onQuiz={startQuiz} onLearn={() => set({ learnIndex: 0, phase: 'learn' })} onBack={leave} />
  if (st.phase === 'learn') {
    const last = st.learnIndex + 1 >= st.words.length
    return (
      <Page title={title} onBack={leave} footer={
        <div class="row gap">
          <button type="button" class="btn outlined grow" disabled={st.learnIndex === 0} onClick={() => set({ learnIndex: st.learnIndex - 1 })}>Trước</button>
          <button type="button" class="btn filled grow" onClick={() => (last ? startQuiz() : set({ learnIndex: st.learnIndex + 1 }))}>{last ? 'Làm bài kiểm tra' : 'Tiếp'}</button>
        </div>
      }>
        <Progress value={(st.learnIndex + 1) / st.words.length} />
        <div class="label center">{st.learnIndex + 1}/{st.words.length}</div>
        <LearnCard item={st.words[st.learnIndex]} />
      </Page>
    )
  }
  if (st.phase === 'quiz') {
    const q = st.questions[st.qIndex]
    const ok = st.chosen === q.answerIndex
    return (
      <Page title={title} onBack={leave} footer={st.chosen >= 0 && (
        <>
          <div class={`feedback ${ok ? 'ok' : 'bad'}`}>
            {ok ? 'Chính xác! 👍' : <>Chưa đúng — <span lang="zh-CN">{q.item.hanzi}</span> ({q.item.pinyin}): {q.item.meaning}</>}
          </div>
          <button type="button" class="btn filled block" onClick={nextQuestion}>{st.qIndex + 1 < st.questions.length ? 'Câu tiếp' : 'Xem kết quả'}</button>
        </>
      )}>
        <Progress value={(st.qIndex + 1) / st.questions.length} />
        <QuestionView key={st.qIndex} q={q} chosen={st.chosen} onChoose={choose} />
      </Page>
    )
  }

  const correct = [...st.results.values()].filter(Boolean).length
  const wrong = st.wrong.filter((w, i, a) => a.findIndex((x) => x.key === w.key) === i)
  return (
    <Page title={title} onBack={leave}>
      <div class="result">
        <div class="emoji">{correct === st.words.length ? '🎉' : '💪'}</div>
        <div class="headline">Hoàn thành bài {lesson}!</div>
        <div class="title-m">Đúng {correct}/{st.words.length} từ ngay lần đầu</div>
        <p class="muted center">Các từ đã được thêm vào lịch ôn tập. Từ trả lời sai sẽ được hỏi lại sớm hơn.</p>
        {wrong.length > 0 && (
          <Card>
            <div class="title-s">Cần chú ý</div>
            {wrong.map((w) => (
              <div class="row gap mt8" key={w.key}>
                <span class="title-l word-col" lang="zh-CN">{w.hanzi}</span>
                <div class="grow"><PinyinText pinyin={w.pinyin} /><div class="small">{w.meaning}</div></div>
              </div>
            ))}
          </Card>
        )}
        {st.next && (
          <button type="button" class="btn filled block" onClick={() => { forget(key); nav.replace(R.itemRoute(st.next!)) }}>
            Tiếp theo: {R.itemLabel(st.next)}
          </button>
        )}
        <button type="button" class="btn outlined block" onClick={startQuiz}>Làm lại bài kiểm tra</button>
        <button type="button" class="btn outlined block" onClick={leave}>Xong</button>
      </div>
    </Page>
  )
}

function Overview({ st, title, onQuiz, onLearn, onBack }: { st: LessonState; title: string; onQuiz: () => void; onLearn: () => void; onBack: () => void }) {
  const s = settings.value
  const newToday = R.newToday()
  return (
    <div class="page">
      <TopBar title={title} onBack={onBack} />
      <main class="page-body">
        <TtsWarning />
        {!st.alreadyDone && newToday >= s.newPerDay && (
          <Card tone="tertiary">
            <div class="title-s">Hôm nay bạn đã học {newToday}/{s.newPerDay} từ mới</div>
            <p class="small">Học thêm vẫn được, nhưng vài ngày tới số từ cần ôn sẽ tăng nhanh. Nên ôn tập xong rồi để mai học bài này.</p>
          </Card>
        )}
        {st.alreadyDone && <div class="small accent">Bạn đã học bài này — có thể xem lại hoặc làm lại bài kiểm tra.</div>}
        <div>
          <div class="title-m">{st.words.length} từ trong bài</div>
          <div class="muted">Xem từng thẻ, nghe phát âm, rồi làm bài kiểm tra nhanh. Kết quả sẽ được đưa vào lịch ôn tập.</div>
        </div>
        <div class="list">
          {st.words.map((w, i) => (
            <button type="button" class="list-row" key={w.key} onClick={() => speak(w.hanzi)}>
              <span class="label idx">{i + 1}</span>
              <span class="word-col title-l" lang="zh-CN">{w.hanzi}</span>
              <span class="grow">
                <PinyinText pinyin={w.pinyin} />
                <span class="small muted ellipsis block">{w.meaning}</span>
              </span>
            </button>
          ))}
        </div>
      </main>
      <div class="page-footer">
        <div class="row gap">
          <button type="button" class="btn outlined grow" onClick={onQuiz}>Kiểm tra luôn</button>
          <button type="button" class="btn filled grow" onClick={onLearn}>Bắt đầu học</button>
        </div>
      </div>
    </div>
  )
}

function LearnCard({ item }: { item: R.StudyItem }) {
  useEffect(() => { if (settings.value.autoPlayAudio) speak(item.hanzi) }, [item.key])
  return <Card><WordDetails item={item} /></Card>
}
