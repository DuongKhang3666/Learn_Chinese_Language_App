// Logic dùng chung với Android: cùng bộ số liệu tools/testdata/vectors.json (xem app/src/test).
import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { readFileSync } from 'node:fs'
import { loadApp, vectors } from './load.mjs'
import { synth } from './tone-synth.mjs'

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
  assert.equal(v.length, 5); assert.equal(new Set(v).size, 5); assert.ok(!v.includes('nǐ hǎo') && !v.includes('ní hǎo'))
  assert.deepEqual(pinyin.toneVariants('yī bàn', '一半').filter((x) => /y[íì]/.test(x)), [])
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

test('chia câu thành bài theo cấp: thứ tự, nhóm, cỡ bài', async () => {
  const S = await app.load('sets')
  const v = vectors.sets
  const refs = v.refs.map(([wordId, topic, pos, unitNo, zh], i) => ({ id: i + 1, wordId, topic, pos, unitNo, zh }))
  const ordered = S.orderRefs(refs)
  assert.deepEqual(ordered.map((r) => r.id), v.ordered)
  assert.deepEqual(['T', 'C', 'U'].flatMap((by) => S.groupRefs(ordered, by)), v.groups)
  assert.deepEqual(S.groupRefs(ordered.slice(0, 14), 'T').map((g) => g.key), v.few)
  assert.deepEqual([S.setByOptions(refs), S.setByOptions(refs.map((r, i) => ({ ...r, unitNo: i })))], [v.options, v.many])
  for (const [n, sizes] of v.sizes) {
    const parts = S.splitSets(Array.from({ length: n }, (_, i) => i))
    assert.deepEqual(parts.map((x) => x.length), sizes)
    assert.deepEqual(parts.flat(), Array.from({ length: Math.min(n, S.MAX_SETS * S.SET_SIZE) }, (_, i) => i))
  }
  assert.equal(S.setFlagKey('lc', 3, 'T', '12', 4), v.key)
  for (const [n, sizes] of v.words) assert.deepEqual(S.splitSets(Array.from({ length: n }, (_, i) => i), S.MAX_WORD_SETS).map((x) => x.length), sizes)
  for (const [w, want] of v.near) assert.deepEqual(S.nearWords(w), want, w)
  const items = v.grammar.in.map(([id, level, afterLesson, pattern, examples]) => ({ id, level, afterLesson, orderNo: 1, title: '', pattern, body: '', examples }))
  const lessons = v.grammar.lessons.map(([level, lesson, unitNo]) => ({ level, lesson, unitNo }))
  assert.deepEqual(S.grammarSentences(items, lessons).map((x) => [x.ref.id, x.ref.wordId, x.ref.unitNo, x.ref.zh, x.row.seg, x.row.word, x.row.translation, x.keys.join(',')]), v.grammar.out)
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

test('Ô ghép từ: xếp hàng và chỗ thả', async () => {
  const { flow, dropAt } = await app.load('tiles')
  const w = [40, 60, 50, 40]
  assert.deepEqual(flow(w, 110, 8, 50, false).at, [[0, 0], [48, 0], [0, 50], [58, 50]])
  assert.deepEqual(flow(w, 110, 8, 50, true).at, [[1, 0], [49, 0], [6, 50], [64, 50]])
  assert.equal(flow([], 110, 8, 50, true).rows, 0)
  // trước chữ đầu, giữa hai chữ, cuối hàng 1, đầu hàng 2, sau chữ cuối, dưới cùng, phía trên khung
  const at = [[5, 10], [45, 10], [109, 10], [5, 60], [109, 60], [5, 300], [5, -20]]
  assert.deepEqual(at.map(([x, y]) => dropAt(w, 110, 8, 50, x, y)), [0, 1, 2, 2, 4, 4, 0])
  assert.equal(dropAt([], 110, 8, 50, 5, 5), 0)
})

test('Câu có chỗ trống: tìm từ ở chỗ trống', async () => {
  const { clozeFills } = await app.load('cloze')
  assert.deepEqual(clozeFills('弟弟比他＿＿高。', '弟弟比他更高。'), ['更'])
  assert.deepEqual(clozeFills('＿＿很累，＿＿很高兴。', '虽然很累，但是很高兴。'), ['虽然', '但是'])
  assert.deepEqual(clozeFills('你好(A)＿＿？', '你好(A)吗？'), ['吗'])
  assert.equal(clozeFills('他＿＿高。', '弟弟比他更高。'), null)
})

test('Hướng dẫn sử dụng: nút nào cũng mở được màn có thật', async () => {
  const { guide } = await app.load('guide')
  const { match } = await import('./routes.mjs')
  assert.deepEqual(guide.map((s) => s.id), ['start', 'review', 'pinyin', 'practice', 'tips', 'backup', 'sound'])
  const links = guide.flatMap((s) => s.blocks).flatMap((b) => b.go ?? []).map((g) => g[2])
  assert.ok(links.length > 15)
  assert.deepEqual(links.filter((l) => !match(l)), [])
  // Đường dẫn vào thẳng một phần của Cài đặt: phần đó phải có thật.
  const { readFileSync } = await import('node:fs')
  const settings = readFileSync(new URL('../src/screens/Settings.tsx', import.meta.url), 'utf8')
  assert.deepEqual(links.filter((l) => l.startsWith('/settings/') && !settings.includes(`head('${l.slice(10)}')`)), [])
})

test('Gom danh sách: chủ đề, vòng, đoạn đều nhau', async () => {
  const F = await app.load('folds')
  assert.deepEqual([1, 4, 5, 9, 10, 13, 14, 18, 19, 22, 23, 28].map(F.topicFamily), ['Con người, cảm xúc', 'Đời sống hằng ngày', 'Học tập, công việc', 'Văn hoá, xã hội', 'Giao tiếp, hành động', 'Mô tả, nối ý'].flatMap((x) => [x, x]))
  assert.deepEqual(F.splitRound('Vòng 2 · Đời sống hằng ngày'), ['Vòng 2', 'Đời sống hằng ngày'])
  assert.equal(F.splitRound('Chào hỏi, làm quen'), null)
  assert.deepEqual(F.evenRanges(38, 10), [[0, 9], [9, 19], [19, 28], [28, 38]])
  assert.deepEqual(F.evenRanges(7, 10), [[0, 7]])
  assert.deepEqual(F.groupInOrder([3, 1, 3, 2, 1], (x) => x), [[3, [3, 3]], [1, [1, 1]], [2, [2]]])
})

test('Chấm thanh điệu: dò cao độ, quãng giọng, nhận thanh giống Android', async () => {
  const P = await app.load('pitch')
  const model = JSON.parse(readFileSync(new URL('../../app/src/main/assets/tones.json', import.meta.url), 'utf8'))
  const v = vectors.pitch
  const near = (a, b, e = 0.002) => { assert.equal(a.length, b.length); a.forEach((x, i) => assert.ok(Math.abs(x - b[i]) <= e, `${x} ≠ ${b[i]}`)) }
  let hist = []
  for (const w of v.words) {
    const t = P.track(synth(w.syl, w.gap))
    near(t.st, w.st)
    hist = P.addRange(hist, t)
    near(P.rangeOf(hist), w.range)
    const c = P.contour(t, P.rangeOf(hist))
    assert.equal(c.x.length, w.len)
    const g = P.guessTones(c, w.syl.length, w.tones[1] === 5, model)
    assert.deepEqual(g.map((x) => x.span), w.spans)
    const marks = P.spoken(w.tones).filter((x) => x < 5).map((k, i) => P.judge(g[i], k))
    assert.deepEqual(marks, w.marks)
    assert.equal(P.toneScore(marks), w.points)
  }
  // Im lặng thì không chấm.
  assert.equal(P.contour(P.track(new Float32Array(16000)), [24, 5]), null)
  for (const [zh, py, want] of v.items) assert.deepEqual(P.toneItem(zh, py), want)
  for (const [k, name] of v.names) assert.equal(P.toneGroupName(k), name)
  near(P.toneShape(model, [3, 1]).flat(), v.shape.flat(), 1e-9)
  assert.deepEqual(v.groups.map((g) => g.key), ['3', '11', '24'])
  for (const [levels, step, st] of v.clips) assert.equal(P.clipState(levels, step), st)
  assert.deepEqual(v.clips.map((c) => c[2]), ['wait', 'silent', 'speaking', 'speaking', 'end', 'end', 'silent', 'wait'])
  for (const [py, want] of v.marked) assert.equal(P.markTone(py), want)
  assert.deepEqual(v.marked.map((m) => m[1]).join(' '), 'hǎo nǚ guì liú xué dōu de ér lüè shuǐ m')
  for (const [seg, py, want] of v.chunks) assert.deepEqual(P.toneChunks(seg, py), want)
  assert.deepEqual(v.chunks[1][2].map((c) => c.zh), ['个', '纸箱', '大', '复印', '机', '在', '会议', '室', '我', '说', '去'])
})

test('Đóng vai: chia lượt và chọn phương án nghe được giống Android', async () => {
  const X = await app.load('extras')
  const M = await app.load('match')
  for (const [who, want] of vectors.talk.turns) assert.deepEqual(X.turnsOf(who.map((w, i) => [w, String(i), '', ''])).map((t) => [t.a.map((l) => Number(l[1])), t.b ? Number(t.b[1]) : -1]), want)
  for (const [zh, py, rd, want] of vectors.talk.read) assert.deepEqual(M.sentencePinyin(zh, py, new Map(Object.entries(rd))), want, zh)
  for (const [zh, py, alts, rd, want] of vectors.talk.best) assert.deepEqual(M.bestMatch(zh, py, alts, new Map(Object.entries(rd))), want)
})
