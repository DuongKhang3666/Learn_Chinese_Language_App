// Sao lưu / khôi phục và chuyển tiến độ cũ, chạy với content.db thật.
import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { loadApp, vectors } from './load.mjs'

let app, backup, content, repo, user
before(async () => {
  app = await loadApp()
  content = await app.load('content'); repo = await app.load('repo'); user = await app.load('user'); backup = await app.load('backup')
  await content.openContent(() => {})
})
after(() => app.close())

test('Lộ trình: đủ cấp, không trùng, mỗi bài từ vựng có đúng số từ', () => {
  const path = repo.path()
  assert.equal(new Set(path.map(repo.itemKey)).size, path.length)
  const vocab = path.filter((p) => p.kind === 'vocab')
  assert.deepEqual([...new Set(vocab.map((p) => p.level))], [1, 2, 3, 4, 5, 6, 7, 8])
  for (const p of vocab) assert.equal(repo.lessonWords(p.level, p.lesson).length, p.wordCount)
  for (const p of vocab.filter((p) => p.level <= 3)) assert.ok(p.title && p.unit)
  // Không bài ngữ pháp / bài đọc nào rơi khỏi lộ trình.
  assert.equal(path.length - vocab.length, content.content.grammarAll().length + content.content.readingsAll().length)
})

test('Sao lưu rồi khôi phục giữ nguyên dữ liệu', async () => {
  await backup.importJson(JSON.stringify(vectors.backup))
  const first = JSON.parse(backup.exportJson())
  await backup.importJson(JSON.stringify(first))
  const second = JSON.parse(backup.exportJson())
  delete first.exportedAt; delete second.exportedAt
  assert.deepEqual(second, first)
  assert.deepEqual(first.cards, vectors.backup.cards)
  assert.deepEqual(first.logs, vectors.backup.logs)
  assert.deepEqual(first.custom, vectors.backup.custom)
})

test('File sao lưu bản cũ: thẻ giữ nguyên, bài được tính lại, XP không tụt', async () => {
  const xpInfo = (await app.load('xp')).xpInfo
  // Học đủ mọi từ của bài 1 mới, thiếu các bài khác; bản cũ ghi 3 bài đã xong.
  const words = content.content.lessonWords(1, 1).map((w) => w.simplified)
  const t = 1_700_000_000_000
  const old = {
    ...vectors.backup, logs: [], flags: [],
    cards: words.map((w) => ({ ...vectors.backup.cards[0], key: `w:${w}`, state: 2, addedAt: t })),
    lessons: [1, 2, 3].map((lesson) => ({ level: 1, lesson, completedAt: t, bestScore: 80 })),
  }
  await backup.importJson(JSON.stringify(old))
  assert.equal(user.cards.size, words.length)
  assert.ok(repo.isLessonDone(1, 1)); assert.ok(!repo.isLessonDone(1, 2)); assert.equal(user.lessons.size, 1)
  assert.equal(user.flags.get('xp_lessons'), 2)
  assert.equal(user.flags.get('old:1-3:80'), t)
  const next = repo.nextItem()
  assert.deepEqual([next.kind, next.level, next.lesson], ['vocab', 1, 2])
  const xp = xpInfo().total
  repo.migrateLayout() // chạy lại không đổi gì
  assert.equal(user.lessons.size, 1); assert.equal(xpInfo().total, xp)
})

test('Mọi từ có từ loại hợp lệ; chia nhỏ dần không còn nhóm dài', async () => {
  const b = await app.load('browse')
  const words = content.content.wordBriefs()
  const codes = new Set(b.WORD_CLASSES.map((c) => c.code))
  assert.deepEqual(words.filter((w) => b.classesOf(w).some((c) => !codes.has(c))), [])
  for (const c of codes) assert.ok(words.some((w) => b.classesOf(w).includes(c)), c)
  // Chọn đủ cấp, từ loại, chủ đề rồi thì mỗi chữ cái đầu không quá hai lần bấm "Xem thêm".
  for (const l of b.groupWords(words, 'LEVEL')) for (const c of b.groupWords(l.words, 'CLASS')) for (const t of b.groupWords(c.words, 'TOPIC'))
    for (const x of b.groupWords(t.words, 'LETTER')) assert.ok(x.words.length <= b.GROUP_LIMIT * 2, [l.key, c.key, t.key, x.key, x.words.length].join())
})

test('File lạ thì báo lỗi, không xoá tiến độ', async () => {
  const n = user.cards.size
  await assert.rejects(backup.importJson('{"app":"khac"}'))
  await assert.rejects(backup.importJson('không phải json'))
  assert.equal(user.cards.size, n)
})

test('Tra từ không dấu và có dấu', () => {
  const has = (q, w) => assert.ok(repo.search(q).some((r) => r.hanzi === w), `${q} → ${w}`)
  has('hoc sinh', '学生'); has('học sinh', '学生'); has('ni hao', '你好'); has('你好', '你好'); has('nihao', '你好')
  assert.equal(repo.search('xuexi')[0].hanzi, '学习') // khớp trọn pinyin đứng trước khớp một phần
})
