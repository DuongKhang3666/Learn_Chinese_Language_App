import { useState } from 'preact/hooks'
import { Check, ChevronDown, ChevronUp, Mic } from 'lucide-preact'
import * as R from '../data/repo'
import { flags, userVersion } from '../data/user'
import { Card, Progress } from '../ui/components'
import { nav } from '../ui/router'

const LEVEL_DESC: Record<number, string> = {
  1: 'Nhập môn · chào hỏi, số đếm, gia đình, đồ ăn',
  2: 'Sơ cấp · sinh hoạt hằng ngày, mua sắm, thời gian',
  3: 'Sơ cấp · học tập, công việc, đi lại',
  4: 'Trung cấp · trao đổi đa dạng chủ đề',
  5: 'Trung cấp · đọc báo, phim, diễn đạt quan điểm',
  6: 'Trung cao cấp · thảo luận chuyên sâu',
  7: 'Cao cấp (HSK 7–9) · học thuật, chuyên ngành',
}

let openLevel: number | null = null

export function Course() {
  userVersion.value
  const path = R.path()
  const next = R.nextItem()
  const [expanded, setExpanded] = useState<number | null>(openLevel ?? next?.level ?? 1)
  const toggle = (level: number) => {
    const v = expanded === level ? null : level
    openLevel = v
    setExpanded(v)
  }
  const levels = [...new Set(path.map((p) => p.level))].sort((a, b) => a - b)
  const vocab = path.filter((p) => p.kind === 'vocab')
  const words = vocab.reduce((s, p) => s + (p.kind === 'vocab' ? p.wordCount : 0), 0)

  return (
    <main class="page-body tab-page">
      <h1 class="headline">Lộ trình học</h1>
      <div class="muted">Chuẩn HSK 3.0 · {words} từ · {vocab.length} bài từ vựng · {path.length - vocab.length} bài ngữ pháp</div>

      <Card onClick={() => nav.go('/pinyin')}>
        <div class="row gap">
          <span class="icon-circle tertiary"><Mic size={20} /></span>
          <div class="grow">
            <div class="title-m">Nhập môn: Pinyin &amp; thanh điệu</div>
            <div class="small">Thanh mẫu, vận mẫu, 4 thanh, quy tắc biến điệu</div>
          </div>
          {flags.has('pinyin_done') && <Check class="accent" aria-label="Đã học" />}
        </div>
      </Card>

      {levels.map((level) => {
        const items = path.filter((p) => p.level === level)
        const ls = items.filter((p) => p.kind === 'vocab')
        const gs = items.filter((p) => p.kind === 'grammar')
        const done = ls.filter(R.isDone).length
        const open = expanded === level
        return (
          <section class="card level-card" key={level}>
            <button type="button" class="level-head" aria-expanded={open} onClick={() => toggle(level)}>
              <div class="grow">
                <div class="level-name">{R.levelName(level)}</div>
                <div class="small">{LEVEL_DESC[level]}</div>
                <Progress value={ls.length ? done / ls.length : 0} />
                <div class="label">
                  {done}/{ls.length} bài · {ls.reduce((s, p) => s + (p.kind === 'vocab' ? p.wordCount : 0), 0)} từ · {gs.filter(R.isDone).length}/{gs.length} ngữ pháp
                </div>
              </div>
              {open ? <ChevronUp /> : <ChevronDown />}
            </button>
            {open && (
              <div class="bubbles">
                {items.map((p) => {
                  const isDone = R.isDone(p)
                  const isNext = next === p
                  const grammar = p.kind === 'grammar'
                  const label = p.kind === 'vocab' ? String(p.lesson) : '语'
                  return (
                    <button
                      type="button"
                      key={p.kind + (p.kind === 'vocab' ? p.lesson : p.id)}
                      class={`bubble ${isDone ? 'done' : isNext ? 'next' : grammar ? 'grammar' : ''}`}
                      aria-label={p.kind === 'vocab' ? `Bài ${p.lesson}${isDone ? ' (đã học)' : ''}` : `Ngữ pháp: ${p.title}${isDone ? ' (đã học)' : ''}`}
                      title={p.kind === 'grammar' ? p.title : undefined}
                      onClick={() => nav.go(R.itemRoute(p))}
                    >
                      {isDone ? <Check size={20} /> : label}
                    </button>
                  )
                })}
              </div>
            )}
          </section>
        )
      })}
    </main>
  )
}
