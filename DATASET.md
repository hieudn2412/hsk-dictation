# HSK 3.0 — Bộ 30 câu HSK 1–2

**15 câu mỗi cấp**, tối đa 20 chữ Hán, không suy đoán cấp bằng độ dài.
Tổng 88,23 giây, 4,24 MB WAV; 23 câu ngắn, 7 câu vừa, chưa có câu dài.
Cấp được xác định từ đề nguồn: H124169Z (HSK 1) và H225172Z (HSK 2).

## Nguồn và quyền tác giả

- [Trang HSK chính thức](https://www.chinesetest.cn/).
- [Gói mẫu HSK 3.0](https://hsk-sample-1409982902.cos.ap-beijing.myqcloud.com/HSK3.0.zip).
- Trong gói: PDF đề/đáp án HSK 1–2 và MP3 trong thư mục HSK/音频.
- Audio chính thức do CTI / Center for Language Education and Cooperation phát hành.
  Quyền tác giả thuộc đơn vị phát hành; dự án không gán giấy phép mở cho audio.
- **Bản chép và pinyin do dự án biên soạn, không phải transcript chính thức.**
  PDF đề và đáp án không cung cấp toàn bộ lời thoại nghe.

Công cụ chỉ tải sáu thành viên cần thiết bằng HTTP Range của ZIP, kiểm tra
CRC/size và SHA-256; không tải toàn bộ archive. Checksum từng PDF/MP3 và đường
dẫn thành viên được lưu trong manifest, không phụ thuộc tên file hoặc mirror.

## Biên soạn và trạng thái kiểm chứng

1. Nhận dạng nguồn MP3 bằng faster-whisper small với timestamp theo từ.
2. Chọn câu trọn nghĩa/lượt thoại ngắn; bỏ hướng dẫn, số câu, nhạc và bản đọc
   lặp trong clip. Mỗi câu chỉ xuất hiện một lần trong bộ.
3. Biên soạn dấu câu/pinyin; kiểm tra số âm tiết/chữ. Một và bất có biến điệu
   thông dụng; biến điệu thanh ba còn lại giữ thanh từ điển. Không chuyển
   chữ đồng âm hoặc chữ số theo phỏng đoán.
4. Dùng large-v3-turbo nhận dạng từng clip, không đưa đáp án làm prompt.
   Loại câu có kết quả không thống nhất. Kiểm tra khoảng lặng trên PCM gốc
   theo cửa sổ 10 ms để bỏ âm của lượt trước và giữ đuôi âm.
5. Xuất mono PCM 16 bit 24 kHz; không đổi tốc độ, giọng, cao độ hay khử nhiễu.
   Kiểm tra toàn vẹn WAV, thời lượng, biên độ và checksum.

**Chưa có người nghe duyệt thủ công hoặc giáo viên hiệu đính.** Hai lượt ASR
cùng họ Whisper không chứng minh tuyệt đối mọi chữ hay thanh điệu. Trạng thái
review.status=approved chỉ có nghĩa đã qua quy trình đối chiếu tự động và
biên tập nêu trên; human_listening_review=false được giữ rõ trong manifest.
Không trình bày bộ này như đã được nghe duyệt bởi chuyên gia.

## Tái tạo và kiểm tra

~~~powershell
python scripts/prepare_hsk3.py
python scripts/validate_dataset.py
# Khi đã có nguồn:
python scripts/prepare_hsk3.py --offline
~~~

Cần Python 3.10+ và FFmpeg. Không cần tải các mô hình ASR để tái tạo clip
theo manifest đã chốt. Nguồn sai checksum hoặc clip chưa duyệt sẽ bị từ chối.

| Đường dẫn | Nội dung |
| --- | --- |
| data/manifests/hsk3.json | Phiên bản/cấp, mã đề/câu/lượt, lần đọc, timestamp, bản chép, pinyin, checksum nguồn, phương pháp kiểm tra |
| data/manifests/hsk3-verification.json | Kết quả nhận dạng trên clip cuối và checksum PCM đã đối chiếu |
| data/raw/hsk3 | PDF, MP3 và chỉ mục nguồn đã tải; thư mục sinh tự động |
| data/processed/hsk3/lessons.json, lessons.jsonl | Metadata cho importer |
| data/processed/hsk3/audio | 30 WAV |
| data/processed/hsk3/report.json | Số bài/cấp, dung lượng, thời lượng |
| backend/runtime/hsk3.mv.db | Database và lịch sử riêng HSK |
| artifacts/hsk3-api-check.json | Kết quả kiểm tra API đủ 30 câu |

ID có dạng HSK3_L1_H124169Z_Q06_T01. T là lượt thoại trong câu hỏi, còn
source_reading xác định lần đọc trong MP3 nguồn; không phải cấp độ suy ra
từ văn bản. Nhóm ngắn ≤10, vừa 11–15, dài 16–20 chữ chỉ đo độ dài.
