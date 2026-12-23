import initSqlJs, { type Database, type SqlValue } from 'sql.js'
import wasmUrl from 'sql.js/dist/sql-wasm-browser.wasm?url'

/**
 * Dữ liệu nội dung (chỉ đọc): đúng file content.db của app Android, nén gzip.
 * Lần đầu tải về rồi giữ trong Cache Storage để lần sau mở offline.
 */

declare const __CONTENT_URL__: string
declare const __CONTENT_GZ_SIZE__: number

export interface Word {
  id: number; simplified: string; traditional: string; pinyin: string; pinyinPlain: string
  hanViet: string; meaningVi: string; meaningEn: string; pos: string; level: number; lesson: number; orderInLevel: number; searchText: string; topic: number
}
export interface Example { id: number; wordId: number; zh: string; pinyin: string; translation: string; lang: string; seg: string }
/** Câu ví dụ kèm từ đích (bài tập mức câu, đề thi thử). */
export interface SentenceRow { id: number; zh: string; pinyin: string; translation: string; seg: string; word: string; wordPinyin: string; wordMeaning: string; level: number }
export interface CharInfo { ch: string; hanViet: string; pinyin: string; meaningVi: string; strokes: string; level: number; writeLevel: number }
export interface DictEntry { id: number; simplified: string; traditional: string; pinyin: string; pinyinPlain: string; meaningVi: string; searchText: string }
export interface Grammar { id: number; level: number; afterLesson: number; orderNo: number; title: string; pattern: string; body: string; examples: string }
/**
 * Bài đọc: body = JSON [{t: [[từ, pinyin], …], vi, sp?}] (mỗi phần tử là một đoạn / một lượt thoại),
 * questions = JSON [{q, o: [...], a}].
 */
export interface Reading { id: number; level: number; afterLesson: number; orderNo: number; title: string; titleZh: string; body: string; questions: string }
/** Một bài từ vựng: thuộc chặng unitNo (tên unit), tên bài title. */
export interface LessonInfo { level: number; lesson: number; unitNo: number; unit: string; title: string; wordCount: number }
/** Chủ đề từ vựng, dùng chung cho mọi cấp. */
export interface Topic { id: number; name: string }
/** Đề thi thử soạn sẵn; data = JSON, xem screens/Exam.tsx. */
export interface ExamRow { id: number; level: number; no: number; data: string }
/** Bản ghi âm người thật: nằm ở byte start, dài size trong audio/<pack>.bin (MP3). */
export interface AudioRow { text: string; pack: string; start: number; size: number }
export interface LevelCount { level: number; total: number }
/** Chữ có dữ liệu nét; số nét = số đường "M " trong JSON của Make Me a Hanzi. */
export interface WritingCharRow { ch: string; pinyin: string; hanViet: string; meaningVi: string; strokeCount: number; writeLevel: number }
/** Một từ trong kho từ vựng: chỉ các cột cần để lọc và hiện danh sách. */
export interface WordBrief { id: number; simplified: string; pinyin: string; pinyinPlain: string; meaningVi: string; level: number; topic: number; pos: string }
export interface WordPos { simplified: string; level: number; lesson: number }

const CACHE = 'hoctiengtrung-content'

async function gunzip(data: Uint8Array): Promise<Uint8Array> {
  // Một số máy chủ gửi kèm Content-Encoding: gzip nên trình duyệt đã tự giải nén.
  if (data[0] !== 0x1f || data[1] !== 0x8b) return data
  if (typeof DecompressionStream !== 'undefined') {
    const stream = new Blob([data as BlobPart]).stream().pipeThrough(new DecompressionStream('gzip'))
    return new Uint8Array(await new Response(stream).arrayBuffer())
  }
  const { gunzipSync } = await import('fflate')
  return gunzipSync(data)
}

/** Đúng là file dữ liệu (gzip, hoặc SQLite đã được giải nén sẵn), không phải trang báo lỗi của mạng hay máy chủ. */
const looksValid = (d: Uint8Array) => d.length > 1_000_000 && ((d[0] === 0x1f && d[1] === 0x8b) || (d[0] === 0x53 && d[1] === 0x51))

/** Tải (hoặc lấy từ bộ nhớ đệm) file dữ liệu, báo tiến độ 0..1. */
async function fetchContent(onProgress: (p: number) => void): Promise<Uint8Array> {
  const url = new URL(__CONTENT_URL__, document.baseURI).href
  let cache: Cache | null = null
  try {
    cache = await caches.open(CACHE)
    const hit = await cache.match(url)
    if (hit) {
      const saved = new Uint8Array(await hit.arrayBuffer())
      if (looksValid(saved)) { onProgress(1); return saved }
      await cache.delete(url) // bản lưu hỏng: tải lại
    }
  } catch {
    cache = null
  }

  const res = await fetch(url)
  if (!res.ok || !res.body) throw new Error(`Không tải được dữ liệu (${res.status})`)
  const total = Number(res.headers.get('content-length')) || __CONTENT_GZ_SIZE__
  const reader = res.body.getReader()
  const chunks: Uint8Array[] = []
  let got = 0
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    chunks.push(value)
    got += value.length
    onProgress(Math.min(0.99, got / total))
  }
  const buf = new Uint8Array(got)
  let off = 0
  for (const c of chunks) { buf.set(c, off); off += c.length }

  if (!looksValid(buf)) throw new Error('Dữ liệu tải về bị lỗi')

  if (cache) {
    const save = () => cache.put(url, new Response(buf as BlobPart, { headers: { 'content-type': 'application/gzip' } }))
    try {
      // Bản cũ do service worker xoá khi bản mới đã sẵn sàng; chỉ xoá ở đây nếu không còn chỗ.
      await save().catch(async () => {
        for (const req of await cache.keys()) if (req.url !== url) await cache.delete(req)
        await save()
      })
    } catch { /* hết dung lượng: lần sau tải lại */ }
  }
  onProgress(1)
  return buf
}

let db: Database

export async function openContent(onProgress: (p: number) => void) {
  const [SQL, gz] = await Promise.all([initSqlJs({ locateFile: () => wasmUrl }), fetchContent(onProgress)])
  db = new SQL.Database(await gunzip(gz))
}

function all<T>(sql: string, params: SqlValue[] = []): T[] {
  const st = db.prepare(sql)
  try {
    st.bind(params)
    const out: T[] = []
    while (st.step()) out.push(st.getAsObject() as T)
    return out
  } finally {
    st.free()
  }
}

const one = <T>(sql: string, params: SqlValue[] = []): T | undefined => all<T>(sql, params)[0]

/** Chia danh sách dài cho câu IN (...). */
function inChunks<T>(list: string[], f: (marks: string, chunk: string[]) => T[]): T[] {
  const out: T[] = []
  for (let i = 0; i < list.length; i += 500) {
    const chunk = list.slice(i, i + 500)
    out.push(...f(chunk.map(() => '?').join(','), chunk))
  }
  return out
}

export const content = {
  exams: () => all<ExamRow>('SELECT * FROM exams ORDER BY level, no'),
  topics: () => all<Topic>('SELECT * FROM topics ORDER BY id'),
  wordBriefs: () => all<WordBrief>('SELECT id, simplified, pinyin, pinyinPlain, meaningVi, level, topic, pos FROM words ORDER BY level, id'),
  wordTopics: () => all<{ simplified: string; topic: number; level: number }>('SELECT simplified, topic, level FROM words'),
  audio: () => all<AudioRow>('SELECT * FROM audio'),
  lessons: () => all<LessonInfo>('SELECT * FROM lessons ORDER BY level, lesson'),
  levelCounts: () => all<LevelCount>('SELECT level, COUNT(*) AS total FROM words GROUP BY level ORDER BY level'),
  lessonWords: (level: number, lesson: number) =>
    all<Word>('SELECT * FROM words WHERE level = ? AND lesson = ? ORDER BY orderInLevel', [level, lesson]),
  wordBySimplified: (s: string) => one<Word>('SELECT * FROM words WHERE simplified = ? LIMIT 1', [s]),
  wordsBySimplified: (list: string[]) =>
    inChunks(list, (m, c) => all<Word>(`SELECT * FROM words WHERE simplified IN (${m})`, c)),
  levelCountsFor: (list: string[]) =>
    inChunks(list, (m, c) => all<LevelCount>(`SELECT level, COUNT(*) AS total FROM words WHERE simplified IN (${m}) GROUP BY level`, c)),
  randomWords: (maxLevel: number, n: number) =>
    all<Word>('SELECT * FROM words WHERE level <= ? ORDER BY RANDOM() LIMIT ?', [maxLevel, n]),
  randomWordsAt: (level: number, n: number) => all<Word>('SELECT * FROM words WHERE level = ? ORDER BY RANDOM() LIMIT ?', [level, n]),
  randomSentences: (minLevel: number, maxLevel: number, maxLen: number, n: number) =>
    all<SentenceRow>(`SELECT e.id, e.zh, e.pinyin, e.translation, e.seg, w.simplified AS word, w.pinyin AS wordPinyin,
     w.meaningVi AS wordMeaning, w.level FROM examples e JOIN words w ON w.id = e.wordId WHERE e.seg != '' AND w.level BETWEEN ? AND ? AND length(e.zh) <= ? ORDER BY RANDOM() LIMIT ?`, [minLevel, maxLevel, maxLen, n]),
  sentencesFor: (list: string[], maxLen: number, n: number) =>
    inChunks(list, (m, c) => all<SentenceRow>(`SELECT e.id, e.zh, e.pinyin, e.translation, e.seg, w.simplified AS word, w.pinyin AS wordPinyin,
     w.meaningVi AS wordMeaning, w.level FROM examples e JOIN words w ON w.id = e.wordId WHERE e.seg != '' AND w.simplified IN (${m}) AND length(e.zh) <= ? ORDER BY RANDOM() LIMIT ?`, [...c, maxLen, n])),
  examples: (wordId: number) => all<Example>('SELECT * FROM examples WHERE wordId = ? ORDER BY id', [wordId]),
  charInfo: (ch: string) => one<CharInfo>('SELECT * FROM chars WHERE ch = ?', [ch]),
  chars: (list: string[]) => inChunks(list, (m, c) => all<CharInfo>(`SELECT * FROM chars WHERE ch IN (${m})`, c)),
  searchWordsPrefix: (q: string, plain: string) =>
    all<Word>(
      `SELECT * FROM words WHERE simplified LIKE ? || '%' OR traditional LIKE ? || '%'
       OR pinyinPlain LIKE ? || '%' ORDER BY pinyinPlain <> ?, length(simplified), level LIMIT 30`, [q, q, plain, plain]),
  searchWordsMeaning: (q: string) =>
    all<Word>(`SELECT * FROM words WHERE meaningVi LIKE '%' || ? || '%' ORDER BY level, length(simplified) LIMIT 40`, [q]),
  /** Tra không dấu: q là các từ đã bỏ dấu; khớp trọn từ trước, đầu từ sau. */
  searchWordsPlain: (q: string) =>
    all<Word>(`SELECT * FROM words WHERE searchText LIKE '% ' || ? || '%'
       ORDER BY searchText NOT LIKE '% ' || ? || ' %', level, length(simplified) LIMIT 40`, [q, q]),
  searchDictPlain: (q: string) =>
    all<DictEntry>(`SELECT * FROM dict WHERE searchText LIKE '% ' || ? || '%'
       ORDER BY searchText NOT LIKE '% ' || ? || ' %', length(simplified), id LIMIT 40`, [q, q]),
  searchDictPrefix: (q: string, plain: string) =>
    all<DictEntry>(
      `SELECT * FROM dict WHERE simplified LIKE ? || '%' OR traditional LIKE ? || '%'
       OR pinyinPlain LIKE ? || '%' ORDER BY pinyinPlain <> ?, length(simplified), id LIMIT 40`, [q, q, plain, plain]),
  searchDictMeaning: (q: string) =>
    all<DictEntry>(`SELECT * FROM dict WHERE meaningVi LIKE '%' || ? || '%' ORDER BY length(simplified), id LIMIT 40`, [q]),
  dictExact: (s: string) => all<DictEntry>('SELECT * FROM dict WHERE simplified = ? OR traditional = ? ORDER BY id', [s, s]),
  writingChars: () =>
    all<WritingCharRow>(
      `SELECT ch, pinyin, hanViet, meaningVi, (length(strokes) - length(replace(strokes, '"M ', ''))) / 3 AS strokeCount, writeLevel
       FROM chars WHERE strokes != ''`),
  wordPositions: () => all<WordPos>('SELECT simplified, level, lesson FROM words ORDER BY level, lesson, orderInLevel'),
  grammarAll: () => all<Grammar>('SELECT * FROM grammar ORDER BY level, afterLesson, orderNo'),
  grammar: (id: number) => one<Grammar>('SELECT * FROM grammar WHERE id = ?', [id]),
  readingsAll: () => all<Reading>('SELECT * FROM readings ORDER BY level, afterLesson, orderNo'),
  reading: (id: number) => one<Reading>('SELECT * FROM readings WHERE id = ?', [id]),
}
