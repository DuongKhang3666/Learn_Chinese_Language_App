// Thể loại bài đọc (cột readings.kind, gán ở tools/curated/reading_kinds.tsv). Bản Android: data/Readings.kt (giữ 1:1).

export const READING_KINDS: { code: string; label: string; icon: string }[] = [
  { code: 'talk', label: 'Hội thoại', icon: '💬' },
  { code: 'home', label: 'Gia đình, bạn bè', icon: '🏡' },
  { code: 'daily', label: 'Sinh hoạt hằng ngày', icon: '☀' },
  { code: 'study', label: 'Học hành, công việc', icon: '🎓' },
  { code: 'series', label: 'Truyện nhiều phần', icon: '📚' },
  { code: 'fable', label: 'Ngụ ngôn, bài học', icon: '💡' },
  { code: 'culture', label: 'Văn hoá Trung Quốc', icon: '🀄' },
  { code: 'life', label: 'Đời sống và suy ngẫm', icon: '🧠' },
  { code: 'world', label: 'Khoa học, kinh tế, xã hội', icon: '📰' },
  { code: 'debate', label: 'Tranh luận, phỏng vấn', icon: '🎤' },
]

/** Chia bài của một cấp theo thể loại, giữ thứ tự trên lộ trình; thể loại không có bài thì bỏ. */
export const readingGroups = <T extends { kind: string }>(rows: T[]) =>
  READING_KINDS.map((k) => ({ ...k, rows: rows.filter((r) => r.kind === k.code) })).filter((g) => g.rows.length > 0)
