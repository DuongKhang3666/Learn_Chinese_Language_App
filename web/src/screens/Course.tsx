import { useEffect, useMemo, useState } from 'preact/hooks'
import { BookOpen, Check, ChevronDown, FileText, Mic, Network, Tags } from 'lucide-preact'
import * as R from '../data/repo'
import { groupInOrder, splitRound } from '../data/folds'
import { flags, userVersion } from '../data/user'
import { Card, Ring } from '../ui/components'
import { Fold } from '../ui/motion'
import { nav, cameBack } from '../ui/router'

const LEVEL_DESC: Record<number, string> = {
  1: 'Nhập môn · chào hỏi, gia đình, giờ giấc, ăn uống, mua sắm',
  2: 'Sơ cấp · trường học, sức khoẻ, đi lại, vui chơi',
  3: 'Sơ cấp · nhà cửa, con người, học hành, công việc, du lịch',
  4: 'Trung cấp · trao đổi đa dạng chủ đề',
  5: 'Trung cấp · đọc báo, phim, diễn đạt quan điểm',
  6: 'Trung cao cấp · thảo luận chuyên sâu',
  7: 'Cao cấp (HSK 7–9) · học thuật, chuyên ngành',
  8: 'Từ thông dụng ngoài đề cương HSK, học thêm nếu thích',
}

/** round: từ HSK 4 các chặng gom thành vòng (HSK 7–9 có 60 chặng). */
interface Unit { round: string; key: string; no: number; title: string; items: R.PathItem[] }

/** Gom lộ trình của một cấp thành các chặng; bài ngữ pháp / bài đọc theo chặng của bài từ vựng đứng trước. */
function unitsOf(level: number, items: R.PathItem[]): Unit[] {
  const out: Unit[] = []
  for (const p of items) {
    if (p.kind === 'vocab' && out[out.length - 1]?.no !== p.unitNo) {
      const r = splitRound(p.unit)
      out.push({ key: `${level}-${p.unitNo}`, no: p.unitNo, round: r?.[0] ?? '', title: r?.[1] ?? p.unit, items: [] })
    }
    out[out.length - 1]?.items.push(p)
  }
  return out
}

const lessonRange = (items: R.PathItem[]) => {
  const ls = items.flatMap((p) => (p.kind === 'vocab' ? [p.lesson] : []))
  return ls.length > 1 ? `Bài ${ls[0]}–${ls[ls.length - 1]}` : `Bài ${ls[0]}`
}

// Giữ cấp và chặng đang mở khi vào bài rồi quay lại.
let openLevel: number | null | undefined
let openUnit: string | null | undefined
let openRound: string | null | undefined

export function Course() {
  const version = userVersion.value
  const learned = useMemo(() => R.learnedCounts(), [version])
  const path = R.path()
  const next = R.nextItem()
  const [, tick] = useState(0)
  const [levels] = useState(() => {
    const m = new Map<number, Unit[]>()
    for (const level of [...new Set(path.map((p) => p.level))]) m.set(level, unitsOf(level, path.filter((p) => p.level === level)))
    return m
  })
  const nextUnit = next && levels.get(next.level)?.find((u) => u.items.includes(next))
  const level = openLevel === undefined ? next?.level ?? 1 : openLevel
  const unit = openUnit === undefined ? nextUnit?.key ?? null : openUnit
  const round = openRound === undefined ? (nextUnit?.round ? `${next!.level}-${nextUnit.round}` : null) : openRound
  const setRound = (v: string | null) => { openRound = v; tick((t) => t + 1) }
  const setLevel = (v: number | null) => { openLevel = v; tick((t) => t + 1) }
  const setUnit = (v: string | null) => { openUnit = v; tick((t) => t + 1) }

  // Mở màn hình là thấy ngay chỗ đang học.
  useEffect(() => { if (!cameBack()) document.querySelector('.path-row.next')?.scrollIntoView({ block: 'center' }) }, [])

  const count = (kind: R.PathItem['kind']) => path.filter((p) => p.kind === kind).length
  const words = path.reduce((s, p) => s + (p.kind === 'vocab' && p.level < 8 ? p.wordCount : 0), 0)

  return (
    <main class="page-body tab-page">
      <h1 class="headline">Lộ trình học</h1>
      <div class="muted">
        Theo đề cương HSK mới: {words.toLocaleString('vi-VN')} từ, {count('vocab')} bài từ vựng, {count('grammar')} bài ngữ pháp, {count('reading')} bài đọc
      </div>

      <Card onClick={() => nav.go('/pinyin')}>
        <div class="row gap">
          <span class="icon-circle"><Mic size={20} /></span>
          <div class="grow">
            <div class="title-m">Nhập môn: Pinyin &amp; thanh điệu</div>
            <div class="small">Thanh mẫu, vận mẫu, 4 thanh, quy tắc biến điệu</div>
          </div>
          {flags.has('pinyin_done') && <Check class="accent" aria-label="Đã học" />}
        </div>
      </Card>
      <Card onClick={() => nav.go('/topics')}>
        <div class="row gap">
          <span class="icon-circle"><Tags size={20} /></span>
          <div class="grow">
            <div class="title-m">Từ vựng theo chủ đề</div>
            <div class="small">Xem từ của mọi cấp theo 28 chủ đề: ăn uống, công việc, du lịch…</div>
          </div>
        </div>
      </Card>

      {[...levels].map(([lv, units]) => {
        const items = units.flatMap((u) => u.items)
        const ls = items.filter((p) => p.kind === 'vocab')
        const gs = items.filter((p) => p.kind === 'grammar')
        const rs = items.filter((p) => p.kind === 'reading')
        const done = ls.filter(R.isDone).length
        const open = level === lv
        const words = ls.reduce((s, p) => s + (p.kind === 'vocab' ? p.wordCount : 0), 0)
        const known = ls.reduce((s, p) => s + (p.kind === 'vocab' ? learned.get(`${lv}:${p.lesson}`) ?? 0 : 0), 0)
        const unitView = (u: Unit) => {
          const doneU = u.items.filter(R.isDone).length
          const openU = unit === u.key
          const all = doneU === u.items.length
          return (
            <div class="unit" key={u.key}>
              <button type="button" class="unit-head" aria-expanded={openU} onClick={() => setUnit(openU ? null : u.key)}>
                <span class={`unit-no ${all ? 'done' : u === nextUnit ? 'next' : ''}`}>{all ? <Check size={18} aria-label="Đã xong" /> : u.no}</span>
                <span class="grow">
                  <span class="title-s block">{u.title || `Chặng ${u.no}`}</span>
                  <span class="tiny muted">{lessonRange(u.items)} · xong {doneU}/{u.items.length} mục</span>
                </span>
                <ChevronDown size={20} class="chev" />
              </button>
              <Fold open={openU} class="path-list">{() => u.items.map((p) => <PathRow key={R.itemKey(p)} p={p} isNext={p === next} known={p.kind === 'vocab' ? learned.get(`${lv}:${p.lesson}`) ?? 0 : 0} />)}</Fold>
            </div>
          )
        }
        return (
          <section class="card level-card" key={lv}>
            <button type="button" class="level-head" aria-expanded={open} onClick={() => setLevel(open ? null : lv)}>
              <Ring value={words ? known / words : 0} color={known >= words ? 'var(--secondary)' : undefined}>
                <b class="small">{words ? Math.floor((known * 100) / words) : 0}%</b>
              </Ring>
              <div class="grow">
                <div class="level-name">{R.levelName(lv)}</div>
                <div class="small">{LEVEL_DESC[lv]}</div>
                <div class="label">
                  {known}/{words} từ · {done}/{ls.length} bài
                  {gs.length > 0 && ` · ${gs.filter(R.isDone).length}/${gs.length} ngữ pháp`}{rs.length > 0 && ` · ${rs.filter(R.isDone).length}/${rs.length} bài đọc`}
                </div>
              </div>
              <ChevronDown class="chev" />
            </button>
            <Fold open={open}>{() => <><Legend />{groupInOrder(units, (u) => u.round || u.key).map(([name, us]) => {
              if (!us[0].round) return unitView(us[0])
              const key = `${lv}-${name}`
              const all = us.flatMap((u) => u.items)
              const doneR = all.filter(R.isDone).length
              return (
                <div class="unit round" key={key}>
                  <button type="button" class="unit-head" aria-expanded={round === key} onClick={() => setRound(round === key ? null : key)}>
                    {doneR === all.length && <span class="unit-no done"><Check size={18} aria-label="Đã xong" /></span>}
                    <span class="grow">
                      <span class="title-m block">{name}</span>
                      <span class="tiny muted">{lessonRange(all)} · {us.length} chặng · xong {doneR}/{all.length} mục</span>
                    </span>
                    <ChevronDown size={20} class="chev" />
                  </button>
                  <Fold open={round === key}>{() => us.map(unitView)}</Fold>
                </div>
              )
            })}</>}</Fold>
          </section>
        )
      })}
    </main>
  )
}

/** Chú thích màu các chấm trên lộ trình. */
const Legend = () => (
  <div class="legend-row" aria-hidden="true">
    <span><i style={{ background: 'var(--primary)' }} />Từ vựng</span>
    <span><i style={{ background: 'var(--gold)' }} />Ngữ pháp</span>
    <span><i style={{ background: 'var(--plum)' }} />Bài đọc</span>
    <span><i style={{ background: 'var(--secondary)' }} />Đã xong</span>
  </div>
)

function PathRow({ p, isNext, known }: { p: R.PathItem; isNext: boolean; known: number }) {
  const done = R.isDone(p)
  const Icon = p.kind === 'vocab' ? BookOpen : p.kind === 'grammar' ? Network : FileText
  const title = p.kind === 'vocab' ? (p.title || `Bài ${p.lesson}`) : p.title
  const sub = p.kind === 'vocab' ? `Bài ${p.lesson} · ${p.wordCount} từ${!done && known > 0 ? `, đã biết ${known}` : ''}` : p.kind === 'grammar' ? 'Ngữ pháp' : 'Bài đọc'
  return (
    <button type="button" class={`path-row p-${p.kind} ${done ? 'done' : ''} ${isNext ? 'next' : ''}`} onClick={() => nav.go(R.itemRoute(p))}>
      <span class="path-dot">{done ? <Check size={18} aria-label="Đã học" /> : <Icon size={18} />}</span>
      <span class="grow">
        <span class="title-s block">{title}</span>
        <span class="tiny muted">{sub}</span>
      </span>
      {isNext && <span class="badge next">Học tiếp</span>}
    </button>
  )
}
