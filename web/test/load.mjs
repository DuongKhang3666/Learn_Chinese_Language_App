import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { createServer } from 'vite'

/** Nạp mã nguồn của app (TypeScript) vào Node để kiểm thử, kèm content.db thật. */
const root = resolve(import.meta.dirname, '..')
export const vectors = JSON.parse(readFileSync(resolve(root, '../tools/testdata/vectors.json'), 'utf8'))

export async function loadApp() {
  // Vài thứ của trình duyệt mà mã nguồn đụng tới khi nạp.
  const store = new Map()
  globalThis.localStorage = { getItem: (k) => store.get(k) ?? null, setItem: (k, v) => store.set(k, String(v)), removeItem: (k) => store.delete(k) }
  globalThis.document = { querySelectorAll: () => [], documentElement: { dataset: {}, classList: { toggle() {} } }, baseURI: 'http://test.local/' }
  globalThis.fetch = async () => new Response(readFileSync(resolve(root, '../app/src/main/assets/content.db')))
  const server = await createServer({
    root, configFile: false, logLevel: 'error', appType: 'custom',
    server: { middlewareMode: true, hmr: false, ws: false, watch: null },
    optimizeDeps: { noDiscovery: true },
    define: { __CONTENT_URL__: '"content.db"', __CONTENT_GZ_SIZE__: '1', __AUDIO_PACKS__: '{}' },
    plugins: [{
      name: 'wasm-path', enforce: 'pre',
      resolveId: (id) => (id.endsWith('.wasm?url') ? '\0wasm' : null),
      load: (id) => (id === '\0wasm' ? `export default ${JSON.stringify(resolve(root, 'node_modules/sql.js/dist/sql-wasm.wasm'))}` : null),
    }],
  })
  return { load: (path) => server.ssrLoadModule(`/src/data/${path}.ts`), close: () => server.close() }
}
