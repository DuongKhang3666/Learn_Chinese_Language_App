# Dữ liệu của app

App dùng hai cơ sở dữ liệu SQLite tách riêng:

| CSDL | Nội dung | Ghi chú |
|---|---|---|
| `content.db` | Từ vựng, câu ví dụ, chữ + nét viết + cấu tạo, bộ thủ, từ điển, ngữ pháp, nội dung luyện thêm | Chỉ đọc, **tạo sẵn** và đóng gói trong `assets/` |
| `user.db` | Thẻ ôn tập, nhật ký ôn, từ tự thêm, tiến độ bài học | Dữ liệu người dùng, nâng cấp bằng Migration |

Thẻ ôn tập dùng **chữ giản thể** làm khoá (`w:学习`), không dùng id số. Nhờ vậy có thể tạo lại `content.db` mà không làm lệch tiến độ đã học.

## Tạo lại `content.db`

```sh
sh tools/download_data.sh /tmp/hsk-raw          # tải dữ liệu nguồn
python -I tools/build_content.py /tmp/hsk-raw   # ghi app/src/main/assets/content.db
```

Script đọc schema Room đã xuất ở `app/schemas/` và nội dung biên soạn tay trong `tools/curated/`:

- `lessons.txt`: chia bài theo chủ đề cho HSK 1–3. `topics.tsv`: chủ đề của từng từ; HSK 4 trở lên được `tools/topic_lessons.py` chia bài từ đó. `syllabus_grammar.tsv`: đối chiếu từng điểm ngữ pháp của đề cương với bài trong app.
- Từ loại (cột `words.pos`): `tools/word_class.py` lấy từ đề cương và chia nhỏ thêm; từ ngoài đề cương dùng nhãn có sẵn của complete-hsk-vocabulary. Từ xếp sai thì sửa ở `FIXED` trong file đó.
- `words_w_work.tsv`: từ của lộ trình Đi làm chưa có ở nơi khác, xếp cấp 8. `words_*.tsv`: nghĩa tiếng Việt, âm Hán Việt và câu ví dụ cho từng từ. Mỗi dòng có dạng
  `chữ<TAB>Hán Việt<TAB>nghĩa<TAB>câu ví dụ (các từ cách nhau bởi dấu cách)<TAB>dịch câu`.
  Nếu một chữ đa âm cần đọc khác cách mặc định, ghi kèm cách đọc: `字|pīnyīn`, ví dụ `种|zhòng`.
- `grammar_<cấp>.json`: các bài ngữ pháp của từng cấp HSK. Mỗi bài có `id` cố định (tiến độ lưu theo `g:<id>`) và `after` là số bài từ vựng mà bài ngữ pháp này đứng sau.
- `reading_<cấp>.json`: các bài đọc. Mỗi bài có `id` cố định (tiến độ lưu theo `r:<id>`), `after`, `title`, `titleZh`, `body` là danh sách đoạn `{zh, vi, sp?}` (`sp` là người nói trong hội thoại), `questions` là danh sách `{q, o, a}`, và `names` là các từ được phép dùng dù ngoài phạm vi (tên riêng, số…). Trong pinyin chỉ định, `_` thay cho dấu cách: `小明|Xiǎo_Míng`.
- `reading_kinds.tsv`: thể loại của từng bài đọc (cột `readings.kind`). Thêm bài đọc thì thêm một dòng; tên và hình của thể loại ở `data/Readings.kt` và `web/src/data/readings.ts`.
- `examples_<cấp>*.tsv`: câu ví dụ bổ sung, mỗi dòng `chữ<TAB>câu tách từ<TAB>dịch`.
- `exam_<cấp>_<số>.txt`: đề thi thử, cú pháp ghi ở đầu `tools/exams.py`.
- `radicals.tsv`: 214 bộ thủ (số, chữ, dạng khác, âm Hán Việt, nghĩa, số nét). `char_tips.tsv`: gợi ý nhớ cho từng chữ, tự soạn. `tools/char_parts.py` ghép hai file này với dữ liệu Make Me a Hanzi thành các cột cấu tạo của bảng `chars`.
- Nội dung luyện thêm, đọc bằng `tools/extras.py` (cú pháp ở đầu file) và ghi vào bảng `extras`, mỗi loại một mã `kind`:

  | File | `kind` | Nội dung | Khoá tiến độ |
  |---|---|---|---|
  | `confuse.txt` | `cf` | 200 nhóm từ dễ nhầm | `cf:<id>` |
  | `mistakes.txt` | `er` | 314 câu sai, 15 chủ điểm | `er:<id>` |
  | `situations.txt` | `st` | 94 hội thoại theo tình huống, vai B là người học | `st:<id>` |
  | `work.txt` | `wk` | 30 hội thoại Đi làm, mỗi bài khoảng 10 từ | `wk:<id>` (đóng vai), `wv:<id>` (điểm bài từ) |
  | `speak.txt` | `sp` | 12 đề thi nói HSK 3–6 | `sp:<id>` |

  `id` cố định, không đánh lại số. Mục mới lấy id lớn nhất + 1.

Cách đọc của chữ đa âm đứng một mình chọn theo từ đứng cạnh bằng `tools/polyphones.py`. Bản ghi âm được `tools/audio_pack.py` gộp thành `app/src/main/assets/audio/*.bin`.

`app/src/main/assets/tones.json` là mẫu cao độ của bốn thanh dùng cho Luyện thanh điệu: trung bình và độ lệch tính từ các bản ghi audio-cmn (âm tiết đơn, âm đầu và âm sau của từ hai âm tiết), không chứa bản ghi nào.

Kiểm tra nội dung biên soạn trước khi build: `python -I tools/check_curated.py [reading|grammar|examples|extras|pics] [cấp…]`. Bài đọc không được dùng từ chưa học. Câu ví dụ phải chứa đúng từ đích, và mọi từ đều phải có trong từ điển.

Sau khi thay `content.db`, phải tăng `ContentDatabase.VERSION`. Nếu không, máy đã cài app vẫn giữ bản dữ liệu cũ.

## Hình minh hoạ

Emoji trong đề thi, chủ đề và huy hiệu chỉ là mã gọi hình: app hiện file `app/src/main/assets/pic/<mã Unicode>.webp` chứ không dùng emoji của máy. Ảnh chụp ghi trong đề là `@tên`, khai báo ở `tools/curated/photos.tsv` cùng tác giả, giấy phép và trang gốc. Chỉ nhận ảnh CC0 hoặc thuộc phạm vi công cộng.

```sh
python -I tools/build_pics.py --fluent <kho fluentui-emoji>    # hình emoji, cần Pillow
python -I tools/build_pics.py --photos <thư mục ảnh gốc>       # ảnh chụp
python -I tools/check_curated.py pics                          # kiểm tra đủ hình, đủ nguồn
```
