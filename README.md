# Java-Based Online Quiz Platform — Scholar Studio 2.0

An enterprise-grade academic **Java** project implementing an online quiz platform across both a **Java Swing desktop client** and a **Java Servlet web portal** backed by **MySQL** over **plain JDBC**:
- **Participants** browse approved assessments, take timed quizzes with a live countdown timer and interactive Question Navigator, receive instant scoring with question-by-question answer rationales, and inspect attempt history & performance charts.
- **Quiz Creators** author quizzes and four-choice (`A`–`D`) questions with marks and explanations, submit quizzes for approval, inspect participant results, and write evaluation feedback.
- **Administrators** govern user accounts and role assignments, inspect and approve/reject submitted quizzes, configure global system settings (dynamic pass percentage and timer enforcement), and view platform reports.

> **100% Java Stack Throughout** — Core Java 17, OOP Architecture, Swing GUI with FlatLaf 3.4.1 & custom `Graphics2D` components, Java Servlets (`javax.servlet` 4.0 / Apache Tomcat 9), Direct JDBC (`PreparedStatement`, batching, transactions), and MySQL 8.

---

## 1. Prerequisites

Before building or running the application, ensure you have:

| Requirement | Version / Notes | Needed For |
|---|---|---|
| **Java Development Kit (JDK)** | **Java 17+** (`<maven.compiler.release>17</maven.compiler.release>`) with `JAVA_HOME` configured | Building, Testing, Desktop App, Tomcat |
| **Apache Maven** | **3.8+** (`mvn` available on `PATH`) | Compilation, JUnit tests, `exec:java`, WAR packaging |
| **MySQL Server** | **MySQL 8.x** running locally (default port `3306`) + `mysql` CLI | Database persistence (`java_quiz_platform`) |
| **Apache Tomcat** | **Tomcat 9.x** (`javax.servlet` 4.0 compatible; Tomcat 10+ uses `jakarta.servlet` and is not supported) | Hosting the Servlet Web Portal (`.war`) |
| **Desktop GUI Session** | Windows / macOS / X11 display environment | Launching the Swing Desktop Application |
| **Docker** *(Optional)* | Docker Engine / Docker Desktop | Containerized Servlet deployment via [`Dockerfile`](Dockerfile) |

> **Note for Automated Tests Only:** Running `mvn test` uses an in-memory **H2** database configured in test scope so all **54 tests** run cleanly without requiring or modifying your live MySQL database.

---

## 2. One-Time Database & Config Setup

### Step 1 — Initialize MySQL Schema & Sample Data
Make sure your MySQL 8 server is running, then create the `java_quiz_platform` database and load [`database/schema.sql`](database/schema.sql) and [`database/sample_data.sql`](database/sample_data.sql).

**Option A — Windows PowerShell Script ([`scripts/init-mysql.ps1`](scripts/init-mysql.ps1)):**
```powershell
# If mysql.exe is on PATH (prompts securely for password):
powershell -ExecutionPolicy Bypass -File scripts\init-mysql.ps1

# If mysql.exe is not on PATH (common on Windows):
powershell -ExecutionPolicy Bypass -File scripts\init-mysql.ps1 `
    -MySqlBin "C:\Program Files\MySQL\MySQL Server 8.0\bin"
```

**Option B — Standard MySQL CLI (Windows / macOS / Linux):**
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/sample_data.sql
```

### Step 2 — Configure Database Credentials
Copy [`config.properties.example`](config.properties.example) to `src/main/resources/config.properties` (a template copy is already included) and set your MySQL password:

```properties
db.driver=com.mysql.cj.jdbc.Driver
db.url=jdbc:mysql://localhost:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
db.user=root
db.password=<your_mysql_password>
```

Runtime configuration resolved in [`DatabaseConnection.java`](src/main/java/com/quizplatform/database/DatabaseConnection.java) also supports environment variable overrides (`DB_URL` or cloud `MYSQL_URL`, `DB_USER`, `DB_PASSWORD`). Rebuild the WAR (`mvn clean package`) after changing `src/main/resources/config.properties` so the updated file is packaged into `target/java-quiz-platform.war`.

---

## 3. How to Run the Application

### A. Run the Automated Test Suite (H2 In-Memory DB)
```powershell
mvn clean test package
```
Runs all **54 JUnit 5 tests** (database config resolution, JDBC DAOs, quiz timer thread safety, submission-token idempotency, Servlet CSRF/token validation, Swing submission navigation, and input validation) and builds `target/java-quiz-platform.war`.

### B. Run the Swing Desktop Application (`QuizApplication`)
```powershell
mvn compile exec:java
```
Launches [`QuizApplication.java`](src/main/java/com/quizplatform/QuizApplication.java) on the Swing Event Dispatch Thread with the FlatLaf Light Look & Feel initialized (`Scholar Studio 2.0`).

### C. Deploy & Run the Servlet Web Portal (Apache Tomcat 9)
1. **Build the WAR:** `mvn clean package` generates `target/java-quiz-platform.war`.
2. **Deploy to Tomcat 9:**
   - **PowerShell script ([`scripts/deploy-tomcat.ps1`](scripts/deploy-tomcat.ps1)):**
     ```powershell
     # Run from an Administrator PowerShell if Tomcat is under C:\Program Files\...
     powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
         -TomcatHome "C:\Program Files\Apache Software Foundation\Tomcat 9.0"

     # Or for XAMPP Tomcat:
     powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
         -TomcatHome "C:\xampp\tomcat"
     ```
   - **Manual Deployment:** Copy `target/java-quiz-platform.war` into `<TOMCAT_9_HOME>/webapps/` (removing any old exploded `webapps/java-quiz-platform/` folder before restarting).
3. **Start Tomcat 9 (with JDK 17+):**
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
   & "<TOMCAT_9_HOME>\bin\startup.bat"
   ```
4. **Open in Browser:**
   - Portal Home: `http://localhost:8080/java-quiz-platform/`
   - Sign In: `http://localhost:8080/java-quiz-platform/login`
   - Architecture Diagram: `http://localhost:8080/java-quiz-platform/architecture.html`

### D. Optional — Run the Web Portal via Docker ([`Dockerfile`](Dockerfile))
```bash
docker build -t java-quiz-platform .
docker run -p 8080:8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8" \
  -e DB_USER="root" \
  -e DB_PASSWORD="your_password" \
  java-quiz-platform
```
Access at `http://localhost:8080/`.

---

## 4. UI Showcase — Desktop Swing vs. Tomcat 9 Web Portal

Screenshots captured from the running MySQL-backed **Scholar Studio 2.0** Swing desktop client (`1200x760`) and Apache Tomcat 9 web application (`http://localhost:8080/java-quiz-platform/`):

| Swing Desktop Client (`FlatLaf + Graphics2D`) | Apache Tomcat 9 Web Portal (`Servlets + CSS`) |
|---|---|
| **Split Auth & Live DB Status (`LoginFrame`)**<br>![Swing Login](docs/screenshots/swing-login.png) | **Hero Landing & Interactive Preview (`index.html`)**<br>![Web Landing](docs/screenshots/web-landing.png) |
| **Participant Timed Quiz Arena (`QuizAttemptPanel`)**<br>![Swing Quiz Attempt](docs/screenshots/swing-quiz-attempt.png) | **Web Timed Quiz Arena (`QuizServlet`)**<br>![Web Quiz Attempt](docs/screenshots/web-quiz-attempt.png) |
| **Admin Governance Dashboard (`AdminDashboard`)**<br>![Swing Admin Dashboard](docs/screenshots/swing-admin-dashboard.png) | **Authenticated Workspace Shell (`WebPages.java`)**<br>![Web Dashboard](docs/screenshots/web-dashboard.png) |
| **Creator Authoring Studio (`QuizCreatorDashboard`)**<br>![Swing Creator Dashboard](docs/screenshots/swing-creator-dashboard.png) | **Result Scorecard & Review (`ResultPanel`)**<br>![Swing Result Review](docs/screenshots/swing-result-review.png) |

---

## 5. Preconfigured Evaluator Accounts

| Role | Email Address | Password | Core Capabilities |
|---|---|---|---|
| **ADMIN** | `admin@quiz.com` | `admin123` | Governance KPIs, User CRUD & roles, Quiz approval/rejection workflow & inspection dialog, dynamic pass percentage & timer settings, platform reports |
| **QUIZ CREATOR** | `creator@quiz.com` | `creator123` | Create & edit quizzes, author `A`–`D` questions with marks & explanations, submit for admin approval, inspect student scores & add mentor feedback |
| **PARTICIPANT** | `student@quiz.com` | `student123` | Self-registration, browse approved quizzes, timed attempts with interactive Question Navigator & auto-submit, instant result scorecard & review, attempt history & analytics |

---

## 6. Architecture, Interactive Diagrams (`archify`) & Design System

### Architectural Layers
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
                           │   MySQL Database    │ java_quiz_platform
                           └─────────────────────┘
```

### Interactive Architecture Diagrams (`.archify`)
Generated explorable SVG architecture diagrams are stored in:
- [`.archify/architecture-quiz-platform/quiz-platform-architecture.html`](.archify/architecture-quiz-platform/quiz-platform-architecture.html) (Archify bundle & metadata in `.archify/architecture-quiz-platform/`)
- [`src/main/webapp/architecture.html`](src/main/webapp/architecture.html) (served live by Tomcat at `/java-quiz-platform/architecture.html` with a return link to the portal)

### Scholar Studio 2.0 UI Specifications ([`UIUtil.java`](src/main/java/com/quizplatform/gui/UIUtil.java) & [`style.css`](src/main/webapp/css/style.css))
- **Color Tokens**: Midnight Navy sidebar (`#111936`), Cool Off-White canvas (`#F3F5F9`), White cards (`#FFFFFF`), Primary Cobalt Accent (`#2563EB`), Marigold highlights (`#F59E0B`), and role-distinct accents (`#4F46E5` Admin Indigo, `#0D9488` Creator Teal, `#2563EB` Participant Cobalt).
- **Custom Swing Widgets**: `RoundedCardPanel` (with viewport-safe clipped accents), `OptionCardButton` (wrapping `JRadioButton` + `A`–`D` circular badges), `QuestionNavTile` (current/answered/unanswered palette tiles), `KpiStatCard`, and `StatusPillLabel`.
- **Submission & Timer Reliability**: UUID `submissionToken` idempotency across Swing and Servlets, transactional JDBC inserts (`AttemptDAOImpl`), `synchronized` stats updates (`ResultManager`), EDT-marshaled `QuizTimer` callbacks (`SwingUtilities.invokeLater`), and direct post-commit navigation to `ResultPanel`.

---

## 7. Complete College Marking Rubric Mapping

### Part A: Java GUI Based Projects (33 Marks Total)

| Rubric Criterion | Marks | Proof in Codebase | File Location |
|---|:---:|---|---|
| **OOP: Polymorphism** | 2.5 | `user.displayDashboard()` called polymorphically on abstract `User` reference opening `AdminDashboard`, `QuizCreatorDashboard`, or `ParticipantDashboard`; `UserDAOImpl.mapRow()` constructs concrete instances by role. | [`LoginFrame.java`](src/main/java/com/quizplatform/gui/LoginFrame.java), [`UserDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/UserDAOImpl.java) |
| **OOP: Inheritance** | 2.5 | `Admin`, `QuizCreator`, and `Participant` extend abstract class `User`; `AdminDashboard`, `QuizCreatorDashboard`, and `ParticipantDashboard` extend `DashboardFrame`. | [`Admin.java`](src/main/java/com/quizplatform/model/Admin.java), [`Participant.java`](src/main/java/com/quizplatform/model/Participant.java), [`DashboardFrame.java`](src/main/java/com/quizplatform/gui/DashboardFrame.java) |
| **OOP: Exception Handling** | 2.5 | 6 custom checked exceptions (`DatabaseException`, `InvalidLoginException`, `InvalidQuizException`, `InvalidUserException`, `QuizNotFoundException`, `TimeExpiredException`) propagated with clear UI feedback. | [`exception` package](src/main/java/com/quizplatform/exception), [`AuthenticationService.java`](src/main/java/com/quizplatform/service/AuthenticationService.java) |
| **OOP: Interfaces** | 2.5 | Service and DAO operation contracts (`Authenticatable`, `UserOperations`, `QuizOperations`, `ResultOperations`, and 8 DAO interfaces). | [`Authenticatable.java`](src/main/java/com/quizplatform/interfaces/Authenticatable.java), [`UserOperations.java`](src/main/java/com/quizplatform/interfaces/UserOperations.java), [`QuizOperations.java`](src/main/java/com/quizplatform/interfaces/QuizOperations.java) |
| **Collections & Generics** | 6 | `List<Question>`, `List<Quiz>`, `Map<Integer, Long>` answer tracking, and generic `Repository<T>` parameterized for `Quiz`, `Question`, and `Result`. | [`Repository.java`](src/main/java/com/quizplatform/repository/Repository.java), [`ResultManager.java`](src/main/java/com/quizplatform/service/ResultManager.java), [`QuizAttemptPanel.java`](src/main/java/com/quizplatform/gui/QuizAttemptPanel.java) |
| **Multithreading & Synchronization** | 4 | `QuizTimer implements Runnable` runs countdown ticks on a worker thread, marshals UI updates onto EDT via `SwingUtilities.invokeLater()`, and `ResultManager.saveResult()` is `synchronized`. | [`QuizTimer.java`](src/main/java/com/quizplatform/timer/QuizTimer.java), [`ResultManager.java`](src/main/java/com/quizplatform/service/ResultManager.java), [`QuizAttemptPanel.java`](src/main/java/com/quizplatform/gui/QuizAttemptPanel.java) |
| **Classes for Database Operations** | 7 | Layered separation between GUI, Service, and DAO interfaces/implementations; zero raw SQL inside Swing or Servlet UI layers. | [`dao` package](src/main/java/com/quizplatform/dao), [`dao.impl` package](src/main/java/com/quizplatform/dao/impl) |
| **Database Connectivity using JDBC** | 3 | `DatabaseConnection` loads `config.properties` (plus `DB_URL`/`MYSQL_URL` env overrides), registers `com.mysql.cj.jdbc.Driver`, and creates `java.sql.Connection` instances. | [`DatabaseConnection.java`](src/main/java/com/quizplatform/database/DatabaseConnection.java) |
| **JDBC Implementation** | 3 | CRUD using `PreparedStatement`, `ResultSet` mapping, generated primary keys, `executeBatch()`, and atomic transactional commits/rollbacks. | [`AttemptDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/AttemptDAOImpl.java), [`UserDAOImpl.java`](src/main/java/com/quizplatform/dao/impl/UserDAOImpl.java) |

### Part B: Java Web Based Projects (33 Marks Total)

| Rubric Criterion | Marks | Proof in Codebase | File Location |
|---|:---:|---|---|
| **Problem Understanding & Solution Design** | 8 | Servlets handle HTTP requests and delegate business logic cleanly to shared Service & DAO layers reusing the domain model. | [`QuizServlet.java`](src/main/java/com/quizplatform/servlet/QuizServlet.java), [`AdminServlet.java`](src/main/java/com/quizplatform/servlet/AdminServlet.java) |
| **Core Java Concepts** | 10 | Encapsulation, abstraction, checked exceptions, streams, CSRF/submission tokens, and SHA-256 credential hashing (`PasswordUtil`). | [`PasswordUtil.java`](src/main/java/com/quizplatform/util/PasswordUtil.java), [`ValidationUtil.java`](src/main/java/com/quizplatform/util/ValidationUtil.java) |
| **Database Integration using JDBC** | 8 | Servlets query MySQL exclusively through the Service and DAO layers using parameterized JDBC calls. | [`AdminServlet.java`](src/main/java/com/quizplatform/servlet/AdminServlet.java), [`ResultServlet.java`](src/main/java/com/quizplatform/servlet/ResultServlet.java) |
| **Servlets and Web Integration** | 7 | `@WebServlet` lifecycle (`doGet`/`doPost`), session authorization (`HttpSession`), HTTP status enforcement (`403`/`400`/`404`), and `web.xml` deployment descriptor. | [`LoginServlet.java`](src/main/java/com/quizplatform/servlet/LoginServlet.java), [`web.xml`](src/main/webapp/WEB-INF/web.xml) |

---

## 8. Comprehensive Java Viva Questions & Answers

### Q1: How does the project demonstrate Runtime Polymorphism?
> When a user signs in through `LoginFrame`, the authentication service returns an abstract `User` reference whose runtime type is `Admin`, `QuizCreator`, or `Participant`. Calling `user.displayDashboard()` polymorphically launches the appropriate dashboard frame without brittle conditional branching.

### Q2: Why is `ResultManager.saveResult()` synchronized?
> Quiz submissions can trigger from either manual submit on the Swing Event Dispatch Thread (EDT) or automatic timeout submission on the background `QuizTimer` thread. Making `ResultManager.saveResult()` `synchronized` ensures mutually exclusive updates to shared aggregate statistics (`totalSubmissions`, `percentageSum`, `bestPercentage`).

### Q3: Why is `SwingUtilities.invokeLater()` necessary in `QuizTimer`?
> Swing components are single-threaded and must only be mutated on the EDT. `QuizTimer` runs countdown ticks on its own worker thread and marshals timer label updates and timeout auto-submission safely onto the EDT via `SwingUtilities.invokeLater()`.

### Q4: How do JDBC transactions guarantee data integrity during quiz submission?
> In `AttemptDAOImpl.submitAttempt()`, writing to `quiz_attempts`, `answers`, and `results` executes inside a manual JDBC transaction (`conn.setAutoCommit(false)`). If any insert fails, `conn.rollback()` reverts partial writes so no orphaned attempt records remain.

### Q5: Why use `PreparedStatement` instead of `Statement`?
> `PreparedStatement` precompiles SQL and binds values through positional parameters (`?`), preventing SQL injection and enabling `addBatch()` / `executeBatch()` for multi-answer inserts.

### Q6: How is password security implemented?
> `PasswordUtil` hashes credentials using Java's `MessageDigest` (`SHA-256`) before persistence and compares digests during login verification so plain-text passwords are never stored in MySQL.

### Q7: What role does the Generic Repository pattern play?
> `Repository<T>` in `com.quizplatform.repository` provides reusable type-safe CRUD storage (`Map<Integer, T>`) parameterized as `Repository<Quiz>`, `Repository<Question>`, and `Repository<Result>`.

### Q8: How does the Servlet module enforce role-based access control?
> `LoginServlet` stores the authenticated user role (`ADMIN`, `QUIZ_CREATOR`, `PARTICIPANT`) in `HttpSession`, and route handlers (`AdminServlet`, `CreatorServlet`, `QuizServlet`) validate the session role and CSRF/submission tokens, returning `HTTP 403` on unauthorized requests.

---

## 9. Project Structure

```text
JAVA-QUIZ-GUVI/
├── .archify/
│   └── architecture-quiz-platform/      # Explorable Archify SVG architecture diagram & metadata
│       └── quiz-platform-architecture.html
├── docs/
│   └── screenshots/                     # Real Swing Desktop & Tomcat 9 Web UI captures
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
│   ├── schema.sql                       # Relational schema (8 tables)
│   └── sample_data.sql                  # Seeded evaluator users, quizzes, 33 questions, 132 options, sample results
├── scripts/
│   ├── init-mysql.ps1                   # One-time MySQL schema + seed helper script
│   └── deploy-tomcat.ps1                # WAR build + Tomcat 9 webapps deployment script
└── src/
    ├── main/
    │   ├── java/com/quizplatform/
    │   │   ├── QuizApplication.java     # Swing desktop entry point
    │   │   ├── database/                # DatabaseConnection (config.properties + DB_URL/MYSQL_URL)
    │   │   ├── model/                   # User hierarchy, Quiz, Question, Option, Result, Attempt, Feedback
    │   │   ├── interfaces/              # Service capability contracts
    │   │   ├── exception/               # Checked domain & persistence exceptions
    │   │   ├── dao/ & dao/impl/         # Plain JDBC DAOs with PreparedStatement & transactions
    │   │   ├── repository/              # Generic Repository<T>
    │   │   ├── service/                 # Authentication, Quiz, Score, Result, SystemSettings, User services
    │   │   ├── timer/                   # Threaded QuizTimer countdown
    │   │   ├── util/                    # PasswordUtil & ValidationUtil
    │   │   ├── gui/                     # Scholar Studio 2.0 Swing frames, panels & custom Graphics2D widgets
    │   │   └── servlet/                 # Tomcat 9 servlets (Login, Quiz, Result, Admin, Creator, WebPages)
    │   ├── resources/
    │   │   └── config.properties        # Active runtime JDBC configuration
    │   └── webapp/
    │       ├── index.html               # Landing portal
    │       ├── architecture.html        # Interactive platform architecture overview
    │       ├── css/style.css            # Scholar Studio 2.0 web stylesheet
    │       └── WEB-INF/web.xml          # Servlet deployment descriptor
    └── test/java/com/quizplatform/      # 54 JUnit 5 tests (DB config, JDBC ops, timer, tokens, security, UI submission flow)
```

---

## 10. Build & Verification Checklist

- [x] **Maven Compile & WAR Build**: `mvn clean test package` compiles all 81 main and 10 test classes for Java 17 and builds `target/java-quiz-platform.war`.
- [x] **Automated Test Suite**: **54/54 tests passing** (`mvn test`) with zero failures, zero errors, and zero skipped tests.
- [x] **Desktop Swing Client**: `mvn compile exec:java` launches Scholar Studio 2.0 cleanly across Auth, Admin, Creator, and Participant workspaces.
- [x] **Web Servlet Module**: Deploys cleanly on Apache Tomcat 9 (`javax.servlet` 4.0) serving `/`, `/login`, `/quiz`, `/result`, `/creator`, `/admin`, and `/architecture.html`.
- [x] **Visual & Interactive Diagrams**: Verified live Swing and Web screenshots archived in `docs/screenshots/` and explorable architecture diagram in `.archify/`.
