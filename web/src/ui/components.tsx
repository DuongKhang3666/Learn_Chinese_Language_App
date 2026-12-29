import { signal } from '@preact/signals'
import type { ComponentChildren, InputHTMLAttributes, TextareaHTMLAttributes } from 'preact'
import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import { ArrowLeft, PenLine, Volume2, X } from 'lucide-preact'
import { content, type CharInfo, type Example } from '../data/content'
import { chars as charsOf, levelName, type StudyItem } from '../data/repo'
import { settings } from '../data/settings'
import { speak, ttsStatus } from '../data/tts'
import { pinyinParts } from './pinyin'
import { markEntering, useLeave } from './motion'
import { justNavigated, nav } from './router'

// ---------------------------------------------------------------- chữ & pinyin

export function PinyinText({ pinyin, class: cls = '', colored = true }: { pinyin: string; class?: string; colored?: boolean }) {
  if (!colored) return <span class={`pinyin ${cls}`}>{pinyin}</span>
  return (
    <span class={`pinyin ${cls}`}>
      {pinyinParts(pinyin).map(([t, tone], i) => (tone ? <span key={i} class={`t${tone}`}>{t}</span> : t))}
    </span>
  )
}

/** Một chữ Hán trong ô 田字格. */
export const Zi = ({ ch }: { ch: string }) => <span class="zi" lang="zh-CN"><span>{ch}</span></span>

/** Chữ Hán lớn, mỗi chữ một ô. */
export function Hanzi({ text, small = false }: { text: string; small?: boolean }) {
  const units = [...text]
  const n = units.length > 4 ? 'many' : `n${Math.max(units.length, small ? 3 : 1)}`
  return <div class={`hanzi-face ${n}`} lang="zh-CN">{units.map((c, i) => <Zi key={i} ch={c} />)}</div>
}

export function SpeakButton({ text, small = false, slow = false, label = 'Phát âm' }: { text: string; small?: boolean; slow?: boolean; label?: string }) {
  return <PlayIcon class={small ? 'sm' : ''} size={small ? 19 : 22} label={label} onPlay={() => speak(text, slow)} />
}

/** Nút loa: phát ra vòng sóng khi bấm. */
export function PlayIcon({ onPlay, size = 22, class: cls = '', label = 'Phát âm' }: { onPlay: () => void; size?: number; class?: string; label?: string }) {
  const [plays, setPlays] = useState(0)
  useEffect(() => {
    if (!plays) return
    const t = setTimeout(() => setPlays(0), 1000)
    return () => clearTimeout(t)
  }, [plays])
  return (
    <button type="button" class={`icon-btn tonal ${cls} ${plays ? 'playing' : ''}`} aria-label={label}
      onClick={(e) => { e.stopPropagation(); onPlay(); setPlays((n) => n + 1) }}>
      <Volume2 size={size} />
    </button>
  )
}

// ---------------------------------------------------------------- khung

/** [index, total]: đang làm bài. Thanh trên chỉ còn nút thoát và tiến độ để không phân tâm. */
export type StudyStep = [number, number]

export function TopBar({ title, onBack = () => nav.back(), right, step }: { title: string; onBack?: () => void; right?: ComponentChildren; step?: StudyStep }) {
  // Sang câu / thẻ mới thì về đầu trang.
  useEffect(() => { if (step) window.scrollTo(0, 0) }, [step?.[0]])
  if (step) return (
    <header class="topbar">
      <button type="button" class="icon-btn" aria-label={`Thoát: ${title}`} onClick={onBack}><X size={24} /></button>
      <Progress value={step[0] / step[1]} />
      <span class="topbar-count">{step[0]}/{step[1]}</span>
      {right}
    </header>
  )
  return (
    <header class="topbar">
      <button type="button" class="icon-btn" aria-label="Quay lại" onClick={onBack}><ArrowLeft size={22} /></button>
      <h1 class="topbar-title">{title}</h1>
      {right}
    </header>
  )
}

/** phase: chặng trong cùng một màn (chọn → làm bài → kết quả). Đổi chặng thì về đầu trang và nội dung mới hiện lên tại chỗ. */
export function Page({ title, children, right, footer, onBack, step, phase }: { phase?: string; step?: StudyStep; title?: string; children: ComponentChildren; right?: ComponentChildren; footer?: ComponentChildren; onBack?: () => void }) {
  const enter = useMemo(() => { markEntering(); return justNavigated() ? '' : 'phase-in' }, [phase])
  const mounted = useRef(false)
  useEffect(() => { if (mounted.current) window.scrollTo(0, 0); mounted.current = true }, [phase])
  return (
    <div class="page">
      {title !== undefined && <TopBar title={title} right={right} onBack={onBack} step={step} />}
      <main key={phase} class={`page-body ${enter}`}>{children}</main>
      {footer && <div class="page-footer">{footer}</div>}
    </div>
  )
}

type CardProps = { children: ComponentChildren; class?: string; onClick?: () => void; tone?: 'primary' | 'secondary' | 'tertiary' | 'error' | 'muted' }

export function Card({ children, class: cls = '', onClick, tone }: CardProps) {
  const c = `card ${tone ? 'card-' + tone : ''} ${onClick ? 'clickable' : ''} ${cls}`
  if (onClick) {
    return <button type="button" class={c} onClick={onClick}>{children}</button>
  }
  return <section class={c}>{children}</section>
}

export function Progress({ value }: { value: number }) {
  return (
    <div class={`progress ${value >= 1 ? 'full' : ''}`} role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(value * 100)}>
      <div style={{ transform: `translateX(${(Math.max(0, Math.min(1, value)) - 1) * 100}%)` }} />
    </div>
  )
}

/** Vòng tròn tiến độ, nội dung ở giữa. */
export function Ring({ value, size = 56, width = 7, color, children }: { value: number; size?: number; width?: number; color?: string; children?: ComponentChildren }) {
  const r = (size - width) / 2
  const len = 2 * Math.PI * r
  const v = Math.max(0, Math.min(1, value))
  return (
    <div class="ring" style={{ width: `${size}px`, height: `${size}px`, ...(color ? { '--ring': color } : {}) }}>
      <svg width={size} height={size} aria-hidden="true">
        <circle cx={size / 2} cy={size / 2} r={r} stroke-width={width} />
        {v > 0 && <circle cx={size / 2} cy={size / 2} r={r} stroke-width={width} stroke-dasharray={len} stroke-dashoffset={len * (1 - v)} />}
      </svg>
      <span>{children}</span>
    </div>
  )
}

export function LevelBadge({ level }: { level: number | null | undefined }) {
  if (!level || level <= 0) return null
  return <span class="badge">{levelName(level)}</span>
}

export function EmptyState({ title, body }: { title: string; body: string }) {
  return (
    <div class="empty">
      <div class="title-m">{title}</div>
      <p class="muted">{body}</p>
    </div>
  )
}

export function Switch({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <label class="toggle-row">
      <span>{label}</span>
      <input type="checkbox" role="switch" class="switch" checked={checked} onChange={(e) => onChange((e.target as HTMLInputElement).checked)} />
    </label>
  )
}

export function Chip({ selected, onClick, disabled, children }: { selected?: boolean; onClick: () => void; disabled?: boolean; children: ComponentChildren }) {
  return <button type="button" disabled={disabled} class={`chip ${selected ? 'selected' : ''}`} aria-pressed={selected} onClick={onClick}>{children}</button>
}

export function Segmented<T extends string | number>({ value, options, onChange }: { value: T; options: { id: T; label: string }[]; onChange: (v: T) => void }) {
  return (
    <div class="segmented" role="radiogroup" style={{ '--n': options.length, '--at': options.findIndex((o) => o.id === value) }}>
      {options.map((o) => (
        <button type="button" role="radio" aria-checked={o.id === value} class={o.id === value ? 'on' : ''} onClick={() => onChange(o.id)}>{o.label}</button>
      ))}
    </div>
  )
}

export function Slider(props: { value: number; min: number; max: number; step: number; onInput: (v: number) => void; label: string }) {
  return (
    <input
      type="range" class="slider" aria-label={props.label}
      min={props.min} max={props.max} step={props.step} value={props.value}
      onInput={(e) => props.onInput(Number((e.target as HTMLInputElement).value))}
    />
  )
}

export function TextField(props: InputHTMLAttributes<HTMLInputElement> & { label?: string; multiline?: boolean }) {
  const { label, multiline, ...rest } = props
  return (
    <label class="field">
      {label && <span class="field-label">{label}</span>}
      {multiline ? <textarea {...(rest as unknown as TextareaHTMLAttributes<HTMLTextAreaElement>)} rows={2} /> : <input {...rest} />}
    </label>
  )
}

// ---------------------------------------------------------------- thông báo

const toastMsg = signal<string | null>(null)
let toastTimer = 0
export function toast(msg: string) {
  toastMsg.value = msg
  clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { toastMsg.value = null }, 3000)
}
export function ToastHost() {
  return toastMsg.value ? <Toast key={toastMsg.value} text={toastMsg.value} /> : null
}
function Toast({ text }: { text: string }) {
  const ref = useLeave<HTMLDivElement>('leave-toast')
  return <div ref={ref} class="toast" role="status">{text}</div>
}

export function Dialog({ title, body, confirm, onConfirm, onCancel }: { title: string; body: string; confirm: string; onConfirm: () => void; onCancel: () => void }) {
  const ref = useLeave<HTMLDivElement>('leave-fade')
  return (
    <div ref={ref} class="scrim" onClick={onCancel}>
      <div class="dialog" role="dialog" aria-modal="true" aria-label={title} onClick={(e) => e.stopPropagation()}>
        <div class="title-l">{title}</div>
        <p>{body}</p>
        <div class="row end gap">
          <button type="button" class="btn text" onClick={onCancel}>Huỷ</button>
          <button type="button" class="btn text danger" onClick={onConfirm}>{confirm}</button>
        </div>
      </div>
    </div>
  )
}

/** Cảnh báo khi máy chưa có giọng đọc tiếng Trung. */
export function TtsWarning() {
  const s = ttsStatus.value
  if (s !== 'missing' && s !== 'unavailable') return null
  return (
    <Card tone="tertiary">
      <div class="title-s">{navigator.onLine === false && s === 'missing' ? 'Chưa có giọng đọc dùng khi mất mạng' : 'Chưa có giọng đọc tiếng Trung'}</div>
      <p class="small">
        {s === 'unavailable'
          ? 'Trình duyệt này không hỗ trợ đọc văn bản. Hãy mở bằng Safari (iPhone) hoặc Chrome (Android).'
          : 'iPhone: vào Cài đặt → Trợ năng → Nội dung được đọc → Giọng nói → Tiếng Trung, tải giọng "Tingting". Android: cài giọng Trung cho "Dịch vụ lời nói của Google".'}
      </p>
    </Card>
  )
}

// ---------------------------------------------------------------- thông tin từ

/** Toàn bộ thông tin của một từ: pinyin, Hán Việt, nghĩa, ví dụ. */
export function WordDetails({ item, showHanzi = true, write = true }: { item: StudyItem; showHanzi?: boolean; write?: boolean }) {
  const [examples, setExamples] = useState<Example[]>([])
  const [chars, setChars] = useState<CharInfo[]>([])
  useEffect(() => {
    setExamples(item.wordId ? content.examples(item.wordId) : [])
    setChars([...item.hanzi].length > 1 ? charsOf(item.hanzi) : [])
  }, [item.key])
  const s = settings.value
  return (
    <div class="word-details">
      {showHanzi && <Hanzi text={item.hanzi} />}
      <div class="row center gap">
        <PinyinText pinyin={item.pinyin} class="pinyin-l" colored={s.toneColors} />
        <SpeakButton text={item.hanzi} />
      </div>
      {s.showHanViet && item.hanViet && <div class="hanviet">Hán Việt: {item.hanViet.toUpperCase()}</div>}
      <div class="meaning">{item.meaning}</div>
      {item.meaning === item.meaningEn && item.meaningEn && <div class="tiny muted">(nghĩa tiếng Anh)</div>}
      {chars.length > 1 && <CharBreakdown chars={chars} word={item.hanzi} wordHanViet={item.hanViet} />}
      {write && (
        <button type="button" class="chip" onClick={(e) => { e.stopPropagation(); nav.go(`/writing/${item.hanzi}`) }}><PenLine size={16} /> Luyện viết</button>
      )}
      {examples.length > 0 && (
        <div class="examples">
          {examples.map((ex) => <ExampleRow key={ex.id} zh={ex.zh} pinyin={ex.pinyin} vi={ex.translation} italic={ex.lang === 'en'} />)}
        </div>
      )}
    </div>
  )
}

/** Nghĩa từng chữ trong từ: 温室 = 温 ÔN (ấm) + 室 THẤT (phòng). Port từ Android CharBreakdown. */
export function CharBreakdown({ chars, word, wordHanViet }: { chars: CharInfo[]; word: string; wordHanViet: string }) {
  const syllables = wordHanViet.split(' ').filter(Boolean)
  const units = [...word]
  return (
    <div class="char-break">
      {chars.map((c) => {
        const hv = syllables[units.indexOf(c.ch)] ?? c.hanViet.split(',')[0].trim()
        return (
          <div class="cb" key={c.ch}>
            <div class="cb-ch" lang="zh-CN">{c.ch}</div>
            {hv && <div class="cb-hv">{hv.toUpperCase()}</div>}
            {c.meaningVi && <div class="cb-m">{(c.meaningVi.replace(/\([^)]*\)/g, '').split(/[;,]/)[0].trim() || c.meaningVi.split(';')[0].trim())}</div>}
          </div>
        )
      })}
    </div>
  )
}

export function ExampleRow({ zh, pinyin, vi, italic = false }: { zh: string; pinyin: string; vi: string; italic?: boolean }) {
  return (
    <div class="example">
      <div class="grow">
        <div class="ex-zh" lang="zh-CN">{zh}</div>
        <PinyinText pinyin={pinyin} class="ex-py" colored={settings.value.toneColors} />
        <div class={`ex-vi ${italic ? 'italic' : ''}`}>{vi}</div>
      </div>
      <SpeakButton text={zh} small />
    </div>
  )
}
