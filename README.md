# ExamGuard CBT - Proctored Examination & Analytics Platform

A full-stack **Spring Boot 3 + Spring Security + JWT** Computer-Based Testing (CBT) platform with server-side MCQ PDF parsing (**Apache PDFBox**), role-based access control (**Admin** and **Student**), real-time tab-switch anti-cheating proctoring, visual performance analytics (**Chart.js**), global and test-wise **Leaderboards**, and **PDF & Excel (.xlsx)** exports.

---

## Project Structure

```text
.
├── backend/                  # Spring Boot 3.3.4 (Java 17+) REST API & Proctoring Engine
│   ├── pom.xml
│   ├── run.ps1
│   └── src/
│       └── main/
│           ├── java/com/examguard/cbt/
│           └── resources/
│               └── application.properties
├── frontend/                 # Vanilla HTML / CSS / JS SPA
│   ├── config.js             # Single configurable API_BASE_URL
│   ├── index.html
│   ├── style.css
│   └── app.js
├── sample_mcq.pdf            # Sample MCQ PDF for testing admin upload
├── sample_mcq_paper.txt      # Sample MCQ text file
├── .gitignore
└── README.md
```

---

## Key Features

- **Spring Security & JWT Authentication**: Stateless HMAC-SHA256 JWT tokens with BCrypt password hashing and `ROLE_ADMIN` / `ROLE_STUDENT` access control.
- **Admin Dashboard**: Upload MCQ PDFs (parsed server-side with Apache PDFBox), manage exams, review student submissions and proctoring violations, and export results to Excel (`.xlsx`).
- **Student Portal & CBT Runner**: Browse active exams, take timed exams with question palette navigation, and view past attempt history.
- **Strict Tab-Switch Anti-Cheating**: Monitors `visibilitychange` and `window.blur` events in real time (`POST /api/student/attempts/{attemptCode}/violation`) and auto-submits on tab switch under strict mode.
- **Result Analytics & Charts**: Doughnut and bar charts (Chart.js) for score breakdown and topic-wise accuracy, plus question-by-question review.
- **Leaderboard**: Global and exam-specific rankings by score, accuracy, and completion time.
- **PDF & Excel Exports**: Download certified PDF scorecards (OpenPDF) and Excel spreadsheets (Apache POI).

---

## How to Run

### 1. Run Backend Only (also serves `/frontend` on `http://localhost:8080`)

The backend is configured to serve the `/frontend` directory directly (`spring.web.resources.static-locations=file:../frontend/,file:frontend/,classpath:/static/`) so you can run a single command to start everything:

```bash
cd backend
mvn spring-boot:run
```

Then open `http://localhost:8080` in your browser.

*(You can also open `backend/pom.xml` in IntelliJ IDEA / Eclipse / VS Code and run `com.examguard.cbt.CbtApplication` with `backend` as the working directory.)*

### 2. Run Backend and Frontend Separately

#### Start the Backend (`http://localhost:8080`)
```bash
cd backend
mvn spring-boot:run
```

#### Start the Frontend on a Separate Port (e.g. `http://localhost:5500` or `http://localhost:3000`)
Serve the `frontend/` folder with any static HTTP server:

```bash
cd frontend
# Option A: Python
python -m http.server 5500

# Option B: Node.js (npx)
npx serve -l 5500
```

Then open `http://localhost:5500` in your browser.

#### Configuring the API Base URL (`frontend/config.js`)
All frontend API requests use `window.APP_CONFIG.API_BASE_URL` defined in `frontend/config.js`:
- When served from the Spring Boot backend on port `8080`, `API_BASE_URL` defaults to `""` (same origin).
- When served from another port (e.g., `5500` or `3000`), it defaults to `http://localhost:8080`.
- To point the frontend at a different host or port, edit `API_BASE_URL` in `frontend/config.js`.
- CORS allowed origins can be configured in `backend/src/main/resources/application.properties` via `examguard.cors.allowed-origin-patterns`.

---

## Quick Test Credentials

Pre-seeded automatically on startup in the H2 in-memory database:

| Role | Username | Password | Capabilities |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` | Upload MCQ PDFs, manage exams, view all results, export Excel |
| **Student** | `student` | `student123` | Attempt CBT exams, view analytics & history, download PDF scorecard |
| **Student** | `priya` | `student123` | Pre-seeded with a completed CS attempt for leaderboard testing |
