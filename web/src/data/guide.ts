import raw from '../../../app/src/main/assets/guide.json'

// Hướng dẫn sử dụng: nội dung dùng chung một file với Android (assets/guide.json). Bản Android: data/Guide.kt

/** Đoạn chữ, các bước, danh sách tên + giải thích, thanh điệu (chữ, pinyin, tên, giải thích) hoặc nút mở mục (tên, phụ đề, đường dẫn web). */
export interface GuideBlock {
  only?: 'web' | 'android'
  p?: string
  steps?: string[]
  list?: [name: string, text: string][]
  tones?: [hanzi: string, pinyin: string, name: string, text: string][]
  go?: [title: string, sub: string, to: string][]
}
export interface GuideSection { id: string; title: string; sub: string; blocks: GuideBlock[] }

export const guide: GuideSection[] = (raw as unknown as GuideSection[])
  .map((s) => ({ ...s, blocks: s.blocks.filter((b) => b.only !== 'android') }))
