import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import { Check, ChevronRight, Plus, Search, X } from 'lucide-preact'
import { classesOf, classLabel, WORD_CLASSES } from '../data/browse'
import { content } from '../data/content'
import { confuseData } from '../data/extras'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Chip, EmptyState, Hanzi, LevelBadge, Page, PinyinText, SpeakButton, WordDetails } from '../ui/components'
import { nav, useKept } from '../ui/router'
import { Catalog, WordRow } from './Browse'

let lastQuery = ''
/** Mỗi lần hiện thêm chừng này kết quả. */
const PAGE = 20

export function Dict() {
  const [query, setQuery] = useState(lastQuery)
  const [results, setResults] = useState<R.SearchHit[]>(() => (lastQuery ? R.search(lastQuery) : []))
  /** Đã tra xong ít nhất một lần kể từ lúc ô tìm trống: chưa tra thì đừng loé "Không tìm thấy". */
  const [searched, setSearched] = useState(!!lastQuery)
  // Lọc kết quả: cấp (0 = ngoài đề cương) và từ loại; null = tất cả. Gõ tiếp vẫn giữ, trừ khi kết quả mới không còn loại đó.
  const [st, set] = useKept('dict', () => ({ level: null as number | null, cls: null as string | null, limit: PAGE }))
  const levels = useMemo(() => {
    const m = new Map<number, number>()
    results.forEach((h) => m.set(h.level ?? 0, (m.get(h.level ?? 0) ?? 0) + 1))
    return [...m].sort((a, b) => (a[0] || 99) - (b[0] || 99))
  }, [results])
  const level = levels.some(([l]) => l === st.level) ? st.level : null
  const atLevel = level === null ? results : results.filter((h) => (h.level ?? 0) === level)
  const classes = WORD_CLASSES.map((c) => ({ ...c, n: atLevel.filter((h) => classesOf(h).includes(c.code)).length })).filter((c) => c.n)
  const cls = classes.some((c) => c.code === st.cls) ? st.cls : null
  const filtered = cls === null ? atLevel : atLevel.filter((h) => classesOf(h).includes(cls))
  const pick = (p: Partial<typeof st>) => { set({ ...p, limit: PAGE }); window.scrollTo(0, 0) }

  const first = useRef(true)
  useEffect(() => {
    lastQuery = query
    const cameBack = first.current && !!query
    first.current = false
    if (cameBack) return // quay lại màn này: giữ kết quả và số dòng đang hiện
    if (!query.trim()) { setResults([]); setSearched(false); set({ level: null, cls: null, limit: PAGE }); return }
    const t = setTimeout(() => { setResults(R.search(query)); setSearched(true); set({ limit: PAGE }) }, 200)
    return () => clearTimeout(t)
  }, [query])

  return (
    <div class="page tab-page-full">
      <header class="tab-header column">
        <h1 class="headline">Tra từ</h1>
        <div class="search">
          <Search size={20} />
          <input
            type="search" value={query} enterKeyHint="search" autoComplete="off"
            placeholder="Chữ Hán, pinyin hoặc tiếng Việt" aria-label="Tìm từ"
            onInput={(e) => setQuery((e.target as HTMLInputElement).value)}
          />
          {query && <button type="button" class="icon-btn sm" aria-label="Xoá" onClick={() => setQuery('')}><X size={18} /></button>}
        </div>
      </header>
      <main class="page-body flush">
        {!query.trim() ? (
          <Catalog />
        ) : !searched ? null : results.length === 0 ? (
          <EmptyState title="Không tìm thấy" body={'Thử gõ pinyin không dấu, ví dụ "xuexi" cho 学习.'} />
        ) : (
          <>
            {results.length > 8 && levels.length > 1 && (
              <div class="chips scroll-row pad">
                <Chip selected={level === null} onClick={() => pick({ level: null })}>Mọi cấp</Chip>
                {levels.map(([l, n]) => <Chip key={l} selected={level === l} onClick={() => pick({ level: level === l ? null : l })}>{l ? R.levelName(l) : 'Từ điển'} ({n})</Chip>)}
              </div>
            )}
            {results.length > 8 && classes.length > 1 && (
              <div class="chips scroll-row pad">
                <Chip selected={cls === null} onClick={() => pick({ cls: null })}>Mọi từ loại</Chip>
                {classes.map((c) => <Chip key={c.code} selected={cls === c.code} onClick={() => pick({ cls: cls === c.code ? null : c.code })}>{c.label} ({c.n})</Chip>)}
              </div>
            )}
            <div class="list">
              {filtered.slice(0, st.limit).map((h) => (
                <WordRow key={h.hanzi + '#' + (h.dictId ?? 0)} hanzi={h.hanzi} pinyin={h.pinyin} meaning={h.meaning} level={h.level} cls={classLabel(h.pos)} />
              ))}
            </div>
            {filtered.length > st.limit && (
              <button type="button" class="btn text block" onClick={() => set({ limit: st.limit + PAGE })}>Xem thêm (còn {filtered.length - st.limit})</button>
            )}
          </>
        )}
      </main>
    </div>
  )
}

/** Chi tiết một từ: nghĩa, ví dụ, từng chữ, thêm vào ôn tập. */
export function WordPage({ hanzi }: { hanzi: string }) {
  userVersion.value
  const data = useMemo(() => {
    const w = content.wordBySimplified(hanzi)
    return { item: w ? R.wordToItem(w) : null, pos: w?.pos ?? '', dict: content.dictExact(hanzi), chars: R.chars(hanzi) }
  }, [hanzi])
  const confusing = useMemo(() => content.confusing(hanzi), [hanzi])
  const inReview = R.isInReview(R.wordKey(hanzi))
  const it = data.item

  return (
    <Page title={hanzi}>
      {it ? (
        <>
          <Card>
            <div class="row gap"><span class="grow label muted">{classLabel(data.pos)}</span><LevelBadge level={it.level} /></div>
            <WordDetails item={it} />
          </Card>
          {confusing.map((e) => (
            <Card key={e.id} tone="tertiary" onClick={() => nav.go(`/confuse/${e.id}`)}>
              <div class="row gap">
                <div class="grow">Dễ nhầm với <span class="title-m" lang="zh-CN">{e.sub.split(' ').filter((w) => w !== hanzi).join('、')}</span><div class="small muted">{confuseData(e).tip}</div></div>
                <ChevronRight size={20} class="muted" />
              </div>
            </Card>
          ))}
          {inReview ? (
            <button type="button" key="in" class="btn outlined block fade-in" disabled><Check size={18} /> Đã có trong lịch ôn tập</button>
          ) : (
            <button type="button" class="btn filled block" onClick={() => R.addToReview(it.key)}><Plus size={18} /> Thêm vào ôn tập</button>
          )}
        </>
      ) : (
        <>
          <Card>
            <div class="column center"><Hanzi text={hanzi} /><SpeakButton text={hanzi} /></div>
          </Card>
          <button type="button" class="btn filled block" onClick={() => nav.go(`/add/${hanzi}`)}><Plus size={18} /> Thêm vào Từ của tôi</button>
        </>
      )}
      {data.dict.length > 0 && (
        <>
          <h2 class="section-title">Từ điển</h2>
          <Card>
            {data.dict.map((d, i) => (
              <div key={d.id} class={i ? 'divided' : ''}>
                <div><PinyinText pinyin={d.pinyin} class="pinyin-m" />{d.traditional !== d.simplified && <span class="small"> · phồn thể <span lang="zh-TW">{d.traditional}</span></span>}</div>
                <ul class="defs">{d.meaningVi.split('; ').map((m, j) => <li key={j}>{m}</li>)}</ul>
              </div>
            ))}
          </Card>
        </>
      )}
      {(data.chars.length > 1 || (data.chars.length === 1 && !it)) && <h2 class="section-title">Từng chữ</h2>}
      {data.chars.map((ch) => (
        <Card key={ch.ch} onClick={() => nav.go(`/char/${ch.ch}`)}>
          <div class="row gap">
            <span class="display-s char-col" lang="zh-CN">{ch.ch}</span>
            <div class="grow">
              <PinyinText pinyin={ch.pinyin} />
              {ch.hanViet && <div class="hanviet left">Hán Việt: {ch.hanViet.toUpperCase()}</div>}
              <div class="small clamp2">{ch.meaningVi}</div>
            </div>
            <ChevronRight size={20} class="muted" />
          </div>
        </Card>
      ))}
    </Page>
  )
}
