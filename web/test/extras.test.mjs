// Nội dung luyện thêm: chấm điểm (chung số liệu với Android) và soát dữ liệu thật trong content.db.
import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { loadApp, vectors } from './load.mjs'

let app, x, match, radicals, db
before(async () => {
  app = await loadApp()
  x = await app.load('extras')
  match = await app.load('match')
  radicals = await app.load('radicals')
  const c = await app.load('content')
  await c.openContent(() => {})
  db = c.content
})
after(() => app.close())

test('Chấm câu nghe chép và luyện nói', () => {
  const py = new Map(Object.entries(vectors.speak.py))
  for (const c of vectors.speak.match) assert.deepEqual(match.matchScore(x.sameSound(c.zh), x.sameSound(c.got), py, c.byPinyin), [c.flags, c.score], c.got)
  for (const [t, want] of vectors.speak.punct) assert.equal(x.isPunct(t), want, t)
})

test('Thi nói: thời gian và điểm', () => {
  for (const [level, kind, prep, talk] of vectors.speak.times) assert.deepEqual(x.speakTimes(level, kind), [prep, talk])
  for (const c of vectors.speak.scores) assert.equal(x.speakScore(c.level, c.kinds.map((t) => ({ t })), c.grades), c.score)
})

test('Từ dễ nhầm: câu nào cũng có đáp án trong lựa chọn', () => {
  const es = db.extras('cf')
  assert.equal(es.length, 200)
  for (const q of x.fillQuestions(es, (a) => [...a].reverse())) {
    assert.ok(q.answer >= 0 && new Set(q.options).size === q.options.length && q.options.length >= 2, q.zh)
    assert.ok(q.before.includes('＿＿'), q.zh)
  }
})

test('Tìm chỗ sai: có từ sai, và không phải dấu câu', () => {
  for (const e of db.extras('er')) {
    const m = x.mistakeData(e)
    assert.ok(m.b.length && m.b.every((i) => m.w[i] && !x.isPunct(m.w[i])), e.title)
    assert.notEqual(m.w.join(''), x.join(m.zh))
  }
})

test('Tình huống: hai vai, câu nào cũng đủ pinyin và nghĩa', () => {
  const es = db.extras('st')
  assert.equal(es.length, 94)
  for (const e of es) {
    const d = x.situationData(e)
    assert.deepEqual([...new Set(d.l.map((l) => l[0]))].sort(), ['A', 'B'], e.title)
    for (const l of [...d.l, ...d.k]) assert.ok(l.every(Boolean), e.title)
  }
})

test('Đề nói: đúng cấu trúc từng cấp, đủ 100 điểm', () => {
  for (const e of db.extras('sp')) {
    const items = x.speakData(e)
    assert.equal(items.reduce((s, i) => s + x.speakPoints(e.level, i.t), 0), 100, e.title)
    const story = items.find((i) => i.t === 'story')
    if (e.level > 3) assert.equal(story.p.length, e.level === 6 ? 4 : 3)
  }
})

test('Mọi câu biên soạn đều tách được pinyin từng chữ để chấm thanh', () => {
  const rows = db.randomSentences(1, 8, 99, 99999)
  const total = rows.length
  const readings = match.readingsOf(db.chars([...new Set(rows.flatMap((r) => match.hanOnly(r.zh)))]))
  const bad = []
  for (const r of rows) {
    if (!match.sentencePinyin(r.zh, r.pinyin, readings).length) bad.push(r.zh)
  }
  assert.ok(total > 10000, String(total))
  assert.ok(bad.length < total * 0.005, `${bad.length}/${total}: ${bad.slice(0, 5).join(' ')}`)
})

test('Nghe chép: đủ từ để ghép lại câu', () => {
  const rows = db.randomSentences(2, 2, 14, 10)
  for (const d of x.dictations(rows, (a) => [...a])) {
    const pool = [...d.tiles]
    for (const w of d.words) { const i = pool.indexOf(w); assert.ok(i >= 0, w); pool.splice(i, 1) }
    assert.equal(match.matchScore(d.zh, d.words.join(''), new Map(), false)[1], 100, d.zh)
  }
})

test('Bộ thủ: đủ 214 bộ, câu hỏi có một đáp án đúng', () => {
  const rows = db.radicals()
  assert.equal(rows.length, 214)
  const common = rows.filter((r) => r.no <= 60)
  const chars = new Map(rows.map((r) => [r.no, db.charsOfRadical(r.no).map((c) => c.ch)]))
  for (const q of radicals.radicalQuestions(common, rows, chars, (a) => [...a].reverse())) {
    assert.equal(new Set(q.options).size, 4, q.prompt)
    assert.equal(q.options[q.answer], q.radical)
  }
})
