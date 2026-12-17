# PawCare Clinic – Project Conventions & Guardrails

## 1. Tech Stack & Runtime Boundaries
- **Backend:** Java 17, Spring Boot 3.3.5 (Gradle), Spring Data JPA, MySQL 8 (`pawcare_db`), server port `8080`.
- **Frontend:** React 18, Vite 5, dev server port `5173` (proxies `/api` to `http://localhost:8080`).
- **System Date:** `TODAY` is read from Spring property `pawcare.today` (`PAWCARE_TODAY` environment variable, default `2026-12-20`). Never hardcode `LocalDate.now()` in business logic; inject the configured `TODAY` provider.

## 2. Security & Protected Files (Verifiable Rules)
- **NEVER** read, open, print, log, or commit `pawcare-clinic/.env`.
- **NEVER** modify `sample-agent.diff` or `pawcare-clinic/database/init.sql`.
- **NEVER** commit `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`, or `.env`.
- All new files, classes, methods, fields, and DB columns must use clear English identifiers.

## 3. API & Domain Rules
- **Error contract:** All `400`, `404`, `409` responses must return JSON `{ "error": "<clear message>" }`.
- **Strict dates:** Parse all `YYYY-MM-DD` dates with `ResolverStyle.STRICT` (`uuuu-MM-dd`). Invalid calendar dates (e.g. `2026-02-31`) must return `400`.
- **Pricing:** `SMALL = 200000` VND/night, `LARGE = 250000` VND/night; `nights` in `[1, 30]`.
- **Capacity:** Max `4` `BOOKED` stays per `checkInDate` per `kennelType` (`SMALL` and `LARGE` tracked separately). Overflow returns `409`.
- **Reschedule:** Only `BOOKED` stays (`409` otherwise); max `2` reschedules (`409` on 3rd); `daysBefore = ChronoUnit.DAYS.between(TODAY, oldCheckInDate)` (`< 0` -> `409`, `0` -> `30%`, `1..2` -> `15%`, `>= 3` -> `0`, integer-rounded via `Math.round`); `newDate` must be valid, `>= TODAY`, and `!= oldCheckInDate` (`400` otherwise). Every reschedule persists a `reschedule_logs` row.
- **Complete & Loyalty:** Only `BOOKED` stays (`409` otherwise). Optional `loyaltyCode`: blank/omitted -> `discount = 0`; `"PAW10"` with `nights >= 2` -> `Math.min(Math.round(totalPrice * 0.10), 100000)`; any other code or `"PAW10"` with `nights < 2` -> `400`. `finalAmount = totalPrice + totalFee - discount`.

## 4. Verification & Git Discipline
- Before committing backend changes: run `gradle test` and ensure 0 failures.
- Before committing frontend changes: run `npm run build` in `pawcare-clinic/frontend` and ensure exit code `0`.
- Before finalizing: verify `git status --short` has no untracked build/env artifacts and commit history has `>= 3` clear commits on top of the baseline commit.
