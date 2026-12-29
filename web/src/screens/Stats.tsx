import { useMemo } from 'preact/hooks'
import { ChartColumn, CalendarClock, GraduationCap, Lock, Trophy } from 'lucide-preact'
import { STATE_LEARNING, STATE_RELEARNING, STATE_REVIEW } from '../data/fsrs'
import * as R from '../data/repo'
import { groupInOrder } from '../data/folds'
import { flags, userVersion } from '../data/user'
import { settings } from '../data/settings'
import { Card, Page, Progress } from '../ui/components'
import { FoldCard, FoldRow, useFolds } from '../ui/groups'
import { Pic } from '../ui/pic'
import { nav } from '../ui/router'

interface Badge { group: string; icon: string; title: string; desc: string; value: number; goal: number }

/** Huy hiệu tính từ dữ liệu sẵn có. Port từ Android StatsScreen.achievements(). */
function achievements(words: number, mature: number, streak: number, grammar: number, readings: number, examPassed: number[]): Badge[] {
  return [
    ...[10, 100, 500, 1000, 2500, 5000].map((g) => ({ group: 'Từ đã học', icon: '📚', title: `Học ${g} từ`, desc: `Đã học ${words}/${g} từ`, value: words, goal: g })),
    ...[100, 1000, 3000].map((g) => ({ group: 'Từ đã thuộc', icon: '🧠', title: `Thuộc ${g} từ`, desc: `Từ ở trạng thái ôn tập: ${mature}/${g}`, value: mature, goal: g })),
    ...[3, 7, 30, 100, 365].map((g) => ({ group: 'Chuỗi ngày học', icon: '🔥', title: `Chuỗi ${g} ngày`, desc: `Chuỗi hiện tại: ${streak}/${g} ngày`, value: streak, goal: g })),
    ...[10, 50, 200].map((g) => ({ group: 'Ngữ pháp', icon: '📐', title: `${g} bài ngữ pháp`, desc: `Đã xong ${grammar}/${g}`, value: grammar, goal: g })),
    ...[5, 20, 50].map((g) => ({ group: 'Bài đọc', icon: '📖', title: `${g} bài đọc`, desc: `Đã xong ${readings}/${g}`, value: readings, goal: g })),
    ...[1, 2, 3, 4, 5, 6, 7].map((l) => {
      const ok = examPassed.includes(l)
      return { group: 'Thi thử', icon: '🏆', title: `Đậu thi thử ${R.levelName(l)}`, desc: ok ? 'Đạt từ 60 điểm' : 'Chưa đạt', value: ok ? 1 : 0, goal: 1 }
    }),
  ]
}

/** Lời khuyên theo tỉ lệ nhớ thực tế so với mức mong muốn. Port từ Android retentionAdvice. */
export function retentionAdvice(total: number, passed: number, target: number) {
  if (total < 30) return `Tỉ lệ nhớ thực tế: cần ít nhất 30 lượt ôn từ đã thuộc để đánh giá (hiện có ${total}). Mục tiêu: ${target}%.`
  const r = Math.floor((passed * 100) / total)
  return `Tỉ lệ nhớ thực tế 30 ngày: ${r}% (mục tiêu ${target}%). ` + (
    r < target - 5 ? 'Thấp hơn mục tiêu — nên giảm số từ mới mỗi ngày và ôn đều đặn hơn.'
      : r > target + 4 ? 'Cao hơn mục tiêu — bạn có thể tăng số từ mới mỗi ngày.'
        : 'Đúng nhịp, cứ giữ như hiện tại.')
}

function Tile({ value, label }: { value: string; label: string }) {
  return (
    <Card class="stat-tile">
      <div class="stat-value">{value}</div>
      <div class="small">{label}</div>
    </Card>
  )
}

export function Stats() {
  const v = userVersion.value
  const data = useMemo(() => {
    const states = R.stateCounts()
    const days = R.dayCounts(30)
    const values: { day: string; total: number; correct: number }[] = []
    for (let i = 29; i >= 0; i--) {
      const d = new Date()
      d.setDate(d.getDate() - i)
      const key = R.dayString(d)
      values.push({ day: key, ...(days.get(key) ?? { total: 0, correct: 0 }) })
    }
    return { states, values, levels: R.levelProgress(), forecast: R.forecast(14), streak: R.streak(), ret: R.retention(), leeches: R.leeches().length }
  }, [v])

  const total = data.states.reduce((a, b) => a + b, 0)
  const mature = data.states[STATE_REVIEW]
  const learning = data.states[STATE_LEARNING] + data.states[STATE_RELEARNING]
  const target = Math.round(settings.value.retention * 100)
  const reviews30 = data.values.reduce((s, d) => s + d.total, 0)
  const correct30 = data.values.reduce((s, d) => s + d.correct, 0)
  const maxDay = Math.max(1, ...data.values.map((d) => d.total))
  const maxF = Math.max(1, ...data.forecast)
  const sumF = data.forecast.reduce((a, b) => a + b, 0)
  const folds = useFolds('stats', () => ['days'])
  const head = (id: string) => ({ on: folds.has(id), onToggle: () => folds.toggle(id) })
  const keys = [...flags.keys()]
  const passed = [1, 2, 3, 4, 5, 6, 7].filter((l) => Number(localStorage.getItem(`exam.best.${l}`) ?? -1) >= 60)
  const badges = achievements(total, mature, data.streak, keys.filter((k) => k.startsWith('g:')).length, keys.filter((k) => k.startsWith('r:')).length, passed)
  const opened = (bs: Badge[]) => bs.filter((b) => b.value >= b.goal).length
  const now = data.levels.find((l) => l.learned < l.total) ?? data.levels[0]

  return (
    <Page title="Thống kê">
      <div class="grid2">
        <Tile value={String(data.streak)} label="ngày liên tiếp" />
        <Tile value={String(total)} label="từ đã học" />
        <Tile value={String(mature)} label="đã thuộc (ôn tập)" />
        <Tile value={data.ret.total ? `${Math.floor((data.ret.passed * 100) / data.ret.total)}%` : '—'} label="tỉ lệ nhớ (30 ngày)" />
      </div>
      {learning > 0 && <div class="small">Đang học: {learning} từ</div>}
      <Card><div>{retentionAdvice(data.ret.total, data.ret.passed, target)}</div></Card>
      {data.leeches > 0 && (
        <Card onClick={() => nav.go('/leeches')}>
          <div class="title-s">{data.leeches} từ hay quên</div>
          <div class="small">Xem danh sách, ôn riêng hoặc tạm ẩn</div>
        </Card>
      )}

      <FoldCard {...head('badges')} title="Thành tích" sub={`Đã mở ${opened(badges)}/${badges.length} huy hiệu`} mark={<span class="icon-circle tertiary"><Trophy /></span>}>{() => (
        <div class="fold-list">
          {groupInOrder(badges, (b) => b.group).map(([name, bs]) => {
            const next = bs.find((b) => b.value < b.goal)
            return (
              <FoldRow key={name} {...head(name)} title={name} mark={<Pic e={bs[0].icon} size={32} />} done={!next}
                sub={`Đã mở ${opened(bs)}/${bs.length}${next ? `, tiếp theo: ${next.title}` : ''}`}>{() => (
                <div class="fold-pad">
                  {bs.map((b, i) => {
                    const done = b.value >= b.goal
                    return (
                      <div class="badge-row" key={i}>
                        <span class="badge-icon">{done ? <Pic e={b.icon} size={32} /> : <Lock size={20} aria-label="Chưa mở" />}</span>
                        <div style={{ flex: 1 }}>
                          <div class={`title-s ${done ? '' : 'muted'}`}>{b.title}</div>
                          <div class="small">{b.desc}</div>
                          {!done && <Progress value={Math.min(1, b.value / b.goal)} />}
                        </div>
                      </div>
                    )
                  })}
                </div>
              )}</FoldRow>
            )
          })}
        </div>
      )}</FoldCard>

      <FoldCard {...head('days')} pad title="Lượt ôn 30 ngày qua" sub={reviews30 ? `${reviews30} lượt, nhớ đúng ${Math.floor((correct30 * 100) / reviews30)}%` : 'Chưa ôn lượt nào'} mark={<span class="icon-circle"><ChartColumn /></span>}>{() => <>
        <div class="bars" role="img" aria-label={`Tổng ${reviews30} lượt ôn trong 30 ngày, nhớ đúng ${correct30}`}>
          {data.values.map((d) => (
            <div class="bar-col" key={d.day} title={`${d.day}: ${d.total} lượt, nhớ ${d.correct}`}>
              <div class="bar miss" style={{ height: `${((d.total - d.correct) / maxDay) * 100}%` }} />
              <div class="bar ok" style={{ height: `${(d.correct / maxDay) * 100}%` }} />
            </div>
          ))}
        </div>
        <div class="row between tiny mt8"><span>30 ngày trước</span><span>Hôm nay</span></div>
        <div class="row gap tiny mt8"><span class="legend ok" /> Nhớ <span class="legend miss" /> Quên</div>
      </>}</FoldCard>

      <FoldCard {...head('forecast')} pad title="Từ cần ôn 14 ngày tới" sub={`Tổng ${sumF} lượt, ngày mai ${data.forecast[0] ?? 0}`} mark={<span class="icon-circle"><CalendarClock /></span>}>{() => <>
        <div class="bars short" role="img" aria-label={`Tổng ${sumF} lượt trong 14 ngày tới`}>
          {data.forecast.map((n, i) => (
            <div class="bar-col" key={i} title={`${n} từ`}><div class="bar primary" style={{ height: `${(n / maxF) * 100}%` }} /></div>
          ))}
        </div>
        <div class="row between tiny mt8"><span>Ngày mai</span><span>Tổng: {sumF} lượt</span></div>
      </>}</FoldCard>

      <FoldCard {...head('levels')} pad title="Tiến độ theo cấp" sub={now && `${R.levelName(now.level)}: ${now.learned}/${now.total} từ`} mark={<span class="icon-circle"><GraduationCap /></span>}>{() => <>
        {data.levels.map((lp) => (
          <div class="row gap level-row" key={lp.level}>
            <span class="title-s level-label">{R.levelName(lp.level)}</span>
            <div class="grow">
              <Progress value={lp.learned / Math.max(1, lp.total)} />
              <div class="tiny">{lp.learned}/{lp.total} từ</div>
            </div>
          </div>
        ))}
      </>}</FoldCard>
    </Page>
  )
}
