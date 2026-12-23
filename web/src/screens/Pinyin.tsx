import { useEffect, useMemo, useState } from 'preact/hooks'
import { Volume2 } from 'lucide-preact'
import { speak, speakSyllable } from '../data/tts'
import { flags, setFlag, userVersion } from '../data/user'
import { Card, Page, PinyinText, TtsWarning } from '../ui/components'
import { Step } from '../ui/motion'

/** Một âm mẫu: ký hiệu pinyin, chữ ví dụ, cách đọc ví dụ, mẹo phát âm cho người Việt. */
type Sound = [symbol: string, hanzi: string, example: string, tip: string]

const TONES: Sound[] = [
  ['ā (thanh 1)', '妈', 'mā', 'Cao và đều, giữ giọng ngang ở mức cao — như hát một nốt cao. Gần thanh ngang tiếng Việt nhưng cao hơn.'],
  ['á (thanh 2)', '麻', 'má', 'Đi lên từ giữa lên cao — như khi hỏi lại "hả?". Gần dấu sắc.'],
  ['ǎ (thanh 3)', '马', 'mǎ', 'Xuống thấp rồi lên — gần dấu hỏi. Trong lời nói nhanh thường chỉ đọc phần thấp.'],
  ['à (thanh 4)', '骂', 'mà', 'Rơi mạnh từ cao xuống thấp, dứt khoát — như ra lệnh. Gần dấu huyền nhưng mạnh và ngắn.'],
  ['a (thanh nhẹ)', '吗', 'ma', 'Ngắn, nhẹ, không nhấn — thường gặp ở trợ từ (吗, 的, 了).'],
]

const INITIALS: Sound[] = [
  ['b', '爸', 'bà', 'Như "p" tiếng Việt, không bật hơi.'],
  ['p', '怕', 'pà', '"p" bật hơi mạnh (để tờ giấy trước miệng sẽ rung).'],
  ['m', '妈', 'mā', 'Như "m".'],
  ['f', '发', 'fā', 'Như "ph".'],
  ['d', '大', 'dà', 'Như "t" tiếng Việt, không bật hơi.'],
  ['t', '他', 'tā', 'Như "th", bật hơi.'],
  ['n', '你', 'nǐ', 'Như "n".'],
  ['l', '来', 'lái', 'Như "l".'],
  ['g', '哥', 'gē', 'Như "c/k", không bật hơi.'],
  ['k', '看', 'kàn', '"k" bật hơi (gần "kh" nhẹ).'],
  ['h', '好', 'hǎo', 'Giữa "h" và "kh".'],
  ['j', '家', 'jiā', 'Gần "ch", mặt lưỡi áp vòm, không bật hơi.'],
  ['q', '去', 'qù', 'Như "j" nhưng bật hơi (gần "ch" bật hơi).'],
  ['x', '小', 'xiǎo', 'Gần "x" tiếng Việt, môi dẹt.'],
  ['zh', '中', 'zhōng', 'Như "tr" — uốn lưỡi, không bật hơi.'],
  ['ch', '吃', 'chī', 'Như "tr" uốn lưỡi, bật hơi.'],
  ['sh', '是', 'shì', 'Như "s" uốn lưỡi (s nặng, đầu lưỡi cong lên).'],
  ['r', '日', 'rì', 'Uốn lưỡi, gần "r" nhẹ / "gi".'],
  ['z', '在', 'zài', '"ch" đầu lưỡi thẳng (như "ts"), không bật hơi.'],
  ['c', '菜', 'cài', '"ts" bật hơi — điểm dễ sai: KHÔNG đọc như "c" tiếng Việt.'],
  ['s', '三', 'sān', 'Như "x" tiếng Việt.'],
  ['y', '一', 'yī', 'Bán nguyên âm, như "i/d" nhẹ.'],
  ['w', '我', 'wǒ', 'Bán nguyên âm, như "u/qu" nhẹ.'],
]

const FINALS: Sound[] = [
  ['a', '啊', 'ā', 'Như "a".'],
  ['o', '哦', 'ó', 'Như "ô" hơi kéo về "ua".'],
  ['e', '饿', 'è', 'Như "ơ" (lưỡi lùi sau) — không phải "e".'],
  ['i', '衣', 'yī', 'Như "i". Sau z/c/s/zh/ch/sh/r đọc thành "ư".'],
  ['u', '五', 'wǔ', 'Như "u".'],
  ['ü', '鱼', 'yú', 'Môi tròn, đọc "i" — gần "uy" nhưng không tách. Sau j/q/x/y viết là u.'],
  ['ai', '爱', 'ài', 'Như "ai".'],
  ['ei', '黑', 'hēi', 'Như "ây".'],
  ['ao', '好', 'hǎo', 'Như "ao".'],
  ['ou', '走', 'zǒu', 'Như "âu".'],
  ['an', '安', 'ān', 'Như "an".'],
  ['en', '很', 'hěn', 'Như "ân".'],
  ['ang', '忙', 'máng', 'Như "ang".'],
  ['eng', '冷', 'lěng', 'Như "âng".'],
  ['ong', '东', 'dōng', 'Như "ung".'],
  ['er', '二', 'èr', '"ơ" rồi uốn lưỡi — như "ơr".'],
  ['ia', '家', 'jiā', 'Như "i-a" lướt nhanh.'],
  ['ie', '谢', 'xiè', 'Như "iê".'],
  ['iao', '小', 'xiǎo', 'Như "i-ao".'],
  ['iu', '六', 'liù', 'Như "iêu" (viết tắt của iou).'],
  ['ian', '天', 'tiān', 'Như "iên" — KHÔNG đọc "i-an".'],
  ['in', '心', 'xīn', 'Như "in".'],
  ['iang', '想', 'xiǎng', 'Như "i-ang".'],
  ['ing', '星', 'xīng', 'Như "inh".'],
  ['iong', '熊', 'xióng', 'Như "i-ung".'],
  ['ua', '花', 'huā', 'Như "oa".'],
  ['uo', '我', 'wǒ', 'Như "uô".'],
  ['uai', '快', 'kuài', 'Như "oai".'],
  ['ui', '对', 'duì', 'Như "uây" (viết tắt của uei).'],
  ['uan', '晚', 'wǎn', 'Như "oan".'],
  ['un', '春', 'chūn', 'Như "uân" (viết tắt của uen).'],
  ['uang', '光', 'guāng', 'Như "oang".'],
  ['üe', '学', 'xué', 'Như "uê" tròn môi.'],
  ['üan', '远', 'yuǎn', 'Như "oen" tròn môi.'],
  ['ün', '云', 'yún', 'Như "uyn" tròn môi.'],
]

const RULES: { title: string; body: string; examples: [string, string][] }[] = [
  { title: 'Hai thanh 3 liền nhau', body: 'Thanh 3 đứng trước một thanh 3 khác sẽ đọc thành thanh 2 (vẫn viết dấu thanh 3).', examples: [['你好', 'nǐ hǎo → ní hǎo'], ['很好', 'hěn hǎo → hén hǎo']] },
  { title: 'Biến điệu của 不 (bù)', body: '不 đứng trước thanh 4 đọc thành bú.', examples: [['不是', 'bù shì → bú shì'], ['不对', 'bù duì → bú duì']] },
  { title: 'Biến điệu của 一 (yī)', body: 'Trước thanh 4 đọc yí; trước thanh 1, 2, 3 đọc yì; đứng một mình hoặc đếm số đọc yī.', examples: [['一个', 'yī gè → yí gè'], ['一天', 'yī tiān → yì tiān'], ['第一', 'dì yī']] },
  { title: 'Viết dấu thanh ở đâu?', body: 'Ưu tiên a > o = e > i, u, ü; với iu và ui thì đặt dấu ở chữ cái sau.', examples: [['好', 'hǎo'], ['对', 'duì'], ['六', 'liù']] },
]

/** Bộ luyện nghe phân biệt thanh: cùng âm, 4 thanh. */
const TONE_SETS: [string, string][][] = [
  [['妈', 'mā'], ['麻', 'má'], ['马', 'mǎ'], ['骂', 'mà']],
  [['八', 'bā'], ['拔', 'bá'], ['把', 'bǎ'], ['爸', 'bà']],
  [['汤', 'tāng'], ['糖', 'táng'], ['躺', 'tǎng'], ['烫', 'tàng']],
  [['诗', 'shī'], ['十', 'shí'], ['使', 'shǐ'], ['是', 'shì']],
  [['衣', 'yī'], ['姨', 'yí'], ['椅', 'yǐ'], ['亿', 'yì']],
  [['灰', 'huī'], ['回', 'huí'], ['毁', 'huǐ'], ['会', 'huì']],
  [['书', 'shū'], ['熟', 'shú'], ['鼠', 'shǔ'], ['树', 'shù']],
  [['通', 'tōng'], ['同', 'tóng'], ['桶', 'tǒng'], ['痛', 'tòng']],
]

const TABS = ['Thanh điệu', 'Thanh mẫu', 'Vận mẫu', 'Quy tắc', 'Luyện nghe']
let lastTab = 0

export function Pinyin() {
  userVersion.value
  const [tab, setTab] = useState(lastTab)
  const [back, setBack] = useState(false)
  const select = (i: number) => { setBack(i < tab); lastTab = i; setTab(i) }
  return (
    <Page title="Nhập môn Pinyin">
      <div class="tabs" role="tablist">
        {TABS.map((t, i) => <button type="button" role="tab" aria-selected={tab === i} class={tab === i ? 'on' : ''} onClick={() => select(i)}>{t}</button>)}
      </div>
      <TtsWarning />
      <Step key={tab} back={back}>
      {tab === 0 && (
        <>
          <Intro text='Tiếng Trung có 4 thanh điệu và 1 thanh nhẹ. Cùng một âm "ma" nhưng khác thanh là khác nghĩa: 妈 mẹ, 麻 cây gai, 马 ngựa, 骂 mắng.' />
          {TONES.map((s) => <SoundCard key={s[0]} s={s} />)}
        </>
      )}
      {tab === 1 && <><Intro text="Thanh mẫu là phụ âm đầu. Chú ý các cặp bật hơi / không bật hơi: b–p, d–t, g–k, j–q, zh–ch, z–c." /><SoundGrid list={INITIALS} /></>}
      {tab === 2 && <><Intro text='Vận mẫu là phần vần. Các vần dễ đọc sai: e (đọc "ơ"), ian (đọc "iên"), ü (tròn môi).' /><SoundGrid list={FINALS} /></>}
      {tab === 3 && RULES.map((r) => (
        <Card key={r.title}>
          <div class="title-m">{r.title}</div>
          <p>{r.body}</p>
          {r.examples.map(([zh, py]) => (
            <div class="row gap mt8" key={zh}>
              <span class="title-l word-col" lang="zh-CN">{zh}</span>
              <span class="grow">{py}</span>
              <button type="button" class="btn outlined sm" onClick={() => speak(zh)}>Nghe</button>
            </div>
          ))}
        </Card>
      ))}
      {tab === 4 && <ToneListening />}
      </Step>
      {!flags.has('pinyin_done') && (
        <button type="button" class="btn filled block mt12" onClick={() => setFlag('pinyin_done')}>Tôi đã nắm được Pinyin — vào học từ vựng</button>
      )}
    </Page>
  )
}

const Intro = ({ text }: { text: string }) => <p class="muted">{text}</p>

function SoundCard({ s }: { s: Sound }) {
  const [symbol, hanzi, example, tip] = s
  return (
    <Card onClick={() => speakSyllable(example, hanzi)}>
      <div class="row gap">
        <PinyinText pinyin={symbol.split(' ')[0]} class="sound-symbol" />
        <div class="grow">
          <div class="label accent-primary">{symbol}</div>
          <div class="title-m"><span lang="zh-CN">{hanzi}</span>  {example}</div>
          <div class="small">{tip}</div>
        </div>
        <Volume2 class="accent-primary" aria-hidden="true" />
      </div>
    </Card>
  )
}

function SoundGrid({ list }: { list: Sound[] }) {
  const [sel, setSel] = useState<Sound | null>(null)
  return (
    <>
      <div class="chips">
        {list.map((s) => (
          <button type="button" key={s[0]} class={`chip lg ${sel === s ? 'selected' : ''}`} onClick={() => { setSel(s); speakSyllable(s[2], s[1]) }}>{s[0]}</button>
        ))}
      </div>
      {sel && (
        <Card tone="secondary" onClick={() => speakSyllable(sel[2], sel[1])}>
          <div class="row gap">
            <span class="sound-symbol">{sel[0]}</span>
            <div class="grow">
              <div class="row gap"><span class="title-l" lang="zh-CN">{sel[1]}</span><PinyinText pinyin={sel[2]} /></div>
              <div>{sel[3]}</div>
            </div>
            <Volume2 aria-label="Nghe lại" />
          </div>
        </Card>
      )}
    </>
  )
}

function ToneListening() {
  const [round, setRound] = useState(0)
  const [answer, setAnswer] = useState(-1)
  const [score, setScore] = useState({ ok: 0, total: 0 })
  const set = useMemo(() => TONE_SETS[Math.floor(Math.random() * TONE_SETS.length)], [round])
  const target = useMemo(() => Math.floor(Math.random() * 4), [round])
  useEffect(() => { setAnswer(-1); if (round > 0) speakSyllable(set[target][1], set[target][0]) }, [round])

  return (
    <>
      <Intro text={`Nghe và đoán thanh điệu. Đúng ${score.ok}/${score.total}.`} />
      <Card>
        <div class="column center gap">
          <button type="button" class="btn outlined" onClick={() => speakSyllable(set[target][1], set[target][0])}><Volume2 size={18} /> {round === 0 && answer < 0 ? 'Nghe' : 'Nghe lại'}</button>
          <div class="tone-options">
            {set.map(([zh, py], i) => (
              <button type="button" key={i} class={`option ${answer >= 0 && i === target ? 'correct' : answer === i ? 'wrong' : ''}`}
                onClick={() => { if (answer < 0) { setAnswer(i); setScore({ ok: score.ok + (i === target ? 1 : 0), total: score.total + 1 }) } }}>
                <span class={`label t${i + 1}`}>Thanh {i + 1}</span>
                {answer >= 0 && <><span class="title-l" lang="zh-CN">{zh}</span><span class="small">{py}</span></>}
              </button>
            ))}
          </div>
          {answer >= 0 && (
            <>
              <div class={answer === target ? 'accent' : 'error-text'}>
                {answer === target ? 'Chính xác!' : `Chưa đúng — đó là thanh ${target + 1}: ${set[target][0]} ${set[target][1]}`}
              </div>
              <button type="button" class="btn filled" onClick={() => setRound(round + 1)}>Câu tiếp</button>
            </>
          )}
        </div>
      </Card>
    </>
  )
}
