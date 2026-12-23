// Logic dùng chung với Android: cùng bộ số liệu tools/testdata/vectors.json (xem app/src/test).
import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { loadApp, vectors } from './load.mjs'

let app, fsrs, pinyin, layout, exam, audio
before(async () => {
  app = await loadApp()
  fsrs = await app.load('fsrs')
  pinyin = await app.load('pinyinCheck')
  layout = await app.load('layout')
  exam = await app.load('exam')
  audio = await app.load('audio')
})
after(() => app.close())

test('FSRS: chuỗi ôn cho đúng lịch, độ ổn định, độ khó', () => {
  for (const seq of vectors.fsrs) {
    const f = new fsrs.Fsrs(seq.retention)
    let card = fsrs.newCard('w:好', seq.start)
    for (const s of seq.steps) {
      card = f.review(card, s.rating, s.at).card
      assert.equal(card.due, s.due); assert.equal(card.state, s.state); assert.equal(card.step, s.step); assert.equal(card.lapses, s.lapses)
      assert.ok(Math.abs(card.stability - s.stability) < 1e-6 && Math.abs(card.difficulty - s.difficulty) < 1e-6)
    }
  }
})

test('FSRS: Quên ≤ Khó ≤ Được ≤ Dễ, và nhớ mục tiêu thấp hơn thì giãn hơn', () => {
  const now = 1_700_000_000_000
  let card = fsrs.newCard('w:好', now)
  for (const at of [now, now + 6e5, now + 4 * 864e5]) card = new fsrs.Fsrs().review(card, 3, at).card
  const p = new fsrs.Fsrs().preview(card, card.due)
  assert.deepEqual([...p].sort((a, b) => a - b), p)
  assert.ok(new fsrs.Fsrs(0.8).intervalDays(10) > new fsrs.Fsrs(0.95).intervalDays(10))
  assert.equal(new fsrs.Fsrs(0.9).intervalDays(10), 10)
})

test('Chấm pinyin gõ tay', () => {
  for (const [input, target, want] of vectors.pinyin) assert.equal(pinyin.checkPinyin(input, target), want, `${input} / ${target}`)
})

test('Đáp án nhiễu đổi thanh: khác bản gốc, không trùng', () => {
  const v = pinyin.toneVariants('nǐ hǎo')
  assert.equal(v.length, 6); assert.equal(new Set(v).size, 6); assert.ok(!v.includes('nǐ hǎo'))
  assert.deepEqual(pinyin.toneVariants('ma'), [])
})

test('Bỏ dấu tiếng Việt để tra từ', () => {
  for (const [input, want] of vectors.search) assert.equal(layout.toSearchText(input), want)
})

test('Chuyển tiến độ sang cách xếp bài mới', () => {
  for (const c of vectors.remap) {
    const r = layout.remapLessons(c.old, new Map(Object.entries(c.addedAt)), c.layout)
    assert.deepEqual(r.lessons, c.lessons, c.name)
    assert.deepEqual(r.flags, c.flags, c.name)
  }
})

test('Kho từ vựng: lọc và chia nhóm', async () => {
  const b = await app.load('browse')
  const words = vectors.browse.words.map((w, i) => ({ id: i + 1, simplified: w[0], pinyin: w[1], pinyinPlain: w[1], meaningVi: '', level: w[2], topic: w[3], pos: w[4] }))
  for (const { by, options, groups, ...f } of vectors.browse.cases) {
    assert.deepEqual(b.groupOptions(f), options)
    assert.deepEqual(b.groupWords(words.filter((w) => b.matches(f, w)), by).map((g) => ({ key: g.key, words: g.words.map((w) => w.simplified) })), groups)
  }
  assert.equal(b.classLabel('n,v'), 'Danh từ, động từ')
})

test('Mục học tiếp theo', () => {
  for (const c of vectors.next) {
    const got = layout.nextAfterFrontier(c.path, c.since, (x) => x.startsWith('v'), (x) => c.done[x] ?? null)
    assert.equal(got, c.want, c.name)
  }
})

test('Đề thi: điểm từng phần, trọng số, câu tự chấm', () => {
  const x = vectors.exam
  for (const c of x.cases) {
    const scores = exam.sectionScores(x.paper, c.answers, c.self)
    assert.deepEqual(scores, c.scores, c.name)
    assert.equal(exam.average(scores), c.average, c.name)
  }
  assert.deepEqual(x.cases.at(-1).scores, [100, 100, 100])
  for (const [a, b, want] of x.same) assert.equal(exam.sameText(a, b), want)
  for (const [s, n] of x.han) assert.equal(exam.hanCount(s), n)
})

test('Khoá âm tiết của bản ghi âm', () => {
  for (const [py, key] of vectors.syllables) assert.equal(audio.syllableKey(py), key)
})
