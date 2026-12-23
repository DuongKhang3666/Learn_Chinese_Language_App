import { useEffect, useState } from 'preact/hooks'
import { Plus, Trash2 } from 'lucide-preact'
import * as R from '../data/repo'
import { customs, userVersion, type CustomWord } from '../data/user'
import { Card, Dialog, EmptyState, LevelBadge, Page, PinyinText, SpeakButton, TextField, toast } from '../ui/components'
import { Fold, reducedMotion } from '../ui/motion'
import { nav } from '../ui/router'

export function MyWords() {
  userVersion.value
  const words = [...customs.values()].sort((a, b) => b.createdAt - a.createdAt)
  const [toDelete, setToDelete] = useState<CustomWord | null>(null)
  // Dòng bị xoá thu lại rồi mới gỡ, các dòng dưới dồn lên êm.
  const [leaving, setLeaving] = useState<number | null>(null)
  const remove = (id: number) => {
    setLeaving(id)
    setTimeout(() => { R.deleteCustom(id); setLeaving(null) }, reducedMotion() ? 0 : 200)
  }
  return (
    <Page title="Từ của tôi" footer={<button type="button" class="btn filled block" onClick={() => nav.go('/add/')}><Plus size={18} /> Thêm từ</button>}>
      {words.length === 0 && (
        <EmptyState title="Chưa có từ nào" body="Gặp từ mới khi xem phim, đọc truyện hay đi du lịch? Thêm vào đây, app sẽ đưa vào lịch ôn tập cho bạn." />
      )}
      <div class="list">
        {words.map((w) => (
          <div class={`fold ${leaving === w.id ? 'closing' : ''}`} key={w.id}><div>
          <div class="list-row">
            <span class="word-col title-l" lang="zh-CN">{w.simplified}</span>
            <span class="grow">
              <PinyinText pinyin={w.pinyin} />
              <span class="small block clamp2">{w.meaning}</span>
              {w.note && <span class="tiny muted block">{w.note}</span>}
            </span>
            <SpeakButton text={w.simplified} small />
            <button type="button" class="icon-btn" aria-label={`Xoá ${w.simplified}`} onClick={() => setToDelete(w)}><Trash2 size={20} /></button>
          </div>
          </div></div>
        ))}
      </div>
      {toDelete && (
        <Dialog
          title={`Xoá "${toDelete.simplified}"?`} body="Từ này và lịch ôn của nó sẽ bị xoá." confirm="Xoá"
          onCancel={() => setToDelete(null)}
          onConfirm={() => { remove(toDelete.id); setToDelete(null) }}
        />
      )}
    </Page>
  )
}

export function AddWord({ initial }: { initial: string }) {
  const [hanzi, setHanzi] = useState(initial)
  const [pinyin, setPinyin] = useState('')
  const [meaning, setMeaning] = useState('')
  const [note, setNote] = useState('')
  const [review, setReview] = useState(true)
  const [suggestion, setSuggestion] = useState<R.SearchHit | null>(null)
  const [suggestions, setSuggestions] = useState<R.SearchHit[]>([])

  useEffect(() => {
    const t = setTimeout(() => {
      const s = R.suggest(hanzi)
      setSuggestion(s)
      setSuggestions(hanzi.trim() ? R.search(hanzi).slice(0, 5) : [])
      if (s) {
        setPinyin((p) => p || s.pinyin)
        setMeaning((m) => m || s.meaning)
      }
    }, 300)
    return () => clearTimeout(t)
  }, [hanzi])

  const val = (f: (v: string) => void) => (e: Event) => f((e.target as HTMLInputElement).value)
  const hit = suggestion

  return (
    <Page title="Thêm từ mới">
      <p class="muted">Nhập chữ Hán (bàn phím viết tay hoặc pinyin của điện thoại). App tự điền pinyin và nghĩa từ từ điển — bạn có thể sửa lại.</p>
      <TextField label="Chữ Hán / pinyin / nghĩa *" value={hanzi} onInput={val(setHanzi)} lang="zh-CN" />
      <Fold open={suggestions.length > 0 && suggestion?.hanzi !== hanzi.trim()}>{() => (
        <Card>
          <div class="label">Có phải bạn muốn tìm?</div>
          <div class="list">
            {suggestions.map((s) => (
              <button type="button" class="list-row" key={s.hanzi} onClick={() => { setHanzi(s.hanzi); setPinyin(s.pinyin); setMeaning(s.meaning) }}>
                <span class="word-col title-l" lang="zh-CN">{s.hanzi}</span>
                <span class="grow"><PinyinText pinyin={s.pinyin} /><span class="small block ellipsis">{s.meaning}</span></span>
                <LevelBadge level={s.level} />
              </button>
            ))}
          </div>
        </Card>
      )}</Fold>
      <TextField label="Pinyin" value={pinyin} onInput={val(setPinyin)} />
      <TextField label="Nghĩa *" value={meaning} onInput={val(setMeaning)} multiline />
      <TextField label="Ghi chú (gặp ở đâu, câu ví dụ…)" value={note} onInput={val(setNote)} multiline />
      <label class="check-row"><input type="checkbox" checked={review} onChange={(e) => setReview((e.target as HTMLInputElement).checked)} /> Thêm vào lịch ôn tập</label>
      {hit?.level != null && hit.hanzi === hanzi.trim() && (
        <>
          <p class="small accent">Từ này có trong giáo trình {R.levelName(hit.level)} — bạn có thể thêm thẳng vào ôn tập (kèm ví dụ, nét viết).</p>
          <button type="button" class="btn tonal block" onClick={() => { R.addToReview(R.wordKey(hit.hanzi)); toast('Đã thêm vào ôn tập'); nav.back() }}>Thêm từ giáo trình vào ôn tập</button>
        </>
      )}
      <button
        type="button" class="btn filled block lg" disabled={!hanzi.trim() || !meaning.trim()}
        onClick={() => { R.addCustom(hanzi, pinyin, meaning, note, review); toast('Đã lưu vào Từ của tôi'); nav.back() }}
      >Lưu vào Từ của tôi</button>
    </Page>
  )
}
