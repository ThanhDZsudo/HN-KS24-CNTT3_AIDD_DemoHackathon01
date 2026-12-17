# PHIẾU NỘP BÀI – HACKATHON 01 (150 PHÚT)

- **Mã đề:** 01
- **Họ và tên:** Nguyễn Tiến Thành
- **Lớp:** K24-CNTT3
- **Link repository GitHub:** https://github.com/ThanhDZsudo/HN-KS24-CNTT3_AIDD_DemoHackathon01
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
>>> GET /api/health
HTTP 200: {"ok":true,"today":"2026-12-20"}

>>> GET /api/stays
HTTP 200: [{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-22","nights":3,"totalPrice":600000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":3,"petName":"Lucky","ownerName":"Le Thu Ha","kennelType":"LARGE","checkInDate":"2026-12-20","nights":2,"totalPrice":500000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":4,"petName":"Kiki","ownerName":"Pham Gia Huy","kennelType":"SMALL","checkInDate":"2026-12-28","nights":1,"totalPrice":200000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"CANCELLED"},{"id":5,"petName":"Max","ownerName":"Do Hai Nam","kennelType":"LARGE","checkInDate":"2026-12-15","nights":2,"totalPrice":500000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":500000,"status":"COMPLETED"},{"id":6,"petName":"Su","ownerName":"Vo Lan Chi","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":7,"petName":"Bi","ownerName":"Hoang Duc Anh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":8,"petName":"Na","ownerName":"Bui Thanh Mai","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},{"id":9,"petName":"Xoai","ownerName":"Dang Quang Vinh","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1,"totalPrice":200000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"}]

>>> GET /api/stays?petName=%20milo%20
HTTP 200: [{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-25","nights":2,"totalPrice":400000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"}]

>>> GET /api/stays?status=INVALID
HTTP 400: {"error":"Invalid status 'INVALID'. Allowed: BOOKED, CANCELLED, COMPLETED"}

>>> POST /api/stays
BODY: {"petName":"Mun","ownerName":"An","kennelType":"SMALL","checkInDate":"2026-02-31","nights":2}
HTTP 400: {"error":"checkInDate must be a valid YYYY-MM-DD calendar date"}

>>> POST /api/stays
BODY: {"petName":"Mun","ownerName":"An","kennelType":"SMALL","checkInDate":"2026-12-26","nights":1}
HTTP 409: {"error":"Full capacity for SMALL on 2026-12-26"}

>>> POST /api/stays
BODY: {"petName":"Mun","ownerName":"An","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2}
HTTP 201: {"id":10,"petName":"Mun","ownerName":"An","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2,"totalPrice":500000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"}

>>> POST /api/stays/4/cancel
HTTP 409: {"error":"Only BOOKED stays can be cancelled"}

>>> POST /api/stays/10/cancel
HTTP 200: {"id":10,"petName":"Mun","ownerName":"An","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2,"totalPrice":500000,"rescheduleCount":0,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"CANCELLED"}

- React UI (http://localhost:5173/): tìm " milo " -> chỉ hiện #1 Milo; F5 giữ nguyên URL ?petName=+milo+ và kết quả lọc từ MySQL; 0 lỗi console, 0 network failure.
```

---

## 3. Bằng chứng chạy thật – Vấn đề 2 (Đổi ngày nhận chuồng & Lịch sử đổi lịch)
Dán đầu vào và kết quả chạy thực tế (phí 0%, phí 15%, phí 30%, chặn lần 3, chặn đầy 4 chỗ cùng loại, lịch sử đổi):

```text
>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-28"}
HTTP 200: {"stay":{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-28","nights":2,"totalPrice":400000,"rescheduleCount":1,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},"fee":0,"history":[{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-28","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"}]}

>>> POST /api/stays/2/reschedule
BODY: {"newDate":"2026-12-29"}
HTTP 200: {"stay":{"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"rescheduleCount":1,"totalFee":90000,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},"fee":90000,"history":[{"id":2,"stayId":2,"oldDate":"2026-12-22","newDate":"2026-12-29","daysBefore":2,"fee":90000,"rescheduledAt":"2026-12-20"}]}

>>> POST /api/stays/3/reschedule
BODY: {"newDate":"2026-12-26"}
HTTP 200: {"stay":{"id":3,"petName":"Lucky","ownerName":"Le Thu Ha","kennelType":"LARGE","checkInDate":"2026-12-26","nights":2,"totalPrice":500000,"rescheduleCount":1,"totalFee":150000,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},"fee":150000,"history":[{"id":3,"stayId":3,"oldDate":"2026-12-20","newDate":"2026-12-26","daysBefore":0,"fee":150000,"rescheduledAt":"2026-12-20"}]}

>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-26"}
HTTP 409: {"error":"Full capacity for SMALL on 2026-12-26"}

>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-28"}
HTTP 400: {"error":"newDate must differ from current checkInDate"}

>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-19"}
HTTP 400: {"error":"newDate cannot be before TODAY"}

>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-30"}
HTTP 200: {"stay":{"id":1,"petName":"Milo","ownerName":"Nguyen Minh Anh","kennelType":"SMALL","checkInDate":"2026-12-30","nights":2,"totalPrice":400000,"rescheduleCount":2,"totalFee":0,"loyaltyCode":null,"discount":0,"finalAmount":null,"status":"BOOKED"},"fee":0,"history":[{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-28","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"},{"id":4,"stayId":1,"oldDate":"2026-12-28","newDate":"2026-12-30","daysBefore":8,"fee":0,"rescheduledAt":"2026-12-20"}]}

>>> POST /api/stays/1/reschedule
BODY: {"newDate":"2026-12-31"}
HTTP 409: {"error":"Maximum reschedule limit (2) reached"}

>>> GET /api/stays/1/history
HTTP 200: [{"id":1,"stayId":1,"oldDate":"2026-12-25","newDate":"2026-12-28","daysBefore":5,"fee":0,"rescheduledAt":"2026-12-20"},{"id":4,"stayId":1,"oldDate":"2026-12-28","newDate":"2026-12-30","daysBefore":8,"fee":0,"rescheduledAt":"2026-12-20"}]

- Kiểm tra bảng `reschedule_logs` trong MySQL (`pawcare_db`): lưu đủ 4 bản ghi (id 1..4) và giữ nguyên sau F5 trên trình duyệt ("Lịch sử đổi lịch đơn #1 (Milo)" hiển thị đủ 2 lần đổi).
```

---

## 4. Bằng chứng chạy thật – Vấn đề 3 (Hoàn tất đơn với PAW10 & Báo cáo theo ngày)
Dán đầu vào và kết quả chạy thực tế (hoàn tất đơn #2 có PAW10, từ chối mã sai/đơn 1 đêm, báo cáo ngày 2026-12-29 & 2026-12-26):

```text
>>> POST /api/stays/6/complete
BODY: {"loyaltyCode":"PAW10"}
HTTP 400: {"error":"PAW10 requires at least 2 nights"}

>>> POST /api/stays/6/complete
BODY: {"loyaltyCode":"WRONG"}
HTTP 400: {"error":"Invalid loyaltyCode: WRONG"}

>>> POST /api/stays/2/complete
BODY: {"loyaltyCode":"PAW10"}
HTTP 200: {"id":2,"petName":"Bong","ownerName":"Tran Quoc Bao","kennelType":"SMALL","checkInDate":"2026-12-29","nights":3,"totalPrice":600000,"rescheduleCount":1,"totalFee":90000,"loyaltyCode":"PAW10","discount":60000,"finalAmount":630000,"status":"COMPLETED"}

>>> POST /api/stays/2/cancel
HTTP 409: {"error":"Only BOOKED stays can be cancelled"}

>>> POST /api/stays/2/reschedule
BODY: {"newDate":"2026-12-30"}
HTTP 409: {"error":"Only BOOKED stays can be rescheduled"}

>>> GET /api/reports/daily?date=2026-12-29
HTTP 200: {"date":"2026-12-29","small":{"used":0,"available":4,"capacity":4},"large":{"used":0,"available":4,"capacity":4},"completedCount":1,"originalRevenue":600000,"totalRescheduleFee":90000,"totalDiscount":60000,"actualRevenue":630000}

>>> GET /api/reports/daily?date=2026-12-26
HTTP 200: {"date":"2026-12-26","small":{"used":4,"available":0,"capacity":4},"large":{"used":1,"available":3,"capacity":4},"completedCount":0,"originalRevenue":0,"totalRescheduleFee":0,"totalDiscount":0,"actualRevenue":0}

>>> GET /api/reports/daily?date=2026-12-15
HTTP 200: {"date":"2026-12-15","small":{"used":0,"available":4,"capacity":4},"large":{"used":0,"available":4,"capacity":4},"completedCount":1,"originalRevenue":500000,"totalRescheduleFee":0,"totalDiscount":0,"actualRevenue":500000}

>>> GET /api/reports/daily
HTTP 400: {"error":"Missing required parameter: date"}

- Kiểm thử tự động `gradle test --offline --rerun-tasks`: 22/22 tests passed (DateParserTest 5/5, StayServiceTest 10/10, ReportServiceTest 2/2, StayAndReportControllerTest 5/5).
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
=== git log --oneline (trước commit cuối submission.md) ===
6052584 docs: update submission.md with diff review, test summary, and git logs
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
