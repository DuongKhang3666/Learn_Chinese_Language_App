import type { ComponentChildren } from 'preact'
import { Ellipsis, House, Layers, Map as MapIcon, Search } from 'lucide-preact'
import * as R from './data/repo'
import { settings } from './data/settings'
import { userVersion } from './data/user'
import { useState } from 'preact/hooks'
import { ToastHost } from './ui/components'
import { useLeave } from './ui/motion'
import { justNavigated, match, nav, route, TABS } from './ui/router'
import { Course } from './screens/Course'
import { Dict, WordPage } from './screens/Dict'
import { Grammar, GrammarList } from './screens/Grammar'
import { Home, Onboarding } from './screens/Home'
import { Lesson } from './screens/Lesson'
import { AddWord, MyWords } from './screens/MyWords'
import { Pinyin } from './screens/Pinyin'
import { ListenList, ListenRun } from './screens/Listen'
import { Exam } from './screens/Exam'
import { QuickTest } from './screens/Practice'
import { Reading, ReadingList } from './screens/Reading'
import { Review } from './screens/Review'
import { More, Settings } from './screens/Settings'
import { Stats } from './screens/Stats'
import { Guide } from './screens/Guide'
import { Leeches } from './screens/Leeches'
import { Browse } from './screens/Browse'
import { CharPage, RadicalPage, RadicalQuiz, Radicals } from './screens/Chars'
import { ConfuseList, ConfusePage, ConfuseQuiz, MistakeDrill, MistakeTopics } from './screens/Traps'
import { SetHub, SetList, SetRunner } from './screens/SentenceSets'
import type { SetBy, Tool } from './data/sets'
import { RolePlay, SituationPage, Situations, Work, type TalkKind } from './screens/Situations'
import { SpeakExam, SpeakExams } from './screens/SpeakExam'
import { Topics } from './screens/Topics'
import { Writing } from './screens/Writing'

type Screen = [string, (p: Record<string, string>) => ComponentChildren]

const SCREENS: Screen[] = [
  ['/', () => <Home />],
  ['/course', () => <Course />],
  ['/review', () => <Review />],
  ['/dict', () => <Dict />],
  ['/more', () => <More />],
  ['/lesson/:level/:lesson', (p) => <Lesson key={`${p.level}/${p.lesson}`} level={Number(p.level)} lesson={Number(p.lesson)} />],
  ['/grammar/:id', (p) => <Grammar key={p.id} id={Number(p.id)} />],
  ['/grammar', () => <GrammarList />],
  ['/reading/:id', (p) => <Reading key={p.id} id={Number(p.id)} />],
  ['/readings', () => <ReadingList />],
  ['/word/:hanzi', (p) => <WordPage key={p.hanzi} hanzi={p.hanzi} />],
  ['/writing/:text', (p) => <Writing key={p.text} initial={p.text} />],
  ['/add/:hanzi', (p) => <AddWord key={p.hanzi} initial={p.hanzi} />],
  ['/topics', () => <Topics />],
  ['/words/:level/:cls/:topic', (p) => <Browse key={`${p.level}${p.cls}${p.topic}`} start={{ level: Number(p.level), cls: p.cls === '-' ? '' : p.cls, topic: Number(p.topic) }} />],
  ['/char/:ch', (p) => <CharPage key={p.ch} ch={p.ch} />],
  ['/radicals', () => <Radicals />],
  ['/radicals/:no', (p) => <RadicalPage key={p.no} no={Number(p.no)} />],
  ['/radical-quiz/:mode', (p) => <RadicalQuiz key={p.mode} mode={p.mode} />],
  ['/confuse', () => <ConfuseList />],
  ['/confuse/:id', (p) => <ConfusePage key={p.id} id={Number(p.id)} />],
  ['/confuse-quiz/:mode', (p) => <ConfuseQuiz key={p.mode} mode={p.mode} />],
  ['/mistakes', () => <MistakeTopics />],
  ['/mistakes/:code', (p) => <MistakeDrill key={p.code} code={p.code} />],
  ['/sentences', () => <SetHub key="lc" tool="lc" />],
  ['/sentencewriting', () => <SetHub key="vc" tool="vc" />],
  ['/dictation', () => <SetHub key="nc" tool="nc" />],
  ['/speaking', () => <SetHub key="ln" tool="ln" />],
  ['/tones', () => <SetHub key="td" tool="td" />],
  ['/sets/:tool/:level/:by/:key', (p) => <SetList key={`${p.tool}${p.level}${p.by}${p.key}`} tool={p.tool as Tool} level={Number(p.level)} by={p.by as SetBy} k={p.key} />],
  ['/sets/:tool/:level/:by/:key/:no', (p) => <SetRunner key={`${p.tool}${p.level}${p.by}${p.key}${p.no}`} tool={p.tool as Tool} level={Number(p.level)} by={p.by} k={p.key} no={Number(p.no)} />],
  ['/situations', () => <Situations />],
  ['/situations/:id', (p) => <SituationPage key={p.id} kind="st" id={Number(p.id)} />],
  ['/work', () => <Work />],
  ['/work/:id', (p) => <SituationPage key={`wk${p.id}`} kind="wk" id={Number(p.id)} />],
  ['/roleplay/:kind/:id', (p) => <RolePlay key={p.kind + p.id} kind={p.kind as TalkKind} id={Number(p.id)} />],
  ['/speak-exam', () => <SpeakExams />],
  ['/speak-exam/:id', (p) => <SpeakExam key={p.id} id={Number(p.id)} />],
  ['/quiz', () => <SetHub key="tv" tool="tv" />],
  ['/grammar-practice', () => <SetHub key="np" tool="np" />],
  ['/listen', () => <ListenList />],
  ['/listen/:id', (p) => <ListenRun key={p.id} id={Number(p.id)} />],
  ['/exam', () => <Exam />],
  ['/quick-test', () => <QuickTest />],
  ['/pinyin', () => <Pinyin />],
  ['/mywords', () => <MyWords />],
  ['/stats', () => <Stats />],
  ['/leeches', () => <Leeches />],
  ['/settings', () => <Settings />],
  ['/settings/:part', (p) => <Settings key={p.part} part={p.part} />],
  ['/guide', () => <Guide />],
]

function current(path: string): ComponentChildren {
  for (const [pattern, render] of SCREENS) {
    const p = match(pattern, path)
    if (p) return render(p)
  }
  return <Home />
}

const NAV_ITEMS = [
  { path: '/', label: 'Trang chủ', icon: House },
  { path: '/course', label: 'Lộ trình', icon: MapIcon },
  { path: '/review', label: 'Ôn tập', icon: Layers },
  { path: '/dict', label: 'Tra từ', icon: Search },
  { path: '/more', label: 'Thêm', icon: Ellipsis },
]

function BottomNav({ active }: { active: string }) {
  userVersion.value
  const due = R.dueCount()
  const ref = useLeave<HTMLElement>('leave-down')
  // Lúc mới mở app thanh có mặt sẵn; quay lại từ màn trong thì trượt lên.
  const [rise] = useState(justNavigated)
  return (
    <nav ref={ref} class={`bottom-nav ${rise ? 'rise' : ''}`} aria-label="Điều hướng chính">
      {NAV_ITEMS.map(({ path, label, icon: Icon }) => (
        <button
          type="button" key={path} class={active === path ? 'on' : ''} aria-current={active === path ? 'page' : undefined}
          onClick={() => nav.tab(path)}
        >
          <span class="nav-icon">
            <Icon size={22} />
            {path === '/review' && due > 0 && <span class="nav-badge">{due > 99 ? '99+' : due}</span>}
          </span>
          <span class="nav-label">{label}</span>
        </button>
      ))}
    </nav>
  )
}

export function App() {
  const path = route.value
  if (!settings.value.onboarded) return <><Onboarding /><ToastHost /></>
  const isTab = TABS.includes(path)
  return (
    <div class={`app ${isTab ? 'has-nav' : ''}`}>
      {current(path)}
      {isTab && <BottomNav active={path} />}
      <ToastHost />
    </div>
  )
}
