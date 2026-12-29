import type { ReviewMode } from './settings'

/** Chiều hỏi thực tế của một thẻ: chế độ Trộn đổi chiều theo thẻ và theo số lần đã ôn. Port từ Android. */
export function effectiveMode(mode: ReviewMode, key: string, reps: number): ReviewMode {
  if (mode !== 'MIXED') return mode
  const modes: ReviewMode[] = ['ZH_TO_VI', 'VI_TO_ZH', 'LISTEN']
  let sum = 0
  for (let i = 0; i < key.length; i++) sum += key.charCodeAt(i)
  return modes[(sum + reps) % modes.length]
}

const MARKS = ['\u0304', '\u0301', '\u030C', '\u0300']
const DIAERESIS = '\u0308'

/** Tách pinyin thành chuỗi chữ cái không dấu (ü = v) và dãy thanh (dấu thanh hoặc số 1–4). */
function parse(s: string) {
  let letters = ''
  const tones: number[] = []
  let hasTone = false
  for (const c of s.toLowerCase().replace(/u:/g, 'ü').normalize('NFD')) {
    const m = MARKS.indexOf(c)
    if (m >= 0) { tones.push(m + 1); hasTone = true }
    else if (c === DIAERESIS) { if (letters.endsWith('u')) letters = letters.slice(0, -1) + 'v' }
    else if (c >= '1' && c <= '5') { if (c !== '5') tones.push(Number(c)); hasTone = true }
    else if (c >= 'a' && c <= 'z') letters += c
  }
  return { letters, tones, hasTone }
}

export type PinyinVerdict = 'OK' | 'TONE' | 'WRONG'

/**
 * So pinyin người học gõ với pinyin đúng. Không gõ thanh thì chỉ so chữ cái; gõ thanh (số "hao3"
 * hoặc dấu) thì so cả thanh, thanh nhẹ bỏ qua.
 */
export function checkPinyin(input: string, target: string): PinyinVerdict {
  const a = parse(input)
  const b = parse(target)
  if (!a.letters || a.letters !== b.letters) return 'WRONG'
  if (!a.hasTone || a.tones.join() === b.tones.join()) return 'OK'
  return 'TONE'
}

const sandhi = (p: string) => p.normalize('NFC').replace(/y[íì]/g, 'yī').replace(/bú/g, 'bù')

/**
 * Các cách đọc cùng âm khác thanh (đổi thanh của một âm tiết), dùng làm đáp án nhiễu.
 * Bỏ những cách trùng với biến điệu khi nói (nǐ hǎo → ní hǎo, 一半 → yíbàn) vì nghe cũng đúng.
 */
export function toneVariants(pinyin: string, hanzi = ''): string[] {
  const d = pinyin.normalize('NFD')
  const out = new Set<string>()
  ;[...d].forEach((c, i, arr) => {
    const m = MARKS.indexOf(c)
    if (m < 0) return
    const next = arr.slice(i + 1).find((x) => MARKS.includes(x))
    MARKS.forEach((other, j) => {
      if (j !== m && !(m === 2 && j === 1 && next === c)) out.add([...arr.slice(0, i), other, ...arr.slice(i + 1)].join('').normalize('NFC'))
    })
  })
  out.delete(pinyin.normalize('NFC'))
  return /[一不]/.test(hanzi) && hanzi.length > 1 ? [...out].filter((v) => sandhi(v) !== sandhi(pinyin)) : [...out]
}
