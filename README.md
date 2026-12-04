# 学中文 · Học Tiếng Trung

App Android học tiếng Trung cho người Việt. Lộ trình đi từ con số 0 theo chuẩn **HSK 3.0 (2021)**, từ cấp 1 đến cấp 7–9. App chạy **hoàn toàn offline** và toàn bộ giao diện bằng tiếng Việt.

Đây là dự án cá nhân, viết để tự học, không phát hành trên cửa hàng ứng dụng.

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
- **Ôn tập ngắt quãng** theo thuật toán **FSRS-5**. App tự xếp lịch ôn đúng lúc bạn sắp quên và có thông báo nhắc ôn mỗi ngày.
- **Luyện viết chữ Hán** theo thứ tự nét, có hoạt ảnh nét viết mẫu.
- **Trắc nghiệm** nghĩa, pinyin và nghe.
- **Tra từ** bằng từ điển Trung–Việt CVDICT. Có thể tìm theo chữ Hán, theo pinyin (có dấu hoặc không) hoặc theo tiếng Việt.
- **Từ của tôi**: tự thêm từ gặp ngoài đời vào bộ ôn tập.
- **Thống kê** chuỗi ngày học và số lượt ôn. **Sao lưu / khôi phục** tiến độ ra file.
- **Cài đặt**:
  - số từ mới mỗi ngày
  - mức ghi nhớ mong muốn
  - tốc độ đọc
  - giờ nhắc ôn

Phát âm dùng engine **Google Text-to-Speech** của máy, giọng tiếng Trung (zh-CN). Nên tải sẵn gói giọng offline trong phần cài đặt giọng nói của Android.

## Cài đặt

Yêu cầu: Android 8.0 (API 26) trở lên.

Tự build APK (xem bên dưới) rồi cài lên máy. File APK được ký bằng debug key nên cần cho phép "Cài ứng dụng không rõ nguồn gốc".

## Build

Cần: Android SDK (compileSdk 37) và **JDK 21**. JDK quá mới (ví dụ 25) không chạy được với Gradle của dự án.

```sh
export JAVA_HOME="/đường/dẫn/tới/jdk-21"
./gradlew :app:assembleRelease
```

APK nằm ở `app/build/outputs/apk/release/app-release.apk`.

## Công nghệ

- Kotlin, Jetpack Compose (Material 3), Navigation Compose
- Room (2 cơ sở dữ liệu), DataStore, WorkManager
- AGP 9 + Gradle 9, KSP
- DI thủ công qua `AppContainer` và CompositionLocal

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
