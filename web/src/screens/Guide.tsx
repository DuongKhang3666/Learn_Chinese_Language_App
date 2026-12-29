import type { ComponentChildren } from 'preact'
import { AudioLines, ChevronRight, Dumbbell, Flag, Layers, Lightbulb, Save, VolumeX } from 'lucide-preact'
import { guide, type GuideBlock } from '../data/guide'
import { speakSyllable } from '../data/tts'
import { Page, PinyinText } from '../ui/components'
import { FoldCard, useFolds } from '../ui/groups'
import { nav } from '../ui/router'

// Hướng dẫn sử dụng: mỗi phần một dòng, mở và đóng riêng để chỗ đang đọc không bị nhảy. Bản Android: ui/more/GuideScreen.kt

const ICONS: Record<string, ComponentChildren> = {
  start: <Flag />, review: <Layers />, pinyin: <AudioLines />, practice: <Dumbbell />, tips: <Lightbulb />, backup: <Save />, sound: <VolumeX />,
}
const TABS = ['/', '/course', '/review', '/dict', '/more']

export function Guide() {
  const folds = useFolds('guide', () => ['start'])
  return (
    <Page title="Hướng dẫn sử dụng">
      {guide.map((s) => (
        <FoldCard key={s.id} title={s.title} sub={s.sub} mark={<span class="icon-circle">{ICONS[s.id]}</span>} on={folds.has(s.id)} onToggle={() => folds.toggle(s.id)}>
          {() => <div class="guide">{s.blocks.map((b, i) => <Block key={i} b={b} />)}</div>}
        </FoldCard>
      ))}
    </Page>
  )
}

function Block({ b }: { b: GuideBlock }) {
  if (b.steps) return <ol class="steps">{b.steps.map((t) => <li key={t}>{t}</li>)}</ol>
  if (b.list) return <dl>{b.list.map(([name, text]) => <div key={name}><dt>{name}</dt><dd>{text}</dd></div>)}</dl>
  if (b.tones) return (
    <div class="guide-rows">
      {b.tones.map(([hanzi, pinyin, name, text]) => (
        <button type="button" class="list-row" key={pinyin} aria-label={`Nghe ${name}: ${pinyin}`} onClick={() => speakSyllable(pinyin, hanzi)}>
          <span class="guide-tone"><PinyinText pinyin={pinyin} /><span lang="zh-CN">{hanzi}</span></span>
          <span class="grow"><b class="block">{name}</b><span class="small muted block">{text}</span></span>
        </button>
      ))}
    </div>
  )
  if (b.go) return (
    <div class="guide-rows">
      {b.go.map(([title, sub, to]) => (
        <button type="button" class="list-row" key={to} onClick={() => (TABS.includes(to) ? nav.tab(to) : nav.go(to))}>
          <span class="grow"><span class="title-s block">{title}</span>{sub && <span class="small muted block">{sub}</span>}</span>
          <ChevronRight size={20} class="muted" aria-hidden="true" />
        </button>
      ))}
    </div>
  )
  return <p>{b.p}</p>
}
