# PawCare Clinic – Requirements, Edge Cases & Design Specification

## 1. Goal & Context
Build the full-stack `pawcare-clinic` pet boarding management application (Spring Boot 3 + MySQL 8 backend, React 18 + Vite frontend) solving Core Stay Management, Rescheduling with Fees & History, Checkout Completion with Loyalty Discount & Daily Reports, and reviewing `sample-agent.diff`.

## 2. Approaches Considered
- **Approach A (Selected): Normalized 2-table schema (`stays` + `reschedule_logs`) & REST action endpoints.**
  - Extends `stays` with `reschedule_count`, `total_fee`, `loyalty_code`, `discount`, `final_amount` (via JPA `ddl-auto=update` with `DEFAULT 0` compatibility for `database/init.sql`) and creates `reschedule_logs` (matching `DROP TABLE IF EXISTS reschedule_logs;` already present in `database/init.sql`).
  - Exposes `GET/POST /api/stays`, `POST /api/stays/{id}/cancel`, `POST /api/stays/{id}/reschedule`, `GET /api/stays/{id}/history`, `POST /api/stays/{id}/complete`, and `GET /api/reports/daily`.
  - Uses `POST` for state transitions so CORS matches the starter `CorsConfig` without needing `PATCH`.
- **Approach B (Rejected): Single `stays` table with JSON history column.**
  - Rejected because `database/init.sql` explicitly drops `reschedule_logs`, and relational rows allow clean SQL querying and ordered history persistence.

## 3. Non-Goals (Scope Boundaries)
- No authentication/login or multi-branch management.
- No modification to `database/init.sql`, `sample-agent.diff`, or `.env`.
- No multi-day overlapping occupancy matrix (capacity is defined per `check_in_date` + `kennel_type` for `BOOKED` stays, consistent with `init.sql` seed data #6–#9 on `2026-12-26`).
- No editing stay pet/owner/nights after creation outside cancel/reschedule/complete flows.

## 4. Detailed Functional Spec & Edge Cases

### 4.1 System Date (`TODAY`)
- Sourced from `pawcare.today` (`PAWCARE_TODAY` env var, default `2026-12-20`) via a dedicated `TodayProvider` component.

### 4.2 Problem 1: Core Stay Management
1. **List & Filter (`GET /api/stays?petName=&status=`)**
   - Always sorted ascending by `id`.
   - `petName`: trim leading/trailing spaces; if non-empty, case-insensitive substring match (`" milo "` finds `"Milo"`).
   - `status`: if omitted or empty string `""`, no status filter; if provided and whitespace-only or not in `{BOOKED, CANCELLED, COMPLETED}`, return `400 {"error": "..."}`.
2. **Create Stay (`POST /api/stays`)**
   - Fields: `petName` (trimmed, non-blank, <= 100 chars), `ownerName` (trimmed, non-blank, <= 100 chars), `kennelType` (`SMALL` or `LARGE`), `checkInDate` (strict `YYYY-MM-DD`, valid calendar date, `>= TODAY`), `nights` (integer `1..30`). Any violation -> `400`.
   - Capacity check: `count(checkInDate, kennelType, BOOKED) >= 4` -> `409`.
   - Compute `totalPrice = (SMALL ? 200000 : 250000) * nights`, persist with `status=BOOKED`, `rescheduleCount=0`, `totalFee=0`, `discount=0`, return `201`.
3. **Cancel Stay (`POST /api/stays/{id}/cancel`)**
   - Not found -> `404`.
   - `status != BOOKED` -> `409`.
   - Set `status = CANCELLED` (keep DB row), save and return `200`.

### 4.3 Problem 2: Reschedule & History
1. **Reschedule (`POST /api/stays/{id}/reschedule` body `{ "newDate": "YYYY-MM-DD" }`)**
   - Parse `newDate` strictly; missing/invalid calendar date -> `400`.
   - Lookup stay -> missing returns `404`.
   - Status must be `BOOKED` -> otherwise `409`.
   - `newDate < TODAY` or `newDate.equals(stay.checkInDate)` -> `400`.
   - `daysBefore = ChronoUnit.DAYS.between(TODAY, stay.checkInDate)`. If `daysBefore < 0` -> `409`.
   - `stay.rescheduleCount >= 2` -> `409`.
   - Capacity on `(newDate, stay.kennelType, BOOKED) >= 4` -> `409`.
   - Fee: `daysBefore >= 3` -> `0`; `daysBefore == 1 || 2` -> `(int) Math.round(totalPrice * 0.15)`; `daysBefore == 0` -> `(int) Math.round(totalPrice * 0.30)`.
   - Persist `RescheduleLog(stay, oldDate, newDate, (int) daysBefore, fee, TODAY)` and update `stay.checkInDate = newDate`, `rescheduleCount += 1`, `totalFee += fee`.
   - Return `200` with `{ stay, fee, history }` (history ordered oldest to newest).
2. **History (`GET /api/stays/{id}/history`)**
   - Lookup stay (`404` if missing), return ordered list of `RescheduleLog` DTOs (`200`).

### 4.4 Problem 3: Completion & Daily Report
1. **Complete (`POST /api/stays/{id}/complete` body `{ "loyaltyCode": "..." }` optional)**
   - Lookup stay -> `404` if missing; `status != BOOKED` -> `409`.
   - Trim `loyaltyCode`; if null or empty -> `discount = 0`, `loyaltyCode = null`.
   - If `"PAW10"`: require `nights >= 2` (else `400`); `discount = Math.min((int) Math.round(totalPrice * 0.10), 100000)`.
   - Any other non-empty code -> `400`.
   - `finalAmount = totalPrice + totalFee - discount`; set `status = COMPLETED`, persist and return `200`.
2. **Daily Report (`GET /api/reports/daily?date=YYYY-MM-DD`)**
   - Missing/blank/invalid calendar `date` -> `400`.
   - `BOOKED` capacity on `date` for `SMALL` and `LARGE` separately (`used`, `available = Math.max(0, 4 - used)`, `capacity = 4`).
   - Revenue metrics over `COMPLETED` stays whose `checkInDate == date`: `completedCount`, `originalRevenue` (sum `totalPrice`), `totalRescheduleFee` (sum `totalFee`), `totalDiscount` (sum `discount`), `actualRevenue` (sum `finalAmount != null ? finalAmount : totalPrice + totalFee - discount` — safely handles seed row #5 `Max` from `init.sql`).

### 4.5 Frontend React UI (`App.jsx`)
- Connects to `/api/health` and loads `/api/stays` on mount and after mutations.
- Supports creating stays, searching/filtering by `petName` + `status`, cancelling `BOOKED` stays, inline/panel rescheduling with fee preview/result & expandable/modal history view, inline/panel completion with optional `loyaltyCode`, and daily capacity + revenue report display.
- Clear error/success banners showing server `{ error }` messages; clean `npm run build`.
