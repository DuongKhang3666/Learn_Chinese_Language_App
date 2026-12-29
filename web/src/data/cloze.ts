/** Các từ nằm ở chỗ trống ＿＿ của [text], tìm trong câu đủ [full]; null khi hai câu không khớp. Bản Android: clozeFills trong ui/components/Transitions.kt */
export function clozeFills(text: string, full: string): string[] | null {
  const esc = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  const m = new RegExp(`^${text.split('＿＿').map(esc).join('(.+?)')}$`, 'u').exec(full)
  return m ? m.slice(1) : null
}
