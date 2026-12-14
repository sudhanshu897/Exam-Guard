# ExamGuard CBT

A full-stack Computer-Based Testing platform built with **Spring Boot 3** and a vanilla JS single-page frontend. Any visitor can upload an MCQ PDF and take an exam without creating an account. Creating an account is optional and unlocks saved history that persists across devices.

---

## Features

- **No login required to use core features.** Upload a PDF, configure the exam, take it, and download a scorecard — all as a guest.
- **Guest identity via `guest_id` cookie.** A secure `HttpOnly SameSite=Lax` cookie is set on the first request and used to associate tests and attempts with the browser session.
- **Account creation and login.** When a user signs up or logs in, any tests and attempts that belong to their `guest_id` cookie are automatically moved to their account.
- **MCQ PDF parsing.** Apache PDFBox extracts questions, options, answer keys, and subject topics from uploaded PDFs server-side.
- **Proctored exam runner.** A timer, question palette, and real-time tab-switch detection (`visibilitychange` + `window.blur`). Three proctor modes: `strict` (auto-submit on first switch), `warning` (one grace, auto-submit on second), `record_only` (log only).
- **Ownership enforcement.** Every view, delete, toggle, violation report, submit, and export endpoint checks that the caller's user ID or `guest_id` matches the owner of that resource. Mismatches return `403`.
- **Results and analytics.** Score summary, topic-wise breakdown table, Chart.js doughnut and bar charts, question-by-question review with correct answer highlighting.
- **Leaderboard.** Global and per-test rankings ordered by score, accuracy, and completion time.
- **Exports.** Certified PDF scorecard (OpenPDF) and Excel `.xlsx` results export (Apache POI). Both endpoints enforce ownership.
- **Saved history.** `GET /api/history/attempts` returns all attempts for the logged-in user. This is the only endpoint that requires a JWT.
- **Dark / light mode toggle**, hamburger mobile navigation, loading spinner, and toast notifications in the frontend.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Backend framework | Spring Boot 3.3.4 (Java 17+) |
| Security | Spring Security 6, JJWT 0.11.5 (HS256), BCrypt |
| Persistence | Spring Data JPA, Hibernate, H2 in-memory |
| PDF parsing | Apache PDFBox 2.0.31 |
| Excel export | Apache POI 5.2.5 |
| PDF export | OpenPDF 1.3.40 |
| Frontend | Vanilla HTML5 / CSS3 / JavaScript (no build step) |
| Charts | Chart.js (CDN) |
| Font | Google Fonts — Inter |

---

## Folder Structure

```text
cbt-exam-springboot/
├── backend/
│   ├── pom.xml
│   ├── run.ps1                        # Convenience launcher (uses system mvn)
│   └── src/
│       ├── main/
│       │   ├── java/com/examguard/cbt/
│       │   │   ├── CbtApplication.java
│       │   │   ├── config/
│       │   │   │   ├── DataInitializer.java   # No-op; schema managed by JPA
│       │   │   │   └── WebConfig.java
│       │   │   ├── controller/
│       │   │   │   ├── AuthController.java    # /api/auth — signup, login, /me
│       │   │   │   ├── ExamController.java    # /api/exam — in-memory session flow
│       │   │   │   ├── ExportController.java  # /api/export — PDF and Excel
│       │   │   │   ├── LeaderboardController.java
│       │   │   │   └── TestController.java    # /api/tests, /api/attempts, /api/history
│       │   │   ├── dto/
│       │   │   ├── exception/
│       │   │   │   └── GlobalExceptionHandler.java
│       │   │   ├── model/
│       │   │   │   ├── ExamAttempt.java       # student (nullable) + guestId
│       │   │   │   ├── ExamQuestion.java
│       │   │   │   ├── ExamSession.java       # In-memory only (ExamController)
│       │   │   │   ├── ExamTest.java          # createdBy (nullable) + createdByGuestId
│       │   │   │   ├── Question.java
│       │   │   │   ├── User.java              # No role field
│       │   │   │   ├── ViolationEvent.java
│       │   │   │   └── ViolationRecord.java
│       │   │   ├── repository/
│       │   │   ├── security/
│       │   │   │   ├── GuestFilter.java       # Sets / reads guest_id cookie
│       │   │   │   ├── SecurityConfig.java
│       │   │   │   ├── jwt/
│       │   │   │   └── services/
│       │   │   └── service/
│       │   │       ├── ExamService.java       # In-memory session logic
│       │   │       ├── ExportService.java
│       │   │       ├── LeaderboardService.java
│       │   │       ├── PdfParserService.java
│       │   │       └── TestService.java       # Unified test + attempt logic
│       │   └── resources/
│       │       └── application.properties
│       └── test/
│           └── java/com/examguard/cbt/
│               └── CbtSmokeTest.java          # 10 integration tests
├── frontend/
│   ├── config.js      # API_BASE_URL
│   ├── index.html
│   ├── style.css
│   └── app.js
├── sample_mcq.pdf
├── sample_mcq_paper.txt
└── README.md
```

---

## How to Run on Windows

### Prerequisites

- Java 17 or later on `PATH` (verify with `java -version`)
- Maven 3.6 or later on `PATH` (verify with `mvn -version`)

### 1. Set the JWT secret environment variable

The backend reads `EXAMGUARD_JWT_SECRET` from the environment. It must be a Base64-encoded string of at least 32 bytes (256 bits). If the variable is absent, a built-in development fallback is used — **do not rely on the fallback in any exposed environment**.

```powershell
$env:EXAMGUARD_JWT_SECRET = "YOUR_BASE64_SECRET_HERE"
```

Replace `YOUR_BASE64_SECRET_HERE` with a securely generated value, for example:

```powershell
# Generate a 64-character hex string and Base64-encode it
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Fill($bytes)
[Convert]::ToBase64String($bytes)
```

Paste the output as the value.

### 2. Start the backend

The backend serves the `frontend/` directory on the same port, so you only need one command:

```powershell
cd backend
mvn spring-boot:run
```

Open `http://localhost:8080` in your browser.

### 3. Optional — serve frontend separately

If you prefer a separate dev server for the frontend (e.g. live-reload):

```powershell
cd frontend
python -m http.server 5500
# or: npx serve -l 5500
```

Then open `http://localhost:5500`. Edit `frontend/config.js` and set `API_BASE_URL` to `"http://localhost:8080"` so API calls reach the backend.

### 4. Run tests

```powershell
cd backend
mvn test
```

All 10 smoke tests pass with no external dependencies (H2 in-memory, MockMvc).

---

## API Reference

All endpoints accept and return JSON unless noted. `{code}` is the UUID attempt code returned by the start endpoint.

### Auth — `/api/auth`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `POST` | `/api/auth/signup` | No | Register a new account. Guest data for the current `guest_id` cookie is migrated to the new account. Body: `{ username, password, fullName, email }` |
| `POST` | `/api/auth/login` | No | Authenticate. Guest data for the current `guest_id` cookie is migrated to the account. Body: `{ username, password }` |
| `GET` | `/api/auth/me` | JWT | Returns the current user's details. |

### Tests — `/api/tests`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `GET` | `/api/tests` | No | List all active tests. |
| `GET` | `/api/tests/all` | No | List every test in the system. |
| `GET` | `/api/tests/mine` | No (uses `guest_id`) | Tests created by the caller (guest or user). |
| `GET` | `/api/tests/stats` | No | Aggregate counts: total tests, questions, attempts, violations. |
| `POST` | `/api/tests/upload` | No (uses `guest_id`) | Upload an MCQ PDF and create a persisted exam. `multipart/form-data` with fields: `file`, `title`, `category`, `durationMinutes`, `positiveMarks`, `negativeMarks`, `proctorMode`. |
| `PUT` | `/api/tests/{id}/toggle` | Owner | Toggle the active flag. Returns `403` if the caller does not own the test. |
| `DELETE` | `/api/tests/{id}` | Owner | Delete a test and all its attempts. Returns `403` if the caller does not own the test. |
| `POST` | `/api/tests/{id}/start` | No (uses `guest_id`) | Start a new attempt. Returns `StudentTestViewDto` with the attempt code and question list (no correct answers). |

### Attempts — `/api/attempts`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `GET` | `/api/attempts` | No | List all attempts (optionally filtered by `?testId=`). |
| `GET` | `/api/attempts/{code}` | Owner | Full result with topic analysis, violation log, and question review. Returns `403` if not the owner. |
| `POST` | `/api/attempts/{code}/violation` | Owner | Report a tab switch or window blur event. |
| `POST` | `/api/attempts/{code}/submit` | Owner | Submit answers. Body: `{ answers: { questionId: selectedIndex }, reason, timeSpentSeconds }`. Returns the full result. |

### History — `/api/history`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `GET` | `/api/history/attempts` | JWT | All attempts belonging to the logged-in user. Returns `401` without a valid token. |

### Leaderboard — `/api/leaderboard`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `GET` | `/api/leaderboard/global` | No | Top `?limit=50` attempts across all tests, ordered by score then accuracy then time. |
| `GET` | `/api/leaderboard/test/{id}` | No | Per-test rankings for completed and auto-submitted attempts. |

### Export — `/api/export`

| Method | Path | Auth required | Description |
|---|---|---|---|
| `GET` | `/api/export/pdf/{code}` | Owner | Download a PDF scorecard for one attempt. Returns `403` if not the owner. |
| `GET` | `/api/export/excel/test/{id}` | Owner | Download an Excel file with all attempts for one test. Returns `403` if not the test owner. |
| `GET` | `/api/export/excel/all` | No | Download an Excel file with every attempt in the system. |

### In-memory session flow — `/api/exam`

An older stateless flow that holds the exam session in a `ConcurrentHashMap` (no database, data lost on restart). Used by `ExamController` / `ExamService`.

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/exam/upload` | Parse a PDF and open an in-memory session. |
| `POST` | `/api/exam/sample/{type}` | Load a built-in sample (`cs` or `aptitude`). |
| `POST` | `/api/exam/paste` | Parse raw pasted MCQ text. |
| `POST` | `/api/exam/{sessionId}/config` | Set duration, marks, candidate name, proctor mode. |
| `POST` | `/api/exam/{sessionId}/start` | Start the timer. |
| `POST` | `/api/exam/{sessionId}/violation` | Report a tab violation. |
| `POST` | `/api/exam/{sessionId}/submit` | Submit and get results. |
| `GET` | `/api/exam/{sessionId}/results` | Retrieve results for a finished session. |

---

## Upload Limits

| Setting | Value |
|---|---|
| Maximum PDF file size | 10 MB |
| Maximum request size | 10 MB |
| Response when exceeded | `413 Payload Too Large` (Tomcat) |

---

## Known Limitations

- **In-memory database.** H2 is configured in memory mode (`jdbc:h2:mem:cbtdb`). All data is lost when the server restarts.
- **In-memory exam sessions.** The `/api/exam` flow stores sessions in a `ConcurrentHashMap` on the JVM heap. Sessions are lost on restart and are not shared across multiple server instances.
- **No email verification.** Accounts are activated immediately on signup.
- **Single server only.** The `guest_id` cookie and in-memory sessions are node-local; horizontal scaling is not supported without an external session or cache store.
- **H2 console is disabled.** `spring.h2.console.enabled=false` in `application.properties`.
- **JWT secret fallback.** If `EXAMGUARD_JWT_SECRET` is not set, a hardcoded development key is used. This is intentional for local development but must be overridden before exposing the service.
