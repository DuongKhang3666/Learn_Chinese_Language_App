// Tạo lại tools/testdata/vectors.json (chỉ khi cố ý đổi thuật toán): node test/make-vectors.mjs
import { writeFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { loadApp } from './load.mjs'

const app = await loadApp()
const { Fsrs, newCard } = await app.load('fsrs')
const START = 1_700_000_000_000
const D = 86_400_000
const M = 60_000
// [đánh giá, chờ thêm bao lâu sau lần trước]
const runs = [
  [0.9, [[3, 0], [3, 10 * M], [3, 3 * D], [3, 11 * D], [4, 40 * D], [1, 200 * D], [3, 10 * M], [2, 5 * D]]],
  [0.9, [[1, 0], [2, M], [3, 6 * M], [3, 10 * M], [1, 2 * D], [1, 10 * M], [2, 10 * M], [3, 15 * M]]],
  [0.8, [[4, 0], [4, 30 * D], [2, 20 * D], [3, 100 * D]]],
  [0.95, [[2, 0], [2, 5 * M], [3, 5 * M], [4, 10 * M], [3, 0.4 * D], [1, 9 * D]]],
]
const fsrs = runs.map(([retention, list]) => {
  const f = new Fsrs(retention)
  let card = newCard('w:好', START)
  let at = START
  return {
    retention, start: START,
    steps: list.map(([rating, wait]) => {
      at += wait
      card = f.review(card, rating, at).card
      const { due, state, step, lapses, stability, difficulty } = card
      return { rating, at, due, state, step, lapses, stability, difficulty }
    }),
  }
})

const pinyin = [
  ['nihao', 'nǐ hǎo', 'OK'], ['ni3 hao3', 'nǐ hǎo', 'OK'], ['nǐhǎo', 'nǐ hǎo', 'OK'], ['ni2hao3', 'nǐ hǎo', 'TONE'],
  ['nihau', 'nǐ hǎo', 'WRONG'], ['', 'nǐ hǎo', 'WRONG'], ['nv', 'nǚ', 'OK'], ['nü3', 'nǚ', 'OK'], ['nu:3', 'nǚ', 'OK'], ['nu3', 'nǚ', 'WRONG'],
  ['ma1ma', 'māma', 'OK'], ['ma1ma5', 'māma', 'OK'], ["xi'an", 'Xī’ān', 'OK'], ['XIE4XIE', 'xiè xie', 'OK'],
]
const search = [
  ['Học sinh', 'hoc sinh'], ['đường; phố', 'duong pho'], ['ĐI', 'di'], ['tốt, hay, khoẻ', 'tot hay khoe'], ['  (trợ từ)  ', 'tro tu'], ['ưu ơ ă â ê ô', 'uu o a a e o'], ['', ''],
]
const old = [{ level: 1, lesson: 1, completedAt: 100, bestScore: 90 }, { level: 1, lesson: 2, completedAt: 200, bestScore: 75 }]
const layout = [{ level: 1, lesson: 1, words: ['你', '好'] }, { level: 1, lesson: 2, words: ['我', '吗'] }, { level: 2, lesson: 1, words: ['书'] }, { level: 8, lesson: 1, words: [] }]
const remap = [
  { name: 'người mới', old: [], addedAt: { 你: 1 }, layout, lessons: [], flags: [] },
  {
    name: 'xong một phần', old, addedAt: { 你: 110, 好: 120, 我: 130 }, layout,
    lessons: [{ level: 1, lesson: 1, completedAt: 120, bestScore: 83 }],
    flags: [{ key: 'old:1-1:90', value: 100 }, { key: 'old:1-2:75', value: 200 }, { key: 'xp_lessons', value: 1 }],
  },
  {
    name: 'bài mới nhiều hơn bài cũ', old: old.slice(0, 1), addedAt: { 你: 1, 好: 2, 我: 3, 吗: 4, 书: 5 }, layout,
    lessons: [{ level: 1, lesson: 1, completedAt: 2, bestScore: 90 }, { level: 1, lesson: 2, completedAt: 4, bestScore: 90 }, { level: 2, lesson: 1, completedAt: 5, bestScore: 90 }],
    flags: [{ key: 'old:1-1:90', value: 100 }, { key: 'xp_lessons', value: 0 }],
  },
]
const path = ['v1', 'g1', 'v2', 'r1', 'v3', 'g2']
const next = [
  { name: 'người mới', path, since: 100, done: {}, want: 'v1' },
  { name: 'vừa chuyển: bỏ qua mốc cũ, vào bài từ vựng đầu chưa xong', path, since: 100, done: { v1: 50, v3: 60 }, want: 'v2' },
  { name: 'học tiếp sau mốc xa nhất', path, since: 100, done: { v1: 50, v2: 150 }, want: 'r1' },
  { name: 'mục mới chèn phía trước không kéo lùi', path, since: 100, done: { v1: 120, v2: 150, r1: 160 }, want: 'v3' },
  { name: 'hết phía sau thì quay lại mục bỏ sót', path, since: 100, done: { v1: 120, v2: 150, r1: 160, v3: 170, g2: 180 }, want: 'g1' },
  { name: 'đọc trước một mục ở xa không làm nhảy cóc', path, since: 100, done: { v1: 120, g2: 150 }, want: 'g1' },
  { name: 'chỉ đọc bài ở xa, chưa học từ vựng', path, since: 100, done: { g2: 150 }, want: 'v1' },
  { name: 'xong hết', path: ['v1'], since: 0, done: { v1: 5 }, want: null },
]
// Đề thi: đủ các dạng câu; HSK 1–2 dùng [từ, pinyin].
const { sectionScores, average, sameText, hanCount } = await app.load('exam')
const paper = [
  { n: 'Nghe', m: 12, p: [
    { k: 'judge', h: '', g: [{ i: [{ a: [['男', '你好。']], q: '🍎', o: ['✓', '✗'], r: 0 }, { q: '🐶', o: ['✓', '✗'], r: 1 }] }] },
    { k: 'pick', h: '', g: [{ a: [['女', '几点了？'], ['男', '三点。']], i: [{ s: '现在几点？', o: ['三点', '四点', '五点'], r: 0 }] }] },
  ] },
  { n: 'Đọc', m: 20, p: [
    { k: 'match', h: '', g: [{ b: [[['我', 'wǒ'], ['很', 'hěn'], ['好', 'hǎo']], [['谢谢', 'xièxie']]], i: [{ q: [['你', 'nǐ'], ['好', 'hǎo'], ['吗', 'ma'], ['？', '']], r: 0 }, { q: 'x', r: 1 }] }] },
    { k: 'order', h: '', g: [{ t: ['一\n二'], b: ['1', '2', '3'], i: [{ r: 2 }] }] },
  ] },
  { n: 'Viết', m: 15, p: [
    { k: 'type', h: '', g: [{ i: [{ q: '（péng you）', x: '朋友' }, { q: '（shū）', x: '书' }] }] },
    { k: 'short', h: '', g: [{ i: [{ q: '他去哪儿？', x: '他去学校。' }, { q: '几个人？', x: '三个人' }] }] },
    { k: 'write', h: '', g: [{ i: [{ q: '🌧️', w: '雨', x: '下雨了。' }, { q: '题目', n: 80, x: '…' }] }] },
    { k: 'speak', h: '', g: [{ i: [{ q: '介绍自己', x: '我叫…' }] }] },
  ] },
]
const exam = {
  paper,
  cases: [
    { name: 'bỏ trống', answers: {}, self: {} },
    { name: 'trắc nghiệm và gõ chữ', answers: { '0.0.0.0': 0, '0.0.0.1': 0, '0.1.0.0': 0, '1.0.0.0': 0, '1.0.0.1': 1, '1.1.0.0': 1, '2.0.0.0': ' 朋友。', '2.0.0.1': '朋', '2.1.0.0': '他去学校', '2.1.0.1': '三人' }, self: {} },
    { name: 'tự chấm', answers: { '2.1.0.0': '他去学校', '2.2.0.0': '下雨了' }, self: { '2.1.0.0': 0, '2.1.0.1': 1, '2.2.0.0': 0.75, '2.2.0.1': 0.5, '2.3.0.0': 1 } },
    { name: 'đúng hết', answers: { '0.0.0.0': 0, '0.0.0.1': 1, '0.1.0.0': 0, '1.0.0.0': 0, '1.0.0.1': 1, '1.1.0.0': 2, '2.0.0.0': '朋友', '2.0.0.1': '书' }, self: { '2.1.0.0': 1, '2.1.0.1': 1, '2.2.0.0': 1, '2.2.0.1': 1, '2.3.0.0': 1 } },
  ].map((c) => { const scores = sectionScores(paper, c.answers, c.self); return { ...c, scores, average: average(scores) } }),
  same: [['你好！', '你好', true], [' 你 好 ', '你好。', true], ['', '', false], ['。', '。', false], ['你', '你好', false]].map(([a, b, want]) => { if (sameText(a, b) !== want) throw Error(a); return [a, b, want] }),
  han: [['我有2个apple，很好。', 5], ['', 0]].map(([s, n]) => { if (hanCount(s) !== n) throw Error(s); return [s, n] }),
}
const { syllableKey } = await app.load('audio')
const syllables = [['mǎ', 'ma3'], ['lǜ', 'lv4'], ['nǚ', 'nv3'], ['ma', 'ma5'], ['ér', 'er2'], ['Xī', 'xi1']].map(([a, b]) => { if (syllableKey(a) !== b) throw Error(a); return [a, b] })
// Kho từ vựng: [chữ, pinyin không dấu, cấp, chủ đề, từ loại]
const { groupOptions, groupWords, matches } = await app.load('browse')
const words = [['爱', 'ai', 1, 3, 'v,n'], ['八', 'ba', 1, 24, 'm'], ['爸爸', 'baba', 1, 1, 'n'], ['安静', 'anjing', 2, 23, 'a'], ['比', 'bi', 2, 26, 'p,v'], ['安全', 'anquan', 3, 18, 'a,n']]
const brief = (w, i) => ({ id: i + 1, simplified: w[0], pinyin: w[1], pinyinPlain: w[1], meaningVi: '', level: w[2], topic: w[3], pos: w[4] })
const browse = {
  words,
  cases: [[0, '', 0, 'LEVEL'], [0, '', 0, 'CLASS'], [1, '', 0, 'CLASS'], [0, 'n', 0, 'TOPIC'], [0, '', 0, 'LETTER'], [3, 'v', 0, 'TOPIC']].map(([level, cls, topic, by]) => {
    const f = { level, cls, topic }
    return { level, cls, topic, by, options: groupOptions(f), groups: groupWords(words.map(brief).filter((w) => matches(f, w)), by).map((g) => ({ key: g.key, words: g.words.map((w) => w.simplified) })) }
  }),
}
// Chấm câu (nghe chép, luyện nói) và điểm thi nói
const { matchScore } = await app.load('match')
const { isPunct, sameSound, speakScore, speakTimes } = await app.load('extras')
const py = { 我: 'wo3', 你: 'ni3', 是: 'shi4', 十: 'shi2', 事: 'shi4' }
const match = [
  ['她是我朋友。', '他是我朋友', false], ['我想喝茶。', '我喝茶', false], ['我想喝茶。', '我想喝一杯茶', false], ['今天很冷。', '', false],
  ['你是我朋友', '你事我朋友', true], ['你是我朋友', '你十我朋友', true], ['OK，好的', '好的', false],
].map(([zh, got, byPinyin]) => { const [flags, score] = matchScore(sameSound(zh), sameSound(got), new Map(Object.entries(py)), byPinyin); return { zh, got, byPinyin, flags, score } })
const kinds = { 3: [...Array(8).fill('repeat'), ...Array(5).fill('photo'), 'answer', 'answer'], 4: ['retell', 'retell', 'story', 'answer', 'answer'] }
const speak = {
  py, match,
  punct: ['。', '，', '你好', '3', '……', '？”', 'A'].map((t) => [t, isPunct(t)]),
  times: [3, 4, 5, 6].flatMap((l) => ['repeat', 'photo', 'retell', 'story', 'answer'].map((k) => [l, k, ...speakTimes(l, k)])),
  scores: [[3, () => 2], [3, (i) => i % 3], [3, () => 1], [4, () => 2], [4, (i) => (i ? 1 : 0)], [6, () => 0]].map(([level, f]) => {
    const ks = kinds[level === 3 ? 3 : 4]
    const grades = ks.map((_, i) => f(i))
    return { level, kinds: ks, grades, score: speakScore(level, ks.map((t) => ({ t })), grades) }
  }),
}
// Chia câu thành bài: [từ, chủ đề, từ loại, chặng, câu]
const S = await app.load('sets')
const refs = Array.from({ length: 48 }, (_, i) => ({ id: i + 1, wordId: 1 + (i >> 1), topic: 1 + (i % 3), pos: ['n', 'v,n', 'a', 'd'][(i >> 1) % 4], unitNo: 1 + (i >> 4), zh: i === 7 ? '句1' : `句${i + 1}` }))
const ordered = S.orderRefs(refs)
const sets = {
  refs: refs.map((r) => [r.wordId, r.topic, r.pos, r.unitNo, r.zh]),
  ordered: ordered.map((r) => r.id),
  groups: ['T', 'C', 'U'].flatMap((by) => S.groupRefs(ordered, by)),
  few: S.groupRefs(ordered.slice(0, 14), 'T').map((g) => g.key),
  options: S.setByOptions(refs), many: S.setByOptions(refs.map((r, i) => ({ ...r, unitNo: i }))),
  sizes: [1, 5, 14, 15, 25, 47, 299, 1000].map((n) => [n, S.splitSets(Array.from({ length: n }, (_, i) => i)).map((x) => x.length)]),
  key: S.setFlagKey('lc', 3, 'T', '12', 4),
  words: [799, 850].map((n) => [n, S.splitSets(Array.from({ length: n }, (_, i) => i), S.MAX_WORD_SETS).map((x) => x.length)]),
  near: ['但是', '着', '汉语'].map((w) => [w, S.nearWords(w)]),
  grammar: (() => {
    const g = [
      { id: 60, level: 4, afterLesson: 9, orderNo: 1, title: 'a', pattern: '即使 / 哪怕 + giả thiết, (Chủ ngữ) + 也 + kết quả', body: '', examples: JSON.stringify([{ zh: '即使 下雨 ， 我 也 去 。', py: 'p', vi: 'v' }, { zh: '我 去 。', py: 'p2', vi: 'v2' }]) },
      { id: 90, level: 6, afterLesson: 3, orderNo: 1, title: 'b', pattern: 'Số + Lượng từ', body: '', examples: JSON.stringify([{ zh: '三 本 书 。', py: 'p', vi: 'v' }]) },
    ]
    const l = [{ level: 4, lesson: 9, unitNo: 7 }, { level: 6, lesson: 3, unitNo: 13 }]
    return { in: g.map((x) => [x.id, x.level, x.afterLesson, x.pattern, x.examples]), lessons: l.map((x) => [x.level, x.lesson, x.unitNo]),
      out: S.grammarSentences(g, l).map((x) => [x.ref.id, x.ref.wordId, x.ref.unitNo, x.ref.zh, x.row.seg, x.row.word, x.row.translation, x.keys.join(',')]) }
  })(),
}
const backup = {
  app: 'hoctiengtrung', version: 1, exportedAt: START,
  cards: [
    { key: 'w:学习', due: START + D, stability: 3.25, difficulty: 5.5, reps: 2, lapses: 1, state: 2, step: 0, lastReview: START, addedAt: START - D, suspended: false },
    { key: 'c:7', due: START, stability: 0, difficulty: 0, reps: 0, lapses: 0, state: 0, step: 0, lastReview: 0, addedAt: START, suspended: true },
  ],
  logs: [{ cardKey: 'w:学习', rating: 3, reviewedAt: START, day: '2023-11-14', stateBefore: 1, scheduledDays: 1 }],
  custom: [{ id: 7, simplified: '芒果', pinyin: 'mángguǒ', meaning: 'xoài', note: 'chợ', createdAt: START }],
  lessons: [{ level: 1, lesson: 1, completedAt: START, bestScore: 90 }],
  flags: [{ key: 'pinyin_done', value: START }, { key: 'g:1', value: START }],
}
writeFileSync(resolve(import.meta.dirname, '../../tools/testdata/vectors.json'), JSON.stringify({ fsrs, pinyin, search, remap, next, exam, syllables, browse, speak, sets, backup }, null, 1) + '\n')
await app.close()
