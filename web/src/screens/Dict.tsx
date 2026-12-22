import { useEffect, useMemo, useState } from 'preact/hooks'
import { Check, Plus, Search, X } from 'lucide-preact'
import { content } from '../data/content'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, EmptyState, Hanzi, LevelBadge, Page, PinyinText, SpeakButton, WordDetails } from '../ui/components'
import { nav } from '../ui/router'

let lastQuery = ''

export function Dict() {
  const [query, setQuery] = useState(lastQuery)
  const [results, setResults] = useState<R.SearchHit[]>(() => (lastQuery ? R.search(lastQuery) : []))

  useEffect(() => {
    lastQuery = query
    if (!query.trim()) { setResults([]); return }
    const t = setTimeout(() => setResults(R.search(query)), 200)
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
            placeholder="Chữ Hán, pinyin (nihao) hoặc tiếng Việt" aria-label="Tìm từ"
            onInput={(e) => setQuery((e.target as HTMLInputElement).value)}
          />
          {query && <button type="button" class="icon-btn sm" aria-label="Xoá" onClick={() => setQuery('')}><X size={18} /></button>}
        </div>
      </header>
      <main class="page-body flush">
        {!query.trim() ? (
          <EmptyState title="Từ điển Trung – Việt" body="Hơn 120.000 mục từ, tra được bằng chữ Hán, pinyin hoặc nghĩa tiếng Việt, gõ có dấu hay không dấu đều được. Hoạt động hoàn toàn offline." />
        ) : results.length === 0 ? (
          <EmptyState title="Không tìm thấy" body={'Thử gõ pinyin không dấu, ví dụ "xuexi" cho 学习.'} />
        ) : (
          <div class="list">
            {results.map((h) => (
              <button type="button" class="list-row" key={h.hanzi + '#' + (h.dictId ?? 0)} onClick={() => nav.go(`/word/${h.hanzi}`)}>
                <span class="word-col title-l" lang="zh-CN">{h.hanzi}</span>
                <span class="grow">
                  <span class="row gap"><PinyinText pinyin={h.pinyin} /> <LevelBadge level={h.level} /></span>
                  <span class="small muted clamp2 block">{h.meaning}</span>
                </span>
              </button>
            ))}
          </div>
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
    return { item: w ? R.wordToItem(w) : null, dict: content.dictExact(hanzi), chars: R.chars(hanzi) }
  }, [hanzi])
  const inReview = R.isInReview(R.wordKey(hanzi))
  const it = data.item

  return (
    <Page title={hanzi}>
      {it ? (
        <>
          <Card>
            <div class="row end"><LevelBadge level={it.level} /></div>
            <WordDetails item={it} />
          </Card>
          {inReview ? (
            <button type="button" class="btn outlined block" disabled><Check size={18} /> Đã có trong lịch ôn tập</button>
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
        <Card key={ch.ch} onClick={() => nav.go(`/writing/${ch.ch}`)}>
          <div class="row gap">
            <span class="display-s char-col" lang="zh-CN">{ch.ch}</span>
            <div class="grow">
              <PinyinText pinyin={ch.pinyin} />
              {ch.hanViet && <div class="hanviet left">Hán Việt: {ch.hanViet.toUpperCase()}</div>}
              <div class="small clamp2">{ch.meaningVi}</div>
            </div>
            <span class="label accent-primary">Viết ›</span>
          </div>
        </Card>
      ))}
    </Page>
  )
}
