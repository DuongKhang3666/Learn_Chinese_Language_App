import { signal } from '@preact/signals'
import { content, type AudioRow } from './content'

/**
 * Giọng người thật cho từ vựng và âm tiết (nguồn: audio-cmn, CC BY-SA 4.0). Mỗi cấp là một gói gồm các file MP3 nối liền;
 * vị trí từng từ nằm trong bảng audio của content.db. Gói của cấp nào được tải về máy khi học tới cấp đó;
 * lúc chưa tải xong thì chỉ lấy đúng đoạn cần nghe (HTTP Range).
 */

declare const __AUDIO_PACKS__: Record<string, { url: string; size: number }>

const CACHE = 'hoctiengtrung-audio'
export const audioPacks = Object.entries(__AUDIO_PACKS__).map(([name, p]) => ({ name, ...p }))
/** Các gói đã nằm trong máy (nghe được khi không có mạng). */
export const savedPacks = signal<Set<string>>(new Set())

let index: Map<string, AudioRow> | null = null
export function audioRow(text: string): AudioRow | undefined {
  if (!index) {
    try { index = new Map(content.audio().map((r) => [r.text, r])) } catch { return undefined }
  }
  return index.get(text)
}

/** "mǎ" → "ma3", "lǜ" → "lv4", thanh nhẹ → số 5. Cùng quy tắc với tools/audio_pack.py. */
export function syllableKey(py: string): string {
  let tone = 5
  let out = ''
  for (const c of py.toLowerCase().normalize('NFD')) {
    const t = '\u0304\u0301\u030c\u0300'.indexOf(c)
    if (t >= 0) tone = t + 1
    else if (c === '\u0308') out = out.slice(0, -1) + 'v'
    else out += c
  }
  return out + tone
}

const hrefOf = (pack: string) => new URL(__AUDIO_PACKS__[pack].url, document.baseURI).href

export async function refreshSavedPacks() {
  try {
    const cache = await caches.open(CACHE)
    const keys = (await cache.keys()).map((r) => r.url)
    const known = new Map(audioPacks.map((p) => [hrefOf(p.name), p.name]))
    // Gói của bản cũ: xoá cho nhẹ máy.
    await Promise.all(keys.filter((k) => !known.has(k)).map((k) => cache.delete(k)))
    savedPacks.value = new Set(keys.flatMap((k) => known.get(k) ?? []))
  } catch { /* trình duyệt chặn Cache Storage */ }
}

const loading = new Map<string, Promise<boolean>>()
/** Tải cả gói về máy; trả về false nếu không được (mất mạng, hết chỗ). */
export function savePack(pack: string): Promise<boolean> {
  if (savedPacks.value.has(pack)) return Promise.resolve(true)
  let job = loading.get(pack)
  if (!job) {
    job = (async () => {
      try {
        const cache = await caches.open(CACHE)
        if (!(await cache.match(hrefOf(pack)))) {
          const res = await fetch(hrefOf(pack))
          if (!res.ok) return false
          await cache.put(hrefOf(pack), res)
        }
        savedPacks.value = new Set([...savedPacks.value, pack])
        return true
      } catch { return false } finally { loading.delete(pack) }
    })()
    loading.set(pack, job)
  }
  return job
}

async function clip(row: AudioRow): Promise<Blob | null> {
  const url = hrefOf(row.pack)
  try {
    const hit = await (await caches.open(CACHE)).match(url)
    if (hit) return (await hit.blob()).slice(row.start, row.start + row.size, 'audio/mpeg')
  } catch { /* không có Cache Storage */ }
  const stop = new AbortController()
  const timer = setTimeout(() => stop.abort(), 2500)
  try {
    const res = await fetch(url, { headers: { Range: `bytes=${row.start}-${row.start + row.size - 1}` }, signal: stop.signal })
    if (res.status !== 206) { stop.abort(); return null }
    const data = await res.arrayBuffer()
    return data.byteLength === row.size ? new Blob([data], { type: 'audio/mpeg' }) : null
  } catch { return null } finally {
    clearTimeout(timer)
    if (!(navigator as { connection?: { saveData?: boolean } }).connection?.saveData) void savePack(row.pack)
  }
}

let el: HTMLAudioElement | null = null
let turn = 0

/** Safari chỉ cho phát bằng code nếu chính thẻ audio này từng được phát lúc người dùng chạm. */
export function unlockAudio() {
  el ??= new Audio()
  el.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA='
  void el.play().catch(() => {})
}

export function stopHuman() {
  turn++
  if (el && !el.paused) el.pause()
}

/** Phát bản ghi âm; [onFail] chạy khi không lấy được hoặc không phát được (để đọc bằng giọng máy). */
export async function playHuman(row: AudioRow, slow: boolean, onStart: () => void, onFail: (blocked: boolean) => void) {
  const mine = ++turn
  const blob = await clip(row)
  if (mine !== turn) return
  if (!blob) { onFail(false); return }
  el ??= new Audio()
  const url = URL.createObjectURL(blob)
  el.onended = el.onerror = () => URL.revokeObjectURL(url)
  el.src = url
  el.playbackRate = slow ? 0.7 : 1
  try {
    await el.play()
    onStart()
  } catch (e) {
    if (mine === turn) onFail((e as DOMException).name === 'NotAllowedError')
  }
}
