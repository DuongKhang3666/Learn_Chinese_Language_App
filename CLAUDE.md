# Học Tiếng Trung — app Android cá nhân

App học tiếng Trung cho một người dùng (chủ dự án), không phát hành/không bán. Toàn bộ giao diện **tiếng Việt**.
Lộ trình theo **HSK 3.0 (2021)** cấp 1 → 6 và 7–9, bắt đầu từ Pinyin, chạy **offline**.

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
- `UserDatabase` (`user.db`): thẻ ôn tập, nhật ký ôn, từ tự thêm, tiến độ bài học. **Không được làm mất dữ liệu này** —
  đổi schema thì viết Migration, không dùng destructive migration.
- Khoá thẻ: `w:<chữ giản thể>` (từ giáo trình) và `c:<id>` (từ tự thêm). Dùng chữ giản thể chứ không dùng id số,
  để tạo lại content.db không làm lệch tiến độ.

## Tạo lại dữ liệu
```
sh tools/download_data.sh <thư_mục_tạm>
python -I tools/build_content.py <thư_mục_tạm>
```
Nguồn: complete-hsk-vocabulary (MIT), CVDICT (CC BY-SA 4.0), Wiktionary/kaikki (CC BY-SA, âm Hán Việt),
Unihan, Tatoeba (CC BY 2.0 FR), Make Me a Hanzi (Arphic PL). Âm Hán Việt tự động chưa hoàn hảo —
sửa chữ sai bằng `HANVIET_OVERRIDES` trong script.

## Bản web (PWA cho iPhone) — `web/`
- Vite + Preact + TypeScript, đọc thẳng `content.db` bằng sql.js; tiến độ lưu IndexedDB, cài đặt ở localStorage.
- Logic port 1:1 từ Android (`web/src/data/fsrs.ts`, `repo.ts`); sửa thuật toán/luồng học ở Android thì sửa cả bên web.
- File sao lưu JSON cùng định dạng với Android (`web/src/data/backup.ts`).
- `npm run build` trong `web/`; deploy GitHub Pages qua `.github/workflows/deploy-web.yml` (base `/Learn_Chinese_Language_App/`).

## Nội dung biên soạn (`tools/curated/`)
- `grammar_*.json` và `reading_*.json` có `id` cố định (khoá tiến độ `g:<id>` và `r:<id>`), **không đánh lại id**. Bài mới lấy id lớn nhất + 1.
- `after` = bài từ vựng đứng trước. Trên lộ trình, ở cùng một vị trí thì thứ tự là: từ vựng → ngữ pháp → bài đọc.
- Bài đọc chỉ dùng từ đã học đến `after`; từ ngoài phạm vi phải nằm trong `names`.
- Luôn chạy `python -I tools/check_curated.py` trước khi tạo lại content.db.
- "Học tiếp" (`nextItem`): mục chưa xong đầu tiên sau mục cuối cùng đã xong; nếu không có thì lấy mục chưa xong đầu tiên.

## Luyện câu và thi thử
- `examples.seg` = câu đã tách từ (chỉ câu biên soạn tay; câu Tatoeba để rỗng). Bài tập mức câu và đề thi thử chỉ dùng câu có `seg`.
- Android: `ui/practice/` (`SentenceQuestions.kt`, `PracticeScreens.kt`); web: `screens/sentences.tsx`, `screens/Practice.tsx`. Đề thi có thêm câu nghe/đọc đoạn lấy từ bài đọc (`passageQuestions`).
- Luyện nói và Viết câu: Android `ui/practice/SkillScreens.kt`, web `screens/Skills.tsx` (`matchScore` = LCS theo chữ Hán). Hội thoại nhiều giọng: `Speaker.speakDialogue` / `speakDialogue` trong `web/src/data/tts.ts`.
- Điểm cao nhất của đề thi lưu cục bộ (SharedPreferences `exam` / localStorage `exam.best.<cấp>`), không nằm trong file sao lưu.

## Thuật toán ôn tập
`srs/Fsrs.kt` — FSRS-5, tham số mặc định; bước học 1 phút/10 phút, học lại 10 phút; thẻ ở trạng thái ôn tập
được làm tròn về 4 giờ sáng của ngày đến hạn (giống Anki). Bài kiểm tra cuối bài học = lần ôn đầu tiên.

## Quy ước
- Chuỗi hiển thị viết thẳng tiếng Việt trong code (app một ngôn ngữ, không cần strings.xml).
- Pinyin tô màu theo thanh: 1 đỏ, 2 xanh lá, 3 xanh dương, 4 tím (`PinyinText`).
- Phát âm: `tts/Speaker.kt`, ưu tiên engine Google TTS, giọng zh-CN offline.
