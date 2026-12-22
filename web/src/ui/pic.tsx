import { useState } from 'preact/hooks'

// Hình minh hoạ đóng gói sẵn (public/pic, chép từ assets/pic của Android; tạo bằng tools/build_pics.py).
// Emoji trong dữ liệu chỉ là mã gọi hình nên máy nào cũng hiện giống nhau. "@tên" = ảnh chụp.
// Bản Android: ui/components/Pic.kt (giữ 1:1).

const PIC = /@[a-z0-9-]+|[\u{1F000}-\u{1FAFF}\u2600-\u2604\u2607-\u26FF\u2705\u2708-\u270D\u231A\u23F0\u2744\u27A1\u2B05-\u2B07\u2B50][\uFE0F\u{1F3FB}-\u{1F3FF}]*(?:\u200D[\u{1F000}-\u{1FAFF}\u2600-\u27BF]\uFE0F?)*/gu

export const hasPic = (t: string) => t.search(PIC) >= 0
export const isPhoto = (t: string) => /^@[a-z0-9-]+$/.test(t)
export const picCode = (e: string) => e.startsWith('@') ? e.slice(1) : [...e].filter((c) => c !== '\uFE0F').map((c) => c.codePointAt(0)!.toString(16)).join('-')

/** Chỉ gồm hình, không kèm chữ. */
export const picOnly = (t: string) => hasPic(t) && t.replace(PIC, '').trim() === ''
/** Cỡ hình trong ô đáp án: càng nhiều hình càng nhỏ. */
export const tileSize = (t: string) => { const n = (t.match(PIC) ?? []).length; return isPhoto(t) ? 220 : n === 1 ? 68 : n === 2 ? 38 : 26 }

/** Một hình; thiếu file thì hiện emoji của máy. */
export function Pic({ e, size = 44, alt = '' }: { e: string; size?: number; alt?: string }) {
  const [bad, setBad] = useState(false)
  if (bad) return <span style={{ fontSize: `${size * .8}px`, lineHeight: 1 }}>{e.startsWith('@') ? '🖼️' : e}</span>
  return <img class={e.startsWith('@') ? 'pic photo' : 'pic'} src={`${import.meta.env.BASE_URL}pic/${picCode(e)}.webp`} width={size} height={size} alt={alt} draggable={false} onError={() => setBad(true)} />
}

/** Chuỗi có hình xen chữ, xuống dòng theo \n. */
export function PicText({ t, size = 44 }: { t: string; size?: number }) {
  return (
    <span class="pic-text">
      {t.split('\n').map((line, i) => {
        const out: (string | preact.JSX.Element)[] = []
        let at = 0
        for (const m of line.matchAll(PIC)) {
          const text = line.slice(at, m.index).trim()
          if (text) out.push(text)
          out.push(<Pic e={m[0]} size={size} alt="Hình" />)
          at = m.index + m[0].length
        }
        const rest = line.slice(at).trim()
        if (rest) out.push(rest)
        return <span class="pic-line" key={i} style={size < 40 ? { gap: '3px' } : undefined}>{out}</span>
      })}
    </span>
  )
}
