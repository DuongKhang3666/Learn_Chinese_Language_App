#!/bin/sh
# Tải dữ liệu thô dùng để tạo app/src/main/assets/content.db.
# Cách dùng:  sh tools/download_data.sh <thư_mục_đích>
#             python -I tools/build_content.py <thư_mục_đích>
set -e
OUT="${1:?Cần thư mục đích}"
mkdir -p "$OUT" && cd "$OUT"
for u in \
  https://raw.githubusercontent.com/drkameleon/complete-hsk-vocabulary/main/complete.min.json \
  https://raw.githubusercontent.com/ph0ngp/CVDICT/master/CVDICT.u8 \
  https://www.unicode.org/Public/UCD/latest/ucd/Unihan.zip \
  https://raw.githubusercontent.com/skishore/makemeahanzi/master/graphics.txt \
  https://downloads.tatoeba.org/exports/per_language/cmn/cmn_sentences.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/vie/vie_sentences.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/eng/eng_sentences.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/cmn/cmn-vie_links.tsv.bz2 \
  https://downloads.tatoeba.org/exports/per_language/cmn/cmn-eng_links.tsv.bz2 ; do
  curl -sSfL -O "$u"
done
curl -sSfL -o kaikki-vi.jsonl https://kaikki.org/dictionary/Vietnamese/kaikki.org-dictionary-Vietnamese.jsonl
mkdir -p unihan && unzip -o -q Unihan.zip -d unihan
echo "Xong: $OUT"
