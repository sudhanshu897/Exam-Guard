# 🛡️ ExamGuard CBT - Spring Boot & JWT Proctored Examination Platform

A comprehensive enterprise-grade **Spring Boot 3 + Spring Security + JWT** Computer-Based Testing (CBT) platform. Features server-side MCQ PDF parsing with **Apache PDFBox**, role-based access control (**Admin** and **Student**), real-time tab-switch anti-cheating proctoring, visual performance analytics with **Chart.js**, global and test-wise **Leaderboards**, and **PDF & Excel (.xlsx)** report exports.

---

## 🌟 Key Features

### 1. 🔐 Spring Security & JWT Authentication
- **Role-Based Access Control**:
  - `ROLE_ADMIN`: Create tests from PDF/manual input, toggle exams, view all candidate attempts, export full data.
  - `ROLE_STUDENT`: Browse active tests, take proctored examinations, view scorecards, access attempt history.
- **Stateless JWT Tokens**: Signed with HMAC-SHA256, validated via `AuthTokenFilter`.
- **Pre-Seeded Demo Accounts**:
  - **Admin**: `admin` / `admin123`
  - **Student**: `student` / `student123` (or `priya` / `student123`)

### 2. 👑 Admin Dashboard
- **MCQ PDF Study & Convert**: Upload any question bank or MCQ exam paper PDF. Apache PDFBox extracts the text, groups options, detects answer keys, and categorizes subject topics.
- **Manual Test Creation**: Create exams with custom duration, positive marks, negative penalty, and category.
- **Exam Management**: Enable/disable exams, view question counts and total submissions.
- **Candidate Submissions & Proctoring Audits**: Table of all student attempts with score, accuracy, tab switches, and integrity status.
- **1-Click Excel Export**: Export all exam submissions to `.xlsx` using Apache POI.

### 3. 🎓 Student Portal & Past Attempts
- **Available Exams**: Browse active tests with difficulty, duration, question count, and proctoring strictness.
- **Past Attempts History**: Review past scores, accuracy, completion time, and tab violations.
- **Certified PDF Download**: Download a certified PDF scorecard anytime.

### 4. 🛡️ Strict Tab-Switch Anti-Cheating Engine
- Real-time client-to-server violation monitoring (`visibilitychange` & `window.blur` $\rightarrow$ `POST /api/student/attempts/{code}/violation`).
- **Strict Auto-Submit Mode**: The moment a student attempts to switch tabs or minimize the test window, an audio alert sounds, the exam is immediately locked, and the test is auto-submitted as a violation with server-side audit logs.

### 5. 📊 Result Analytics & Visual Charts (Chart.js)
- **Question Breakdown Chart**: Doughnut chart showing Correct, Incorrect, and Unattempted questions.
- **Topic-Wise Performance Chart & Table**: Accuracy percentage for each subject topic (e.g. Data Structures, Algorithms, OS, Databases).
- **Proctoring Audit Log**: Full timestamped log of each tab switch violation.
- **Detailed Question Review**: Filter by Correct, Incorrect, or Unattempted with explanations.

### 6. 🏆 Leaderboard
- Filterable by specific exam or Global Leaderboard (all exams).
- Ranked by Score (DESC), Accuracy (DESC), and Completion Speed (ASC).
- Highlights clean attempts vs flagged candidates.

### 7. 📥 Export Formats
- **Scorecard PDF Export**: Formatted official report generated using OpenPDF (`/api/export/pdf/{attemptCode}`).
- **Excel (.xlsx) Export**: Full spreadsheet export generated using Apache POI (`/api/export/excel/test/{id}` or `/api/export/excel/all`).

---

## 🏗️ Architecture & Technologies

- **Backend**:
  - Java 17+ / Spring Boot 3.3.4
  - Spring Security 6 (Stateless JWT, BCryptPasswordEncoder)
  - Spring Data JPA with H2 In-Memory Database (`jdbc:h2:mem:cbtdb`)
  - Apache PDFBox 2.0.31 (PDF Study & Text Extraction)
  - Apache POI 5.2.5 (Excel `.xlsx` Generation)
  - OpenPDF 1.3.40 (Certified PDF Scorecard Generation)
  - JJWT 0.11.5 (JSON Web Token)
- **Frontend** (in `src/main/resources/static/`):
  - `index.html`: Responsive single-page application (Landing, Admin, Student, Exam, Results, Leaderboard)
  - `style.css`: Clean modern stylesheet with dark hero accents, question palette, and print layout
  - `app.js`: REST client managing JWT token headers, timer, tab proctoring, and Chart.js analytics

---

## 🚀 How to Run

### Method 1: IntelliJ IDEA / Eclipse / VS Code
1. Open the project folder `C:\Users\hi\.gemini\antigravity\scratch\cbt-exam-springboot`.
2. Locate `src/main/java/com/examguard/cbt/CbtApplication.java`.
3. Right-click and choose **Run 'CbtApplication'**.
4. Open your browser to `http://localhost:8080`.

### Method 2: Maven Command Line
```powershell
cd "C:\Users\hi\.gemini\antigravity\scratch\cbt-exam-springboot"
mvn spring-boot:run
```
Visit `http://localhost:8080`.

---

## 🔑 Quick Test Credentials

| Role | Username | Password | Access Privileges |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` | PDF Upload, Test Management, All Results, Excel Export |
| **Student** | `student` | `student123` | Attempt Exams, Tab-Switch Proctoring, Scorecards, History |
| **Student (Priya)** | `priya` | `student123` | Pre-seeded with 1 past attempt on CS Test (Leaderboard #1) |
