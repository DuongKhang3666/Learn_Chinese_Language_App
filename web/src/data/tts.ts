import { signal } from '@preact/signals'
import { audioRow, playHuman, stopHuman, syllableKey, unlockAudio } from './audio'
import { settings } from './settings'

/**
 * Phát âm bằng giọng đọc có sẵn của máy (Web Speech API).
 * iPhone/iPad: giọng "Tingting" (zh-CN) có sẵn và chạy offline.
 */

export type TtsStatus = 'loading' | 'ready' | 'missing' | 'unavailable'
export const ttsStatus = signal<TtsStatus>('loading')
export const ttsVoiceName = signal('')
/** Các giọng tiếng Trung có trên máy (để chọn trong Cài đặt). */
export const zhVoiceList = signal<{ name: string; label: string }[]>([])

/** Câu đang được đọc trong một bài hội thoại (thứ tự trong lines), -1 khi không đọc. */
export const spokenLine = signal(-1)
let dialogue = 0

const synth: SpeechSynthesis | undefined = typeof window !== 'undefined' ? window.speechSynthesis : undefined
let voice: SpeechSynthesisVoice | null = null

function score(v: SpeechSynthesisVoice): number {
  if (!v.localService && navigator.onLine === false) return -1 // đang mất mạng: giọng này sẽ im lặng
  const lang = v.lang.toLowerCase().replace('_', '-')
  if (!lang.startsWith('zh') && !lang.startsWith('cmn')) return -1
  let s = 0
  if (lang === 'zh-cn' || lang.includes('hans') || lang === 'cmn-cn') s += 10
  else if (lang === 'zh') s += 6
  else if (lang.includes('tw') || lang.includes('hk') || lang.includes('yue')) s += 1
  else s += 3
  if (v.localService) s += 3 // ưu tiên giọng chạy offline
  if (/tingting|xiaoxiao|google|premium|enhanced/i.test(v.name)) s += 1
  return s
}

function pickVoice() {
  if (!synth) return
  const voices = synth.getVoices()
  if (voices.length === 0) return
  const ranked = voices.map((v) => [score(v), v] as const).filter(([s]) => s >= 6).sort((a, b) => b[0] - a[0])
  zhVoiceList.value = ranked.map(([, v]) => ({ name: v.name, label: `${v.name}${v.localService ? '' : ' (cần mạng)'}` }))
  const best = voices.map((v) => [score(v), v] as const).filter(([s]) => s >= 0).sort((a, b) => b[0] - a[0])[0]
  voice = voices.find((v) => v.name === settings.value.ttsVoice && score(v) >= 0) ?? best?.[1] ?? null
  ttsVoiceName.value = voice ? `${voice.name}${voice.localService ? '' : ' (cần mạng)'}` : ''
  ttsStatus.value = voice ? 'ready' : 'missing'
}

export function initTts() {
  if (!synth || typeof SpeechSynthesisUtterance === 'undefined') {
    ttsStatus.value = 'unavailable'
    return
  }
  pickVoice()
  synth.addEventListener?.('voiceschanged', pickVoice)
  for (const ev of ['online', 'offline']) window.addEventListener(ev, pickVoice)
  // Một số trình duyệt nạp danh sách giọng chậm và không báo sự kiện.
  setTimeout(() => { if (ttsStatus.value === 'loading') { pickVoice(); if (ttsStatus.value === 'loading') ttsStatus.value = 'missing' } }, 2500)
}

/**
 * Safari (iPhone/iPad) chỉ cho đọc sau khi người dùng chạm vào trang. Lần tự phát âm
 * trước đó bị bỏ qua im lặng, nên giữ lại câu đó và đọc ngay ở lần chạm đầu tiên.
 */
let unlocked = false
let gestured = false
let pending: { text: string; slow: boolean; fallback: string; at: number } | null = null

function unlock() {
  if (gestured) return
  gestured = true
  unlockAudio()
  if (unlocked) { removeUnlock(); return }
  unlocked = true
  removeUnlock()
  const p = pending
  pending = null
  if (p && Date.now() - p.at < 15_000) {
    speak(p.text, p.slow, p.fallback)
  } else if (synth) {
    // Câu rỗng, tắt tiếng: chỉ để Safari mở khoá giọng đọc.
    const u = new SpeechSynthesisUtterance(' ')
    u.volume = 0
    synth.speak(u)
  }
}

const removeUnlock = () => { for (const ev of UNLOCK_EVENTS) window.removeEventListener(ev, unlock, true) }
const UNLOCK_EVENTS = ['touchend', 'click', 'keydown'] as const
for (const ev of UNLOCK_EVENTS) window.addEventListener(ev, unlock, { capture: true, passive: true })

/** Chọn lại giọng sau khi đổi cài đặt. */
export function refreshVoice() { pickVoice() }

function makeUtterance(text: string, rate: number) {
  const u = new SpeechSynthesisUtterance(text)
  u.lang = voice?.lang ?? 'zh-CN'
  if (voice) u.voice = voice
  u.rate = rate
  return u
}

function utter(text: string, slow: boolean) {
  if (!synth) return
  if (ttsStatus.value === 'loading') pickVoice()
  if (slow) {
    // Đọc chậm: tách theo dấu câu, mỗi vế một lượt để có quãng nghỉ giữa các cụm.
    const parts = text.split(/(?<=[，。！？；：、,.!?;:])/).map((p) => p.trim()).filter(Boolean)
    if (parts.length > 1) {
      if (synth.speaking || synth.pending) synth.cancel()
      synth.resume()
      parts.forEach((p, i) => {
        const u = makeUtterance(p, settings.value.ttsRate * 0.65)
        if (i === 0) u.onstart = () => { unlocked = true; pending = null }
        synth.speak(u)
      })
      return
    }
  }
  const u = new SpeechSynthesisUtterance(text)
  u.lang = voice?.lang ?? 'zh-CN'
  if (voice) u.voice = voice
  const rate = settings.value.ttsRate
  u.rate = slow ? rate * 0.6 : rate
  // Đọc được rồi thì không cần mở khoá nữa (tránh đọc lại khi chạm lần đầu).
  u.onstart = () => { unlocked = true; pending = null }
  if (synth.speaking || synth.pending) synth.cancel()
  synth.resume() // Safari đôi khi kẹt ở trạng thái tạm dừng sau khi chuyển app
  synth.speak(u)
}

/** Lượt đọc cả bài bị thay hoặc dừng: bỏ dấu câu đang đọc, các sự kiện tới muộn của lượt cũ không còn tác dụng. */
function endDialogue() { dialogue++; spokenLine.value = -1 }

export function stopSpeaking() {
  endDialogue()
  pending = null
  stopHuman()
  if (synth && (synth.speaking || synth.pending)) synth.cancel()
}

export function speak(text: string, slow = false, fallback = text) {
  if (!text) return
  if (!unlocked) pending = { text, slow, fallback, at: Date.now() }
  endDialogue()
  stopHuman()
  const row = settings.value.humanVoice ? audioRow(text) : undefined
  if (!row) { utter(text, slow); return }
  if (synth && (synth.speaking || synth.pending)) synth.cancel()
  void playHuman(row, slow, () => { unlocked = true; pending = null }, (blocked) => { if (!blocked) utter(fallback, slow) })
}

/** Đọc một âm tiết ("mǎ"): bản ghi âm nếu có, không thì đọc chữ ví dụ bằng giọng máy. */
export function speakSyllable(pinyin: string, hanzi: string, slow = false) {
  const key = syllableKey(pinyin)
  if (settings.value.humanVoice && audioRow(key)) speak(key, slow, hanzi)
  else speak(hanzi, slow)
}

/**
 * Đọc hội thoại: mỗi người nói một giọng (nếu máy có nhiều giọng tiếng Trung),
 * không thì đổi cao độ. Port từ Android Speaker.speakDialogue.
 */
export function speakDialogue(lines: [string, string][]) {
  if (!synth || !lines.length) return
  if (ttsStatus.value === 'loading') pickVoice()
  const zh = synth.getVoices().filter((v) => score(v) >= 6).sort((a, b) => score(b) - score(a))
  const speakers: string[] = []
  lines.forEach(([s]) => { if (!speakers.includes(s)) speakers.push(s) })
  const pitches = [1, 0.72, 1.25, 0.9]
  endDialogue()
  const turn = dialogue
  stopHuman()
  if (synth.speaking || synth.pending) synth.cancel()
  synth.resume()
  unlocked = true
  pending = null
  lines.forEach(([s, text], line) => {
    if (!text.trim()) return
    const i = Math.max(0, speakers.indexOf(s))
    const u = new SpeechSynthesisUtterance(text)
    // Đề thi ghi rõ 男 / 女: giữ một giọng, đổi cao độ để luôn phân biệt được nam nữ.
    const sex = s === '男' ? 0.7 : s === '女' ? 1.15 : 0
    const v = !sex && s && zh.length > 1 ? zh[i % zh.length] : voice
    if (v) u.voice = v
    u.lang = v?.lang ?? 'zh-CN'
    u.rate = settings.value.ttsRate
    u.pitch = sex || !s ? sex || 1 : zh.length > 1 && i < zh.length ? 1 : pitches[i % pitches.length]
    u.onstart = () => { if (turn === dialogue) spokenLine.value = line }
    u.onend = u.onerror = () => { if (turn === dialogue && line === lines.length - 1) endDialogue() }
    synth.speak(u)
  })
}

/** Đợi đọc xong (tối đa capMs) rồi gọi done; trả về hàm huỷ. Dùng cho phần nghe của thi nói. */
export function afterSpeech(capMs: number, done: () => void): () => void {
  const start = Date.now()
  const id = setInterval(() => {
    const t = Date.now() - start
    if (t >= capMs || (t > 1200 && !(synth && (synth.speaking || synth.pending)))) { clearInterval(id); done() }
  }, 200)
  return () => clearInterval(id)
}
