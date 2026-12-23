import { createHash } from 'node:crypto'
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { gzipSync } from 'node:zlib'
import { defineConfig } from 'vite'
import preact from '@preact/preset-vite'
import { VitePWA } from 'vite-plugin-pwa'

/**
 * Dùng chung đúng file content.db của app Android: nén gzip, đặt tên theo hash
 * vào public/data/ (không đưa vào git) để trình duyệt tự nhận bản mới.
 */
function prepareContent() {
  const src = resolve(import.meta.dirname, '../app/src/main/assets/content.db')
  const outDir = resolve(import.meta.dirname, 'public/data')
  if (!existsSync(src)) throw new Error(`Không thấy ${src} — hãy tạo bằng tools/build_content.py`)
  const raw = readFileSync(src)
  const hash = createHash('sha256').update(raw).digest('hex').slice(0, 10)
  const name = `content-${hash}.gz.bin`
  mkdirSync(outDir, { recursive: true })
  const target = resolve(outDir, name)
  if (!existsSync(target)) {
    for (const f of readdirSync(outDir)) if (f.startsWith('content-')) rmSync(resolve(outDir, f))
    writeFileSync(target, gzipSync(raw, { level: 9 }))
  }
  return { url: `data/${name}`, size: readFileSync(target).length, sw: swContent(outDir, `data/${name}`) }
}

/**
 * Đoạn mã nạp thêm vào service worker: chỉ cài xong khi file dữ liệu đã nằm trong máy. Nhờ vậy bản cập nhật
 * không thay bản cũ khi chưa đủ dữ liệu, mất mạng lúc nào cũng mở được app. Tên kèm hash để không dính bản đệm cũ.
 */
function swContent(outDir: string, url: string) {
  const code = `const CONTENT = 'hoctiengtrung-content'
const contentUrl = () => new URL('${url}', self.registration.scope).href
self.addEventListener('install', (e) => e.waitUntil((async () => {
  const cache = await caches.open(CONTENT)
  if (await cache.match(contentUrl())) return
  const res = await fetch(contentUrl())
  if (!res.ok) throw new Error('content ' + res.status)
  await cache.put(contentUrl(), res)
})()))
self.addEventListener('activate', (e) => e.waitUntil((async () => {
  const cache = await caches.open(CONTENT)
  for (const r of await cache.keys()) if (r.url !== contentUrl()) await cache.delete(r)
})()))
`
  const name = `sw-${createHash('sha256').update(code).digest('hex').slice(0, 10)}.js`
  for (const f of readdirSync(outDir)) if (f.startsWith('sw-') && f !== name) rmSync(resolve(outDir, f))
  writeFileSync(resolve(outDir, name), code)
  return `data/${name}`
}

/** Gói giọng người thật (dùng chung với Android): chép vào public/data/audio/, tên kèm hash. */
function prepareAudio() {
  const src = resolve(import.meta.dirname, '../app/src/main/assets/audio')
  const outDir = resolve(import.meta.dirname, 'public/data/audio')
  mkdirSync(outDir, { recursive: true })
  const packs: Record<string, { url: string; size: number }> = {}
  for (const f of readdirSync(src).filter((x) => x.endsWith('.bin'))) {
    const raw = readFileSync(resolve(src, f))
    const name = f.replace('.bin', '')
    const file = `${name}-${createHash('sha256').update(raw).digest('hex').slice(0, 10)}.bin`
    packs[name] = { url: `data/audio/${file}`, size: raw.length }
    if (!existsSync(resolve(outDir, file))) writeFileSync(resolve(outDir, file), raw)
  }
  const keep = new Set(Object.values(packs).map((p) => p.url.split('/').pop()))
  for (const f of readdirSync(outDir)) if (!keep.has(f)) rmSync(resolve(outDir, f))
  return packs
}

/** Hình minh hoạ (dùng chung với Android): chép vào public/pic/, được lưu sẵn để dùng khi mất mạng. */
function preparePics() {
  const outDir = resolve(import.meta.dirname, 'public/pic')
  rmSync(outDir, { recursive: true, force: true })
  cpSync(resolve(import.meta.dirname, '../app/src/main/assets/pic'), outDir, { recursive: true })
}

preparePics()
const data = prepareContent()
const audio = prepareAudio()

export default defineConfig({
  base: process.env.VITE_BASE ?? '/',
  define: {
    __CONTENT_URL__: JSON.stringify(data.url),
    __AUDIO_PACKS__: JSON.stringify(audio),
    __CONTENT_GZ_SIZE__: String(data.size),
    __APP_VERSION__: JSON.stringify(JSON.parse(readFileSync(resolve(import.meta.dirname, 'package.json'), 'utf8')).version.replace(/\.0$/, '')),
  },
  plugins: [
    preact(),
    VitePWA({
      registerType: 'autoUpdate',
      injectRegister: false, // đăng ký trong src/data/offline.ts
      includeAssets: ['icons/apple-touch-icon.png', 'icons/favicon.png'],
      manifest: {
        name: 'Học Tiếng Trung',
        short_name: 'Học Trung',
        description: 'Học tiếng Trung theo đề cương HSK mới — từ vựng, ngữ pháp, ôn tập FSRS, luyện viết. Chạy offline.',
        lang: 'vi',
        theme_color: '#F3F6FB',
        background_color: '#F3F6FB',
        display: 'standalone',
        orientation: 'portrait',
        start_url: '.',
        scope: '.',
        icons: [
          { src: 'icons/icon-192.png', sizes: '192x192', type: 'image/png' },
          { src: 'icons/icon-512.png', sizes: '512x512', type: 'image/png' },
          { src: 'icons/icon-maskable-512.png', sizes: '512x512', type: 'image/png', purpose: 'maskable' },
        ],
      },
      workbox: {
        importScripts: [data.sw],
        skipWaiting: true,
        clientsClaim: true,
        globPatterns: ['**/*.{js,css,html,wasm,png,svg,ico,woff2,webp}'],
        // File dữ liệu lớn do app tự quản lý trong Cache Storage.
        globIgnores: ['data/**'],
        navigateFallback: 'index.html',
        maximumFileSizeToCacheInBytes: 5 * 1024 * 1024,
        cleanupOutdatedCaches: true,
      },
    }),
  ],
  build: { target: 'es2022' },
})
