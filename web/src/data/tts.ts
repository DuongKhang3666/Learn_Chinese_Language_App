import { signal } from '@preact/signals'
import { settings } from './settings'

/**
 * Phát âm bằng giọng đọc có sẵn của máy (Web Speech API).
 * iPhone/iPad: giọng "Tingting" (zh-CN) có sẵn và chạy offline.
 */

export type TtsStatus = 'loading' | 'ready' | 'missing' | 'unavailable'
export const ttsStatus = signal<TtsStatus>('loading')
export const ttsVoiceName = signal('')

const synth: SpeechSynthesis | undefined = typeof window !== 'undefined' ? window.speechSynthesis : undefined
let voice: SpeechSynthesisVoice | null = null

function score(v: SpeechSynthesisVoice): number {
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
  const best = voices.map((v) => [score(v), v] as const).filter(([s]) => s >= 0).sort((a, b) => b[0] - a[0])[0]
  voice = best?.[1] ?? null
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
  // Một số trình duyệt nạp danh sách giọng chậm và không báo sự kiện.
  setTimeout(() => { if (ttsStatus.value === 'loading') { pickVoice(); if (ttsStatus.value === 'loading') ttsStatus.value = 'missing' } }, 2500)
}

/**
 * Safari (iPhone/iPad) chỉ cho đọc sau khi người dùng chạm vào trang. Lần tự phát âm
 * trước đó bị bỏ qua im lặng, nên giữ lại câu đó và đọc ngay ở lần chạm đầu tiên.
 */
let unlocked = false
let pending: { text: string; slow: boolean; at: number } | null = null

function unlock() {
  if (unlocked || !synth) return
  unlocked = true
  for (const ev of UNLOCK_EVENTS) window.removeEventListener(ev, unlock, true)
  const p = pending
  pending = null
  if (p && Date.now() - p.at < 15_000) {
    utter(p.text, p.slow)
  } else {
    // Câu rỗng, tắt tiếng: chỉ để Safari mở khoá giọng đọc.
    const u = new SpeechSynthesisUtterance(' ')
    u.volume = 0
    synth.speak(u)
  }
}

const UNLOCK_EVENTS = ['touchend', 'click', 'keydown'] as const
if (synth) for (const ev of UNLOCK_EVENTS) window.addEventListener(ev, unlock, { capture: true, passive: true })

function utter(text: string, slow: boolean) {
  if (!synth) return
  if (ttsStatus.value === 'loading') pickVoice()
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

export function speak(text: string, slow = false) {
  if (!synth || !text) return
  if (!unlocked) pending = { text, slow, at: Date.now() }
  utter(text, slow)
}
