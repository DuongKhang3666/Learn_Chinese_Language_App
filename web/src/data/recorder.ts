// Ghi âm giọng người học (Thi nói, Đóng vai). Bản ghi chỉ nằm trong bộ nhớ của trang, đóng trang là mất.
// Bản Android: tts/Recorder.kt

export const canRecord = typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia && typeof MediaRecorder !== 'undefined'

export interface Recording { stop(): Promise<string | null> }

/** Mở micro và ghi ngay. Ném lỗi khi không được phép. Mỗi lần ghi mở micro một lần, xong thì tắt để loa to trở lại (iPhone). */
export async function startRecording(): Promise<Recording> {
  const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
  const rec = new MediaRecorder(stream)
  const chunks: Blob[] = []
  rec.ondataavailable = (e) => { if (e.data.size) chunks.push(e.data) }
  const ended = new Promise<string | null>((done) => {
    rec.onstop = () => {
      stream.getTracks().forEach((t) => t.stop())
      done(chunks.length ? URL.createObjectURL(new Blob(chunks, { type: rec.mimeType })) : null)
    }
  })
  rec.start()
  return { stop: () => { if (rec.state !== 'inactive') rec.stop(); return ended } }
}

let player: HTMLAudioElement | null = null
export function playRecording(url: string) {
  stopRecordingPlayback()
  player = new Audio(url)
  void player.play().catch(() => {})
}
export function stopRecordingPlayback() { player?.pause(); player = null }
