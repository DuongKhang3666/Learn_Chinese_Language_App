import { useMemo } from 'preact/hooks'
import { Check, ChevronRight, Lightbulb, PenLine } from 'lucide-preact'
import { content, type CharBrief, type Radical } from '../data/content'
import { COMMON_RADICAL, forms, formsLabel, KIND_LABEL, parseParts, radicalQuestions, ROLE_LABEL, type RQuestion } from '../data/radicals'
import * as R from '../data/repo'
import { evenRanges } from '../data/folds'
import { flags, setFlag, userVersion } from '../data/user'
import { Card, EmptyState, LevelBadge, Page, PinyinText, Segmented, SpeakButton, Zi } from '../ui/components'
import { FoldCard, useFolds } from '../ui/groups'
import { LevelChips, useLevel } from '../ui/level'
import { Fold, Swap } from '../ui/motion'
import { nav, useKept } from '../ui/router'
import { WordRow } from './Browse'
import { Drill, Options } from './Drill'

// Port 1:1 từ Android: ui/dict/CharScreens.kt

const upper = (s: string) => s.toUpperCase()

// ====================================================================== một chữ

export function CharPage({ ch }: { ch: string }) {
  const d = useMemo(() => {
    const c = content.charInfo(ch)
    if (!c) return null
    const parts = parseParts(c.parts)
    const sound = parts.find((p) => p.r === 'p')
    return {
      c, parts, sound,
      radical: R.radicals().find((r) => r.no === c.radical),
      family: sound ? content.charsOfSound(sound.c).filter((x) => x.ch !== ch) : [],
      words: content.wordsWith(ch, 8),
      strokes: (c.strokes.match(/"M /g) ?? []).length,
    }
  }, [ch])
  if (!d) return <Page title={ch}><EmptyState title="Chưa có dữ liệu" body="Chữ này nằm ngoài đề cương HSK nên app chưa có phần cấu tạo." /></Page>
  const { c, parts, radical } = d
  const kind = KIND_LABEL[c.kind]
  return (
    <Page title={`Chữ ${ch}`} footer={c.strokes && <button type="button" class="btn filled block lg" onClick={() => nav.go(`/writing/${ch}`)}><PenLine size={18} /> Luyện viết</button>}>
      <Card>
        <div class="row gap char-head">
          <Zi ch={ch} />
          <div class="grow">
            <div class="row gap"><PinyinText pinyin={c.pinyin} class="pinyin-l" /><SpeakButton text={ch} small /></div>
            {c.hanViet && <div class="hanviet left">Hán Việt: {upper(c.hanViet)}</div>}
            <div>{c.meaningVi}</div>
            <div class="small muted">{d.strokes > 0 && `${d.strokes} nét `}<LevelBadge level={c.level} /></div>
          </div>
        </div>
      </Card>
      {(parts.length > 0 || kind) && (
        <Card>
          <div class="title-m">Cấu tạo</div>
          {kind && <div class="small"><b>{kind[0]}.</b> <span class="muted">{kind[1]}</span></div>}
          {parts.map((p, i) => (
            <button type="button" key={i} class={`part-row ${p.r}`} onClick={() => openPart(p.c)}>
              <Zi ch={p.c} />
              <span class="grow">
                <span class="label block">{ROLE_LABEL[p.r]}</span>
                {p.r === 'p' && p.py ? <span class="block"><PinyinText pinyin={p.py} />{p.m && <span class="small muted"> · {p.m}</span>}</span> : <span class="block">{p.m || <PinyinText pinyin={p.py} />}</span>}
                {p.hv && <span class="hanviet left block">{upper(p.hv)}</span>}
              </span>
              <ChevronRight size={18} class="muted" />
            </button>
          ))}
        </Card>
      )}
      {c.tip && <Card tone="tertiary"><div class="row gap align-top"><Lightbulb size={20} /><div class="grow"><b>Cách nhớ:</b> {c.tip}</div></div></Card>}
      {radical && (
        <Card onClick={() => nav.go(`/radicals/${radical.no}`)}>
          <div class="row gap">
            <span class="display-s char-col" lang="zh-CN">{radical.ch}</span>
            <div class="grow">
              <div class="label">Bộ thủ {forms(radical).length > 1 && <>(còn viết <span lang="zh-CN">{forms(radical).slice(1).join(' ')}</span>)</>}</div>
              <div class="title-m">Bộ {radical.hanViet}</div>
              <div class="small muted">{radical.meaningVi}</div>
            </div>
            <ChevronRight size={20} class="muted" />
          </div>
        </Card>
      )}
      {d.family.length > 0 && d.sound && (
        <Card>
          <div class="title-m">Cùng phần gợi âm <span lang="zh-CN">{d.sound.c}</span></div>
          <div class="small muted">Các chữ này thường đọc na ná nhau.</div>
          <CharGrid chars={d.family.slice(0, 18)} />
        </Card>
      )}
      {d.words.length > 0 && (
        <Card class="word-group">
          <div class="title-m pad">Từ có chữ <span lang="zh-CN">{ch}</span></div>
          {d.words.map((w) => <WordRow key={w.id} hanzi={w.simplified} pinyin={w.pinyin} meaning={w.meaningVi} level={w.level} learned={R.isLearned(R.wordKey(w.simplified))} />)}
        </Card>
      )}
    </Page>
  )
}

/** Phần là chữ có trong đề cương thì mở trang chữ, không thì mở trang bộ thủ. */
function openPart(c: string) {
  const r = R.radicals().find((x) => forms(x).includes(c) || x.variants.split(' ').includes(c))
  if (r) nav.go(`/radicals/${r.no}`)
  else if (content.charInfo(c)) nav.go(`/char/${c}`)
  else nav.go(`/word/${c}`)
}

function CharGrid({ chars }: { chars: CharBrief[] }) {
  return (
    <div class="char-grid wide">
      {chars.map((c) => (
        <button type="button" key={c.ch} class="char-tile named" onClick={() => nav.go(`/char/${c.ch}`)}>
          <span class="char-big" lang="zh-CN">{c.ch}</span>
          <PinyinText pinyin={c.pinyin} class="tiny" />
          <span class="tiny muted ellipsis">{c.hanViet.split(',')[0]}</span>
        </button>
      ))}
    </div>
  )
}

// ====================================================================== 214 bộ thủ

export const radicalFlag = (no: number) => `bt:${no}`

export function Radicals() {
  userVersion.value
  const [st, set] = useKept('radicals', () => ({ mode: 'level' as 'level' | 'common' | 'strokes' }))
  const [level, setLevel] = useLevel()
  const all = R.radicals()
  const n = useMemo(() => new Map(content.radicalCounts().map((r) => [r.radical, r.n])), [])
  const common = useMemo(() => all.filter((r) => (n.get(r.no) ?? 0) >= COMMON_RADICAL).sort((a, b) => n.get(b.no)! - n.get(a.no)!), [])
  const ofLevel = useMemo(() => { const m = R.radicalsAt(level); return all.filter((r) => m.has(r.no)).sort((a, b) => m.get(b.no)! - m.get(a.no)!) }, [level])
  const chunk = (rs: Radical[]): [string, Radical[]][] => evenRanges(rs.length, 16).map(([a, b]) => [`Bộ ${a + 1}–${b}`, rs.slice(a, b)])
  const groups = st.mode === 'level' ? chunk(ofLevel) : st.mode === 'common' ? chunk(common)
    : [...new Set(all.map((r) => r.strokes))].map((s): [string, Radical[]] => [`${s} nét`, all.filter((r) => r.strokes === s)])
  const got = (r: Radical) => flags.has(radicalFlag(r.no))
  // Mở sẵn nhóm có bộ chưa nhớ đầu tiên.
  const folds = useFolds(`radicals${st.mode}${st.mode === 'level' ? level : ''}`, () => [(groups.find(([, rs]) => !rs.every(got)) ?? groups[0])[0]])
  const known = all.filter((r) => flags.has(radicalFlag(r.no))).length
  return (
    <Page title="Bộ thủ" footer={<button type="button" class="btn filled block lg" onClick={() => nav.go(`/radical-quiz/${st.mode === 'level' ? `l${level}` : st.mode}`)}>Luyện 10 câu{st.mode === 'level' ? ` ${R.levelName(level)}` : ''}</button>}>
      <p class="muted">Bộ thủ là phần cho biết chữ nói về việc gì. Nhớ các bộ hay gặp thì đoán được nghĩa của nhiều chữ mới.</p>
      <Segmented value={st.mode} options={[{ id: 'level', label: 'Theo cấp' }, { id: 'common', label: 'Hay gặp' }, { id: 'strokes', label: 'Đủ 214 bộ' }]} onChange={(mode) => set({ mode })} />
      <Fold open={st.mode === 'level'}>{() => <LevelChips value={level} onChange={setLevel} />}</Fold>
      {known > 0 && <div class="small muted">Đã trả lời đúng {known}/214 bộ.</div>}
      {st.mode !== 'strokes' && <div class="small muted">{st.mode === 'level' ? `${ofLevel.length} bộ có trong chữ ${R.levelName(level)}` : `${common.length} bộ có nhiều chữ nhất`}, bộ nhiều chữ đứng trước.</div>}
      <Swap on={['level', 'common', 'strokes'].indexOf(st.mode) * 10 + (st.mode === 'level' ? level : 0)}>{groups.map(([name, rs]) => (
        <FoldCard key={name} pad title={name} done={rs.every(got)} on={folds.has(name)} onToggle={() => folds.toggle(name)}
          sub={<>{rs.some(got) && `Đã nhớ ${rs.filter(got).length}/${rs.length}: `}<span lang="zh-CN">{rs.slice(0, 10).map((r) => r.ch).join(' ')}{rs.length > 10 && ' …'}</span></>}>{() => (
          <div class="char-grid radicals">
            {rs.map((r) => (
              <button type="button" key={r.no} class={`char-tile named ${flags.has(radicalFlag(r.no)) ? 'done' : ''}`} onClick={() => nav.go(`/radicals/${r.no}`)}
                aria-label={`Bộ ${r.hanViet}, ${r.meaningVi}${flags.has(radicalFlag(r.no)) ? ', đã nhớ' : ''}`}>
                {flags.has(radicalFlag(r.no)) && <Check size={14} class="tile-check" />}
                <span class="char-big" lang="zh-CN">{forms(r).slice(0, 2).join(' ')}</span>
                <b class="small ellipsis">{r.hanViet}</b>
                <span class="tiny muted ellipsis">{r.meaningVi.split(/[;,(]/)[0]}</span>
              </button>
            ))}
          </div>
        )}</FoldCard>
      ))}</Swap>
    </Page>
  )
}

export function RadicalPage({ no }: { no: number }) {
  const r = R.radicals().find((x) => x.no === no)
  const groups = useMemo(() => {
    const m = new Map<number, CharBrief[]>()
    content.charsOfRadical(no).forEach((c) => m.set(c.level, [...(m.get(c.level) ?? []), c]))
    return [...m]
  }, [no])
  const folds = useFolds(`radical${no}`, () => (groups.length ? [String(groups[0][0])] : []))
  if (!r) return <Page title="Bộ thủ"><EmptyState title="Không có bộ này" body="Số bộ thủ từ 1 đến 214." /></Page>
  return (
    <Page title={`Bộ ${r.hanViet}`}>
      <Card>
        <div class="row center gap wrap-row radical-forms">{forms(r).map((f) => <Zi key={f} ch={f} />)}</div>
        <div class="center title-l">Bộ {r.hanViet}</div>
        <div class="row center gap"><PinyinText pinyin={r.pinyin} class="pinyin-m" /><SpeakButton text={r.ch} small /></div>
        <div class="center">{r.meaningVi}</div>
        <div class="center small muted">Bộ số {r.no}, {r.strokes} nét{forms(r).length > 1 && `. Dạng khác: ${forms(r).slice(1).join(', ')}`}</div>
      </Card>
      {r.tip && <Card tone="tertiary"><div class="row gap align-top"><Lightbulb size={20} /><div class="grow">{r.tip}.</div></div></Card>}
      {groups.length === 0 && <EmptyState title="Chưa có chữ nào" body="Đề cương HSK không có chữ nào thuộc bộ này." />}
      {groups.map(([level, cs]) => (
        <FoldCard key={level} pad title={level ? R.levelName(level) : 'Ngoài đề cương'} on={folds.has(String(level))} onToggle={() => folds.toggle(String(level))}
          sub={<>{cs.length} chữ: <span lang="zh-CN">{cs.slice(0, 10).map((c) => c.ch).join(' ')}{cs.length > 10 && ' …'}</span></>}>{() => <CharGrid chars={cs} />}</FoldCard>
      ))}
    </Page>
  )
}

// ====================================================================== luyện bộ thủ

const QUIZ_SIZE = 10

/** mode: common = bộ hay gặp, strokes = đủ 214 bộ, l3 = bộ có trong chữ HSK 3. */
export function RadicalQuiz({ mode }: { mode: string }) {
  const make = (): RQuestion[] => {
    const all = R.radicals()
    const n = new Map(content.radicalCounts().map((r) => [r.radical, r.n]))
    const at = /^l\d$/.test(mode) ? R.radicalsAt(Number(mode[1])) : null
    const pool = all.filter((r) => (at ? at.has(r.no) : (n.get(r.no) ?? 0) >= (mode === 'common' ? COMMON_RADICAL : 1)))
    // Bộ chưa trả lời đúng lần nào được hỏi trước.
    const targets = R.shuffle(pool).sort((a, b) => Number(flags.has(radicalFlag(a.no))) - Number(flags.has(radicalFlag(b.no)))).slice(0, QUIZ_SIZE)
    const chars = new Map(targets.map((r) => [r.no, content.charsOfRadical(r.no).filter((c) => c.level > 0 && c.ch !== r.ch).slice(0, 12).map((c) => c.ch)]))
    return radicalQuestions(targets, pool, chars, R.shuffle)
  }
  return (
    <Drill<RQuestion>
      store={`radicalQuiz${mode}`} title="Luyện bộ thủ" make={make}
      onAnswer={(q, ok) => { if (ok) setFlag(radicalFlag(q.radical.no)) }}
      view={(q, chosen, answer) => (
        <>
          <Card class="q-prompt">
            {q.kind === 'GLYPH'
              ? <><div class="label">Đâu là bộ này?</div><div class="headline">Bộ {q.radical.hanViet}</div><div class="center">{q.radical.meaningVi}</div></>
              : <><div class="label">{q.kind === 'MEANING' ? 'Bộ này nghĩa là gì?' : 'Chữ này thuộc bộ nào?'}</div><div class="hanzi-face n1"><Zi ch={q.prompt} /></div></>}
          </Card>
          <Options
            wide={q.kind !== 'MEANING'} answer={q.answer} chosen={chosen} onPick={(i) => answer(i, i === q.answer)}
            items={q.options.map((o) => (q.kind === 'MEANING'
              ? <span><b>{o.hanViet}</b>: {o.meaningVi}</span>
              : <span class="opt-hanzi"><span class="title-l" lang="zh-CN">{formsLabel(o)}</span>{chosen >= 0 && <span class="tiny">{o.hanViet}</span>}</span>))}
          />
        </>
      )}
      explain={(q) => <><span lang="zh-CN">{formsLabel(q.radical)}</span> bộ {q.radical.hanViet}: {q.radical.meaningVi}{q.kind === 'IN_CHAR' && <>, có trong chữ <span lang="zh-CN">{q.prompt}</span></>}</>}
      review={(q) => <><span class="title-l" lang="zh-CN">{formsLabel(q.radical)}</span> bộ {q.radical.hanViet}: {q.radical.meaningVi}</>}
    />
  )
}
