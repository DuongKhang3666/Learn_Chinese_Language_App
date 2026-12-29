import { useState } from 'preact/hooks'
import { Bookmark, Check, FileText, Flame, ListChecks, Shuffle, Trophy, PenLine, Plus, Share, Mic, X, Speech, NotebookPen } from 'lucide-preact'
import type { ComponentChildren } from 'preact'
import { daysSinceBackup, saveBackup, shouldRemindBackup, snoozeBackupReminder } from '../data/backup'
import * as R from '../data/repo'
import { settings, updateSettings } from '../data/settings'
import { flags, persistent, userVersion } from '../data/user'
import { Card, Progress, Ring, Slider, toast, TtsWarning, Zi } from '../ui/components'
import { CountUp } from '../ui/feedback'
import { useJust, useSeen } from '../ui/motion'
import { nav } from '../ui/router'
import { xpInfo } from '../data/xp'

export const isIos = () => /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.userAgent.includes('Macintosh') && navigator.maxTouchPoints > 1)
export const isStandalone = () =>
  (navigator as Navigator & { standalone?: boolean }).standalone === true || matchMedia('(display-mode: standalone)').matches

function greeting() {
  const h = new Date().getHours()
  if (h >= 4 && h <= 10) return 'Chào buổi sáng'
  if (h >= 11 && h <= 13) return 'Chào buổi trưa'
  if (h >= 14 && h <= 17) return 'Chào buổi chiều'
  return 'Chào buổi tối'
}

/** Gợi ý cài app lên màn hình chính (iPhone mở bằng Safari). */
function InstallHint() {
  if (isStandalone() || settings.value.installHintDismissed) return null
  return (
    <Card>
      <div class="row gap">
        <div class="grow">
          <div class="title-s">Cài app lên màn hình chính</div>
          <p class="small">
            {isIos()
              ? <>Trong Safari, bấm nút <Share size={14} style={{ verticalAlign: '-2px' }} /> <b>Chia sẻ</b> → <b>Thêm vào MH chính</b>. App sẽ mở toàn màn hình và dùng được khi không có mạng.</>
              : <>Mở menu trình duyệt → <b>Cài đặt ứng dụng</b> / <b>Thêm vào màn hình chính</b> để mở nhanh và dùng offline.</>}
          </p>
        </div>
        <button type="button" class="icon-btn" aria-label="Ẩn gợi ý" onClick={() => updateSettings({ installHintDismissed: true })}><X size={20} /></button>
      </div>
    </Card>
  )
}

/** Nhắc sao lưu: tiến độ chỉ nằm trong trình duyệt, xoá dữ liệu Safari là mất. */
function BackupReminder() {
  if (!shouldRemindBackup()) return null
  const days = daysSinceBackup()
  return (
    <Card>
      <div class="title-s">{days === null ? 'Bạn chưa sao lưu tiến độ lần nào' : `Đã ${days} ngày chưa sao lưu`}</div>
      <p class="small">
        Tiến độ chỉ lưu trong trình duyệt của máy này — xoá dữ liệu Safari hay xoá app khỏi màn hình chính là mất hết.
        Lưu file sao lưu vào app Tệp hoặc iCloud Drive để giữ an toàn.
      </p>
      <div class="row gap mt8">
        <button type="button" class="btn filled" onClick={async () => {
          const r = await saveBackup()
          if (r !== 'cancelled') toast(r === 'shared' ? 'Đã tạo file sao lưu' : 'Đã tải file sao lưu')
        }}>Sao lưu ngay</button>
        <button type="button" class="btn text" onClick={snoozeBackupReminder}>Để sau</button>
      </div>
    </Card>
  )
}

type Tone = '' | 'secondary' | 'tertiary' | 'plum'

/** Công cụ luyện tập. Màu theo kỹ năng: lam = từ và chữ, ngọc = câu và bài. */
function Tool({ label, icon, to, tone = '' }: { label: string; icon: ComponentChildren; to: string; tone?: Tone }) {
  return (
    <button type="button" class="tool" onClick={() => nav.go(to)}>
      <span class={`icon-circle ${tone}`}>{icon}</span>
      <span>{label}</span>
    </button>
  )
}

export function Home() {
  userVersion.value // vẽ lại khi dữ liệu học đổi
  const s = settings.value
  const due = R.dueCount()
  const streak = R.streak()
  const newToday = R.newToday()
  const reviewsToday = R.reviewsToday()
  const next = R.nextItem()
  const pinyinDone = flags.has('pinyin_done')
  const goal = Math.max(1, s.newPerDay)

  return (
    <main class="page-body tab-page">
      <div class="row">
        <div class="grow">
          <h1 class="headline">{greeting()}</h1>
          <div class="muted"><span lang="zh-CN">加油！</span>Jiāyóu! Cố lên!</div>
        </div>
        <button type="button" class={`streak ${reviewsToday > 0 ? 'hot' : ''}`} aria-label={`Chuỗi ${streak} ngày học liên tiếp`} onClick={() => nav.go('/stats')}>
          <Flame size={22} /> <b>{streak}</b> <span class="small">ngày</span>
        </button>
      </div>

      {!persistent.value && (
        <Card tone="error">
          <div class="title-s">Trình duyệt không cho lưu dữ liệu</div>
          <p class="small">Tiến độ sẽ mất khi đóng trang (có thể do chế độ ẩn danh). Hãy mở bằng tab thường hoặc cài app lên màn hình chính.</p>
        </Card>
      )}

      {next && <NextCard next={next} rest={newToday >= s.newPerDay && next.kind === 'vocab'} newToday={newToday} pinyinDone={pinyinDone} due={due} />}
      <TodayCard newToday={newToday} goal={goal} due={due} />

      <InstallHint />
      <BackupReminder />
      <TtsWarning />

      <h2 class="section-title">Luyện tập</h2>
      <Card class="tools">
        <Tool label="Trắc nghiệm" icon={<ListChecks />} to="/quiz" />
        <Tool label="Viết chữ" icon={<PenLine />} to="/writing/" />
        <Tool label="Pinyin" icon={<Mic />} to="/pinyin" />
        <Tool label="Từ của tôi" icon={<Bookmark />} to="/mywords" />
        <Tool label="Luyện câu" icon={<Shuffle />} to="/sentences" tone="secondary" />
        <Tool label="Viết câu" icon={<NotebookPen />} to="/sentencewriting" tone="secondary" />
        <Tool label="Luyện nói" icon={<Speech />} to="/speaking" tone="secondary" />
        <Tool label="Bài đọc" icon={<FileText />} to="/readings" tone="secondary" />
      </Card>
      <div class="grid2">
        <Card class="wide-tile" onClick={() => nav.go('/exam')}><span class="icon-circle plum"><Trophy size={22} /></span><span class="title-s">Thi thử HSK</span></Card>
        <Card class="wide-tile" onClick={() => nav.go('/add/')}><span class="icon-circle tertiary"><Plus size={22} /></span><span class="title-s">Thêm từ mới</span></Card>
      </div>
    </main>
  )
}

export function Onboarding() {
  const [perDay, setPerDay] = useState(10)
  return (
    <main class="page-body onboarding">
      <div class="logo" aria-hidden="true"><Zi ch="学" /><Zi ch="中" /><Zi ch="文" /></div>
      <h1 class="headline center">Học Tiếng Trung</h1>
      <p class="center lead">
        Lộ trình từ con số 0 theo đề cương HSK mới (thi từ 2026, cấp 1 → 9, gần 11.000 từ), nghĩa tiếng Việt, âm Hán Việt, phát âm chuẩn và ôn tập thông minh FSRS.
      </p>
      <Card>
        <div class="title-m">Cách học</div>
        <ol class="steps">
          <li>Học Pinyin &amp; thanh điệu — nền móng để đọc đúng.</li>
          <li>Mỗi ngày học số từ mới bạn chọn bên dưới, theo thứ tự HSK 1 → 9.</li>
          <li>Ôn tập mỗi ngày: app xếp lịch ôn đúng lúc bạn sắp quên.</li>
          <li>Luyện viết chữ, trắc nghiệm, và tự thêm từ gặp ngoài đời.</li>
        </ol>
        <p class="small muted">Xem kỹ hơn lúc nào cũng được: tab Thêm, mục Hướng dẫn sử dụng.</p>
      </Card>
      <Card>
        <div class="title-m">Số từ mới mỗi ngày: {perDay}</div>
        <Slider label="Số từ mới mỗi ngày" value={perDay} min={5} max={30} step={5} onInput={setPerDay} />
        <div class="small">Người mới nên chọn 10 từ/ngày. Có thể đổi trong Cài đặt.</div>
      </Card>
      <TtsWarning />
      <button type="button" class="btn filled block lg" onClick={() => { updateSettings({ newPerDay: perDay, onboarded: true }); window.scrollTo(0, 0) }}>Bắt đầu học</button>
    </main>
  )
}

const HAN = /\p{Script=Han}/u

/** Chữ Hán đại diện cho bài sắp học, hiện trong ô ở góc thẻ. */
function sampleChar(p: R.PathItem): string {
  const text = p.kind === 'vocab' ? R.lessonWords(p.level, p.lesson).find((w) => !R.isLearned(w.key))?.hanzi ?? '' : p.kind === 'reading' ? p.titleZh : p.title
  return [...text].find((c) => HAN.test(c)) ?? '学'
}

function Hero({ label, title, sub, ch, action, onAction, second, onSecond }: {
  label: string; title: string; sub: string; ch: string; action: string; onAction: () => void; second?: string; onSecond?: () => void
}) {
  return (
    <Card class="hero">
      <div class="hero-top">
        <div class="grow">
          <div class="hero-label">{label}</div>
          <div class="hero-title">{title}</div>
          <div class="hero-sub">{sub}</div>
        </div>
        <Zi ch={ch} />
      </div>
      <button type="button" class="btn hero-btn block lg" onClick={onAction}>{action}</button>
      {second && <button type="button" class="btn text hero-text block" onClick={onSecond}>{second}</button>}
    </Card>
  )
}

/** Việc nên làm tiếp: một nút lớn duy nhất ở đầu trang. */
function NextCard({ next, rest, newToday, pinyinDone, due }: { next: R.PathItem; rest: boolean; newToday: number; pinyinDone: boolean; due: number }) {
  const open = () => nav.go(R.itemRoute(next))
  // Đã đủ từ mới mà còn từ cần ôn: việc chính là ôn tập, học thêm thành nút phụ.
  if (rest && due > 0) return (
    <Hero label={`Đã đủ ${newToday} từ mới hôm nay`} title={`Ôn ${due} từ đến hạn`} sub="Ôn xong rồi mai học tiếp: học dồn sẽ làm số từ cần ôn tăng vọt." ch="复"
      action="Ôn tập ngay" onAction={() => nav.tab('/review')} second="Vẫn học bài mới" onSecond={open} />
  )
  if (!pinyinDone && next.kind === 'vocab' && next.level === 1 && next.lesson === 1) return (
    <Hero label="Bắt đầu từ đây" title="Nhập môn Pinyin" sub="Cách đọc pinyin và 4 thanh điệu, nền móng để phát âm đúng." ch="音"
      action="Học Pinyin" onAction={() => nav.go('/pinyin')} second="Tôi biết rồi, vào bài 1" onSecond={open} />
  )
  const known = next.kind === 'vocab' ? R.learnedInLesson(next.level, next.lesson) : 0
  const where = next.kind === 'vocab' ? `${R.levelName(next.level)}, bài ${next.lesson}` : `${R.levelName(next.level)}, ${next.kind === 'grammar' ? 'ngữ pháp' : 'bài đọc'}`
  const sub = rest ? 'Đã đủ từ mới hôm nay. Học thêm hay để mai đều được.'
    : next.kind === 'vocab' ? `${next.wordCount - known} từ mới${known > 0 ? `, ${known} từ đã biết` : ''}, có kiểm tra cuối bài`
    : next.kind === 'grammar' ? 'Giải thích, ví dụ, bài tập sắp xếp câu' : 'Đọc hiểu, nghe, trả lời câu hỏi'
  return <Hero label={where} title={next.title || (next.kind === 'vocab' ? `Bài ${next.lesson}` : '')} sub={sub} ch={sampleChar(next)} action={rest ? 'Học thêm' : 'Học tiếp'} onAction={open} />
}

function Day({ name, hit, now }: { name: string; hit: boolean; now: boolean }) {
  const just = useJust(`day${R.today()}${name}`, hit)
  return <span class={`${hit ? 'hit' : ''} ${now ? 'now' : ''} ${just ? 'just' : ''}`}><i>{hit && <Check size={16} strokeWidth={3.5} />}</i>{name}</span>
}

/** Hôm nay: vòng từ mới, số từ cần ôn, bảy ngày gần nhất và cấp độ. */
function TodayCard({ newToday, goal, due }: { newToday: number; goal: number; due: number }) {
  const x = xpInfo()
  // Vừa học xong quay lại: vòng và số chạy từ lần xem trước tới số mới.
  const learned = useSeen('home.new', newToday)
  const waiting = useSeen('home.due', due)
  const xp = useSeen('home.xp', x.into / x.size)
  const counts = R.dayCounts(7)
  const days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date()
    d.setDate(d.getDate() - (6 - i))
    return { name: d.getDay() === 0 ? 'CN' : `T${d.getDay() + 1}`, hit: (counts.get(R.dayString(d))?.total ?? 0) > 0, now: i === 6 }
  })
  return (
    <Card class="today">
      <Ring value={learned / goal} size={92} width={10} color={learned >= goal ? 'var(--secondary)' : undefined}>
        <span class={`today-num ${`${newToday}/${goal}`.length > 4 ? 'long' : ''}`}><CountUp value={learned} from={learned} />/{goal}</span><br /><span class="tiny">từ mới</span>
      </Ring>
      <div class="column gap">
        <div><span class="today-num"><CountUp value={waiting} from={waiting} /></span> <span class="muted">từ cần ôn</span></div>
        {due > 0
          ? <button type="button" class="btn tonal block" onClick={() => nav.tab('/review')}>Ôn tập</button>
          : <div class="small muted">Chưa có từ nào đến hạn. Từ sắp quên sẽ hiện ở đây.</div>}
      </div>
      <button type="button" class="week" aria-label="Bảy ngày gần nhất, mở thống kê" onClick={() => nav.go('/stats')}>
        {days.map((d) => <Day key={d.name} {...d} />)}
      </button>
      <button type="button" class="xp" onClick={() => nav.go('/stats')}>
        <span class="row between small"><b>Cấp {x.level}</b><span class="muted">{x.today > 0 ? `+${x.today} XP hôm nay, còn` : 'còn'} {x.size - x.into} XP lên cấp {x.level + 1}</span></span>
        <Progress value={xp} />
      </button>
    </Card>
  )
}
