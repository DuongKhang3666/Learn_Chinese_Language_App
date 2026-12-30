// Nhận giọng nói tiếng Trung có sẵn của trình duyệt (Luyện nói, Đóng vai). Bản Android: tts/Listener.kt

type Recognition = { lang: string; interimResults: boolean; maxAlternatives: number; start(): void; abort(): void; onresult: ((e: any) => void) | null; onerror: ((e: any) => void) | null; onend: (() => void) | null }
const Ctor: (new () => Recognition) | undefined =
  typeof window !== 'undefined' ? ((window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition) : undefined

export const canListen = !!Ctor

export interface ListenEvents {
  /** Các phương án nghe được, phương án chắc nhất đứng đầu. */
  heard: (alts: string[]) => void
  /** fatal: máy hiện không nhận giọng nói được (chưa cho phép, mất mạng), thử lại ngay cũng vô ích. */
  error: (message: string, fatal: boolean) => void
  end: () => void
}

/** Nghe một câu. Trả về hàm để ngừng. */
export function listen(on: ListenEvents): () => void {
  if (!Ctor) { on.end(); return () => {} }
  const r = new Ctor()
  let live = true
  let said = false
  r.lang = 'zh-CN'
  r.interimResults = false
  r.maxAlternatives = 5
  r.onresult = (e) => {
    const res = e.results?.[0]
    const alts: string[] = []
    for (let k = 0; k < (res?.length ?? 0); k++) alts.push(String(res[k].transcript ?? ''))
    if (live && alts.length) { said = true; on.heard(alts) }
  }
  r.onerror = (e) => {
    if (!live) return
    said = true
    const code = e?.error
    if (code === 'not-allowed' || code === 'service-not-allowed') on.error('Chưa cho phép dùng micro. Hãy bật quyền micro cho trang này.', true)
    else if (code === 'no-speech') on.error('Không nghe thấy gì, hãy thử lại.', false)
    else if (code === 'network' || navigator.onLine === false) on.error('Nhận giọng nói cần có mạng trên máy này.', true)
    else on.error('Không nhận được giọng nói, hãy thử lại.', false)
  }
  r.onend = () => {
    if (!live) return
    live = false
    if (!said) on.error('Không nghe rõ, hãy thử lại.', false)
    on.end()
  }
  r.start()
  return () => { live = false; r.abort() }
}
