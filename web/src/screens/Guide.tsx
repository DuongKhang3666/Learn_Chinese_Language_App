import type { ComponentChildren } from 'preact'
import { AudioLines, ChevronDown, ChevronRight, Dumbbell, Flag, Layers, Lightbulb, Save, VolumeX } from 'lucide-preact'
import { guide, type GuideBlock } from '../data/guide'
import { speakSyllable } from '../data/tts'
import { Card, Page, PinyinText } from '../ui/components'
import { Fold } from '../ui/motion'
import { nav, useKept } from '../ui/router'

// Hướng dẫn sử dụng: mỗi phần một dòng, mở và đóng riêng để chỗ đang đọc không bị nhảy. Bản Android: ui/more/GuideScreen.kt

const ICONS: Record<string, ComponentChildren> = {
  start: <Flag />, review: <Layers />, pinyin: <AudioLines />, practice: <Dumbbell />, tips: <Lightbulb />, backup: <Save />, sound: <VolumeX />,
}
const TABS = ['/', '/course', '/review', '/dict', '/more']

export function Guide() {
  const [st, set] = useKept('guide', () => ({ open: ['start'] }))
  return (
    <Page title="Hướng dẫn sử dụng">
      {guide.map((s) => {
        const on = st.open.includes(s.id)
        return (
          <Card class="word-group" key={s.id}>
            <button type="button" class="list-row" aria-expanded={on} onClick={() => set({ open: on ? st.open.filter((x) => x !== s.id) : [...st.open, s.id] })}>
              <span class="icon-circle">{ICONS[s.id]}</span>
              <span class="grow"><span class="title-m block">{s.title}</span><span class="small muted block">{s.sub}</span></span>
              <ChevronDown size={20} class={`muted turn ${on ? 'on' : ''}`} aria-hidden="true" />
            </button>
            <Fold open={on}>{() => <div class="guide">{s.blocks.map((b, i) => <Block key={i} b={b} />)}</div>}</Fold>
          </Card>
        )
      })}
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
