import { useEffect } from 'preact/hooks'
import { Check } from 'lucide-preact'
import { WORK_LEVEL } from '../data/extras'
import * as R from '../data/repo'
import { settings } from '../data/settings'
import { speak } from '../data/tts'
import { userVersion } from '../data/user'
import { Card, Page, PinyinText, TtsWarning, Switch, WordDetails } from '../ui/components'
import { AnswerSheet, Celebrate } from '../ui/feedback'
import { useStep } from '../ui/motion'
import { forget, nav, useKept } from '../ui/router'
import { buildQuestion, buildQuestions, QuestionView, WordLine, type Question } from './questions'

type Phase = 'overview' | 'learn' | 'quiz' | 'result'

interface LessonState {
  /** Cả bài. */
  all: R.StudyItem[]
  /** Từ đã học từ trước (ở bài khác hoặc tự thêm). */
  known: Set<string>
  /** Các từ học và kiểm tra lần này: mặc định bỏ qua từ đã biết. */
  words: R.StudyItem[]
  alreadyDone: boolean
  phase: Phase
  learnIndex: number
  /** Vừa bấm Trước: thẻ trượt vào từ bên trái. */
  learnBack: boolean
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
  const info = R.lessonInfo(level, lesson)
  const [st, set] = useKept<LessonState>(key, () => {
    const all = R.lessonWords(level, lesson)
    const known = new Set(all.filter((w) => R.isLearned(w.key)).map((w) => w.key))
    const fresh = all.filter((w) => !known.has(w.key))
    return {
      all, known, words: fresh.length ? fresh : all,
      alreadyDone: R.isLessonDone(level, lesson),
      phase: 'overview', learnIndex: 0, learnBack: false, questions: [], qIndex: 0, chosen: -1,
      results: new Map(), wrong: [], next: null,
    }
  })
  const title = `${R.levelName(level)} · Bài ${lesson}`
  const leave = () => { forget(key); nav.back() }

  const startQuiz = () => {
    const pool = [...st.all, ...R.distractors(level, 30)]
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
      : [...st.questions, buildQuestion(q.item, q.type, [...st.all, ...R.distractors(level, 30)])]
    set({ chosen: i, wrong: [...st.wrong, q.item], questions: again })
  }

  const nextQuestion = () => {
    if (st.qIndex + 1 < st.questions.length) return set({ qIndex: st.qIndex + 1, chosen: -1 })
    const correct = [...st.results.values()].filter(Boolean).length
    const score = st.words.length ? Math.floor((correct * 100) / st.words.length) : 0
    R.completeLesson(level, lesson, st.results, score)
    set({ phase: 'result', next: level === WORK_LEVEL ? null : R.nextItem() })
  }

  if (st.phase === 'overview') return <Overview st={st} title={title} topic={info?.title ?? ''} setAll={(v) => set({ words: v ? st.all : st.all.filter((w) => !st.known.has(w.key)) })} onQuiz={startQuiz} onLearn={() => set({ learnIndex: 0, phase: 'learn' })} onBack={leave} />
  if (st.phase === 'learn') {
    const last = st.learnIndex + 1 >= st.words.length
    return (
      <Page phase="learn" title={title} onBack={leave} step={[st.learnIndex + 1, st.words.length]} footer={
        <div class="row gap">
          <button type="button" class="btn outlined grow" disabled={st.learnIndex === 0} onClick={() => set({ learnIndex: st.learnIndex - 1, learnBack: true })}>Trước</button>
          <button type="button" class="btn filled grow" onClick={() => (last ? startQuiz() : set({ learnIndex: st.learnIndex + 1, learnBack: false }))}>{last ? 'Làm bài kiểm tra' : 'Tiếp'}</button>
        </div>
      }>
        <LearnCard key={st.learnIndex} item={st.words[st.learnIndex]} back={st.learnBack} />
      </Page>
    )
  }
  if (st.phase === 'quiz') {
    const q = st.questions[st.qIndex]
    const ok = st.chosen === q.answerIndex
    return (
      <Page phase="quiz" title={title} onBack={leave} step={[st.qIndex + 1, st.questions.length]} footer={st.chosen >= 0 && (
        <AnswerSheet ok={ok} next={st.qIndex + 1 < st.questions.length ? 'Câu tiếp' : 'Xem kết quả'} onNext={nextQuestion}>
          {!ok && <WordLine item={q.item} />}
        </AnswerSheet>
      )}>
        <QuestionView key={st.qIndex} q={q} chosen={st.chosen} onChoose={choose} />
      </Page>
    )
  }

  const correct = [...st.results.values()].filter(Boolean).length
  const wrong = st.wrong.filter((w, i, a) => a.findIndex((x) => x.key === w.key) === i)
  return (
    <Page phase="result" title={title} onBack={leave}>
      <div class="result">
        <Celebrate seal={correct === st.words.length ? '满分' : '完成'} />
        <div class="headline">Hoàn thành bài {lesson}!</div>
        {info?.title && <div class="title-m muted">{info.title}</div>}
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

function Overview({ st, title, topic, setAll, onQuiz, onLearn, onBack }: { st: LessonState; title: string; topic: string; setAll: (v: boolean) => void; onQuiz: () => void; onLearn: () => void; onBack: () => void }) {
  const s = settings.value
  const newToday = R.newToday()
  const fresh = st.all.length - st.known.size
  return (
    <Page phase="overview" title={title} onBack={onBack} footer={
      <div class="row gap">
        <button type="button" class="btn outlined grow" onClick={onQuiz}>Kiểm tra luôn</button>
        <button type="button" class="btn filled grow" onClick={onLearn}>Bắt đầu học</button>
      </div>
    }>
        <TtsWarning />
        {!st.alreadyDone && newToday >= s.newPerDay && (
          <Card tone="tertiary">
            <div class="title-s">Hôm nay bạn đã học {newToday}/{s.newPerDay} từ mới</div>
            <p class="small">Học thêm vẫn được, nhưng vài ngày tới số từ cần ôn sẽ tăng nhanh. Nên ôn tập xong rồi để mai học bài này.</p>
          </Card>
        )}
        {st.alreadyDone && <div class="small accent">Bạn đã học bài này — có thể xem lại hoặc làm lại bài kiểm tra.</div>}
        <div>
          {topic && <h2 class="headline" lang={/[\u4e00-\u9fff]/.test(topic) ? 'zh-CN' : undefined}>{topic}</h2>}
          <div class="title-m">{st.all.length} từ{st.known.size > 0 && fresh > 0 && <> · <span class="accent-primary">{fresh} từ mới</span></>}</div>
          <div class="muted">Xem từng thẻ, nghe phát âm, rồi làm bài kiểm tra nhanh. Kết quả sẽ được đưa vào lịch ôn tập.</div>
        </div>
        {!st.alreadyDone && st.known.size > 0 && fresh > 0 && (
          <Card>
            <Switch label={`Học lại cả ${st.known.size} từ đã biết`} checked={st.words.length === st.all.length} onChange={setAll} />
          </Card>
        )}
        <div class="list card">
          {st.all.map((w, i) => (
            <button type="button" class="list-row" key={w.key} onClick={() => speak(w.hanzi)}>
              <span class="label idx">{i + 1}</span>
              <span class="word-col title-l" lang="zh-CN">{w.hanzi}</span>
              <span class="grow">
                <PinyinText pinyin={w.pinyin} />
                <span class="small muted ellipsis block">{w.meaning}</span>
              </span>
              {st.known.has(w.key) && <Check size={18} class="accent" aria-label="Đã học" />}
            </button>
          ))}
        </div>
    </Page>
  )
}

function LearnCard({ item, back }: { item: R.StudyItem; back: boolean }) {
  useEffect(() => { if (settings.value.autoPlayAudio) speak(item.hanzi) }, [item.key])
  return <Card class={useStep(back)}><WordDetails item={item} /></Card>
}
