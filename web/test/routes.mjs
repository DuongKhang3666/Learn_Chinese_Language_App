import { readFileSync } from 'node:fs'

/** Đường dẫn có trong bảng màn hình của src/app.tsx hay không. */
const src = readFileSync(new URL('../src/app.tsx', import.meta.url), 'utf8')
const patterns = [...src.matchAll(/^  \['(\/[^']*)', \(/gm)].map((m) => new RegExp(`^${m[1].replace(/:\w+/g, '[^/]*')}$`))
export const match = (path) => patterns.some((p) => p.test(path))
