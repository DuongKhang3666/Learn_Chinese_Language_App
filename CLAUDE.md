# Học Tiếng Trung — app Android cá nhân

App học tiếng Trung cho một người dùng (chủ dự án), không phát hành/không bán. Toàn bộ giao diện **tiếng Việt**.
Lộ trình theo **đề cương HSK mới (11/2025, thi từ 2026)** cấp 1 → 6 và 7–9 (level 7), từ ngoài đề cương = level 8 "Mở rộng"; bắt đầu từ Pinyin, chạy **offline**.

## Công nghệ
- Kotlin + Jetpack Compose (Material 3), một module `:app`, package `vn.hoctiengtrung`.
- AGP 9.5 (Kotlin tích hợp sẵn), Gradle 9.8 wrapper, KSP + Room 2.8, DataStore, WorkManager, Navigation Compose.
- `compileSdk 37`, `minSdk 26`, `targetSdk 36`. Khi nâng thư viện, kiểm tra yêu cầu compileSdk (SDK máy đang có: 37.0).
- DI thủ công: `AppContainer` trong `App.kt`, lấy qua `LocalContainer` / `LocalSettings` (CompositionLocal).

## Build
```
export JAVA_HOME="C:/Program Files/Android/openjdk/jdk-21.0.8"   # JDK 25 mặc định của máy không dùng được
./gradlew :app:assembleRelease      # APK ký debug key, cài thẳng lên điện thoại
```
APK: `app/build/outputs/apk/release/app-release.apk` (bản đã kiểm tra được chép ra `dist/`).

## Hai cơ sở dữ liệu (quan trọng)
- `ContentDatabase` (`assets/content.db`, chỉ đọc): từ vựng, câu ví dụ, chữ + nét viết, từ điển CVDICT.
  Được **tạo sẵn** bằng `tools/build_content.py` từ schema Room xuất ra ở `app/schemas/`.
  - Đổi entity nội dung → chạy `./gradlew :app:kspDebugKotlin` để xuất schema mới → chạy lại script.
  - Mỗi lần thay `content.db` phải **tăng `ContentDatabase.VERSION`** (và version trong `@Database`), nếu không máy đã cài vẫn dùng bản cũ.
    Tăng số trước, chạy `:app:kspDebugKotlin`, rồi mới tạo `content.db`: file phải mang đúng số đó, lệch thì Room xoá sạch bảng nội dung (test `content db dung phien ban`).
- `UserDatabase` (`user.db`): thẻ ôn tập, nhật ký ôn, từ tự thêm, tiến độ bài học. **Không được làm mất dữ liệu này** —
  đổi schema thì viết Migration, không dùng destructive migration.
- Khoá thẻ: `w:<chữ giản thể>` (từ giáo trình) và `c:<id>` (từ tự thêm). Dùng chữ giản thể chứ không dùng id số,
  để tạo lại content.db không làm lệch tiến độ.

## Đề cương và cách xếp bài
- `tools/syllabus/*.csv` (ofou/hsk, MIT): cấp của từ, chữ, chữ viết tay, ngữ pháp. `tools/curated/syllabus_grammar.tsv`: điểm ngữ pháp → id bài.
- `tools/curated/lessons.txt`: chặng và bài theo chủ đề của HSK 1–3 (mỗi từ của cấp có đúng một lần). Cấp ≥ 4: `tools/topic_lessons.py` chia theo `tools/curated/topics.tsv` (28 chủ đề, mỗi từ một chủ đề) thành "Vòng N · <nhóm>", vòng đầu là từ thông dụng.
- Đổi cách xếp bài thì ngữ pháp/bài đọc phải đặt lại chỗ: `tools/place_items.py` ghi lại `after`, rồi chạy `check_curated.py`.
- **Đổi cách xếp bài** (từ chuyển bài/cấp) sẽ lệch `lesson_progress`: phải đổi `LAYOUT_FLAG` trong `data/Layout.kt` và `web/src/data/layout.ts`.
  `migrateLayout` chạy khi mở app và sau khi khôi phục sao lưu: bài mới coi là xong khi mọi từ đã có thẻ; tiến độ cũ giữ ở cờ `old:<cấp>-<bài>:<điểm>`.

## Kiểm thử
- `./gradlew :app:testDebugUnitTest` và `npm test` trong `web/`. Chung bộ số liệu `tools/testdata/vectors.json`; tạo lại bằng `node test/make-vectors.mjs` chỉ khi cố ý đổi thuật toán.

## Tài liệu
- `README.md` cho người dùng (chỉ nêu bản mới nhất), `CHANGELOG.md` ghi từng phiên bản, `docs/du-lieu.md` nói về dữ liệu và file biên soạn.

## Tạo lại dữ liệu
```
sh tools/download_data.sh <thư_mục_tạm>
python -I tools/build_content.py <thư_mục_tạm>
```
Nguồn: ofou/hsk (MIT, có sẵn trong repo), complete-hsk-vocabulary (MIT), CVDICT (CC BY-SA 4.0), Wiktionary/kaikki (CC BY-SA, âm Hán Việt),
Unihan, Tatoeba (CC BY 2.0 FR), audio-cmn (CC BY-SA 4.0), Make Me a Hanzi (Arphic PL). Âm Hán Việt tự động chưa hoàn hảo —
sửa chữ sai bằng `HANVIET_OVERRIDES` trong script.

## Bản web (PWA cho iPhone) — `web/`
- Vite + Preact + TypeScript, đọc thẳng `content.db` bằng sql.js; tiến độ lưu IndexedDB, cài đặt ở localStorage.
- Logic port 1:1 từ Android (`web/src/data/fsrs.ts`, `repo.ts`); sửa thuật toán/luồng học ở Android thì sửa cả bên web.
- File sao lưu JSON cùng định dạng với Android (`web/src/data/backup.ts`).
- Offline: `web/src/data/offline.ts` đăng ký service worker; đoạn mã `swContent` trong `vite.config.ts` làm SW chỉ cài xong khi `content-<hash>` đã vào Cache Storage, nên không để bản mới thay bản cũ lúc chưa có dữ liệu. Thử offline bằng Playwright WebKit phải dùng `launchPersistentContext` (phiên thường giữ cache trong RAM, có thể mất và báo lỗi giả).
- `npm run build` trong `web/`; deploy GitHub Pages qua `.github/workflows/deploy-web.yml` (base `/Learn_Chinese_Language_App/`).

## Nội dung biên soạn (`tools/curated/`)
- `grammar_*.json` và `reading_*.json` có `id` cố định (khoá tiến độ `g:<id>` và `r:<id>`), **không đánh lại id**. Bài mới lấy id lớn nhất + 1.
- Bài đọc mới phải có thể loại trong `reading_kinds.tsv` (mã ở `data/Readings.kt` = `web/src/data/readings.ts`).
- `after` = bài từ vựng đứng trước. Trên lộ trình, ở cùng một vị trí thì thứ tự là: từ vựng → ngữ pháp → bài đọc.
- Bài đọc chỉ dùng từ đã học đến `after`; từ ngoài phạm vi phải nằm trong `names`.
- Tách pinyin cả câu ra từng chữ (`sentencePinyin`, dùng để chấm nói và chấm thanh): bảng chữ chỉ ghi cách đọc thường gặp, cách đọc khác thêm vào `MORE_READINGS` ở `SkillScreens.kt` = `web/src/data/match.ts` (test yêu cầu ≥ 99,5% câu tách được).
- Chữ đa âm đứng một mình: `tools/polyphones.py` chọn cách đọc theo từ đứng cạnh; ghi `字|pīnyīn` thì luôn thắng. Pinyin sai của một từ: sửa ở `words_z_syllabus.tsv`.
- Luôn chạy `python -I tools/check_curated.py` trước khi tạo lại content.db.
- "Học tiếp" (`nextItem`): mục chưa xong đầu tiên sau bài từ vựng xa nhất đã xong kể từ lúc chuyển cách xếp bài (đọc trước bài đọc/ngữ pháp không tính); chưa học gì từ lúc đó thì lấy bài từ vựng chưa xong đầu tiên.

## Luyện câu và thi thử
- `examples.seg` = câu đã tách từ (chỉ câu biên soạn tay; câu Tatoeba để rỗng). Bài tập mức câu và đề thi thử chỉ dùng câu có `seg`.
- Luyện câu (`lc`), Viết câu (`vc`), Nghe chép (`nc`), Luyện nói (`ln`) chung một khung: cấp HSK → nhóm (T = chủ đề, U = chặng, C = từ loại) → bài cố định ~10 câu. Chia bài: `data/Sets.kt` = `web/src/data/sets.ts` (vector "sets"); màn hình: `ui/practice/SetScreens.kt` = `screens/SentenceSets.tsx`. Điểm cao nhất ở bảng flags, khoá `<công cụ>:<cấp>-<cách chia><nhóm>-<số bài>` (có trong sao lưu, không tính XP). Đổi câu ví dụ hoặc cách chia thì bài đổi câu, điểm cũ vẫn giữ.
- Luyện thanh điệu (`td`, nhóm P = cặp thanh) chạy trên khung này nhưng không dùng nhận giọng nói: đo cao độ rồi so với mô hình `assets/tones.json`. Phép tính `data/Pitch.kt` = `web/src/data/pitch.ts` (vector "pitch"); ghi mẫu thô `tts/ClipRecorder.kt` = `web/src/data/clip.ts`; màn hình `ui/practice/ToneScreens.kt` = `screens/Tones.tsx`. `ToneSentence` mở đè từ Luyện nói và Đóng vai. Quãng giọng của người học lưu cục bộ (SharedPreferences `tone`, localStorage `tone.range`), không vào sao lưu.
- Trắc nghiệm (`tv`, mọi từ của cấp, tối đa `MAX_WORD_SETS` bài mỗi nhóm) và Bài tập ngữ pháp (`np`, câu ví dụ trong `grammar_*.json`, nhóm theo chặng, từ HSK 5 theo "Vòng N") cũng chạy trên khung này: `ui/quiz/QuizScreen.kt` = `Quiz.tsx`, `GrammarRun(Screen)`. Từ khoá điền chỗ trống lấy từ `pattern` (`patternKeys`), đáp án nhiễu tránh nhóm gần nghĩa `NEAR`.
- Nghe đoạn văn: `ui/practice/ListenScreens.kt` = `screens/Listen.tsx`, lấy bài từ bảng readings, điểm ở cờ `nd:<id bài đọc>`, đạt từ 70%.
- Đáp án nhiễu về thanh (`toneVariants`) phải bỏ cách đọc trùng biến điệu (thanh 3 + 3, 一, 不).
- Mục luyện tập nào cũng phải chọn được cấp HSK: dùng `LevelChips` + `rememberLevel()` (`ui/components/Level.kt`) = `useLevel` (`web/src/ui/level.tsx`), cấp nhớ chung cho mọi mục. Danh sách dài chia nhóm mở từng cái: `ui/components/Groups.kt` = `web/src/ui/groups.tsx` (Bài đọc theo `readings.kind`, Ngữ pháp theo chặng).
- Câu hỏi: Android `ui/practice/` (`SentenceQuestions.kt`, `PracticeScreens.kt`); web: `screens/sentences.tsx`, `screens/Practice.tsx`. "Kiểm tra nhanh" (đề ngẫu nhiên, route quicktest / quick-test) có thêm câu nghe/đọc đoạn lấy từ bài đọc (`passageQuestions`).
- Thi thử = đề soạn sẵn theo cấu trúc HSK mới: `tools/curated/exam_<cấp>_<số>.txt` → `tools/exams.py` (cú pháp ở đầu file) → bảng `exams`. Chấm điểm: `ui/practice/Exam.kt` = `web/src/data/exam.ts`; màn hình `ExamScreen.kt` = `screens/Exam.tsx`. Không chép câu hỏi của đề thật.
- **Không dùng emoji của hệ thống làm hình.** Emoji trong đề/chủ đề/huy hiệu chỉ là mã gọi hình `assets/pic/<mã Unicode>.webp` (Fluent Emoji 3D, MIT); ảnh chụp ghi `@tên`, khai báo ở `tools/curated/photos.tsv` (chỉ CC0/phạm vi công cộng). Hiện bằng `Pic`/`PicText`: `ui/components/Pic.kt` = `web/src/ui/pic.tsx`. Dấu nhỏ (khoá, cảnh báo, đúng/sai) dùng icon Material / lucide.
  Thêm hình: `python -I tools/build_pics.py --fluent <kho fluentui-emoji>` hoặc `--photos <thư mục ảnh gốc>` (cần Pillow), rồi `check_curated.py pics`. Web chép `assets/pic` vào `public/pic` khi build.
- Luyện nói và Viết câu: Android `ui/practice/SkillScreens.kt`, web `screens/Skills.tsx`, chấm điểm ở `web/src/data/match.ts` (`matchScore` = LCS theo chữ Hán). Hội thoại nhiều giọng: `Speaker.speakDialogue` / `speakDialogue` trong `web/src/data/tts.ts`.
- Nội dung luyện thêm (`tools/curated/confuse.txt`, `mistakes.txt`, `situations.txt`, `work.txt`, `speak.txt` → `tools/extras.py` → bảng `extras`): id cố định, khoá tiến độ `cf: er: st: wk: sp:<id>` và `bt:<số bộ thủ>` trong bảng flags. Logic `data/Extras.kt` = `web/src/data/extras.ts`, `data/Radicals.kt` = `radicals.ts`. Kiểm tra: `check_curated.py extras`.
  - Đi làm (`work.txt`, kind `wk`, 30 bài): cùng khung với Tình huống (`SituationScreens.kt` = `Situations.tsx`), thêm nhóm `g` và 10 từ `w`. Từ của bài học ở màn bài học với cấp số 0 (`WORK_LEVEL`), điểm ở cờ `wv:<id>`, không ghi `lesson_progress`. Từ mới nằm ở `words_w_work.tsv`, xếp cấp 8.
  - Đóng vai: nghe bằng `tts/Listener.kt` = `web/src/data/listen.ts`, chấm bằng `bestMatch`, đạt từ `TURN_PASS` (60). Không nhận được giọng nói thì phải tự chấm được.
  - Màn hình: `ui/practice/TrapScreens.kt` = `Traps.tsx` (từ dễ nhầm, tìm chỗ sai), `DictationScreen.kt` = `Dictation.tsx`, `SituationScreens.kt` = `Situations.tsx`, `SpeakExamScreen.kt` = `SpeakExam.tsx`, `ui/dict/CharScreens.kt` = `Chars.tsx` (chữ, bộ thủ).
  - Bài trắc nghiệm mới dùng khung chung `ui/practice/Drill.kt` = `screens/Drill.tsx`, không viết lại phần kết quả và bảng đáp án.
  - Ghi âm: `tts/Recorder.kt` = `web/src/data/recorder.ts`. Bản ghi chỉ là tạm, xoá khi rời đề; không có micro thì vẫn phải làm được đề.
- Điểm cao nhất lưu cục bộ (SharedPreferences `exam`: `paper_<id>`, `best_<cấp>`, `quick_<cấp>`, `speak_<id>`; localStorage `exam.paper.<id>`, `exam.best.<cấp>`, `exam.quick.<cấp>`, `exam.speak.<id>`), không nằm trong file sao lưu.

## Thuật toán ôn tập
`srs/Fsrs.kt` — FSRS-5, tham số mặc định; bước học 1 phút/10 phút, học lại 10 phút; thẻ ở trạng thái ôn tập
được làm tròn về 4 giờ sáng của ngày đến hạn (giống Anki). Bài kiểm tra cuối bài học = lần ôn đầu tiên.

Ôn tập còn có: chế độ Trộn (`effectiveMode`), gõ pinyin (`checkPinyin`), Hoàn tác, Từ hay quên (≥ 3 lần quên), lệch ngẫu nhiên ±5%.

## Giao diện (men lam: xanh cô-ban trên nền sứ)
- Mỗi màu một nghĩa, không dùng để trang trí: xanh (primary) = bấm được / đang học; ngọc (`ok`) = đúng, đã xong; vàng (`gold`, tertiary) = chuỗi ngày, XP, ghi chú; đỏ (error) = sai; tím (`plum`) = bài đọc, thi thử. Đúng/sai luôn kèm biểu tượng hoặc chữ. Cặp màu chữ/nền phải ≥ 4,5:1.
- Màu khai báo hai nơi, sửa cả hai: Android `ui/theme/Theme.kt` (`extraColors`), web biến ở đầu `web/src/styles.css`.
- Bộ thành phần chung: Android `ui/components/Kit.kt` ↔ web `ui/components.tsx` + `ui/feedback.tsx` (`StudyBar`, `AnswerOption`, `AnswerSheet`, `HanziTiles`, `Ring`…). Android: lấy `Button`, `FilledTonalButton`, `OutlinedButton`, `LinearProgressIndicator` từ `ui.components`, **không** import bản của material3.
- Màn làm bài: `StudyBar` trên, một nút chính ở đáy, `AnswerSheet` để trong `bottomBar` của Scaffold.
- Kho từ vựng (Tra từ lúc chưa gõ, `words/{cấp}/{từ loại}/{chủ đề}`): logic lọc và chia nhóm ở `data/Browse.kt` = `web/src/data/browse.ts`, màn hình `ui/dict/BrowseScreen.kt` = `screens/Browse.tsx`. Không hiện danh sách phẳng dài: nhóm > `GROUP_LIMIT` (40) từ thì mở thành màn hẹp hơn.
- `words.pos` = mã từ loại do `tools/word_class.py` đặt (đề cương trước, nhãn tự động chỉ cho từ cấp 8; sửa từ xếp sai ở `FIXED`). Thêm mã thì thêm tên ở cả hai file Browse.
- `TOPIC_ICONS` (theo id chủ đề) có ở `TopicScreen.kt` và `Topics.tsx`. Phông Lexend tạo bằng `tools/build_font.py` (tự ghép dấu pinyin thanh 3).

- **Trang dài thì gập lại**: quá khoảng 2 màn hình (danh sách trên 16 dòng) thì chia thành các dòng tiêu đề, bấm mới xổ nội dung. Dùng `FoldCard` / `FoldRow` + `rememberFolds` (`ui/components/Groups.kt`) = `useFolds` (`web/src/ui/groups.tsx`), chia nhóm bằng `data/Folds.kt` = `web/src/data/folds.ts` (nhóm lớn của chủ đề, vòng, đoạn đều nhau). Dòng tiêu đề phải có tóm tắt để biết bên trong có gì; mở sẵn phần đang học dở; mỗi phần mở / đóng riêng. Trang Thêm nhớ nhóm đang mở cả khi tắt app.
- Mở thẳng một phần của Cài đặt: `/settings/<hoc|giong|dulieu>` (guide.json dùng).
- Hướng dẫn sử dụng (Thêm → dưới Cài đặt): nội dung ở `app/src/main/assets/guide.json`, dùng chung cho cả hai bản (`only` = chỉ hiện ở một bản, đường dẫn viết theo web). Màn hình `ui/more/GuideScreen.kt` = `screens/Guide.tsx`. Đổi tên nút, đổi cách làm hoặc thêm mục luyện tập thì sửa file này.

## Chuyển động và rung
- Thời lượng ở `Motion` (Kit.kt) và biến `--fast/--mid/--slow` (styles.css): 120 / 220 / 280 ms. Chỉ chuyển động khi người dùng vừa làm gì đó, không có hiệu ứng lặp để trang trí.
- Mở ra êm thì đóng lại cũng phải êm. Dùng đồ có sẵn, đừng viết `AnimatedContent` / `@keyframes` riêng cho từng màn:
  - Android `ui/components/Transitions.kt`: `PhaseContent` (đổi chặng trong một màn), `StepContent` (câu / trang kế, ở Kit.kt), `NextContent` (thẻ kế), `Reveal` (mở ra / thu lại), `SheetSlot` (chỗ của `AnswerSheet`), `rowMotion()` (dòng danh sách). Nội dung đang rời đi vẫn được vẽ lại, nên chỉ số phải chặn biên và trạng thái đã trả lời đọc qua `held()`.
  - Web `ui/motion.tsx`: `Page phase=…`, `Step` / `useStep`, `Fold`, `useLeave` / `ghost` (Preact gỡ phần tử ngay nên để lại bản sao chạy nốt hiệu ứng rời đi).
  - Cả hai bản, cùng tên: `Swap` (danh sách đổi theo cấp HSK / cách chia nhóm; trong LazyColumn dùng `swapMotion()`), `Tick` + `rememberJust` / `useJust` (dấu xong nảy lên đúng một lần khi vừa xong; Android phải đọc xong cờ rồi mới vẽ, đừng để `initial = emptyMap()`), `rememberSeen` / `useSeen` (số ở Trang chủ chạy từ lần xem trước), `Cloze` (từ đúng rơi vào chỗ trống ＿＿), `Segmented` (thanh chọn có ô nền trượt, không dùng `SegmentedButton` của material3).
- Ghép câu từ các ô chữ (Viết câu, Nghe chép, Sắp xếp câu, bài tập ngữ pháp): dùng chung `WordTiles` (`ui/components/WordTiles.kt` = `web/src/ui/tiles.tsx`, phép tính ở `data/tiles.ts`). Mỗi từ là một phần tử suốt câu, chạm thì bay, kéo thì theo tay; trạng thái chỉ là danh sách chỉ số đã chọn.
- Câu đang đọc trong "Nghe cả bài": `Speaker.line` = `spokenLine` (`data/tts.ts`), -1 khi không đọc.
- Rung và phản hồi: Android `ui/components/Feedback.kt`, web `ui/feedback.tsx` + khối "chuyển động" trong `styles.css`. Tôn trọng cài đặt giảm chuyển động của máy; rung tắt được trong Cài đặt.

## Quy ước
- Chuỗi hiển thị viết thẳng tiếng Việt trong code (app một ngôn ngữ, không cần strings.xml).
- Pinyin tô màu theo thanh: 1 đỏ, 2 xanh lá, 3 xanh dương, 4 tím (`PinyinText`).
- Phát âm: từ/âm tiết có bản ghi (bảng `audio`, gói `assets/audio/*.bin` do `tools/audio_pack.py` tạo, nguồn audio-cmn CC BY-SA 4.0) thì phát giọng người, không thì TTS. Android `tts/Speaker.kt` (`.bin` phải để `noCompress`), web `data/audio.ts` + `data/tts.ts`.
