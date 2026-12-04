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

## Tính năng

- **Nhập môn Pinyin**: thanh mẫu, vận mẫu, 4 thanh điệu và quy tắc biến điệu, có phát âm mẫu.
- **Lộ trình HSK 1 → 7–9**: 10.969 từ, chia thành 733 bài. Mỗi từ có:
  - nghĩa tiếng Việt và âm Hán Việt
  - câu ví dụ kèm pinyin và bản dịch
  - phát âm
- **124 bài ngữ pháp**: đặt xen giữa các bài từ vựng. Mỗi bài có công thức, giải thích, ví dụ và bài luyện sắp xếp câu.
- **Ôn tập ngắt quãng** theo thuật toán **FSRS-5**. App tự xếp lịch ôn đúng lúc bạn sắp quên và có thông báo nhắc ôn mỗi ngày (bản Android).
- **Luyện viết chữ Hán** theo thứ tự nét, có hoạt ảnh nét viết mẫu. Mục lục gần 3.000 chữ chia nhóm theo bài HSK, theo số nét, theo từ đã học; chữ đã tự viết xong được đánh dấu ✓.
- **Trắc nghiệm** nghĩa, pinyin và nghe.
- **Tra từ** bằng từ điển Trung–Việt CVDICT. Có thể tìm theo chữ Hán, theo pinyin (có dấu hoặc không) hoặc theo tiếng Việt.
- **Từ của tôi**: tự thêm từ gặp ngoài đời vào bộ ôn tập.
- **Thống kê** chuỗi ngày học và số lượt ôn. **Sao lưu / khôi phục** tiến độ ra file.
- **Cài đặt**:
  - số từ mới mỗi ngày
  - mức ghi nhớ mong muốn
  - tốc độ đọc
  - giờ nhắc ôn (bản Android)
  - giao diện sáng / tối

Phát âm dùng giọng đọc tiếng Trung (zh-CN) có sẵn trên máy: **Google Text-to-Speech** trên Android, giọng **Tingting** trên iPhone. Nên tải sẵn gói giọng để nghe được khi không có mạng.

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
3. Mở app từ màn hình chính. Lần đầu app tải khoảng 14 MB dữ liệu, sau đó dùng được khi không có mạng.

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
- `grammar_<cấp>.json`: các bài ngữ pháp của từng cấp HSK.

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
