import { useState } from 'preact/hooks'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { EmptyState, Page, PinyinText } from '../ui/components'
import { LevelChips } from '../ui/level'
import { Swap } from '../ui/motion'
import { nav } from '../ui/router'

/** Từ hay quên: quên từ R.LEECH_LAPSES lần trở lên, cùng các thẻ đang tạm ẩn. Port từ Android LeechScreen. */
export function Leeches() {
  userVersion.value
  const all = R.leeches()
  const levels = [...new Set(all.map((x) => x.item.level))].sort((a, b) => a - b)
  const [pick, setPick] = useState(0)
  // Chỉ lọc theo cấp khi có từ của nhiều cấp.
  const level = levels.includes(pick) ? pick : 0
  const list = level ? all.filter((x) => x.item.level === level) : all
  return (
    <Page title="Từ hay quên">
      <p class="small muted">
        Những từ bạn đã quên từ {R.LEECH_LAPSES} lần trở lên. Mẹo: xem nghĩa từng chữ và âm Hán Việt, đọc to câu ví dụ,
        tự đặt một câu với từ, hoặc luyện viết. Từ quá khó có thể tạm ẩn khỏi lịch ôn.
      </p>
      {levels.length > 1 && <LevelChips value={level} levels={[0, ...levels]} onChange={setPick} />}
      {list.length === 0 && <EmptyState title="Chưa có từ nào hay quên" body="Khi một từ bị quên nhiều lần, nó sẽ hiện ở đây." />}
      <Swap on={level}><div class="list">
        {list.map(({ card, item }) => (
          <div class="list-row" key={card.key}>
            <button type="button" class="word-col title-l link-like" lang="zh-CN" onClick={() => nav.go(`/word/${item.hanzi}`)}>{item.hanzi}</button>
            <span class="grow">
              <PinyinText pinyin={item.pinyin} />
              <span class="small block clamp2">{item.meaning}</span>
              <span class={`tiny block ${card.suspended ? 'muted' : 'accent-error'}`}>{card.suspended ? 'Đang tạm ẩn · ' : ''}Quên {card.lapses} lần</span>
            </span>
            <span class="col gap-s">
              <button type="button" class="btn outlined" onClick={() => R.reviewNow(card.key)}>Ôn ngay</button>
              <button type="button" class="btn text" onClick={() => R.setSuspended(card.key, !card.suspended)}>{card.suspended ? 'Bỏ ẩn' : 'Tạm ẩn'}</button>
            </span>
          </div>
        ))}
      </div></Swap>
    </Page>
  )
}
