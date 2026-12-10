# AGENTS.md — Quy tắc cho AI Agent khi phát triển code

Tài liệu này là hợp đồng làm việc giữa dự án **Tīngxiě** và bất kỳ agent nào
(Claude, Codex, Copilot…) chỉnh sửa mã nguồn. Đọc hết file này **trước khi**
viết dòng code đầu tiên. Khi quy tắc ở đây mâu thuẫn với thói quen mặc định của
agent, file này thắng. Khi nghi ngờ, hỏi lại thay vì đoán.

---

## 0. Nguyên tắc nền

1. **Không bịa, không đoán.** Không phát biểu điều chưa kiểm chứng như thể là
   sự thật. Nếu không chắc một API, cấu hình hay hành vi — đọc code thật hoặc
   chạy thử, đừng suy diễn.
2. **Thay đổi tối thiểu.** Giải quyết đúng việc được giao. Không refactor,
   đổi tên, nâng version hay "dọn dẹp" ngoài phạm vi nếu không được yêu cầu.
3. **Giữ nguyên quy ước sẵn có.** Bám theo style của file đang sửa; không áp
   style cá nhân lên codebase.
4. **Chưa test = chưa xong.** Mọi thay đổi code phải có lệnh build/test tương
   ứng chạy xanh (mục 6). Không tự nhận "đã xong" khi chưa chạy.
5. **Dữ liệu là bất khả xâm phạm.** Không chỉnh tay manifest, checksum hay file
   audio. Xem mục 7 — đây là ranh giới nghiêm ngặt nhất của dự án.

---

## 1. Dự án là gì

Ứng dụng luyện nghe–chép chính tả tiếng Trung. Bộ mặc định: HSK 3.0, 30 câu
ngắn (15 câu HSK 1 + 15 câu HSK 2). Audio là đề mẫu chính thức, giữ nguyên
giọng và tốc độ gốc; bản chép và pinyin do dự án biên soạn (**không phải**
transcript chính thức, **chưa qua người nghe duyệt thủ công**).

Hệ quả cho agent: không được trình bày dataset như đã được chuyên gia hiệu
đính, và không gán giấy phép mở cho phần audio.

---

## 2. Tech stack & phiên bản

| Phần | Công nghệ | Phiên bản chốt |
| --- | --- | --- |
| Backend | Java + Spring Boot (Web, Data JPA, Validation, Security, OAuth2 Client, Lombok) | Java **17**, Spring Boot **3.5.16** |
| CSDL | H2 (dev, file) / PostgreSQL (runtime, **chưa kiểm thử**) | — |
| Frontend | React + Vite + Vitest + Testing Library | React **19.3.1**, Vite **8.4.2**, Vitest **5.1.2** |
| Scripts | Python + FFmpeg | Python **3.10+** |
| Build tool | Maven (backend), npm (frontend) | Node **22.12+** |

Không nâng/hạ các phiên bản này nếu không được yêu cầu rõ ràng. Thêm dependency
mới phải có lý do và được nêu trong phần mô tả thay đổi.

---

## 3. Bản đồ thư mục

```
backend/      Spring Boot API (Maven). Mã tại src/main/java/com/learning
frontend/     React app (Vite). Mã tại src/, chia theo feature
scripts/      Python: chuẩn bị dataset, validate, kiểm tra API
tests/        unittest cho scripts Python
data/manifests/   Nguồn sự thật của dataset (hsk3.json, hsk3-verification.json)
data/raw, data/processed   Sinh tự động — ĐÃ gitignore, không commit
artifacts/    Log & báo cáo kiểm tra — ĐÃ gitignore, không commit
backend/runtime/  JAR + database H2 — ĐÃ gitignore, không commit
```

Frontend chia theo feature: `src/features/dictation/{api,components}`,
dùng chung ở `src/lib` và `src/components`. Đặt file mới đúng theo cấu trúc này.

---

## 4. Ranh giới — tuyệt đối không làm

- **Không commit** thư mục sinh tự động: `data/raw/`, `data/processed/`,
  `artifacts/`, `backend/runtime/`, `node_modules/`, `dist/`, `target/`.
- **Không commit** secrets: `.env`, credentials, `/.aws/`, giá trị
  `GOOGLE_CLIENT_ID/SECRET`. Chỉ commit mẫu `*.example`.
- **Không sửa tay** `data/manifests/*.json`, checksum, hay file WAV. Dataset
  chỉ được tạo lại qua script (mục 7).
- **Không phục vụ** JSON nguồn như tài nguyên tĩnh của backend.
- **Không trả đáp án/pinyin** ở các endpoint danh sách hay nộp bài — chỉ trả
  khi người dùng chủ động mở (xem mục 8).
- **Không hạ chuẩn kiểm chứng**: giữ `human_listening_review=false` trung thực
  trong manifest; không đổi `review.status` thủ công.

---

## 5. Chạy & phát triển

Yêu cầu trên PATH: Java 17+, Maven, Node 22.12+, Python 3.10+, FFmpeg.

```powershell
# Lần đầu: chuẩn bị dữ liệu rồi khởi động
python scripts/prepare_hsk3.py
python scripts/validate_dataset.py
.\scripts\start.ps1

# Tái tạo offline từ nguồn đã tải (không cần mạng)
python scripts/prepare_hsk3.py --offline

# Dừng / khởi động lại nhanh
.\scripts\stop.ps1
.\scripts\start.ps1 -SkipBuild
```

- Linux/macOS: `scripts/start.sh` (`--skip-build`) và `scripts/stop.sh` làm cùng
  các bước, kiểm tra như bản `.ps1`. Đổi hành vi launcher thì sửa cả hai bản.
- App: http://127.0.0.1:5173 · Backend: http://127.0.0.1:8080/api/catalog
- Profile mặc định **hsk3**, DB riêng tại `backend/runtime/hsk3.mv.db`.
- Phát triển rời: `mvn spring-boot:run` (backend) + `npm run dev` (frontend).
- **Dừng server đang chạy trước khi đổi cách chạy.** Launcher chạy JAR tại
  `backend/runtime/dictation-api.jar`, nên có thể `mvn clean package` khi app
  đang chạy; muốn áp dụng build mới thì stop + start lại bằng launcher.

---

## 6. Build & test — phải xanh trước khi báo xong

Chạy đúng bộ tương ứng với vùng đã sửa. Nếu sửa nhiều vùng, chạy tất cả.

```powershell
# Backend
cd backend && mvn clean package

# Frontend
cd frontend && npm test && npm run build

# Scripts Python
python -m unittest discover -s tests -v
python scripts/validate_dataset.py

# Kiểm tra API (backend PHẢI đang chạy) — tạo 60 lượt trong session riêng
python scripts/check_hsk3_api.py   # báo cáo: artifacts/hsk3-api-check.json
```

`check_hsk3_api.py` kiểm: đủ 30 audio (Range + checksum), đáp án/pinyin, chấm
đúng/sai, lịch sử, cách ly session, kết hợp cấp/độ dài/phân trang, đầu vào sai,
ẩn đáp án, và 100 ID BZNSYP cũ phải trả 404.

Khi báo cáo kết quả: ghi rõ lệnh nào đã chạy và kết quả thật. Nếu không chạy
được lệnh nào, nói rõ "chưa chạy" — không giả định là pass.

---

## 7. Kỷ luật dataset (quan trọng nhất)

Nguồn sự thật là `data/manifests/hsk3.json`. Mọi WAV được tái tạo từ manifest
đã chốt; checksum nguồn (CRC/size/SHA-256) và checksum PCM phải khớp, nếu không
script sẽ **từ chối**. Đó là tính năng, không phải lỗi — đừng vô hiệu hóa nó.

Quy tắc khi đụng tới dữ liệu:

- Thay đổi nội dung bộ câu → sửa **quy trình/manifest** rồi tái tạo bằng script,
  không chỉnh file đầu ra.
- Không suy đoán: không đoán cấp HSK theo độ dài câu, không đổi chữ đồng âm hay
  chữ số theo phỏng đoán. Cấp lấy từ mã đề nguồn (H124169Z = HSK 1,
  H225172Z = HSK 2).
- Xuất audio giữ nguyên: mono PCM 16-bit 24 kHz, **không** đổi tốc độ, giọng,
  cao độ hay khử nhiễu.
- ID có dạng `HSK3_L1_H124169Z_Q06_T01`; `T` là lượt thoại, `source_reading`
  là lần đọc trong MP3 — không phải cấp suy từ văn bản. Nhóm độ dài chỉ đo số
  chữ: ngắn ≤10, vừa 11–15, dài 16–20.

---

## 8. Hợp đồng API (giữ ổn định)

| Method | Endpoint | Ghi chú |
| --- | --- | --- |
| GET | `/api/catalog` | Nguồn, số bài mỗi cấp |
| GET | `/api/lessons?page=0&size=6&hskLevel=1&band=short` | **Không** kèm đáp án |
| GET | `/api/lessons/{id}` | Có `hskLevel`/`hskVersion` |
| GET | `/api/lessons/{id}/audio` | WAV, HTTP byte range |
| POST | `/api/lessons/{id}/attempts` | Body có `answer`; **không** trả đáp án |
| GET | `/api/lessons/{id}/answer` | Đáp án/pinyin — chỉ khi chủ động mở |
| GET | `/api/attempts?page=0&size=10` | Page object, mới nhất trước · Khách: tối đa 20 lượt của phiên · Tài khoản: toàn bộ |
| GET | `/api/auth/me` | `{user, googleEnabled}` |
| POST | `/api/auth/register` · `/api/auth/login` · `/api/auth/logout` | Session cookie |
| GET | `/oauth2/authorization/google` | Chỉ khi có `GOOGLE_CLIENT_ID/SECRET` |

Ràng buộc đầu vào (giữ nguyên, có test phủ):
`hskLevel` chỉ nhận `1` hoặc `2`; bỏ tham số → cả hai cấp; giá trị khác → **400**.
`band`: short/medium/long hoặc bỏ. `size`: 1–50. `page` bắt đầu từ 0.
Đổi hành vi endpoint = đổi hợp đồng: phải cập nhật test và ghi rõ trong mô tả.

Bảo mật (giữ nguyên, có test phủ):
- Phản hồi chấm bài chỉ chứa chữ người dùng đã gõ (`type`, `actual`, `gapBefore`)
  và `gapAtEnd`; **không bao giờ** trả chữ đáp án hay vị trí đáp án cụ thể.
- Mọi POST yêu cầu CSRF (`X-XSRF-TOKEN` từ cookie `XSRF-TOKEN`). Test MockMvc
  dùng `.with(csrf())`; script Python và frontend đọc cookie rồi gửi header.
- Lịch sử khách khoá theo khoá trong session (`tingxie.practiceKey`), không theo
  session id (id đổi khi đăng nhập). Đăng nhập chuyển lượt khách sang tài khoản.
- Liên kết Google theo `sub`, không theo email. Tự liên kết với email trùng chỉ khi
  `email_verified=true`, và thu hồi mật khẩu của tài khoản chưa xác minh.
- Mật khẩu: BCrypt (delegating encoder), tối đa 72 byte; lỗi đăng nhập trả cùng
  một thông báo cho email sai, mật khẩu sai, tài khoản chỉ có Google.

---

## 9. Quy ước theo vùng

**Backend (Java/Spring)**
- Dùng Lombok sẵn có; không tự viết lại getter/setter thủ công.
- Validation bằng annotation (`spring-boot-starter-validation`), không rải
  if-check rải rác.
- Cấu hình qua biến môi trường (xem bảng env trong README); không hardcode port,
  đường dẫn hay origin. Launcher yêu cầu **không** override path/port/profile.
- Giữ ranh giới controller → service → repository rõ ràng. `ServiceBoundaryTest`
  khoá: `ApiController` chỉ có field `LessonService`, `AttemptService`, mọi method
  trả `ResponseEntity`; service không nhận/trả kiểu `jakarta.servlet` hay
  `org.springframework.http`. Helper HTTP đặt ở `web/` hoặc `security/`.

**Frontend (React)**
- React 19, ESM, function component + hooks. Theo cấu trúc feature ở mục 3.
- Gọi API qua `src/lib/http.js` và lớp `features/dictation/api`, không fetch
  rải rác trong component.
- Giữ hành vi UI đã mô tả trong README (sessionStorage cho bộ lọc, phím tắt
  Tab/Enter/Shift+Tab/Esc, tốc độ 0.8/1.0/1.2x, IME tối đa 32 chữ). Đổi hành vi
  phải cập nhật test `*.test.jsx` kèm theo.

**Scripts (Python)**
- Python 3.10+, thuần stdlib + công cụ hiện có; mỗi hàm thay đổi hành vi phải có
  test trong `tests/`.
- Script phải **idempotent** và tôn trọng checksum; thất bại thì fail rõ ràng,
  không "sửa lặng" dữ liệu.

---

## 10. Git & bàn giao

- Nhánh: tạo nhánh riêng cho mỗi thay đổi; **không** commit thẳng lên `main`.
- Commit nhỏ, một chủ đề; message mô tả *cái gì* và *tại sao*, không chỉ *cái gì*.
- Trước khi mở PR: chạy đủ bộ test ở mục 6 và nêu kết quả trong mô tả PR.
- Không commit file sinh tự động / secrets (mục 4).

**Định nghĩa "Hoàn thành":**
1. Code chạy đúng yêu cầu, trong phạm vi được giao.
2. Build + test vùng liên quan đã chạy và **xanh** (nêu rõ lệnh & kết quả).
3. Không chạm file bị cấm ở mục 4 & 7.
4. Hợp đồng API và hành vi UI được giữ, hoặc nếu đổi thì test đã cập nhật.
5. Mô tả thay đổi trung thực: đã làm gì, chưa làm gì, giả định nào còn mở.
