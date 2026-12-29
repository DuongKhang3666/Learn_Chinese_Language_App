// Gom danh sách dài thành nhóm mở / đóng. Bản Android: data/Folds.kt (giữ 1:1).

/** Nhóm lớn của 28 chủ đề: tên và id chủ đề cuối cùng của nhóm. Trùng với GROUPS trong tools/topic_lessons.py. */
const TOPIC_FAMILIES: [name: string, last: number][] = [
  ['Con người, cảm xúc', 4], ['Đời sống hằng ngày', 9], ['Học tập, công việc', 13],
  ['Văn hoá, xã hội', 18], ['Giao tiếp, hành động', 22], ['Mô tả, nối ý', 28],
]
export const topicFamily = (id: number) => (TOPIC_FAMILIES.find(([, last]) => id <= last) ?? TOPIC_FAMILIES[TOPIC_FAMILIES.length - 1])[0]

/** Tên chặng từ HSK 4: "Vòng 2 · Ăn uống" → ["Vòng 2", "Ăn uống"]. Chặng của HSK 1–3 không có vòng → null. */
export function splitRound(unit: string): [round: string, name: string] | null {
  const i = unit.indexOf(' · ')
  return unit.startsWith('Vòng ') && i > 0 ? [unit.slice(0, i), unit.slice(i + 3)] : null
}

/** Danh sách từ chừng này dòng trở xuống thì để nguyên, không chia. */
export const FOLD_FROM = 16

/** Chia đều n dòng thành các đoạn không quá size, để đoạn cuối không bị lẻ vài dòng: [đầu, cuối) tính từ 0. */
export function evenRanges(n: number, size: number): [from: number, to: number][] {
  const k = Math.max(1, Math.ceil(n / size))
  return Array.from({ length: k }, (_, i) => [Math.floor((i * n) / k), Math.floor(((i + 1) * n) / k)])
}

/** Gom theo khoá, giữ thứ tự gặp lần đầu. */
export function groupInOrder<T, K>(list: T[], key: (t: T) => K): [K, T[]][] {
  const m = new Map<K, T[]>()
  for (const x of list) {
    const k = key(x)
    const arr = m.get(k)
    if (arr) arr.push(x)
    else m.set(k, [x])
  }
  return [...m]
}
