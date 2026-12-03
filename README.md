# Java-Based Online Quiz Platform — Scholar Studio 2.0

An enterprise-grade academic **Java** project implementing an online quiz platform across both a **Java Swing desktop client** and a **Java Servlet web portal** backed by **MySQL** over **plain JDBC**:
- **Participants** browse approved assessments, take timed quizzes with a live countdown timer and interactive question navigator, receive instant scoring with question-by-question answer rationales, and inspect attempt history & performance charts.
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
| **Docker** *(Optional)* | Docker Engine / Docker Desktop | Containerized Servlet deployment via [Dockerfile](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/Dockerfile) |

> **Note for Automated Tests Only:** Running `mvn test` uses an in-memory **H2** database configured in test scope so all 54 tests run safely without requiring or modifying your live MySQL database.

---

## 2. One-Time Database & Config Setup

### Step 1 — Initialize MySQL Schema & Sample Data
Make sure your MySQL 8 server is running, then create the `java_quiz_platform` database and load [schema.sql](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/database/schema.sql) and [sample_data.sql](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/database/sample_data.sql).

**Option A — Windows PowerShell Script ([scripts/init-mysql.ps1](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/scripts/init-mysql.ps1)):**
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

### Step 2 — Verify Database Credentials
Database settings are loaded by [DatabaseConnection.java](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/src/main/java/com/quizplatform/database/DatabaseConnection.java) from `src/main/resources/config.properties` (see [config.properties.example](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/config.properties.example) for the template):

```properties
db.driver=com.mysql.cj.jdbc.Driver
db.url=jdbc:mysql://localhost:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
db.user=root
db.password=<your_mysql_password>
```

You can also override connection settings at runtime via environment variables (`DB_URL` or cloud `MYSQL_URL`, `DB_USER`, `DB_PASSWORD`). Remember to rebuild the WAR (`mvn clean package`) after editing `src/main/resources/config.properties` so the updated resource is packaged into `target/java-quiz-platform.war`.

---

## 3. How to Run the Application

### A. Run the Automated Test Suite (H2 In-Memory DB)
```powershell
mvn test
```
Executes all **54 JUnit 5 tests** across connection config parsing, JDBC DAO operations, timer thread safety, submission-token idempotency, Servlet CSRF/token verification, Swing submission flow, and input validation.

---

### B. Run the Swing Desktop Application (`QuizApplication`)
```powershell
mvn compile exec:java
```
Launches [QuizApplication.java](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/src/main/java/com/quizplatform/QuizApplication.java) on the Swing Event Dispatch Thread with the FlatLaf Light Look & Feel initialized (`Scholar Studio 2.0`).

---

### C. Run the Java Servlet Web Portal (Apache Tomcat 9)

1. **Build the WAR & run all tests:**
   ```powershell
   mvn clean package
   ```
   Generates `target/java-quiz-platform.war`.

2. **Deploy to Tomcat 9:**
   - **Using [scripts/deploy-tomcat.ps1](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/scripts/deploy-tomcat.ps1):**
     ```powershell
     # Run from an Administrator PowerShell if Tomcat is under C:\Program Files\...
     powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
         -TomcatHome "C:\Program Files\Apache Software Foundation\Tomcat 9.0"

     # Or for XAMPP Tomcat:
     powershell -ExecutionPolicy Bypass -File scripts\deploy-tomcat.ps1 `
         -TomcatHome "C:\xampp\tomcat"
     ```
   - **Manual Deployment:**
     Copy `target/java-quiz-platform.war` into your `<TOMCAT_9_HOME>/webapps/` folder (removing any old `webapps/java-quiz-platform` directory if redeploying).

3. **Start Tomcat 9:**
   Make sure `JAVA_HOME` points to JDK 17+ (and `CATALINA_HOME` points to your Tomcat 9 directory if launching `catalina.bat` directly):
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
   & "<TOMCAT_9_HOME>\bin\startup.bat"
   ```

4. **Open in Browser:**
   ```text
   http://localhost:8080/java-quiz-platform/
   ```
   Sign-in portal: `http://localhost:8080/java-quiz-platform/login`  
   Architecture documentation: `http://localhost:8080/java-quiz-platform/architecture.html`

---

### D. Optional — Run the Web Portal via Docker ([Dockerfile](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/Dockerfile))
Builds the WAR with `maven:3.9-eclipse-temurin-17` and runs it as `ROOT.war` on `tomcat:9.0-jre17-temurin-alpine`:
```bash
docker build -t java-quiz-platform .
docker run -p 8080:8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/java_quiz_platform?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8" \
  -e DB_USER="root" \
  -e DB_PASSWORD="your_password" \
  java-quiz-platform
```
Then open `http://localhost:8080/`.

---

## 4. Preconfigured Evaluator Accounts

| Role | Email Address | Password | Core Capabilities |
|---|---|---|---|
| **ADMIN** | `admin@quiz.com` | `admin123` | Governance KPIs, User CRUD & roles, Quiz approval/rejection workflow & inspection dialog, dynamic pass percentage & timer settings, platform reports |
| **QUIZ CREATOR** | `creator@quiz.com` | `creator123` | Create & edit quizzes, author `A`–`D` questions with marks & explanations, submit for admin approval, inspect student scores & add mentor feedback |
| **PARTICIPANT** | `student@quiz.com` | `student123` | Self-registration, browse approved quizzes, timed attempts with interactive Question Navigator & auto-submit, instant result scorecard & review, attempt history & analytics |

---

## 5. Architecture & Scholar Studio 2.0 Design System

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

### Design Tokens & Desktop/Web UI ([UIUtil.java](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/src/main/java/com/quizplatform/gui/UIUtil.java) & [style.css](file:///c:/Users/manis/OneDrive/Desktop/JAVA-QUIZ-GUVI/src/main/webapp/css/style.css))
- **Color Palette**: Midnight Navy sidebar (`#111936`), Cool Off-White canvas (`#F3F5F9`), White elevated surfaces (`#FFFFFF`), Primary Cobalt Accent (`#2563EB`), Marigold highlight (`#F59E0B`), and role-distinct accents (`#4F46E5` Indigo for Admin, `#0D9488` Teal for Creator, `#2563EB` Cobalt for Participant).
- **Custom Swing Components**: `RoundedCardPanel` (with viewport-safe clipped accents), `OptionCardButton`, `QuestionNavTile`, `KpiStatCard`, `StatusPillLabel`, and responsive `ViewportWidthPanel` wrappers tested at `980x640` and `1200x760`.
- **Quiz Submission & Timer Safety**: UUID `submissionToken` idempotency across Swing and Servlets, transaction-bounded JDBC writes (`AttemptDAOImpl`), `synchronized` stats updates (`ResultManager`), EDT-marshaled `QuizTimer` callbacks (`SwingUtilities.invokeLater`), and direct post-submission navigation to `ResultPanel`.

---

## 6. Project Structure

```text
JAVA-QUIZ-GUVI/
├── config.properties.example            # Template JDBC properties file
├── Dockerfile                           # Multi-stage Maven + Tomcat 9 build
├── pom.xml                              # Maven WAR build (Java 17, FlatLaf, MySQL, JUnit 5, H2)
├── database/
│   ├── schema.sql                       # Relational schema (users, quizzes, questions, options, attempts, results, feedback, settings)
│   └── sample_data.sql                  # Seeded users, quizzes, 33 questions, 132 options, sample results
├── scripts/
│   ├── init-mysql.ps1                   # One-time MySQL schema + seed helper script
│   └── deploy-tomcat.ps1                # WAR build + Tomcat 9 webapps deployment script
└── src/
    ├── main/
    │   ├── java/com/quizplatform/
    │   │   ├── QuizApplication.java     # Swing desktop entry point
    │   │   ├── database/                # DatabaseConnection (config.properties + DB_URL/MYSQL_URL support)
    │   │   ├── model/                   # User hierarchy (Admin, QuizCreator, Participant), Quiz, Question, Option, Result, Attempt, Feedback
    │   │   ├── interfaces/              # Service capability contracts
    │   │   ├── exception/               # Checked domain & persistence exceptions
    │   │   ├── dao/ & dao/impl/         # Plain JDBC DAOs with PreparedStatement & transactions
    │   │   ├── repository/              # Generic Repository<T>
    │   │   ├── service/                 # Authentication, Quiz, Score, Result, SystemSettings, User services
    │   │   ├── timer/                   # Threaded QuizTimer countdown
    │   │   ├── util/                    # PasswordUtil (SHA-256) & ValidationUtil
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

## 7. Build & Verification Status

- [x] **Maven Compile & WAR Build**: `mvn clean test package` compiles all 81 main and 10 test classes for Java 17 and builds `target/java-quiz-platform.war`.
- [x] **Automated Test Suite**: **54/54 tests passing** (`mvn test`) with zero failures or skipped tests.
- [x] **Desktop Swing Client**: `mvn compile exec:java` launches Scholar Studio 2.0 cleanly across Admin, Creator, and Participant workspaces.
- [x] **Web Servlet Module**: Deploys cleanly on Apache Tomcat 9 (`javax.servlet` 4.0) serving `/`, `/login`, `/quiz`, `/result`, `/creator`, `/admin`, and `/architecture.html`.
