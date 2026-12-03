<div align="center">

# 🎓 Scholar Studio 2.0 — Java-Based Online Quiz Platform

*A dual-interface enterprise assessment suite pairing a FlatLaf Java Swing Desktop Client with an Apache Tomcat 9 Servlet Web Portal over a shared Service/DAO & MySQL 8 JDBC core.*

[![Java 17](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Swing FlatLaf](https://img.shields.io/badge/Swing%20GUI-FlatLaf%203.4.1-2563EB?style=for-the-badge&logo=java&logoColor=white)](https://www.formdev.com/flatlaf/)
[![Servlets 4.0](https://img.shields.io/badge/Java%20Servlets-4.0%20(javax)-4F46E5?style=for-the-badge)](https://tomcat.apache.org/)
[![Apache Tomcat 9](https://img.shields.io/badge/Apache%20Tomcat-9.x-F8DC75?style=for-the-badge&logo=apachetomcat&logoColor=black)](https://tomcat.apache.org/download-90.cgi)
[![MySQL 8 JDBC](https://img.shields.io/badge/MySQL%208-Plain%20JDBC-4479A1?style=for-the-badge&logo=mysql&logoColor=white)](https://dev.mysql.com/)
[![JUnit 5](https://img.shields.io/badge/JUnit%205-54%2F54%20Passing-16A34A?style=for-the-badge&logo=junit5&logoColor=white)](src/test/java/com/quizplatform)

<br/>

[✨ UI Showcase](#-visual-tour--ui-showcase) &bull; [🚀 Quickstart Tutorial](#-step-by-step-quickstart-tutorial) &bull; [🧭 Role Walkthrough](#-interactive-role-walkthrough-tutorial) &bull; [🏗️ Architecture](#-system-architecture) &bull; [📊 Rubric & Viva](#-academic-rubric--viva-reference)

<br/>

| 🖥️ Swing Desktop Client (Scholar Studio 2.0) | 🌐 Tomcat 9 Web Portal (Servlets + CSS) |
|:---:|:---:|
| ![Swing Timed Quiz Attempt](docs/screenshots/swing-quiz-attempt.png) | ![Web Landing Portal](docs/screenshots/web-landing.png) |

</div>

---

## ✨ Visual Tour & UI Showcase

Both interfaces share one cohesive **Scholar Studio 2.0** design language—Midnight Navy navigation (`#111936`), Cobalt Blue actions (`#2563EB`), Marigold status badges (`#F59E0B`), and role-distinct visual accents (`Admin` Indigo `#4F46E5`, `Creator` Teal `#0D9488`, `Participant` Cobalt `#2563EB`)—while persisting against the exact same **MySQL 8** database via plain **JDBC**.

### A. Authentication & Landing Experience

| Swing Split Auth (`LoginFrame`) | Web Portal Landing (`index.html`) |
|:---:|:---:|
| ![Swing Login](docs/screenshots/swing-login.png) | ![Web Landing](docs/screenshots/web-landing.png) |
| Split editorial sign-in featuring live asynchronous MySQL health status, SHA-256 authentication, and one-glance evaluator demo credentials. | Responsive Scholar Studio landing portal highlighting all three user roles with an interactive `Q1` Core Java OOP preview card. |

### B. Participant Timed Quiz Arena & Instant Scorecard

| Swing Timed Quiz (`QuizAttemptPanel`) | Web Timed Quiz (`QuizServlet`) |
|:---:|:---:|
| ![Swing Quiz Attempt](docs/screenshots/swing-quiz-attempt.png) | ![Web Quiz Attempt](docs/screenshots/web-quiz-attempt.png) |
| Real-time EDT-marshaled `QuizTimer`, custom `Graphics2D` A–D `OptionCardButton`s, `QuestionNavTile` palette, and auto-submit on timeout. | Responsive browser assessment view with sticky countdown banner, clickable question jump pills, and UUID submission token idempotency. |

<div align="center">

**Instant Score Breakdown & Question-by-Question Review (`ResultPanel`)**

![Swing Result Review](docs/screenshots/swing-result-review.png)

*Immediate post-submission navigation to `ResultPanel` displaying percentage gauge, dynamic pass/fail badge, per-question key comparison, explanations, and creator feedback.*

</div>

### C. Creator Authoring Studio, Admin Governance & Web Workspace

| Faculty Studio (`QuizCreatorDashboard`) | Admin Governance (`AdminDashboard`) | Authenticated Web Shell (`WebPages`) |
|:---:|:---:|:---:|
| ![Swing Creator Dashboard](docs/screenshots/swing-creator-dashboard.png) | ![Swing Admin Dashboard](docs/screenshots/swing-admin-dashboard.png) | ![Web Dashboard](docs/screenshots/web-dashboard.png) |
| KPI summary row, quiz lifecycle badges (`Draft`, `Pending`, `Approved`, `Rejected`), and A–D question/explanation studio. | User & role administration with self-protection guards, quiz inspection & approval queue, and system threshold configuration. | Unified `244px` Midnight Navy sidebar workspace across Participant, Creator, and Admin Servlet routes. |

---

## 🚀 Step-by-Step Quickstart Tutorial

### Prerequisites

| Requirement | Version / Notes | Needed For |
|---|---|---|
| **Java Development Kit (JDK)** | **Java 17+** (`<maven.compiler.release>17</maven.compiler.release>`) with `JAVA_HOME` set | Building, JUnit tests, Desktop Swing App, Tomcat 9 |
| **Apache Maven** | **3.8+** (`mvn` on `PATH`) | Compiling, running tests, `exec:java`, WAR packaging |
| **MySQL Server** | **MySQL 8.x** running locally (default port `3306`) + `mysql` CLI | Schema & data persistence (`java_quiz_platform`) |
| **Apache Tomcat** | **Tomcat 9.x** (`javax.servlet` 4.0 API; Tomcat 10+ uses `jakarta.servlet` and is incompatible) | Running the Servlet Web Portal (`.war`) |
| **Desktop Display Session** | Windows / macOS / X11 GUI environment | Launching the Swing Desktop Client |
| **Docker** *(Optional)* | Docker Engine / Docker Desktop | Running the containerized Tomcat 9 WAR build via [`Dockerfile`](Dockerfile) |

> **Zero-Setup Unit & Integration Testing:** Running `mvn test` uses an in-memory **H2** database configured exclusively in test scope—all **54 tests** run safely without touching your live MySQL database.

---

### Step 1: Clone & Initialize MySQL 8 (`java_quiz_platform`)

Ensure your MySQL 8 server is running, then create the `java_quiz_platform` database (10 relational tables) and seed the sample quizzes and accounts using [`database/schema.sql`](database/schema.sql) and [`database/sample_data.sql`](database/sample_data.sql).

**Option A — Windows PowerShell Helper ([`scripts/init-mysql.ps1`](scripts/init-mysql.ps1)):**
```powershell
# Run from the repository root (prompts securely for your MySQL password)
powershell -ExecutionPolicy Bypass -File scripts\init-mysql.ps1

# If mysql.exe is not on your PATH (common on Windows):
powershell -ExecutionPolicy Bypass -File scripts\init-mysql.ps1 `
    -MySqlBin "C:\Program Files\MySQL\MySQL Server 8.0\bin"
```

**Option B — Standard MySQL CLI (Windows / macOS / Linux):**
```bash
git clone <your-repo-url>
cd JAVA-QUIZ-GUVI

mysql -u root -p < database/schema.sql
mysql -u root -p < database/sample_data.sql
```

### Step 2: Configure JDBC Credentials

Copy [`config.properties.example`](config.properties.example) to `src/main/resources/config.properties` (a template copy is included) and update `db.password` with your local MySQL password:

```properties
db.driver=com.mysql.cj.jdbc.Driver
db.url=jdbc:mysql://localhost:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
db.user=root
db.password=<your_mysql_password>
```

> **Environment Variable Overrides:** [`DatabaseConnection.java`](src/main/java/com/quizplatform/database/DatabaseConnection.java) also accepts `DB_URL` (or cloud-style `MYSQL_URL`), `DB_USER`, and `DB_PASSWORD` at runtime—ideal for containers or cloud hosts without modifying packaged files. If you edit `src/main/resources/config.properties`, rebuild the WAR (`mvn clean package`) so the updated resource is bundled into `target/java-quiz-platform.war`.

### Step 3: Verify Build & Run All 54 Automated Tests (H2 In-Memory)

```powershell
mvn clean test package
```
This compiles all **81 main** and **10 test** Java files under Java 17, runs all **54 JUnit 5 tests** against H2 in memory, and packages the deployable web archive at `target/java-quiz-platform.war`.

### Step 4: Launch the Swing Desktop Application

```powershell
mvn compile exec:java
```
Launches [`QuizApplication.java`](src/main/java/com/quizplatform/QuizApplication.java) on the Swing EDT with FlatLaf Light initialized (`1040x680` auth showcase; `1200x760` responsive workspace down to `820x560`).

### Step 5: Deploy & Launch the Tomcat 9 Web Portal

1. **Deploy the WAR generated in Step 3 (`target/java-quiz-platform.war`):**
   ```powershell
   # Standard Tomcat 9 installation (run from an Administrator PowerShell if under Program Files)
   powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
       -TomcatHome "C:\Program Files\Apache Software Foundation\Tomcat 9.0"

   # Or XAMPP Tomcat 9 installation
   powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
       -TomcatHome "C:\xampp\tomcat"
   ```
   *(Manual alternative: delete any stale `<TOMCAT_9_HOME>\webapps\java-quiz-platform\` folder and copy `target\java-quiz-platform.war` into `<TOMCAT_9_HOME>\webapps\`.)*

2. **Start Apache Tomcat 9 (requires `JAVA_HOME` pointing to JDK 17+):**
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
   & "<TOMCAT_9_HOME>\bin\startup.bat"
   ```

3. **Open the Web Portal in Your Browser:**
   - **Landing Page:** http://localhost:8080/java-quiz-platform/
   - **Portal Sign In:** http://localhost:8080/java-quiz-platform/login
   - **Architecture Viewer:** http://localhost:8080/java-quiz-platform/architecture.html

<details>
<summary>🐳 Optional: Run the Web Portal with Docker (Dockerfile)</summary>

Build the multi-stage container image (`maven:3.9-eclipse-temurin-17` &rarr; `tomcat:9.0-jre17-temurin-alpine` deploying as `ROOT.war`):

```bash
docker build -t java-quiz-platform .
docker run -p 8080:8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8" \
  -e DB_USER="root" \
  -e DB_PASSWORD="<your_mysql_password>" \
  java-quiz-platform
```
Open http://localhost:8080/ once the container starts.

</details>

---

## 🧭 Interactive Role Walkthrough Tutorial

### Preconfigured Demo Evaluator Accounts

| Role | Email | Password | Core Scope |
|---|---|---|---|
| **ADMIN** | `admin@quiz.com` | `admin123` | User & role CRUD, quiz approval workflow, dynamic pass %, timer toggle, reports |
| **QUIZ CREATOR** | `creator@quiz.com` | `creator123` | Quiz drafting, A–D question & explanation authoring, submission, student feedback |
| **PARTICIPANT** | `student@quiz.com` | `student123` | Self-registration, approved quiz catalog, timed quiz attempts, scorecards & history |

### 5-Minute End-to-End Test Flow (Works Identically on Desktop & Web)

1. **Sign in as Quiz Creator (`creator@quiz.com` / `creator123`):**
   - Open **Create Quiz** &rarr; create a new assessment (e.g., `"Java Streams & Lambdas"`, `10` min duration) saved initially as `DRAFT`.
   - Open **Manage Questions** (`QuestionManagementPanel` / Creator Servlet) &rarr; add A–D answer choices, mark the correct radio option, set marks & explanation, and click **Submit for Approval** (`PENDING_APPROVAL`).
2. **Sign in as Administrator (`admin@quiz.com` / `admin123`):**
   - Open **Quiz Approval** &rarr; select the pending quiz, click **Inspect Questions** to verify every option and answer key, then click **Approve Quiz** (`APPROVED`).
   - Open **System Settings** &rarr; adjust the global **Pass Percentage** (e.g., `60%`) or **Timer Enabled** setting and verify live enforcement.
3. **Sign in as Participant (`student@quiz.com` / `student123`):**
   - Open **Available Quizzes** &rarr; start your newly approved quiz, jump between questions via the **Question Navigator** (`1`..`N`), watch the countdown timer tick down, and click **Submit Quiz** (or wait for `00:00` auto-submission).
   - Verify immediate navigation to the **Result Scorecard** (`ResultPanel` / `ResultServlet`) showing your percentage, `PASSED` / `NEEDS IMPROVEMENT` badge, correct-key explanations, and recorded entry under **My Attempts**.

---

## 🏗️ System Architecture

### Multi-Interface Layered Design
```text
┌─────────────────────────────────┐       ┌─────────────────────────────────┐
│  Swing Desktop (Scholar Studio) │       │     Java Servlets (Tomcat 9)    │
└────────────────┬────────────────┘       └────────────────┬────────────────┘
                 │                                         │
                 └────────────────────┬────────────────────┘
                                      │
                           ┌──────────▼──────────┐
                           │    Service Layer    │ AuthenticationService, UserService,
                           │   (Business Logic   │ QuizService, ScoreService,
                           │  & Validations)     │ ResultService, SystemSettingsService,
                           └──────────┬──────────┘ ResultManager (synchronized stats)
                                      │
                           ┌──────────▼──────────┐
                           │     DAO Layer       │ UserDAO, QuizDAO, QuestionDAO,
                           │  (Plain JDBC/MySQL) │ OptionDAO, AttemptDAO, ResultDAO,
                           └──────────┬──────────┘ FeedbackDAO, SystemSettingsDAO
                                      │
                           ┌──────────▼──────────┐
                           │   MySQL Database    │ java_quiz_platform (10 tables)
                           └─────────────────────┘
```

### Engineering Highlights
- **Polymorphic Role Dispatch:** Concrete subclasses `Admin`, `QuizCreator`, and `Participant` override `User.displayDashboard()` for zero-`switch` role-specific workspace launch.
- **Thread-Safe Timer & EDT Marshaling:** `QuizTimer` (`Runnable`) ticks off-thread every second and marshals all UI updates and `00:00` timeout submissions onto the Swing Event Dispatch Thread via `SwingUtilities.invokeLater()`, while `ResultManager.saveResult()` uses `synchronized` coordination.
- **Idempotent UUID Submission Tokens & ACID Transactions:** Both Swing (`QuizAttemptPanel`) and Web (`QuizServlet`) stamp each attempt with a `UUID` `submissionToken`, executing `quiz_attempts`, `answers`, and `results` inserts inside manual JDBC `commit()` / `rollback()` transactions in `AttemptDAOImpl` to eliminate duplicate submissions on double-clicks or manual/timeout races.
- **Security Hardening:** `SHA-256` salted/digested authentication verified via constant-time `MessageDigest.isEqual()`, session role enforcement on Servlet endpoints (`403 Forbidden`), CSRF token protection on state-changing web POST forms, and parameterized `PreparedStatement` queries everywhere.
- **Explorable Architecture Diagram (`.archify`):** Open [`.archify/architecture-quiz-platform/quiz-platform-architecture.html`](.archify/architecture-quiz-platform/quiz-platform-architecture.html) (also served live at [`src/main/webapp/architecture.html`](src/main/webapp/architecture.html)) for an interactive pan/zoom SVG breakdown of packages and request flows.

### Repository Structure

```text
JAVA-QUIZ-GUVI/
├── .archify/
│   └── architecture-quiz-platform/      # Explorable Archify SVG architecture diagram & JSON artifacts
│       └── quiz-platform-architecture.html
├── docs/
│   └── screenshots/                     # Real Scholar Studio 2.0 Swing & Tomcat 9 captures
│       ├── swing-login.png
│       ├── swing-admin-dashboard.png
│       ├── swing-creator-dashboard.png
│       ├── swing-quiz-attempt.png
│       ├── swing-result-review.png
│       ├── web-landing.png
│       ├── web-dashboard.png
│       └── web-quiz-attempt.png
├── config.properties.example            # Template JDBC properties file
├── Dockerfile                           # Multi-stage Maven + Tomcat 9 build
├── pom.xml                              # Maven WAR build (Java 17, FlatLaf, MySQL, JUnit 5, H2)
├── database/
│   ├── schema.sql                       # 10 relational tables (roles, users, quizzes, questions, options,
│   │                                    # quiz_attempts, answers, results, feedback, system_settings)
│   └── sample_data.sql                  # Seeded evaluator users, quizzes, 33 questions, 132 options, sample results
├── scripts/
│   ├── init-mysql.ps1                   # One-time MySQL schema + seed PowerShell script
│   └── deploy-tomcat.ps1                # WAR build + Tomcat 9 deployment script
└── src/
    ├── main/
    │   ├── java/com/quizplatform/
    │   │   ├── QuizApplication.java     # Swing desktop entry point
    │   │   ├── database/                # DatabaseConnection (config.properties + DB_URL/MYSQL_URL)
    │   │   ├── model/                   # User hierarchy, Quiz, Question, Option, Result, Attempt, Feedback
    │   │   ├── interfaces/              # Authenticatable, UserOperations, QuizOperations, ResultOperations
    │   │   ├── exception/               # Checked domain & persistence exceptions
    │   │   ├── dao/ & dao/impl/         # Plain JDBC DAOs with PreparedStatement batching & transactions
    │   │   ├── repository/              # Generic Repository<T>
    │   │   ├── service/                 # Authentication, Quiz, Score, Result, SystemSettings, User services
    │   │   ├── timer/                   # Threaded QuizTimer countdown
    │   │   ├── util/                    # PasswordUtil (SHA-256) & ValidationUtil
    │   │   ├── gui/                     # Scholar Studio 2.0 Swing frames, panels & custom Graphics2D widgets
    │   │   └── servlet/                 # Tomcat 9 servlets (Login, Quiz, Result, Admin, Creator, WebPages)
    │   ├── resources/
    │   │   └── config.properties        # Active runtime JDBC configuration (not committed with prod secrets)
    │   └── webapp/
    │       ├── index.html               # Landing portal
    │       ├── architecture.html        # Live architecture viewer
    │       ├── css/style.css            # Scholar Studio 2.0 stylesheet
    │       └── WEB-INF/web.xml          # Servlet deployment descriptor
    └── test/java/com/quizplatform/      # 54 JUnit 5 tests (DB config, JDBC ops, timer, tokens, security, Swing flow)
```

---

## 📊 Academic Rubric & Viva Reference

<details>
<summary>📋 Part A: Java GUI Based Project Rubric Mapping (33 Marks Total)</summary>

<br/>

| Rubric Criterion | Marks | Proof in Codebase | File Location |
|---|:---:|---|---|
| **OOP: Polymorphism** | 2.5 | `user.displayDashboard()` invoked polymorphically on abstract `User` reference opening `AdminDashboard`, `QuizCreatorDashboard`, or `ParticipantDashboard`; `UserDAOImpl.mapRow()` constructs concrete instances by role. | [`LoginFrame.java`](src/main/java/com/quizplatform/gui/LoginFrame.java), [`UserDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/UserDAOImpl.java) |
| **OOP: Inheritance** | 2.5 | `Admin`, `QuizCreator`, and `Participant` extend abstract class `User`; `AdminDashboard`, `QuizCreatorDashboard`, and `ParticipantDashboard` extend `DashboardFrame`. | [`Admin.java`](src/main/java/com/quizplatform/model/Admin.java), [`Participant.java`](src/main/java/com/quizplatform/model/Participant.java), [`DashboardFrame.java`](src/main/java/com/quizplatform/gui/DashboardFrame.java) |
| **OOP: Exception Handling** | 2.5 | 6 custom checked exceptions (`DatabaseException`, `InvalidLoginException`, `InvalidQuizException`, `InvalidUserException`, `QuizNotFoundException`, `TimeExpiredException`) with clean user-facing recovery. | [`exception` package](src/main/java/com/quizplatform/exception), [`AuthenticationService.java`](src/main/java/com/quizplatform/service/AuthenticationService.java) |
| **OOP: Interfaces** | 2.5 | Service and DAO contracts (`Authenticatable`, `UserOperations`, `QuizOperations`, `ResultOperations`, plus 8 DAO interfaces). | [`Authenticatable.java`](src/main/java/com/quizplatform/interfaces/Authenticatable.java), [`UserOperations.java`](src/main/java/com/quizplatform/interfaces/UserOperations.java), [`QuizOperations.java`](src/main/java/com/quizplatform/interfaces/QuizOperations.java) |
| **Collections & Generics** | 6 | `List<Question>`, `List<Quiz>`, `Map<Integer, Long>` answer tracking, and generic `Repository<T>` parameterized for `Quiz`, `Question`, and `Result`. | [`Repository.java`](src/main/java/com/quizplatform/repository/Repository.java), [`ResultManager.java`](src/main/java/com/quizplatform/service/ResultManager.java), [`QuizAttemptPanel.java`](src/main/java/com/quizplatform/gui/QuizAttemptPanel.java) |
| **Multithreading & Synchronization** | 4 | `QuizTimer implements Runnable` runs countdown ticks on a worker thread, marshals UI updates onto EDT via `SwingUtilities.invokeLater()`, and `ResultManager.saveResult()` is `synchronized`. | [`QuizTimer.java`](src/main/java/com/quizplatform/timer/QuizTimer.java), [`ResultManager.java`](src/main/java/com/quizplatform/service/ResultManager.java), [`QuizAttemptPanel.java`](src/main/java/com/quizplatform/gui/QuizAttemptPanel.java) |
| **Classes for Database Operations** | 7 | Layered separation between Swing/Servlet UIs, Service layer, and DAO interfaces/implementations with zero raw SQL in UI classes. | [`dao` package](src/main/java/com/quizplatform/dao), [`dao.impl` package](src/main/java/com/quizplatform/dao/impl) |
| **Database Connectivity using JDBC** | 3 | `DatabaseConnection` resolves `config.properties` (plus `DB_URL`/`MYSQL_URL` env overrides), registers `com.mysql.cj.jdbc.Driver`, and creates `Connection` objects. | [`DatabaseConnection.java`](src/main/java/com/quizplatform/database/DatabaseConnection.java) |
| **JDBC Implementation** | 3 | Full CRUD using `PreparedStatement`, `ResultSet` mapping, generated keys, `executeBatch()`, and atomic multi-table transactional commits/rollbacks. | [`AttemptDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/AttemptDAOImpl.java), [`UserDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/UserDAOImpl.java) |

</details>

<details>
<summary>🌐 Part B: Java Web Based Project Rubric Mapping (33 Marks Total)</summary>

<br/>

| Rubric Criterion | Marks | Proof in Codebase | File Location |
|---|:---:|---|---|
| **Problem Understanding & Solution Design** | 8 | Servlets handle HTTP requests and delegate cleanly to shared Service & DAO layers reusing the core domain model. | [`QuizServlet.java`](src/main/java/com/quizplatform/servlet/QuizServlet.java), [`AdminServlet.java`](src/main/java/com/quizplatform/servlet/AdminServlet.java) |
| **Core Java Concepts** | 10 | Encapsulation, abstraction, checked exception hierarchy, stream aggregations, CSRF/submission tokens, and `SHA-256` hashing (`PasswordUtil`). | [`PasswordUtil.java`](src/main/java/com/quizplatform/util/PasswordUtil.java), [`ValidationUtil.java`](src/main/java/com/quizplatform/util/ValidationUtil.java) |
| **Database Integration using JDBC** | 8 | Servlets query MySQL exclusively through Service and DAO layers using parameterized JDBC calls and transactions. | [`AdminServlet.java`](src/main/java/com/quizplatform/servlet/AdminServlet.java), [`ResultServlet.java`](src/main/java/com/quizplatform/servlet/ResultServlet.java) |
| **Servlets and Web Integration** | 7 | `@WebServlet` lifecycle (`doGet`/`doPost`), `HttpSession` authorization, HTTP status enforcement (`403`/`400`/`404`), and `web.xml` deployment descriptor. | [`LoginServlet.java`](src/main/java/com/quizplatform/servlet/LoginServlet.java), [`web.xml`](src/main/webapp/WEB-INF/web.xml) |

</details>

<details>
<summary>🎤 Comprehensive Java Viva Questions &amp; Answers (Q1–Q8)</summary>

<br/>

**Q1: How does the project demonstrate Runtime Polymorphism?**
> When a user signs in through `LoginFrame`, the authentication service returns an abstract `User` reference whose runtime type is `Admin`, `QuizCreator`, or `Participant`. Calling `user.displayDashboard()` polymorphically launches the appropriate dashboard frame without conditional type checks.

**Q2: Why is `ResultManager.saveResult()` synchronized?**
> Quiz submissions can trigger from manual submit on the Swing Event Dispatch Thread (EDT) or automatic timeout submission on the background `QuizTimer` thread. Making `ResultManager.saveResult()` `synchronized` ensures mutually exclusive updates to shared aggregate statistics (`totalSubmissions`, `percentageSum`, `bestPercentage`).

**Q3: Why is `SwingUtilities.invokeLater()` necessary in `QuizTimer`?**
> Swing components are not thread-safe and must only be mutated on the EDT. `QuizTimer` runs countdown ticks on its own worker thread and marshals timer label updates and `00:00` auto-submission safely onto the EDT via `SwingUtilities.invokeLater()`.

**Q4: How do JDBC transactions guarantee data integrity during quiz submission?**
> In `AttemptDAOImpl.submitAttempt()`, writing to `quiz_attempts`, `answers`, and `results` executes inside a manual JDBC transaction (`conn.setAutoCommit(false)`). If any insert fails, `conn.rollback()` reverts partial writes so no orphaned attempt records remain.

**Q5: Why use `PreparedStatement` instead of `Statement`?**
> `PreparedStatement` precompiles SQL and binds values via positional parameters (`?`), neutralizing SQL injection and enabling `addBatch()` / `executeBatch()` for multi-answer inserts.

**Q6: How is password security implemented?**
> `PasswordUtil` hashes credentials using Java's `MessageDigest` (`SHA-256`) before persistence and compares digests using constant-time equality during login verification so plain-text passwords are never stored in MySQL.

**Q7: What role does the Generic Repository pattern play?**
> `Repository<T>` in `com.quizplatform.repository` provides reusable type-safe CRUD storage (`Map<Integer, T>`) parameterized as `Repository<Quiz>`, `Repository<Question>`, and `Repository<Result>`.

**Q8: How does the Servlet module enforce role-based access control?**
> `LoginServlet` stores the authenticated user role (`ADMIN`, `QUIZ_CREATOR`, `PARTICIPANT`) in `HttpSession`, and route handlers (`AdminServlet`, `CreatorServlet`, `QuizServlet`) validate the session role and CSRF/submission tokens, returning `HTTP 403` on unauthorized requests.

</details>
