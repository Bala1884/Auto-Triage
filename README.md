# Incident & Change Auto-Triage Hub

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![LangChain4j](https://img.shields.io/badge/LangChain4j-0.31.0-blue.svg)](https://github.com/langchain4j/langchain4j)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue.svg)](https://www.postgresql.org/)
[![Flyway](https://img.shields.io/badge/Flyway-Versioned-red.svg)](https://flywaydb.org/)
[![Resilience4j](https://img.shields.io/badge/Resilience4j-Circuit%20Breaker-yellow.svg)](https://resilience4j.readme.io/)

The **Incident & Change Auto-Triage Hub** is a modular enterprise solution that automates first-pass IT incident classification, routing, and prioritization using a dual-stage pipeline (Stage A Rule-Based Heuristics + Stage B LangChain4j Tool-Calling AI Agent) while keeping human reviewers firmly in control of all write-backs to ServiceNow.

---

## 🌟 Key Features

1. **Incremental, Idempotent ServiceNow Sync (FR-1 to FR-5)**:
   - Polls ServiceNow Table API on a configurable schedule (default: 5 minutes) using timestamp watermarks.
   - Guaranteed idempotency (`ON CONFLICT (id) DO UPDATE`).
   - Exponential backoff retry via Resilience4j; downtime does not corrupt data or watermarks.
   - Syncs Change Requests (read-only) for cross-team operational visibility.

2. **Dual-Stage Triage Engine (FR-6 to FR-9, AI-1 to AI-7)**:
   - **Stage A (Rule Engine)**: Rapid keyword matching and ITIL priority heuristic mapping.
   - **Data Sanitization & PII Masking**: Automatically redacts emails, IPv4/IPv6, phone numbers, and employee IDs before model interaction.
   - **Stage B (LangChain4j AI Agent)**: Uses tool calling (`findSimilarIncidents`, `getAssignmentGroupHistory`, `suggestPriority`) with structured JSON schema validation.
   - **Graceful Degradation**: Seamlessly falls back to Stage A if the AI agent times out or errors, logging all telemetry in `agent_run_logs`.
   - **Top 3 Similar Incidents**: Surface top 3 historical resolved tickets using similarity indexing.

3. **Human-in-the-Loop Review & Write-Back (FR-10 to FR-12)**:
   - Reviewer can **Approve**, **Edit**, or **Reject** suggestions.
   - Rejections strictly require a non-empty reason.
   - Approved decisions post an immutable **Work Note** back to the ServiceNow incident.
   - Every human decision feeds the continuous accuracy metrics report.

4. **Notifications & Integrations (FR-13, FR-14)**:
   - **P1/P2 Email Alerts**: Dispatches immediate SMTP alerts for Critical/High severity tickets.
   - **Automated Jira Bug Filing**: Automatically opens a Jira Bug ticket when identical incidents occur $N$ times within a configurable time window.

5. **Full Web Review Dashboard**:
   - Modern, responsive SPA with live incident search and multi-criteria filtering.
   - Detailed incident inspection modal with Stage A vs Stage B comparison and similarity badges.
   - Interactive Accuracy KPI page with approval rates, category breakdowns, and monthly trends.
   - Manual Sync trigger and sync audit inspection.

---

## 📁 Project Structure

```text
Auto Triage/
├── frontend/             # Angular 18 SPA Dashboard (UI)
├── backend/              # Java 21 / Spring Boot 3 REST API, Sync, Triage & AI Agent
├── docs/                 # Architecture, ER Diagram, Sequence Diagrams & OpenAPI Spec
├── docker-compose.yml    # Full stack orchestration (PostgreSQL, Mailhog, Backend)
├── .env.example          # Environment variable template
└── README.md             # Project overview and setup guide
```

---

## 🏗️ Architecture & Documentation

- [Detailed Architecture Document](docs/ARCHITECTURE.md)
- [Entity-Relationship Diagram & Schemas](docs/ER_DIAGRAM.md)
- [End-to-End Sequence Diagrams](docs/SEQUENCE_DIAGRAM.md)
- [REST API Specification (OpenAPI 3.0)](docs/API_SPECIFICATION.md)
- [Configs & Docker Deep-Dive Guide (Word)](docs/01_Configs_and_Docker_Guide.docx)
- [Complete Codebase & Component Walkthrough (Word)](docs/02_Codebase_and_Architecture_Guide.docx)
- [Setup & Completion Checklist — What to Fill Out (Word)](docs/03_Setup_and_Completion_Checklist.docx)

---

## 🚀 Quick Start Guide

### Prerequisites
- **Java 21** or later
- **Node.js 18+** & **npm 10+** (for Angular frontend development)
- **Docker & Docker Compose** (optional for containerized deployment)
- **Maven 3.8+** (or use the included `backend/mvnw` / `backend/mvnw.cmd` wrapper)

### Running Locally with Docker Compose

1. Clone or navigate to the project directory:
   ```bash
   cd "Auto Triage"
   ```

2. Start the database and SMTP mail catcher:
   ```bash
   docker compose up -d postgres mailhog
   ```

3. Build and launch the Spring Boot backend:
   ```bash
   cd backend
   ./mvnw clean spring-boot:run
   ```
   *(On Windows Command Prompt or PowerShell: `.\mvnw.cmd clean spring-boot:run`)*

4. *(Optional)* Run the Angular frontend dev server with live reload:
   ```bash
   cd frontend
   npm install
   npm start
   ```
   - **Angular Dev Server:** [http://localhost:4200/](http://localhost:4200/) *(proxies `/api/*` to `http://localhost:8080`)*

5. Open the Web Dashboard in your browser:
   - **Reviewer Dashboard (Served by Backend):** [http://localhost:8080/](http://localhost:8080/)
   - **Swagger / OpenAPI UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
   - **Mailhog SMTP UI:** [http://localhost:8025/](http://localhost:8025/)

---

## ⚙️ Configuration Properties

All credentials and tuning thresholds are externalized via environment variables (see `.env.example` and `application.yml`):

| Property | Env Variable | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `servicenow.base-url` | `SERVICENOW_BASE_URL` | `http://localhost:8089` | ServiceNow Table API endpoint |
| `servicenow.username` | `SERVICENOW_USERNAME` | `admin` | Basic Auth user |
| `servicenow.password` | `SERVICENOW_PASSWORD` | `secret` | Basic Auth password |
| `sync.cron` | `SYNC_CRON` | `0 */5 * * * *` | Data sync schedule (every 5 mins) |
| `jira.base-url` | `JIRA_BASE_URL` | `http://localhost:8090` | Jira REST API endpoint |
| `jira.threshold.count`| `JIRA_THRESHOLD_COUNT`| `3` | Duplicate threshold to trigger Jira bug |
| `jira.threshold.window-minutes` | `JIRA_WINDOW_MINUTES` | `60` | Time window for duplicate evaluation |
| `langchain4j.timeout-ms` | `AI_TIMEOUT_MS` | `5000` | Model execution timeout before fallback |

---

## 🧪 Testing

Execute backend unit tests and WireMock integration tests:
```bash
cd backend
./mvnw clean test
```
*(On Windows: `.\mvnw.cmd clean test`)*

Test coverage targets >70% on service layer logic, verifying:
- PII regex masking accuracy.
- Top-3 similarity vector calculation.
- Stage A deterministic rule heuristics.
- Stage B LangChain4j agent with tool-calling and fallback handling.
- Reviewer workflow and mandatory rejection validation.
- Mocked ServiceNow incremental sync and work note write-back with WireMock.
