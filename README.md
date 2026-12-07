# 学中文 · Học Tiếng Trung

App Android (và bản web cho iPhone) học tiếng Trung cho người Việt. Lộ trình đi từ con số 0 theo chuẩn **HSK 3.0 (2021)**, từ cấp 1 đến cấp 7–9. App chạy **hoàn toàn offline** và toàn bộ giao diện bằng tiếng Việt.

Đây là dự án cá nhân, viết để tự học, không phát hành trên cửa hàng ứng dụng.

## Tải về

| Thiết bị | Cách dùng |
|---|---|
| **Android** 8.0+ | Tải file APK ở [**Releases**](https://github.com/DuongKhang3666/Learn_Chinese_Language_App/releases/latest) rồi cài lên máy |
| **iPhone / iPad** | Mở [**duongkhang3666.github.io/Learn_Chinese_Language_App**](https://duongkhang3666.github.io/Learn_Chinese_Language_App/) bằng Safari → Chia sẻ → Thêm vào MH chính |

Hướng dẫn chi tiết ở mục [Cài đặt](#cài-đặt).

<p align="center">
  <img src="docs/screenshots/lo-trinh.png" width="240" alt="Lộ trình học">
  <img src="docs/screenshots/ngu-phap.png" width="240" alt="Bài ngữ pháp">
  <img src="docs/screenshots/cap-do.png" width="240" alt="Các cấp HSK">
</p>

## Nội dung theo cấp

| Cấp HSK | Từ vựng | Ngữ pháp | Bài đọc |
|---|---:|---:|---:|
| HSK 1 | 506 | 49 | 7 |
| HSK 2 | 750 | 81 | 14 |
| HSK 3 | 953 | 82 | 14 |
| HSK 4 | 972 | 76 | 32 |
| HSK 5 | 1.059 | 71 | 31 |
| HSK 6 | 1.123 | 67 | 28 |
| HSK 7–9 | 5.606 | 150 | 33 |
| **Tổng** | **10.969** | **576** | **159** |

Ngoài ra có khoảng 19.000 câu ví dụ đã tách từ (mọi từ HSK 4 trở lên có thêm câu ví dụ thứ hai) và gần 3.000 chữ Hán có nét viết.

## Tính năng

### Học
- **Nhập môn Pinyin**: thanh mẫu, vận mẫu, 4 thanh điệu và quy tắc biến điệu, có phát âm mẫu.
- **Lộ trình HSK 1 → 7–9**: 733 bài từ vựng. Mỗi từ có nghĩa tiếng Việt, âm Hán Việt, **nghĩa từng chữ** (温室 = 温 ÔN ấm + 室 THẤT phòng), câu ví dụ kèm pinyin và bản dịch, phát âm. Bài ngữ pháp và bài đọc xen giữa các bài từ vựng: mỗi bài đọc đặt ở bài từ vựng sớm nhất đã đủ từ để đọc. Nút **Học tiếp** đưa thẳng đến mục tiếp theo.
- **Ngữ pháp**: đủ các điểm ngữ pháp của đề cương HSK 3.0. Mỗi bài có công thức, giải thích, ví dụ và bài luyện sắp xếp câu.
- **Bài đọc**: hội thoại nhiều người nói, văn nghị luận, ngụ ngôn, nhân vật, văn hoá. Bài đọc chỉ dùng từ đã học đến vị trí đó. Có pinyin trên từng từ, bản dịch, nghe cả bài (mỗi người nói một giọng), chạm vào từ để tra nghĩa, và câu hỏi đọc hiểu.

### Luyện tập
- **Ôn tập ngắt quãng** theo thuật toán **FSRS-5**, có thông báo nhắc ôn mỗi ngày (bản Android).
  - Ba chiều hỏi (Chữ Hán → Nghĩa, Nghĩa → Chữ Hán, Nghe → Nghĩa) hoặc **Trộn** cả ba.
  - Tùy chọn **gõ pinyin trước khi lật thẻ**: máy chấm cả chữ cái và thanh điệu.
  - Gợi ý (số chữ, âm Hán Việt) ở chiều Nghĩa → Chữ Hán; nút **Hoàn tác** khi bấm nhầm.
  - Lịch ôn có độ lệch ngẫu nhiên và xáo thứ tự, để không nhớ theo vị trí trong bài.
- **Trắc nghiệm** nghĩa, pinyin và nghe. Câu chọn cách đọc dùng cùng âm khác thanh; câu sai trong bài kiểm tra được hỏi lại.
- **Luyện câu**: sắp xếp câu, điền từ, nghe hiểu, đọc hiểu, nghe từ, chọn theo cấp HSK hoặc theo từ đã học.
- **Luyện viết chữ Hán** theo thứ tự nét, có hoạt ảnh nét mẫu. Mục lục chữ chia theo bài HSK, số nét, từ đã học.
- **Luyện nói**: nghe câu mẫu rồi đọc to, máy chấm từng chữ và cả thanh điệu (xanh = đúng, cam = đúng âm sai thanh, đỏ = chưa nghe ra).
- **Viết câu**: dịch câu Việt → Trung và đặt câu với từ cho trước.
- **Thi thử HSK** từng cấp: Nghe – Đọc – Viết, có nghe/đọc đoạn văn, tính giờ, chấm từng phần (đạt từ 60), lưu điểm cao nhất, xem lại câu sai.

### Công cụ
- **Tra từ** bằng từ điển Trung–Việt CVDICT, tìm theo chữ Hán, pinyin (có dấu hoặc không) hoặc tiếng Việt.
- **Từ của tôi**: tự thêm từ gặp ngoài đời vào bộ ôn tập.
- **Thống kê**: chuỗi ngày học, số lượt ôn, **tỉ lệ nhớ thực tế** so với mục tiêu (kèm lời khuyên tăng/giảm số từ mới), **XP và cấp độ** người học, **27 huy hiệu** thành tích.
- **Từ hay quên**: danh sách từ đã quên từ 3 lần, ôn riêng hoặc tạm ẩn khỏi lịch ôn.
- **Sao lưu / khôi phục** tiến độ ra file (dùng chung giữa Android và web).
- **Cài đặt**: số từ mới mỗi ngày, mức ghi nhớ mong muốn, tốc độ đọc, **chọn giọng đọc**, giờ nhắc ôn (Android), giao diện sáng / tối.

Phát âm dùng giọng đọc tiếng Trung (zh-CN) có sẵn trên máy: **Google Text-to-Speech** trên Android, giọng **Tingting** trên iPhone. Nên tải sẵn gói giọng để nghe được khi không có mạng. "Nghe chậm" tách câu theo dấu câu và nghỉ giữa các cụm.

## Có gì mới

**v1.3**
- Bài đọc rải đều trên lộ trình (trước đây dồn về cuối mỗi cấp); thêm 6 bài cho phần đầu HSK 7–9 (tổng 159 bài).
- Thẻ từ hiện nghĩa và âm Hán Việt của từng chữ.
- Ôn tập: chế độ Trộn, gõ pinyin trước khi lật thẻ, gợi ý chiều Nghĩa → Chữ Hán, nút Hoàn tác.
- Lịch ôn lệch ngẫu nhiên và xáo trộn thứ tự trong ngày.
- Bài kiểm tra cuối bài khó hơn: đáp án nhiễu cùng số chữ, chọn thanh điệu đúng, hỏi lại câu sai.
- Danh sách Từ hay quên (ôn riêng / tạm ẩn); Thống kê có tỉ lệ nhớ thực tế và lời khuyên.

**v1.2**
- Ngữ pháp tăng lên 576 bài, phủ đủ đề cương HSK 3.0 từ cấp 1 đến 7–9.
- Bài đọc tăng lên 153 bài (HSK 4 trở lên 27–32 bài mỗi cấp), có câu hỏi đọc hiểu.
- Thêm câu ví dụ thứ hai cho mọi từ HSK 4 trở lên (hơn 8.300 câu).
- Thêm Luyện câu, Luyện nói (chấm thanh điệu), Viết câu, Thi thử HSK.
- Thêm XP, cấp độ và huy hiệu; chọn giọng đọc; nghe chậm theo cụm.

**v1.1** — Mục lục chữ cho Luyện viết; bản web nhắc sao lưu.

**v1.0** — Bản đầu tiên.

## Cài đặt

### Android

Yêu cầu: Android 8.0 (API 26) trở lên.

1. Tải file APK mới nhất (`HocTiengTrung-v….apk`) ở [Releases](https://github.com/DuongKhang3666/Learn_Chinese_Language_App/releases/latest) (hoặc tự build, xem bên dưới).
2. Mở file trên điện thoại và cho phép "Cài ứng dụng không rõ nguồn gốc" (APK được ký bằng debug key).
3. Để nghe phát âm offline, vào cài đặt giọng nói của máy, chọn **Google Text-to-Speech** và tải gói giọng tiếng Trung.

### iPhone / iPad (bản web)

Thư mục [`web/`](web) là bản web (PWA) có đủ tính năng như app Android, dùng chung đúng file dữ liệu `content.db`.

1. Mở **https://duongkhang3666.github.io/Learn_Chinese_Language_App/** bằng **Safari**.
2. Bấm nút **Chia sẻ** → **Thêm vào MH chính**.
3. Mở app từ màn hình chính. Lần đầu app tải khoảng 15 MB dữ liệu, sau đó dùng được khi không có mạng.

Lưu ý:
- Phát âm dùng giọng đọc của iOS. Nên tải giọng **Tingting** (Cài đặt → Trợ năng → Nội dung được đọc → Giọng nói → Tiếng Trung).
- Bản web không có thông báo nhắc ôn hằng ngày.
- Tiến độ lưu trong trình duyệt: xoá dữ liệu Safari hoặc xoá app khỏi màn hình chính là mất. Hãy **sao lưu** thường xuyên trong Cài đặt và lưu file vào app Tệp / iCloud Drive. Trang chủ sẽ hiện **lời nhắc sao lưu** khi chưa sao lưu lần nào hoặc đã quá 7 ngày.
- App ở màn hình chính và tab Safari dùng hai kho dữ liệu riêng, nên cài lên màn hình chính trước rồi mới học.
- File sao lưu dùng chung định dạng với app Android, nên có thể chuyển tiến độ qua lại giữa hai máy.

## Build

### Android

Cần: Android SDK (compileSdk 37) và **JDK 21**. JDK quá mới (ví dụ 25) không chạy được với Gradle của dự án.

```sh
export JAVA_HOME="/đường/dẫn/tới/jdk-21"
./gradlew :app:assembleRelease
```

APK nằm ở `app/build/outputs/apk/release/app-release.apk`.

### Web

Cần Node.js 20 trở lên. Vite + Preact + TypeScript; dữ liệu đọc bằng sql.js (SQLite chạy bằng WebAssembly).

```sh
cd web
npm install
npm run dev        # chạy thử tại http://localhost:5173
npm run build      # bản build ở web/dist
```

Khi build, `web/vite.config.ts` tự nén `app/src/main/assets/content.db` vào `web/public/data/`. Mỗi lần push lên `main` có thay đổi trong `web/` hoặc `content.db`, workflow `.github/workflows/deploy-web.yml` sẽ build và đăng lên GitHub Pages.

## Công nghệ

**Android**
- Kotlin, Jetpack Compose (Material 3), Navigation Compose
- Room (2 cơ sở dữ liệu), DataStore, WorkManager
- AGP 9 + Gradle 9, KSP
- DI thủ công qua `AppContainer` và CompositionLocal

**Web (`web/`)**
- Vite, Preact + Signals, TypeScript
- sql.js đọc `content.db`; tiến độ học lưu IndexedDB
- Service worker (vite-plugin-pwa) để chạy offline, Web Speech API để phát âm
- Thuật toán ôn tập FSRS-5 và định dạng file sao lưu giống hệt bản Android

## Cấu trúc dữ liệu

App dùng hai cơ sở dữ liệu SQLite tách riêng:

| CSDL | Nội dung | Ghi chú |
|---|---|---|
| `content.db` | Từ vựng, câu ví dụ, chữ + nét viết, từ điển, ngữ pháp | Chỉ đọc, **tạo sẵn** và đóng gói trong `assets/` |
| `user.db` | Thẻ ôn tập, nhật ký ôn, từ tự thêm, tiến độ bài học | Dữ liệu người dùng, nâng cấp bằng Migration |

Thẻ ôn tập dùng **chữ giản thể** làm khoá (`w:学习`), không dùng id số. Nhờ vậy có thể tạo lại `content.db` mà không làm lệch tiến độ đã học.

### Tạo lại `content.db`

```sh
sh tools/download_data.sh /tmp/hsk-raw          # tải dữ liệu nguồn
python -I tools/build_content.py /tmp/hsk-raw   # ghi app/src/main/assets/content.db
```

Script đọc schema Room đã xuất ở `app/schemas/` và nội dung biên soạn tay trong `tools/curated/`:

- `words_*.tsv`: nghĩa tiếng Việt, âm Hán Việt và câu ví dụ cho từng từ. Mỗi dòng có dạng
  `chữ<TAB>Hán Việt<TAB>nghĩa<TAB>câu ví dụ (các từ cách nhau bởi dấu cách)<TAB>dịch câu`.
  Nếu một chữ đa âm cần đọc khác cách mặc định, ghi kèm cách đọc: `字|pīnyīn`, ví dụ `种|zhòng`.
- `grammar_<cấp>.json`: các bài ngữ pháp của từng cấp HSK. Mỗi bài có `id` cố định (tiến độ lưu theo `g:<id>`) và `after` là số bài từ vựng mà bài ngữ pháp này đứng sau.
- `reading_<cấp>.json`: các bài đọc. Mỗi bài có `id` cố định (tiến độ lưu theo `r:<id>`), `after`, `title`, `titleZh`, `body` là danh sách đoạn `{zh, vi, sp?}` (`sp` là người nói trong hội thoại), `questions` là danh sách `{q, o, a}`, và `names` là các từ được phép dùng dù ngoài phạm vi (tên riêng, số…). Trong pinyin chỉ định, `_` thay cho dấu cách: `小明|Xiǎo_Míng`.
- `examples_<cấp>*.tsv`: câu ví dụ bổ sung, mỗi dòng `chữ<TAB>câu tách từ<TAB>dịch`.

Kiểm tra nội dung biên soạn trước khi build: `python -I tools/check_curated.py [reading|grammar|examples] [cấp…]`. Bài đọc không được dùng từ chưa học. Câu ví dụ phải chứa đúng từ đích, và mọi từ đều phải có trong từ điển.

Sau khi thay `content.db`, phải tăng `ContentDatabase.VERSION`. Nếu không, máy đã cài app vẫn giữ bản dữ liệu cũ.

## Nguồn dữ liệu và giấy phép

App dùng dữ liệu mở từ các nguồn sau:

| Dữ liệu | Nguồn | Giấy phép |
|---|---|---|
| Danh sách từ HSK 3.0 | [complete-hsk-vocabulary](https://github.com/drkameleon/complete-hsk-vocabulary) | MIT |
| Từ điển Trung–Việt | [CVDICT](https://github.com/ph0ngp/CVDICT) | CC BY-SA 4.0 |
| Âm Hán Việt | [Wiktionary](https://vi.wiktionary.org) qua [kaikki.org](https://kaikki.org) | CC BY-SA 4.0 / GFDL |
| Cách đọc chữ Hán | [Unihan Database](https://www.unicode.org/charts/unihan.html) | Unicode License |
| Câu ví dụ tham khảo | [Tatoeba](https://tatoeba.org) | CC BY 2.0 FR |
| Nét viết chữ Hán | [Make Me a Hanzi](https://github.com/skishore/makemeahanzi) | Arphic Public License |

Nghĩa tiếng Việt, câu ví dụ và bài ngữ pháp trong `tools/curated/` được biên soạn riêng cho dự án này, có tham khảo các nguồn trên. Vì `content.db` chứa dữ liệu dẫn xuất từ CVDICT và Wiktionary, phần dữ liệu đó tuân theo giấy phép **CC BY-SA 4.0**.

Âm Hán Việt và cách đọc chữ đa âm phần lớn được tạo tự động rồi soát lại, nên có thể vẫn còn sót lỗi.
