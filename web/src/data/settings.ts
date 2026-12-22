import { effect, signal } from '@preact/signals'

export type ReviewMode = 'ZH_TO_VI' | 'VI_TO_ZH' | 'LISTEN' | 'MIXED'
export const REVIEW_MODES: { id: ReviewMode; label: string }[] = [
  { id: 'ZH_TO_VI', label: 'Chữ Hán → Nghĩa' },
  { id: 'VI_TO_ZH', label: 'Nghĩa → Chữ Hán' },
  { id: 'LISTEN', label: 'Nghe → Nghĩa' },
  { id: 'MIXED', label: 'Trộn cả ba chiều' },
]

export interface AppSettings {
  newPerDay: number
  ttsRate: number
  /** Tên giọng đọc đã chọn; rỗng = tự chọn. */
  ttsVoice: string
  /** 0 = theo hệ thống, 1 = sáng, 2 = tối. */
  theme: number
  autoPlayAudio: boolean
  /** Từ vựng dùng bản ghi âm người thật (nếu có), không thì giọng máy. */
  humanVoice: boolean
  showHanViet: boolean
  toneColors: boolean
  reviewMode: ReviewMode
  retention: number
  /** Ôn tập: gõ pinyin trước khi xem đáp án. */
  typePinyin: boolean
  /** Rung nhẹ khi trả lời đúng/sai và khi xong bài. */
  haptics: boolean
  onboarded: boolean
  installHintDismissed: boolean
  /** Lần sao lưu gần nhất (ms), 0 = chưa sao lưu lần nào. */
  lastBackupAt: number
  /** Bấm "Để sau" ở lời nhắc sao lưu: ẩn đến thời điểm này. */
  backupSnoozeUntil: number
}

const DEFAULTS: AppSettings = {
  newPerDay: 10,
  ttsRate: 0.9,
  ttsVoice: '',
  theme: 0,
  autoPlayAudio: true,
  humanVoice: true,
  showHanViet: true,
  toneColors: true,
  reviewMode: 'ZH_TO_VI',
  retention: 0.9,
  typePinyin: false,
  haptics: true,
  onboarded: false,
  installHintDismissed: false,
  lastBackupAt: 0,
  backupSnoozeUntil: 0,
}

const KEY = 'hoctiengtrung-settings'

function load(): AppSettings {
  try {
    const raw = localStorage.getItem(KEY)
    if (raw) return { ...DEFAULTS, ...JSON.parse(raw) }
  } catch { /* bộ nhớ trình duyệt bị chặn */ }
  return { ...DEFAULTS }
}

export const settings = signal<AppSettings>(load())

export function updateSettings(patch: Partial<AppSettings>) {
  settings.value = { ...settings.value, ...patch }
}

effect(() => {
  const s = settings.value
  try { localStorage.setItem(KEY, JSON.stringify(s)) } catch { /* bỏ qua */ }
  const root = document.documentElement
  if (s.theme === 1) root.dataset.theme = 'light'
  else if (s.theme === 2) root.dataset.theme = 'dark'
  else delete root.dataset.theme
  // Màu thanh trạng thái đi theo giao diện đang chọn trong app, không chỉ theo máy.
  document.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]').forEach((m) => {
    const dark = s.theme === 2 || (s.theme !== 1 && m.media.includes('dark'))
    m.content = dark ? '#101729' : '#F3F6FB'
  })
  root.classList.toggle('no-tone-colors', !s.toneColors)
})
