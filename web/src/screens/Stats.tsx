import { useMemo } from 'preact/hooks'
import { STATE_LEARNING, STATE_RELEARNING, STATE_REVIEW } from '../data/fsrs'
import * as R from '../data/repo'
import { userVersion } from '../data/user'
import { Card, Page, Progress } from '../ui/components'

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
    return { states, values, levels: R.levelProgress(), forecast: R.forecast(14), streak: R.streak() }
  }, [v])

  const total = data.states.reduce((a, b) => a + b, 0)
  const mature = data.states[STATE_REVIEW]
  const learning = data.states[STATE_LEARNING] + data.states[STATE_RELEARNING]
  const reviews30 = data.values.reduce((s, d) => s + d.total, 0)
  const correct30 = data.values.reduce((s, d) => s + d.correct, 0)
  const maxDay = Math.max(1, ...data.values.map((d) => d.total))
  const maxF = Math.max(1, ...data.forecast)

  return (
    <Page title="Thống kê">
      <div class="grid2">
        <Tile value={`🔥 ${data.streak}`} label="ngày liên tiếp" />
        <Tile value={String(total)} label="từ đã học" />
        <Tile value={String(mature)} label="đã thuộc (ôn tập)" />
        <Tile value={reviews30 ? `${Math.floor((correct30 * 100) / reviews30)}%` : '—'} label="nhớ đúng (30 ngày)" />
      </div>
      {learning > 0 && <div class="small">Đang học: {learning} từ</div>}

      <h2 class="section-title">Lượt ôn 30 ngày qua</h2>
      <Card>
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
      </Card>

      <h2 class="section-title">Dự báo số từ cần ôn (14 ngày tới)</h2>
      <Card>
        <div class="bars short" role="img" aria-label={`Tổng ${data.forecast.reduce((a, b) => a + b, 0)} lượt trong 14 ngày tới`}>
          {data.forecast.map((n, i) => (
            <div class="bar-col" key={i} title={`${n} từ`}><div class="bar primary" style={{ height: `${(n / maxF) * 100}%` }} /></div>
          ))}
        </div>
        <div class="row between tiny mt8"><span>Ngày mai</span><span>Tổng: {data.forecast.reduce((a, b) => a + b, 0)} lượt</span></div>
      </Card>

      <h2 class="section-title">Tiến độ theo cấp</h2>
      <Card>
        {data.levels.map((lp) => (
          <div class="row gap level-row" key={lp.level}>
            <span class="title-s level-label">{R.levelName(lp.level)}</span>
            <div class="grow">
              <Progress value={lp.learned / Math.max(1, lp.total)} />
              <div class="tiny">{lp.learned}/{lp.total} từ</div>
            </div>
          </div>
        ))}
      </Card>
    </Page>
  )
}
