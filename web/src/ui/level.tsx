import { useState } from 'preact/hooks'
import * as R from '../data/repo'
import { Chip } from './components'

// Chọn cấp HSK, dùng chung cho mọi mục luyện. Bản Android: ui/components/Level.kt

const KEY = 'pick.level'
export const ALL_LEVELS = [1, 2, 3, 4, 5, 6, 7]

/** Cấp gần nhất có trong danh sách. */
export const nearestLevel = (want: number, levels: number[]) =>
  levels.reduce((a, b) => (Math.abs(b - want) < Math.abs(a - want) ? b : a), levels[0])

/** Cấp đang chọn: chọn ở một mục thì mục khác cũng mở đúng cấp đó. Chưa chọn lần nào thì theo cấp đang học. */
export function useLevel(levels = ALL_LEVELS): [number, (l: number) => void] {
  const [level, set] = useState(() => nearestLevel(Number(localStorage.getItem(KEY)) || R.currentLevel(), levels))
  return [level, (l) => { localStorage.setItem(KEY, String(l)); set(l) }]
}

export function LevelChips({ value, levels = ALL_LEVELS, onChange }: { value: number; levels?: number[]; onChange: (l: number) => void }) {
  return (
    <div class="chips" role="group" aria-label="Cấp HSK">
      {levels.map((l) => <Chip key={l} selected={value === l} onClick={() => onChange(l)}>{l === 0 ? 'Mọi cấp' : R.levelName(l)}</Chip>)}
    </div>
  )
}
