# PawCare Clinic Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the complete PawCare Clinic pet boarding backend (Spring Boot 3 + JPA + MySQL), React frontend, TDD test suite, `sample-agent.diff` review, and real verification evidence in `submission.md`.

**Architecture:** Spring Boot layered architecture (`model`, `repository`, `dto`, `exception`, `service`, `controller`) backed by MySQL tables `stays` and `reschedule_logs`, paired with a single-page React 18 Vite UI consuming `/api/stays` and `/api/reports/daily`. All dates use strict `uuuu-MM-dd` parsing against an injectable `TodayProvider` (`PAWCARE_TODAY`, default `2026-12-20`).

**Tech Stack:** Java 17, Spring Boot 3.3.5, Spring Data JPA, MySQL Connector/J, JUnit 5 + Mockito + MockMvc, React 18.3, Vite 5.4.

**Spec:** `docs/superpowers/specs/2026-12-17-pawcare-clinic-design.md`

## Global Constraints
- `TODAY` defaults to `"2026-12-20"` from `PAWCARE_TODAY` (`pawcare.today`).
- `SMALL = 200000` VND/night, `LARGE = 250000` VND/night, `nights` in `1..30`, max `4` `BOOKED` stays per day per kennel type.
- Reschedule max `2` times; fees `0%` (`>=3` days), `15%` (`1..2` days), `30%` (`0` days), `<0` days -> `409`.
- Loyalty `"PAW10"` requires `nights >= 2`, `10%` of `totalPrice` rounded integer capped at `100000`; `finalAmount = totalPrice + totalFee - discount`.
- Error JSON is always `{"error": "..."}` with exact HTTP statuses (`400`, `404`, `409`).
- Never open, print, or commit `.env`; never modify `sample-agent.diff` or `database/init.sql`.

## Review Focus
- Seed row #5 (`Max`, `COMPLETED` in `init.sql`) has `final_amount = NULL` initially in DB; daily report must derive `totalPrice + totalFee - discount` when `finalAmount` is null.
- Strict calendar validation (`2026-02-31`, `2026-02-29`, `2026-13-01`) must return `400 {"error": "..."}`, not `500` or lenient rollover to March.
- Malformed JSON / wrong field types (e.g. `nights: "abc"` or `1.5`, empty request body) must be caught by `@RestControllerAdvice` and return `400 {"error": "..."}`.
- Reschedule `newDate` checks (`< TODAY` or `== oldDate`) must return `400` even when `daysBefore` is calculated against `TODAY -> oldDate`.
- Re-filtering or reloading stays in React must preserve filters and persist across browser reload.

---

### Task 1: Project Docs & Domain Foundations (Entities, Repositories, Exceptions, DTOs)

**Files:**
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/model/KennelType.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/model/StayStatus.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/model/Stay.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/model/RescheduleLog.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/repository/StayRepository.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/repository/RescheduleLogRepository.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/exception/ApiException.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/exception/GlobalExceptionHandler.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/service/TodayProvider.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/service/DateParser.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/dto/*.java`
- Test: `pawcare-clinic/backend/src/test/java/com/pawcare/service/DateParserTest.java`

**Interfaces:**
- Produces: `Stay`, `RescheduleLog`, `KennelType`, `StayStatus`, `StayRepository`, `RescheduleLogRepository`, `ApiException`, `TodayProvider`, `DateParser.parseStrictDate(String, String)`, DTO records (`CreateStayRequest`, `RescheduleRequest`, `CompleteStayRequest`, `StayResponse`, `RescheduleLogDto`, `RescheduleResponse`, `KennelCapacityDto`, `DailyReportResponse`).

- [ ] **Step 1: Write failing `DateParserTest` covering valid date, `2026-02-31`, `2026-02-29`, wrong format, blank**
- [ ] **Step 2: Run `gradle test --tests com.pawcare.service.DateParserTest` -> verify FAIL**
- [ ] **Step 3: Implement domain models, enums, repositories, exceptions, `TodayProvider`, `DateParser`, and DTOs**
- [ ] **Step 4: Run `gradle test --tests com.pawcare.service.DateParserTest` -> verify PASS**
- [ ] **Step 5: Commit docs + domain foundation**

---

### Task 2: Problem 1–3 Service Logic (TDD)

**Files:**
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/service/StayService.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/service/ReportService.java`
- Test: `pawcare-clinic/backend/src/test/java/com/pawcare/service/StayServiceTest.java`
- Test: `pawcare-clinic/backend/src/test/java/com/pawcare/service/ReportServiceTest.java`

**Interfaces:**
- Consumes: Task 1 entities, repositories, `ApiException`, `TodayProvider`, `DateParser`, DTOs.
- Produces:
  - `StayService.listStays(String petName, String status): List<StayResponse>`
  - `StayService.createStay(CreateStayRequest req): StayResponse`
  - `StayService.cancelStay(Long id): StayResponse`
  - `StayService.rescheduleStay(Long id, RescheduleRequest req): RescheduleResponse`
  - `StayService.getRescheduleHistory(Long id): List<RescheduleLogDto>`
  - `StayService.completeStay(Long id, CompleteStayRequest req): StayResponse`
  - `ReportService.getDailyReport(String rawDate): DailyReportResponse`

- [ ] **Step 1: Write failing `StayServiceTest` covering Problem 1 (list/filter trim `" milo "`, invalid status 400, create pricing/date/nights/capacity 409, cancel 200/404/409)**
- [ ] **Step 2: Run `gradle test --tests com.pawcare.service.StayServiceTest` -> verify FAIL**
- [ ] **Step 3: Implement Problem 1 methods in `StayService` and verify GREEN**
- [ ] **Step 4: Add failing tests for Problem 2 (0%/15%/30% fees, overdue `<0` -> 409, 3rd attempt -> 409, separate SMALL/LARGE capacity 409, past/same newDate -> 400, log persisted) -> verify FAIL -> implement `rescheduleStay` & `getRescheduleHistory` -> verify PASS**
- [ ] **Step 5: Add failing tests for Problem 3 (`PAW10` cap 100k, `<2` nights 400, invalid code 400, `finalAmount`, post-complete 409, daily report capacity & revenue including null `finalAmount` fallback) -> verify FAIL -> implement `completeStay` & `ReportService` -> verify PASS**
- [ ] **Step 6: Commit backend service layer and unit tests**

---

### Task 3: REST Controllers & MockMvc Integration Tests

**Files:**
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/controller/StayController.java`
- Create: `pawcare-clinic/backend/src/main/java/com/pawcare/controller/ReportController.java`
- Test: `pawcare-clinic/backend/src/test/java/com/pawcare/controller/StayAndReportControllerTest.java`

**Interfaces:**
- Consumes: `StayService`, `ReportService`, `GlobalExceptionHandler`.
- Produces: `/api/stays`, `/api/stays/{id}/cancel`, `/api/stays/{id}/reschedule`, `/api/stays/{id}/history`, `/api/stays/{id}/complete`, `/api/reports/daily`.

- [ ] **Step 1: Write failing `@WebMvcTest` controller tests covering HTTP statuses (200, 201, 400, 404, 409), JSON error payload `{"error": ...}`, strict JSON number/date rejection**
- [ ] **Step 2: Run `gradle test --tests com.pawcare.controller.StayAndReportControllerTest` -> verify FAIL**
- [ ] **Step 3: Implement `StayController` and `ReportController`**
- [ ] **Step 4: Run full `gradle test` -> verify all tests PASS**
- [ ] **Step 5: Commit controllers and controller tests**

---

### Task 4: Frontend React UI & Vite Production Build

**Files:**
- Modify: `pawcare-clinic/frontend/src/App.jsx`
- Modify: `pawcare-clinic/frontend/src/styles.css`

**Interfaces:**
- Consumes: `/api/health`, `/api/stays`, `/api/stays/{id}/cancel`, `/api/stays/{id}/reschedule`, `/api/stays/{id}/history`, `/api/stays/{id}/complete`, `/api/reports/daily`.

- [ ] **Step 1: Install frontend dependencies (`npm install` in `frontend/`) if `node_modules` missing**
- [ ] **Step 2: Implement full interactive UI in `App.jsx` + `styles.css` (create, filter/search, cancel, reschedule + history modal/panel, complete + loyalty code, daily capacity & revenue report)**
- [ ] **Step 3: Run `npm run build` in `frontend/` -> verify exit code 0**
- [ ] **Step 4: Commit frontend implementation**

---

### Task 5: `sample-agent.diff` Review, Evidence Verification & `submission.md`

**Files:**
- Modify: `submission.md`

- [ ] **Step 1: Inspect `sample-agent.diff` line-by-line and document the 3 critical bugs, consequences, and fixes in `submission.md` Section 5**
- [ ] **Step 2: Run all real verification commands (`gradle test`, `npm run build`, and live MySQL/API check if DB accessible; or document exact run evidence and any blocked live MySQL credential requirement honestly)**
- [ ] **Step 3: Populate `submission.md` Sections 1–6 accurately from observed outputs**
- [ ] **Step 4: Commit `submission.md` and verify `git log --oneline`, `git diff --stat`, and `git status` are clean**
