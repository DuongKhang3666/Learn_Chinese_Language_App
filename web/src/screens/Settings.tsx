import { useRef, useState } from 'preact/hooks'
import { ChartLine, Bookmark, TriangleAlert, FileText, ListChecks, Shuffle, Trophy, PenLine, Mic, Speech, NotebookPen, Settings as SettingsIcon } from 'lucide-preact'
import type { ComponentChildren } from 'preact'
import { daysSinceBackup, importJson, saveBackup } from '../data/backup'
import { settings, updateSettings } from '../data/settings'
import { refreshVoice, speak, ttsStatus, ttsVoiceName, zhVoiceList } from '../data/tts'
import { persistent } from '../data/user'
import { Card, Chip, Dialog, Page, Segmented, Slider, Switch, toast } from '../ui/components'
import { nav } from '../ui/router'

declare const __APP_VERSION__: string

export function Settings() {
  const s = settings.value
  const fileRef = useRef<HTMLInputElement>(null)
  const [pending, setPending] = useState<string | null>(null)
  const status = ttsStatus.value

  const onFile = async (e: Event) => {
    const input = e.target as HTMLInputElement
    const f = input.files?.[0]
    input.value = ''
    if (f) setPending(await f.text())
  }

  return (
    <Page title="Cài đặt">
      <h2 class="section-title">Học tập</h2>
      <Card>
        <div>Số từ mới mỗi ngày: <b>{s.newPerDay}</b></div>
        <Slider label="Số từ mới mỗi ngày" value={s.newPerDay} min={5} max={40} step={5} onInput={(v) => updateSettings({ newPerDay: v })} />
        <div>Mức ghi nhớ mong muốn: <b>{Math.round(s.retention * 100)}%</b></div>
        <Slider label="Mức ghi nhớ mong muốn" value={s.retention} min={0.8} max={0.95} step={0.05} onInput={(v) => updateSettings({ retention: Math.round(v * 100) / 100 })} />
        <p class="small muted">Cao hơn = nhớ chắc hơn nhưng phải ôn nhiều hơn. 90% là mức khuyên dùng.</p>
        <Switch label="Hiện âm Hán Việt" checked={s.showHanViet} onChange={(v) => updateSettings({ showHanViet: v })} />
        <Switch label="Tô màu pinyin theo thanh điệu" checked={s.toneColors} onChange={(v) => updateSettings({ toneColors: v })} />
      </Card>

      <h2 class="section-title">Phát âm</h2>
      <Card>
        <div>
          {status === 'ready' && `✅ Sẵn sàng · ${ttsVoiceName.value}`}
          {status === 'loading' && 'Đang tìm giọng đọc…'}
          {status === 'missing' && '⚠️ Chưa có giọng tiếng Trung'}
          {status === 'unavailable' && '⚠️ Trình duyệt không hỗ trợ đọc văn bản'}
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
        <p class="small muted">
          Thiếu giọng? iPhone: Cài đặt → Trợ năng → Nội dung được đọc → Giọng nói → Tiếng Trung → tải "Tingting" (bản Nâng cao nghe tự nhiên hơn).
          Android: cài giọng Trung (Phổ thông) cho "Dịch vụ lời nói của Google".
        </p>
      </Card>

      <h2 class="section-title">Giao diện</h2>
      <Card>
        <Segmented value={s.theme} options={[{ id: 0, label: 'Theo máy' }, { id: 1, label: 'Sáng' }, { id: 2, label: 'Tối' }]} onChange={(v) => updateSettings({ theme: v })} />
      </Card>

      <h2 class="section-title">Dữ liệu</h2>
      <Card>
        <p class="small muted">
          Tiến độ được lưu trong trình duyệt của máy này. Hãy sao lưu thường xuyên — file sao lưu dùng chung được với app Android,
          nên có thể chuyển tiến độ qua lại giữa hai máy.
        </p>
        <p class="small">
          {(() => {
            const d = daysSinceBackup()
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
      </Card>

      <h2 class="section-title">Nguồn dữ liệu</h2>
      <p class="small muted">
        Từ vựng HSK 3.0: complete-hsk-vocabulary (MIT) · Từ điển Trung–Việt: CVDICT (CC BY-SA 4.0) · Âm Hán Việt: Wiktionary (CC BY-SA), Unicode Unihan ·
        Câu ví dụ: Tatoeba (CC BY 2.0 FR) · Nét viết: Make Me a Hanzi (Arphic Public License) · Ôn tập: thuật toán FSRS-5.
      </p>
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

function Entry({ icon, title, subtitle, to }: { icon: ComponentChildren; title: string; subtitle: string; to: string }) {
  return (
    <Card onClick={() => nav.go(to)}>
      <div class="row gap">
        <span class="accent-primary">{icon}</span>
        <div class="grow">
          <div class="title-m">{title}</div>
          <div class="small muted">{subtitle}</div>
        </div>
      </div>
    </Card>
  )
}

export function More() {
  return (
    <main class="page-body tab-page">
      <h1 class="headline">Thêm</h1>
      <Entry icon={<ChartLine />} title="Thống kê" subtitle="Chuỗi ngày học, số từ đã thuộc, dự báo ôn tập" to="/stats" />
      <Entry icon={<TriangleAlert />} title="Từ hay quên" subtitle="Từ đã quên nhiều lần: ôn riêng hoặc tạm ẩn" to="/leeches" />
      <Entry icon={<Bookmark />} title="Từ của tôi" subtitle="Những từ bạn tự thêm khi gặp ngoài đời" to="/mywords" />
      <Entry icon={<FileText />} title="Bài đọc" subtitle="Đoạn văn, hội thoại ngắn theo cấp HSK, có câu hỏi đọc hiểu" to="/readings" />
      <Entry icon={<Shuffle />} title="Luyện câu" subtitle="Sắp xếp câu, điền từ, nghe hiểu, đọc hiểu" to="/sentences" />
      <Entry icon={<Trophy />} title="Thi thử HSK" subtitle="Đề Nghe – Đọc – Viết có tính giờ, chấm điểm như thi thật" to="/exam" />
      <Entry icon={<Speech />} title="Luyện nói" subtitle="Đọc to câu mẫu, máy nhận giọng và chấm từng chữ" to="/speaking" />
      <Entry icon={<NotebookPen />} title="Viết câu" subtitle="Dịch Việt → Trung và đặt câu với từ, có chấm điểm" to="/sentencewriting" />
      <Entry icon={<ListChecks />} title="Trắc nghiệm" subtitle="Ôn nhanh bằng câu hỏi nhiều lựa chọn" to="/quiz" />
      <Entry icon={<PenLine />} title="Luyện viết chữ" subtitle="Xem thứ tự nét và tự viết theo" to="/writing/" />
      <Entry icon={<Mic />} title="Nhập môn Pinyin" subtitle="Thanh điệu, thanh mẫu, vận mẫu, luyện nghe" to="/pinyin" />
      <Entry icon={<SettingsIcon />} title="Cài đặt" subtitle="Giọng đọc, sao lưu, giao diện" to="/settings" />
    </main>
  )
}
