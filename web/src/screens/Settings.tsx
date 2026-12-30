import { useEffect, useRef, useState } from 'preact/hooks'
import { AudioLines, BriefcaseBusiness, GraduationCap, Info, Palette, Save, UserRound, Volume2, BookOpenText, ChartLine, CircleCheck, CircleHelp, ChevronRight, Bookmark, TriangleAlert, FileText, Tags, ListChecks, ListTree, Headphones, Shuffle, Trophy, PenLine, Shapes, Split, SearchX, Ear, MessagesSquare, Mic, Speech, NotebookPen, Settings as SettingsIcon } from 'lucide-preact'
import type { ComponentChildren } from 'preact'
import { audioPacks, refreshSavedPacks, savedPacks, savePack } from '../data/audio'
import { daysSinceBackup, importJson, saveBackup } from '../data/backup'
import { offlineReady } from '../data/offline'
import { settings, updateSettings } from '../data/settings'
import { refreshVoice, speak, ttsStatus, ttsVoiceName, zhVoiceList } from '../data/tts'
import { persistent } from '../data/user'
import { Card, Chip, Dialog, Page, Segmented, Slider, Switch, toast } from '../ui/components'
import { FoldCard, useFolds } from '../ui/groups'
import { nav } from '../ui/router'

declare const __APP_VERSION__: string

const THEMES = [{ id: 0, label: 'Theo máy' }, { id: 1, label: 'Sáng' }, { id: 2, label: 'Tối' }]

/** part: phần mở sẵn khi vào từ nơi khác (hoc, giong, dulieu). */
export function Settings({ part = '' }: { part?: string }) {
  const s = settings.value
  const fileRef = useRef<HTMLInputElement>(null)
  const [pending, setPending] = useState<string | null>(null)
  const status = ttsStatus.value
  const folds = useFolds(`settings${part}`, () => (part ? [part] : []))
  const head = (id: string) => ({ on: folds.has(id), onToggle: () => folds.toggle(id), pad: true })
  const backupDays = daysSinceBackup()
  const voiceSub = status === 'ready' ? `Sẵn sàng, tốc độ ${s.ttsRate.toFixed(1).replace('.', ',')}×` : status === 'loading' ? 'Đang tìm giọng đọc…' : status === 'missing' ? 'Chưa có giọng tiếng Trung' : 'Trình duyệt không hỗ trợ đọc văn bản'

  const onFile = async (e: Event) => {
    const input = e.target as HTMLInputElement
    const f = input.files?.[0]
    input.value = ''
    if (f) setPending(await f.text())
  }

  return (
    <Page title="Cài đặt">
      <FoldCard {...head('hoc')} title="Học tập" sub={`${s.newPerDay} từ mới mỗi ngày, mức ghi nhớ ${Math.round(s.retention * 100)}%`} mark={<span class="icon-circle"><GraduationCap /></span>}>{() => <>
        <div>Số từ mới mỗi ngày: <b>{s.newPerDay}</b></div>
        <Slider label="Số từ mới mỗi ngày" value={s.newPerDay} min={5} max={40} step={5} onInput={(v) => updateSettings({ newPerDay: v })} />
        <div>Mức ghi nhớ mong muốn: <b>{Math.round(s.retention * 100)}%</b></div>
        <Slider label="Mức ghi nhớ mong muốn" value={s.retention} min={0.8} max={0.95} step={0.05} onInput={(v) => updateSettings({ retention: Math.round(v * 100) / 100 })} />
        <p class="small muted">Cao hơn = nhớ chắc hơn nhưng phải ôn nhiều hơn. 90% là mức khuyên dùng.</p>
        <Switch label="Hiện âm Hán Việt" checked={s.showHanViet} onChange={(v) => updateSettings({ showHanViet: v })} />
        <Switch label="Tô màu pinyin theo thanh điệu" checked={s.toneColors} onChange={(v) => updateSettings({ toneColors: v })} />
        {'vibrate' in navigator && <Switch label="Rung nhẹ khi trả lời" checked={s.haptics} onChange={(v) => updateSettings({ haptics: v })} />}
      </>}</FoldCard>

      <FoldCard {...head('giong')} title="Phát âm" sub={voiceSub} mark={<span class={`icon-circle ${status === 'ready' || status === 'loading' ? '' : 'tertiary'}`}><Volume2 /></span>}>{() => <>
        <div class="row gap">
          {status === 'ready' && <><CircleCheck size={20} color="var(--ok, var(--secondary))" /> <span>Sẵn sàng · {ttsVoiceName.value}</span></>}
          {status === 'loading' && 'Đang tìm giọng đọc…'}
          {status === 'missing' && <><TriangleAlert size={20} class="accent-tone" /> <span>Chưa có giọng tiếng Trung</span></>}
          {status === 'unavailable' && <><TriangleAlert size={20} class="accent-tone" /> <span>Trình duyệt không hỗ trợ đọc văn bản</span></>}
        </div>
        <Switch label="Tự động phát âm" checked={s.autoPlayAudio} onChange={(v) => updateSettings({ autoPlayAudio: v })} />
        <div>Tốc độ đọc: <b>{s.ttsRate.toFixed(1).replace('.', ',')}×</b></div>
        <Slider label="Tốc độ đọc" value={s.ttsRate} min={0.5} max={1.3} step={0.1} onInput={(v) => updateSettings({ ttsRate: Math.round(v * 10) / 10 })} />
        {zhVoiceList.value.length > 1 && (
          <>
            <div>Giọng đọc</div>
            <div class="chips">
              <Chip selected={!s.ttsVoice} onClick={() => { updateSettings({ ttsVoice: '' }); refreshVoice() }}>Tự chọn</Chip>
              {zhVoiceList.value.map((v) => (
                <Chip key={v.name} selected={s.ttsVoice === v.name} onClick={() => { updateSettings({ ttsVoice: v.name }); refreshVoice(); speak('你好，我是你的中文老师。') }}>{v.label}</Chip>
              ))}
            </div>
          </>
        )}
        <button type="button" class="btn outlined" onClick={() => speak('你好，欢迎学习中文！')}>Nghe thử</button>
        <Switch label="Giọng người thật cho từ vựng" checked={s.humanVoice} onChange={(v) => updateSettings({ humanVoice: v })} />
        <p class="small muted">Hơn 7.000 từ có bản ghi âm của người bản ngữ. Từ chưa có bản ghi, câu và bài đọc dùng giọng máy.</p>
        {s.humanVoice && <VoicePacks />}
        <p class="small muted">
          Thiếu giọng? iPhone: Cài đặt → Trợ năng → Nội dung được đọc → Giọng nói → Tiếng Trung → tải "Tingting" (bản Nâng cao nghe tự nhiên hơn).
          Android: cài giọng Trung (Phổ thông) cho "Dịch vụ lời nói của Google".
        </p>
      </>}</FoldCard>

      <FoldCard {...head('giaodien')} title="Giao diện" sub={THEMES[s.theme].label} mark={<span class="icon-circle"><Palette /></span>}>{() => (
        <Segmented value={s.theme} options={THEMES} onChange={(v) => updateSettings({ theme: v })} />
      )}</FoldCard>

      <FoldCard {...head('dulieu')} title="Dữ liệu" sub={backupDays === null ? 'Chưa sao lưu lần nào' : backupDays === 0 ? 'Đã sao lưu hôm nay' : `Sao lưu gần nhất: ${backupDays} ngày trước`} mark={<span class="icon-circle"><Save /></span>}>{() => <>
        <div class="row gap">
          {offlineReady.value
            ? <><CircleCheck size={20} color="var(--ok, var(--secondary))" /> <span class="grow">Đã sẵn sàng dùng khi không có mạng</span></>
            : <><TriangleAlert size={20} class="accent-tone" /> <span class="grow">Chưa sẵn sàng dùng khi không có mạng. Giữ app mở thêm một lát lúc có mạng.</span></>}
        </div>
        <p class="small muted">
          Tiến độ được lưu trong trình duyệt của máy này. Hãy sao lưu thường xuyên — file sao lưu dùng chung được với app Android,
          nên có thể chuyển tiến độ qua lại giữa hai máy.
        </p>
        <p class="small">
          {(() => {
            const d = backupDays
            if (d === null) return <b>Chưa sao lưu lần nào.</b>
            const when = new Date(s.lastBackupAt).toLocaleDateString('vi-VN')
            return <>Lần sao lưu gần nhất: <b>{when}</b> ({d === 0 ? 'hôm nay' : `${d} ngày trước`}).</>
          })()}
          {' '}App sẽ nhắc trên Trang chủ nếu quá 7 ngày chưa sao lưu.
        </p>
        {!persistent.value && <p class="small error-text">Trình duyệt đang không cho lưu dữ liệu — tiến độ sẽ mất khi đóng trang.</p>}
        <div class="row gap mt8">
          <button type="button" class="btn outlined" onClick={async () => {
            const r = await saveBackup()
            if (r !== 'cancelled') toast(r === 'shared' ? 'Đã tạo file sao lưu' : 'Đã tải file sao lưu')
          }}>Sao lưu</button>
          <button type="button" class="btn outlined" onClick={() => fileRef.current?.click()}>Khôi phục</button>
          <input ref={fileRef} type="file" accept="application/json,.json,text/plain" hidden onChange={onFile} />
        </div>
      </>}</FoldCard>

      <FoldCard {...head('nguon')} title="Nguồn dữ liệu" sub="Đề cương, từ điển, câu, hình và giọng đọc" mark={<span class="icon-circle"><Info /></span>}>{() => (
      <p class="small muted">
        Đề cương HSK 2025: ofou/hsk (MIT), theo chinesetest.cn · Dữ liệu từ: complete-hsk-vocabulary (MIT) · Từ điển Trung–Việt: CVDICT (CC BY-SA 4.0) · Âm Hán Việt: Wiktionary (CC BY-SA), Unicode Unihan ·
        Hình minh hoạ: Fluent Emoji của Microsoft (MIT), ảnh chụp từ Wikimedia Commons (CC0, phạm vi công cộng) · Câu ví dụ: Tatoeba (CC BY 2.0 FR) · Nét viết: Make Me a Hanzi (Arphic Public License) · Cấu tạo chữ: Make Me a Hanzi, từ Unihan và CJKlib (LGPL) · Giọng người thật: audio-cmn của Yue Tan, Chen Wang, Nicolas Vion, Hugo Lopez (CC BY-SA 4.0) · Cấu trúc đề thi: 汉考国际 (chinesetest.cn), câu hỏi do app tự soạn · Ôn tập: thuật toán FSRS-5.
      </p>
      )}</FoldCard>
      <p class="small muted center">Phiên bản {__APP_VERSION__}</p>

      {pending !== null && (
        <Dialog
          title="Khôi phục tiến độ?" confirm="Khôi phục"
          body="Toàn bộ tiến độ hiện tại trên máy sẽ bị thay bằng dữ liệu trong file sao lưu."
          onCancel={() => setPending(null)}
          onConfirm={async () => {
            const json = pending
            setPending(null)
            try { toast(`Đã khôi phục ${await importJson(json)} thẻ`) } catch (e) { toast(`Không đọc được file: ${(e as Error).message}`) }
          }}
        />
      )}
    </Page>
  )
}

/** Tải trước các gói giọng người thật để nghe khi không có mạng. */
function VoicePacks() {
  const [busy, setBusy] = useState(false)
  useEffect(() => { void refreshSavedPacks() }, [])
  const saved = savedPacks.value
  const mb = (list: typeof audioPacks) => (list.reduce((n, p) => n + p.size, 0) / 1e6).toFixed(0)
  const rest = audioPacks.filter((p) => !saved.has(p.name))
  if (rest.length === 0) return <p class="small">Đã tải đủ giọng người thật, nghe được khi không có mạng.</p>
  return (
    <>
      <p class="small">Đã tải {saved.size}/{audioPacks.length} gói. Gói của mỗi cấp tự tải khi bạn học tới cấp đó.</p>
      <button type="button" class="btn outlined" disabled={busy} onClick={async () => {
        setBusy(true)
        let ok = true
        for (const p of rest) ok = (await savePack(p.name)) && ok
        setBusy(false)
        toast(ok ? 'Đã tải đủ giọng người thật' : 'Chưa tải hết — kiểm tra mạng rồi thử lại')
      }}>{busy ? 'Đang tải…' : `Tải hết để nghe offline (${mb(rest)} MB)`}</button>
    </>
  )
}

type Item = [icon: ComponentChildren, title: string, sub: string, to: string]
const GROUPS: { title: string; tone: string; icon: ComponentChildren; items: Item[] }[] = [
  { title: 'Của tôi', tone: 'tertiary', icon: <UserRound />, items: [
    [<ChartLine />, 'Thống kê', 'Chuỗi ngày học, số từ đã thuộc, huy hiệu', '/stats'],
    [<TriangleAlert />, 'Từ hay quên', 'Ôn riêng hoặc tạm ẩn từ đã quên nhiều lần', '/leeches'],
    [<Bookmark />, 'Từ của tôi', 'Từ bạn tự thêm khi gặp ngoài đời', '/mywords'],
  ] },
  { title: 'Từ và chữ', tone: '', icon: <BookOpenText />, items: [
    [<Tags />, 'Từ vựng theo chủ đề', 'Ăn uống, công việc, cảm xúc… của mọi cấp', '/topics'],
    [<ListChecks />, 'Trắc nghiệm', 'Mọi từ của từng cấp chia thành bài 10 từ, nhớ điểm', '/quiz'],
    [<Shapes />, 'Bộ thủ', '214 bộ, chữ cùng bộ và bài luyện', '/radicals'],
    [<Split />, 'Từ dễ nhầm', '以为 hay 认为? 200 nhóm từ gần nghĩa', '/confuse'],
    [<PenLine />, 'Luyện viết chữ', 'Xem thứ tự nét và viết theo', '/writing/'],
    [<BookOpenText />, 'Ngữ pháp', 'Mục lục theo cấp HSK, từng chặng một', '/grammar'],
    [<Mic />, 'Nhập môn Pinyin', 'Thanh điệu, thanh mẫu, vận mẫu, luyện nghe', '/pinyin'],
  ] },
  { title: 'Đọc và viết câu', tone: 'secondary', icon: <NotebookPen />, items: [
    [<FileText />, 'Bài đọc', '341 bài theo cấp HSK và thể loại, có câu hỏi', '/readings'],
    [<Shuffle />, 'Luyện câu', 'Theo cấp HSK, chủ đề: sắp xếp, điền từ, nghe, đọc', '/sentences'],
    [<ListTree />, 'Bài tập ngữ pháp', 'Điền từ, sắp xếp, đọc, nghe theo từng chặng', '/grammar-practice'],
    [<SearchX />, 'Tìm chỗ sai', '314 câu mắc lỗi thường gặp, kèm lý do', '/mistakes'],
    [<NotebookPen />, 'Viết câu', 'Theo cấp HSK, chủ đề: ghép gợi ý, dịch, đặt câu', '/sentencewriting'],
  ] },
  { title: 'Nghe và nói', tone: 'secondary', icon: <Headphones />, items: [
    [<Headphones />, 'Nghe đoạn văn', '341 bài nghe theo cấp HSK và thể loại, có câu hỏi', '/listen'],
    [<Ear />, 'Nghe chép', 'Theo cấp HSK, chủ đề: nghe rồi viết lại câu', '/dictation'],
    [<BriefcaseBusiness />, 'Tiếng Trung đi làm', '30 hội thoại, 302 từ: nhận ca, báo lỗi máy, giục hàng', '/work'],
    [<MessagesSquare />, 'Tình huống giao tiếp', '94 hội thoại HSK 1 đến 7–9, app nghe và đáp lại', '/situations'],
    [<Speech />, 'Luyện nói', 'Theo cấp HSK, chủ đề: đọc to, máy chấm từng chữ', '/speaking'],
    [<AudioLines />, 'Luyện thanh điệu', 'Đo cao độ giọng bạn, thấy ngay sai thanh nào', '/tones'],
  ] },
  { title: 'Thi thử', tone: 'plum', icon: <Trophy />, items: [
    [<Trophy />, 'Thi thử HSK', 'Đề theo cấu trúc HSK mới, tính giờ, chấm điểm', '/exam'],
    [<Mic />, 'Thi nói', '12 đề HSK 3–6: tính giờ, ghi âm, tự chấm', '/speak-exam'],
  ] },
]
const LAST: Item[] = [
  [<SettingsIcon />, 'Cài đặt', 'Giọng đọc, sao lưu, giao diện', '/settings'],
  [<CircleHelp />, 'Hướng dẫn sử dụng', 'Học mỗi ngày thế nào, nên luyện mục nào', '/guide'],
]

const ItemRow = ({ item: [icon, title, sub, to], tone }: { item: Item; tone: string }) => (
  <button type="button" class="list-row" onClick={() => nav.go(to)}>
    <span class={`icon-circle ${tone}`}>{icon}</span>
    <span class="grow"><span class="title-m block">{title}</span><span class="small muted block">{sub}</span></span>
    <ChevronRight size={20} class="muted" aria-hidden="true" />
  </button>
)

/** Mỗi nhóm một dòng, bấm thì xổ ra; nhóm hay dùng mở sẵn cho lần sau. */
export function More() {
  const folds = useFolds('more', () => [], true)
  return (
    <main class="page-body tab-page">
      <h1 class="headline">Thêm</h1>
      {GROUPS.map((g) => (
        <FoldCard key={g.title} title={g.title} sub={g.items.map((x) => x[1]).join(', ')} mark={<span class={`icon-circle ${g.tone}`}>{g.icon}</span>} on={folds.has(g.title)} onToggle={() => folds.toggle(g.title)}>
          {() => <div class="fold-list">{g.items.map((x) => <ItemRow key={x[3]} item={x} tone={g.tone} />)}</div>}
        </FoldCard>
      ))}
      <Card class="word-group">{LAST.map((x) => <ItemRow key={x[3]} item={x} tone="" />)}</Card>
    </main>
  )
}
