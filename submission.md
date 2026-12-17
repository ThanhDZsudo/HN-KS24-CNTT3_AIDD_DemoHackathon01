# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:**
- **Lớp:**
- **Link repository GitHub:**
- **Hệ điều hành:** Windows
- **Phiên bản Java, Gradle, Node:** Java 17.0.20.1, Gradle 9.2.0, Node v22.18.0

---

## 1. Tóm tắt quy trình AI-Driven & Tài liệu trong repository
Liệt kê đường dẫn các tệp quy ước, phân tích/đặc tả và kế hoạch bạn đã tạo trong repository:

```text
- AGENTS.md: Quy ước dự án cho agent (stack, quy tắc bảo mật không mở/commit .env, ràng buộc TODAY=2026-12-20, chuẩn JSON lỗi 400/404/409, quy tắc giá/sức chứa/phí đổi/PAW10 và kiểm thử bắt buộc).
- docs/superpowers/specs/2026-12-17-pawcare-clinic-design.md: Làm rõ yêu cầu chức năng, các trường hợp biên (ngày không hợp lệ, seed Max #5 null final_amount, tách sức chứa SMALL/LARGE, thứ tự validate) và phạm vi không làm.
- docs/superpowers/plans/2026-12-17-pawcare-clinic-plan.md: Kế hoạch chia 5 task theo từng bước kiểm chứng được (Entity/Repo -> Service TDD -> Controller MockMvc -> React UI -> Review & Submission).
```

---

## 2. Bằng chứng chạy thật – Vấn đề 1 (Quản lý đơn cốt lõi: Danh sách, Lọc, Tạo đơn, Huỷ đơn)
Dán đầu vào và kết quả chạy thực tế (cả ca thành công lẫn ca lỗi biên như tìm `" milo "`, trạng thái sai, đầy 4 chuồng, huỷ đơn đã huỷ):

```text
[KẾT QUẢ KIỂM THỬ TỰ ĐỘNG ĐÃ CHẠY - gradle test]
- DateParserTest (5/5 passed), StayServiceTest (10/10 passed), StayAndReportControllerTest (5/5 passed):
  + listStays(" milo ", "") -> trim + lowercase thành "milo", escape wildcard SQL LIKE (" 50%_! " -> "50!%!_!!").
  + listStays(null, "PENDING") & listStays(null, "   ") -> trả 400 {"error": "..."}.
  + createStay("  Biscuit ", " Lan ", "LARGE", "2026-12-24", 3) -> 201 Created, totalPrice = 750000, status = BOOKED.
  + createStay với petName rỗng / kennelType="MEDIUM" / checkInDate="2026-02-31" / checkInDate="2026-12-19" / nights=0 / nights=31 / nights=1.5 / nights="abc" -> 400 {"error": "..."}.
  + createStay khi ngày 2026-12-26 (SMALL) đã có 4 đơn BOOKED -> 409 Conflict.
  + cancelStay: BOOKED -> CANCELLED (200 OK); đơn #4 CANCELLED -> 409 Conflict; đơn #999 -> 404 Not Found.

[CẦN BỔ SUNG BẰNG CHỨNG HTTP THỰC TẾ TRÊN MYSQL SAU KHI KHỞI CHẠY SERVER VỚI MẬT KHẨU MYSQL CỦA BẠN]
- Sau khi nạp database/init.sql và chạy `gradle bootRun` (PAWCARE_TODAY=2026-12-20), chạy lần lượt các ca trên cổng 8080 và dán response JSON thực tế vào đây:
  1) GET /api/stays?petName=%20milo%20
  2) GET /api/stays?status=INVALID
  3) POST /api/stays (hợp lệ -> 201; checkInDate=2026-02-31 -> 400; 2026-12-26 SMALL đầy 4 chỗ -> 409)
  4) POST /api/stays/4/cancel (409) và tạo mới rồi cancel -> 200 (vẫn giữ dòng trong MySQL)
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
[KẾT QUẢ KIỂM THỬ TỰ ĐỘNG ĐÃ CHẠY - gradle test]
- StayServiceTest & StayAndReportControllerTest (passed):
  + Đổi đơn #1 Milo (2026-12-25 -> 2026-12-28, TODAY=2026-12-20, daysBefore=5 >= 3): fee = 0, rescheduleCount = 1, lưu RescheduleLog.
  + Đổi đơn #2 Bong (2026-12-22 -> 2026-12-29, daysBefore=2): fee = 90000 (15% của 600000), totalFee = 90000.
  + Đổi đơn #3 Lucky (2026-12-20 -> 2026-12-26, daysBefore=0, LARGE): fee = 150000 (30% của 500000), không bị chặn bởi 4 đơn SMALL của ngày 2026-12-26.
  + Đơn quá ngày nhận chuồng (checkInDate=2026-12-19, daysBefore=-1) -> 409 Conflict.
  + Đổi lần thứ 3 (rescheduleCount=2) -> 409 Conflict.
  + Đổi sang ngày đầy 4 chỗ cùng loại (2026-12-26 SMALL) -> 409 Conflict.
  + Đổi sang ngày cũ hoặc < TODAY -> 400 Bad Request.

[CẦN BỔ SUNG BẰNG CHỨNG HTTP THỰC TẾ TRÊN MYSQL SAU KHI KHỞI CHẠY SERVER VỚI MẬT KHẨU MYSQL CỦA BẠN]
- Dán kết quả chạy thật POST /api/stays/{id}/reschedule và GET /api/stays/{id}/history cho các ca trên.
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
[KẾT QUẢ KIỂM THỬ TỰ ĐỘNG ĐÃ CHẠY - gradle test]
- StayServiceTest & ReportServiceTest (passed):
  + completeStay đơn #2 Bong (totalPrice=600000, nights=3, totalFee=90000, loyaltyCode="PAW10") -> discount=60000, finalAmount=630000, status=COMPLETED.
  + completeStay đơn 6 đêm (totalPrice=1500000, loyaltyCode="PAW10") -> discount bị chặn trần 100000, finalAmount=1400000.
  + completeStay đơn 1 đêm với "PAW10" hoặc mã sai "WRONG" -> 400 Bad Request.
  + Sau khi COMPLETED, gọi cancelStay hoặc rescheduleStay -> 409 Conflict.
  + ReportServiceTest ngày 2026-12-29 & missing date -> tách riêng SMALL/LARGE (4 chỗ/loại), cộng đúng totalPrice, totalFee, discount, finalAmount (kể cả fallback nếu finalAmount null như đơn mẫu #5 Max), thiếu/sai ngày -> 400.

[CẦN BỔ SUNG BẰNG CHỨNG HTTP THỰC TẾ TRÊN MYSQL SAU KHI KHỞI CHẠY SERVER VỚI MẬT KHẨU MYSQL CỦA BẠN]
- Dán kết quả chạy thật POST /api/stays/2/complete (PAW10), ca lỗi 1 đêm/mã sai, và GET /api/reports/daily?date=2026-12-29 & 2026-12-26.
```

---

## 5. Phản biện mã agent – Vấn đề 4 (`sample-agent.diff`)

| STT | Vị trí / Đoạn mã lỗi | Hậu quả khi chạy thực tế | Cách sửa đúng |
|---|---|---|---|
| 1 | `StayService.java` – hàm `cancelStay` (`sample-agent.diff` dòng 9–14): Agent đã xoá đoạn kiểm tra `if (stay.getStatus() != StayStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, ...); }`. | Đơn đã `COMPLETED` (đã chốt thanh toán) hoặc đã `CANCELLED` vẫn bị huỷ lại thành `CANCELLED` và trả `200 OK` thay vì `409 Conflict`, làm sai lệch dữ liệu đơn hoàn tất và báo cáo doanh thu ngày. | Khôi phục kiểm tra trạng thái trước khi cập nhật: chỉ cho phép huỷ khi `stay.getStatus() == StayStatus.BOOKED`, ngược lại ném `ApiException(HttpStatus.CONFLICT, "Only BOOKED stays can be cancelled")`. |
| 2 | `StayService.java` – hàm `rescheduleStay` (`sample-agent.diff` dòng 27–30): `stayRepository.countByCheckInDateAndStatus(newDate, StayStatus.BOOKED)` không truyền `kennelType`. | Đếm gộp cả hai loại chuồng `SMALL` và `LARGE` vào chung giới hạn 4 chỗ/ngày. Ví dụ ngày `2026-12-26` đã đầy 4 đơn `SMALL` nhưng trống `LARGE`, khi đổi đơn `LARGE` sang `2026-12-26` sẽ bị chặn nhầm lỗi `409`, hoặc ngược lại vượt quá 4 chỗ một loại. | Thay bằng truy vấn lọc theo cả loại chuồng: `stayRepository.countByCheckInDateAndKennelTypeAndStatus(newDate, stay.getKennelType(), StayStatus.BOOKED)` trước khi kiểm tra `>= 4`. |
| 3 | `StayService.java` – hàm `rescheduleStay` (`sample-agent.diff` dòng 32–36 và 17–41): Tính `long daysBefore = ChronoUnit.DAYS.between(stay.getCheckInDate(), newDate);`; đồng thời thiếu chặn `newDate < TODAY`, `newDate.equals(oldDate)`, `daysBefore < 0`, và dòng 40–41 không lưu `RescheduleLog` mà trả về `List.of()`. | Sai hoàn toàn logic phí đổi lịch (VD dời `2026-12-22` -> `2026-12-25` ra `3` ngày nên miễn phí `0`, dù tính từ `TODAY = 2026-12-20` chỉ báo trước `2` ngày phải chịu phí `15%`; dời lùi ngày ra số âm cũng miễn phí `0`). Đơn quá hạn hoặc ngày mới không hợp lệ không bị chặn (`409`/`400`), và lịch sử đổi lịch mất hoàn toàn không lưu vào MySQL. | Validate `newDate >= TODAY` và `!newDate.equals(oldDate)` (`400`); tính `daysBefore = ChronoUnit.DAYS.between(today, oldDate)` và nếu `< 0` ném `409`; lưu bản ghi `RescheduleLog(stay, oldDate, newDate, (int) daysBefore, fee, today)` vào MySQL rồi truy vấn lại danh sách `history` để trả về trong `RescheduleResponse`. |

---

## 6. Rà soát thay đổi, Build React & Lịch sử Git
Dán kết quả `git log --oneline`, `git diff --stat` (hoặc `git log --stat -n 3`), `git status` và kết quả `npm run build` ở `frontend/`:

```text
=== git log --oneline (trước commit submission.md) ===
56a20c2 fix: escape SQL LIKE wildcards, expand controller tests, and persist React URL filters
835e49b feat(frontend): connect PawCare React UI to stay, reschedule, checkout, and report APIs
3a29126 feat(backend): add stay and report REST controllers with MockMvc tests
edea7e6 feat(backend): add project specs, domain models, and stay/report services
202e6e7 chore: initial starter-kit baseline

=== git diff --stat 202e6e7..56a20c2 ===
 AGENTS.md                                          |  25 ++
 .../plans/2026-12-17-pawcare-clinic-plan.md        | 128 ++++++
 .../specs/2026-12-17-pawcare-clinic-design.md      |  69 ++++
 pawcare-clinic/backend/build.gradle                |   1 +
 .../com/pawcare/controller/ReportController.java   |  25 ++
 .../com/pawcare/controller/StayController.java     |  66 +++
 .../java/com/pawcare/dto/CompleteStayRequest.java  |   4 +
 .../java/com/pawcare/dto/CreateStayRequest.java    |   9 +
 .../java/com/pawcare/dto/DailyReportResponse.java  |  12 +
 .../java/com/pawcare/dto/KennelCapacityDto.java    |   4 +
 .../java/com/pawcare/dto/RescheduleLogDto.java     |  25 ++
 .../java/com/pawcare/dto/RescheduleRequest.java    |   4 +
 .../java/com/pawcare/dto/RescheduleResponse.java   |   6 +
 .../main/java/com/pawcare/dto/StayResponse.java    |  42 ++
 .../java/com/pawcare/exception/ApiException.java   |  18 +
 .../pawcare/exception/GlobalExceptionHandler.java  |  41 ++
 .../main/java/com/pawcare/model/KennelType.java    |  17 +
 .../main/java/com/pawcare/model/RescheduleLog.java |  86 ++++
 .../src/main/java/com/pawcare/model/Stay.java      | 173 ++++++++
 .../main/java/com/pawcare/model/StayStatus.java    |   8 +
 .../repository/RescheduleLogRepository.java        |  11 +
 .../com/pawcare/repository/StayRepository.java     |  27 ++
 .../main/java/com/pawcare/service/DateParser.java  |  29 ++
 .../java/com/pawcare/service/ReportService.java    |  65 +++
 .../main/java/com/pawcare/service/StayService.java | 268 ++++++++++++
 .../java/com/pawcare/service/TodayProvider.java    |  20 +
 .../src/main/resources/application.properties      |   1 +
 .../controller/StayAndReportControllerTest.java    | 203 +++++++++
 .../java/com/pawcare/service/DateParserTest.java   |  60 +++
 .../com/pawcare/service/ReportServiceTest.java     |  83 ++++
 .../java/com/pawcare/service/StayServiceTest.java  | 318 ++++++++++++++
 pawcare-clinic/frontend/src/App.jsx                | 460 +++++++++++++++++++--
 pawcare-clinic/frontend/src/styles.css             |  48 ++-
 33 files changed, 2316 insertions(+), 40 deletions(-)

=== git log --stat -n 3 (tính đến 56a20c2) ===
commit 56a20c2d24f9444fef0c9408f56f4216b59efd81
Author: nguyen thanh <thenngk6@gmail.com>
Date:   Thu Dec 17 12:59:38 2026 +0700

    fix: escape SQL LIKE wildcards, expand controller tests, and persist React URL filters

 .../com/pawcare/repository/StayRepository.java     |   2 +-
 .../main/java/com/pawcare/service/StayService.java |   9 +-
 .../controller/StayAndReportControllerTest.java    |  47 ++++++
 .../java/com/pawcare/service/DateParserTest.java   |   6 +
 .../java/com/pawcare/service/StayServiceTest.java  |  17 ++
 pawcare-clinic/frontend/src/App.jsx                | 172 +++++++++++++++------
 6 files changed, 206 insertions(+), 47 deletions(-)

commit 835e49bef2037c1e5858319535bf34d645b44800
Author: nguyen thanh <thenngk6@gmail.com>
Date:   Thu Dec 17 12:54:48 2026 +0700

    feat(frontend): connect PawCare React UI to stay, reschedule, checkout, and report APIs

 pawcare-clinic/frontend/src/App.jsx    | 366 ++++++++++++++++++++++++++++++---
 pawcare-clinic/frontend/src/styles.css |  48 ++++-
 2 files changed, 380 insertions(+), 34 deletions(-)

commit 3a29126daaabdc8aef61d46a0c5ceb5acd7693af6d
Author: nguyen thanh <thenngk6@gmail.com>
Date:   Thu Dec 17 12:53:53 2026 +0700

    feat(backend): add stay and report REST controllers with MockMvc tests

 .../com/pawcare/controller/ReportController.java   |  25 ++++
 .../com/pawcare/controller/StayController.java     |  66 +++++++++
 .../controller/StayAndReportControllerTest.java    | 156 +++++++++++++++++++++
 3 files changed, 247 insertions(+)

=== git status ===
On branch main
nothing to commit, working tree clean

=== npm run build (pawcare-clinic/frontend) ===
> pawcare-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 31 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-BlP-YM69.css    1.63 kB │ gzip:  0.66 kB
dist/assets/index-BPpqLNL7.js   153.72 kB │ gzip: 49.06 kB
✓ built in 1.01s (exit code 0)
```
