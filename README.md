# Tīngxiě — Luyện nghe và chép chính tả tiếng Trung

Spring Boot + React/Vite. Bộ mặc định: **HSK 3.0, 30 câu ngắn, 15 câu HSK 1
và 15 câu HSK 2**. Audio đề mẫu chính thức, giữ giọng/tốc độ gốc, WAV mono
PCM 16 bit, 24 kHz. Bản chép và pinyin do dự án biên soạn.

Nội dung đã được đối chiếu bằng nhận dạng giọng nói và kiểm tra văn bản/điểm cắt
tự động; **chưa có người nghe duyệt thủ công**. Xem [DATASET.md](DATASET.md)
và [manifest](data/manifests/hsk3.json) để biết nguồn và giới hạn kiểm chứng.

## Chạy trên Windows

Cần Java 17+, Maven, Node 22.12+, Python 3.10+ và FFmpeg trên PATH.
Cài dependency frontend bằng npm ci trong frontend nếu chưa có.

Từ thư mục gốc, chuẩn bị dữ liệu rồi chạy:

~~~powershell
python scripts/prepare_hsk3.py
python scripts/validate_dataset.py
.\scripts\start.ps1
~~~

App: [http://127.0.0.1:5173](http://127.0.0.1:5173).
Backend: [http://127.0.0.1:8080/api/catalog](http://127.0.0.1:8080/api/catalog).
Profile mặc định **hsk3**, database riêng tại backend/runtime/hsk3.mv.db.
Launcher xác nhận 30 câu, 15 câu mỗi cấp và frontend proxy trước khi báo sẵn sàng.

~~~powershell
.\scripts\stop.ps1
.\scripts\start.ps1 -SkipBuild
# Tái tạo từ nguồn đã tải, không cần mạng:
python scripts/prepare_hsk3.py --offline
~~~

## Chạy trên Linux/macOS

Cùng yêu cầu như trên (lệnh Python thường là python3). Launcher scripts/start.sh
làm đúng các bước và kiểm tra của start.ps1, kể cả chạy server nền sau khi đóng terminal:

~~~bash
python3 scripts/prepare_hsk3.py
python3 scripts/validate_dataset.py
(cd frontend && npm ci)
scripts/start.sh
~~~

~~~bash
scripts/stop.sh
scripts/start.sh --skip-build
~~~

Để phát triển: chạy mvn spring-boot:run trong backend và npm run dev trong frontend.
Dừng server hiện tại trước khi đổi cách chạy.

### Đăng nhập Google (tuỳ chọn)

Không đặt biến môi trường thì app chỉ có đăng ký/đăng nhập bằng email.

1. Google Cloud Console → APIs & Services → Credentials → OAuth client ID,
   loại **Web application**.
2. Authorized redirect URIs: `http://localhost:5173/login/oauth2/code/google`
   và `http://127.0.0.1:5173/login/oauth2/code/google`.
3. Chép `backend/.env.example` thành `backend/.env` (đã gitignore) và điền hai
   giá trị, hoặc đặt biến môi trường trong cùng cửa sổ PowerShell trước khi chạy
   launcher (biến môi trường được ưu tiên). Không commit các giá trị này:

~~~powershell
$env:GOOGLE_CLIENT_ID = "<client-id>"
$env:GOOGLE_CLIENT_SECRET = "<client-secret>"
.\scripts\start.ps1
~~~

Email Google đã xác minh trùng với tài khoản email/mật khẩu có sẵn sẽ được tự
liên kết. Vì chưa có bước xác minh email khi đăng ký, mật khẩu của tài khoản
chưa xác minh đó bị thu hồi khi liên kết (chống chiếm tài khoản bằng email của
người khác); sau đó tài khoản đăng nhập bằng Google.

## Chọn trình độ và luyện tập

- Mở **Chọn câu** → **Tất cả / HSK 1 / HSK 2**, có số bài mỗi cấp.
- Bộ lọc độ dài nằm riêng. Đổi cấp đưa danh sách về trang đầu.
- Lần đầu bắt đầu HSK 1. Bộ lọc đã chọn được giữ trong sessionStorage của tab;
  đóng tab sẽ kết thúc phiên lựa chọn.
- Đổi bộ lọc trong dialog chỉ xem trước. Đóng dialog giữ câu và bản nháp.
  Bài mới được chọn từ danh sách đã tải thành công.
- Câu trước/sau chỉ đi trong tập đã chọn. Tải trang lỗi giữ nguyên bài/bản nháp.
- Nghe/tua/lặp lại, tốc độ 0.8x/1.0x/1.2x. Nhập chữ Hán qua IME, tối đa 32 chữ.
- Mặc định nền giấy sáng; nút ☾/☀ trên header chuyển nền tối/sáng, lựa chọn lưu
  trong localStorage của trình duyệt (không theo chế độ tối của hệ điều hành).
- Tab nghe lại; Enter kiểm tra; Shift+Tab chuyển focus; Esc rời ô/đóng dialog.
- Chấm bằng khoảng cách chỉnh sửa, bỏ dấu câu/khoảng trắng. Màu từng chữ theo
  cùng phép căn chỉnh: xanh đúng, đỏ sai/thừa, vạch vàng ở chỗ thiếu chữ (không
  lộ chữ thiếu). Chỉ gửi đáp án và pinyin khi nhấn **Hiện đáp án**.
- Bộ lọc độ dài hiện số câu theo cấp; nhóm không có câu bị khoá. Tải lại trang
  giữ bộ lọc và đúng câu đang luyện trong phiên của tab.
- Chưa đăng nhập: lịch sử 20 lượt gần nhất theo phiên trình duyệt. Đăng nhập
  (email/mật khẩu hoặc Google): toàn bộ lịch sử theo tài khoản, phân trang, xem
  được trên mọi thiết bị; các lượt luyện khi chưa đăng nhập trong phiên được chuyển vào
  tài khoản.

## Build và kiểm tra

~~~powershell
cd backend
mvn clean package
cd ../frontend
npm test
npm run build
cd ..
python -m unittest discover -s tests -v
python scripts/validate_dataset.py
# Backend phải đang chạy; tạo 60 lượt kiểm thử trong session riêng:
python scripts/check_hsk3_api.py
~~~

Báo cáo API: artifacts/hsk3-api-check.json. Kiểm tra đủ 30 audio (Range và
checksum), đáp án/pinyin, chấm đúng/sai, lịch sử và cách ly session, kết hợp
cấp/độ dài/phân trang, đầu vào sai, ẩn đáp án và 100 ID BZNSYP cũ trả 404.

Launcher chạy JAR tại **backend/runtime/dictation-api.jar** và ghi log trong
**artifacts/**. Vì vậy có thể chạy mvn clean package khi app đang hoạt động.
Muốn áp dụng build mới: dừng và khởi động lại bằng launcher.

## Dữ liệu và API

Manifest cùng mã nguồn: data/manifests/hsk3.json. Audio/cache được sinh trong
data/raw/hsk3 và data/processed/hsk3 (đã gitignore); ASR không cần để tái tạo.
Bộ BZNSYP, database/lịch sử và công cụ/profile riêng của bộ cũ được loại bỏ.

| Method | Endpoint | Nội dung |
| --- | --- | --- |
| GET | /api/catalog | HSK 3.0, nguồn, số bài mỗi cấp |
| GET | /api/lessons?page=0&size=6&hskLevel=1&band=short | Danh sách không đáp án |
| GET | /api/lessons/{id} | Thông tin bài có hskLevel/hskVersion |
| GET | /api/lessons/{id}/audio | WAV, HTTP byte range |
| POST | /api/lessons/{id}/attempts | JSON có trường answer; không trả đáp án |
| GET | /api/lessons/{id}/answer | Đáp án/pinyin khi chủ động mở |
| GET | /api/attempts?page=0&size=10 | `{items,totalElements,totalPages,page,size}`, mới nhất trước. Khách: tối đa 20 lượt của phiên; đã đăng nhập: toàn bộ lịch sử tài khoản. size 1–50 |
| GET | /api/auth/me | `{user, googleEnabled}`; user là null khi chưa đăng nhập |
| POST | /api/auth/register | email, password (8–72 ký tự), displayName; đăng nhập luôn |
| POST | /api/auth/login | email, password; sai thông tin trả 401 với thông báo chung |
| POST | /api/auth/logout | 204, huỷ phiên |
| GET | /oauth2/authorization/google | Bắt đầu đăng nhập Google (chỉ khi đã cấu hình) |

Mọi POST cần header `X-XSRF-TOKEN` lấy từ cookie `XSRF-TOKEN` (backend cấp ở
mọi response); thiếu thì trả 403. `/api/catalog` có thêm `bandCounts` (số câu
theo cấp × độ dài, gồm cả 0).

hskLevel chỉ nhận 1 hoặc 2; bỏ tham số trả cả hai cấp, giá trị khác trả 400.
band: short/medium/long hoặc bỏ tham số. size: 1–50; page bắt đầu từ 0.
JSON nguồn không được phục vụ như tài nguyên tĩnh.

| Biến môi trường | Mặc định |
| --- | --- |
| PORT / BIND_ADDRESS | 8080 / 127.0.0.1 |
| DATASET_DIRECTORY | ../data/processed/hsk3 (từ backend) |
| DATABASE_URL | jdbc:h2:file:./runtime/hsk3;DB_CLOSE_ON_EXIT=FALSE |
| DATABASE_USERNAME / DATABASE_PASSWORD | sa / rỗng |
| IMPORT_ENABLED / INCLUDE_PENDING | true / false |
| ALLOWED_ORIGINS | http://localhost:5173,http://127.0.0.1:5173 |
| API_PROXY_TARGET (Vite) | http://127.0.0.1:8080 |
| GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET | rỗng (tắt đăng nhập Google) |

Launcher yêu cầu bỏ override đường dẫn/port/profile để chạy đúng cấu hình này.
Tài khoản lưu trong cùng database (bảng user_account, user_identity; cột
user_id của attempt). Chưa có xác minh email, quên mật khẩu hay giới hạn số lần
đăng nhập sai. H2/ddl-auto:update phục vụ phát triển; PostgreSQL chưa được
kiểm thử.
