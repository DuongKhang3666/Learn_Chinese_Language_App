import { signal } from '@preact/signals'
import { refreshSavedPacks, savePack } from './audio'
import { nextItem } from './repo'
import { settings } from './settings'

/**
 * Dùng khi không có mạng. Service worker giữ vỏ app và chỉ cài xong khi file dữ liệu cũng đã nằm trong máy
 * (xem swContent trong vite.config.ts), nên bản cập nhật không bao giờ thay bản cũ lúc dữ liệu mới chưa tải.
 */

/** Đã đủ để mở app khi mất mạng. */
export const offlineReady = signal(false)

/** Gọi khi dữ liệu đã mở xong: đăng ký sau để lần đầu không tải file dữ liệu hai lần. */
export function startOffline() {
  if (import.meta.env.PROD && 'serviceWorker' in navigator) {
    navigator.serviceWorker.register(`${import.meta.env.BASE_URL}sw.js`, { updateViaCache: 'none' }).catch(() => {})
    void navigator.serviceWorker.ready.then(() => { offlineReady.value = true })
  }
  // Giọng người thật của cấp đang học và âm tiết pinyin: tải sẵn, không đợi tới lúc bấm nghe.
  setTimeout(async () => {
    await refreshSavedPacks()
    const saver = (navigator as { connection?: { saveData?: boolean } }).connection?.saveData
    if (navigator.onLine === false || saver || !settings.value.onboarded || !settings.value.humanVoice) return
    if (await savePack('pinyin')) await savePack(`hsk${nextItem()?.level ?? 1}`)
  }, 8000)
}
