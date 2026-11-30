# Architecture Design Document: Incident & Change Auto-Triage Hub

**Target Stack:** Java 21 • Spring Boot 3.2 • LangChain4j • PostgreSQL 15 • Flyway • Resilience4j • WireMock  
**Project:** Incident & Change Auto-Triage Hub  
**Document Version:** 1.0.0

---

## 1. System Architecture & Component Topology

The **Incident & Change Auto-Triage Hub** is an enterprise-grade service designed to automate first-pass ticket classification, routing, and prioritization for IT Service Management (ITSM), while preserving strict human-in-the-loop governance over all ServiceNow updates.

### 1.1 Logical Component Architecture

```
                       ┌─────────────────────────────────────────┐
                       │          ServiceNow ITSM System         │
                       └────▲───────────────────────────────┬────┘
                            │ (POST Work Notes)             │ (GET Incidents / Changes)
                            │                               ▼
   ┌────────────────────────┴───────────────────────────────────────────────────────┐
   │                                SPRING BOOT 3 SERVICE                           │
   │                                                                                │
   │   ┌────────────────────────┐      ┌─────────────────┐      ┌───────────────┐   │
   │   │  Data Sync Scheduler   │◄────►│ServiceNow Client│      │Jira Integrator│───┼─► Jira REST API
   │   │ (Watermark / Cron / B.O)│      │(Resilience4j)   │      │(N-Occurrence) │   │   (Auto-Bugs)
   │   └───────────┬────────────┘      └─────────────────┘      └───────────────┘   │
   │               ▼                                                                │
   │   ┌────────────────────────┐      ┌─────────────────┐      ┌───────────────┐   │
   │   │   Triage Orchestrator  │      │Notification Svc │      │ Metrics Svc   │───┼─► SMTP / Mailhog
   │   └─────┬────────────┬─────┘      │(P1/P2 Alerts)   │      │ (Accuracy KPI)│   │   (Alerts)
   │         │            │            └─────────────────┘      └───────────────┘   │
   │         ▼            ▼                                                         │
   │   ┌───────────┐ ┌──────────────┐     ┌─────────────────────────────────────┐   │
   │   │  Stage A  │ │   Stage B    │     │       LangChain4j AI Agent          │   │
   │   │Rule Engine│ │  (AI Agent)  │◄───►│  Tools: findSimilar, getHist, prio  │   │
   │   └───────────┘ └──────┬───────┘     └──────────────────▲──────────────────┘   │
   │                        │                                │                      │
   │                        ▼                                │                      │
   │               ┌─────────────────┐                       │                      │
   │               │PII Data Masking ├───────────────────────┘                      │
   │               │(Regex Intercept)│                                              │
   │               └─────────────────┘                                              │
   │                                                                                │
   │   ┌────────────────────────────────────────────────────────────────────────┐   │
   │   │               Spring Data JPA & Flyway Versioned Persistence           │   │
   │   └────────────────────────────────────┬───────────────────────────────────┘   │
   └────────────────────────────────────────┼───────────────────────────────────────┘
                                            ▼
                          ┌──────────────────────────────────┐
                          │   PostgreSQL 15 (Relational DB)  │
                          │   B-Tree & Composite Indexes     │
                          └──────────────────────────────────┘
```

---

## 2. Component Responsibilities

| Component | Key Responsibilities |
| :--- | :--- |
| **Data Sync Scheduler & Client** | Incremental sync of ServiceNow `incident` and `change_request` tables via REST Table API using timestamp watermarks (`sys_updated_on`). Employs Resilience4j exponential backoff and stores job run metrics in `sync_job_audits`. |
| **Triage Pipeline (Stage A)** | Deterministic keyword and priority matrix heuristic engine that produces baseline category, priority, and assignment group recommendations with instant execution. |
| **PII Data Masking Interceptor** | Redacts sensitive identifiers (emails, IPv4/IPv6, phone numbers, employee/user IDs) before passing text to the LLM agent. |
| **Triage Pipeline (Stage B AI Agent)** | LangChain4j tool-calling AI agent. Calls tools (`findSimilarIncidents`, `getAssignmentGroupHistory`, `suggestPriority`) and outputs structured recommendations. Validates output against strict schema enums and falls back to Stage A on timeout/error. |
| **Review Workflow & Write-Back** | REST endpoints allowing reviewers to Approve, Edit, or Reject triage suggestions. Enforces mandatory rejection reasons. Posts approved suggestions to ServiceNow as immutable Work Notes. |
| **Jira Recurring Issue Detector** | Monitors incoming incidents for repeat occurrences within a rolling time window. When threshold $N$ is breached, automatically creates a linked Jira Bug. |
| **Notification Engine** | Asynchronous email dispatcher sending immediate alerts for newly synced P1 (Critical) and P2 (High) incidents. |
| **Reviewer Dashboard Web UI** | Modern responsive single-page application for triage review, search/filtering, similar ticket inspection, and analytics. |

---

## 3. External Integrations Matrix

| External System | Protocol / Format | Architectural Purpose & Direction |
| :--- | :--- | :--- |
| **ServiceNow ITSM** | REST API (JSON / Basic / OAuth2) | **Inbound:** Paginated incremental sync of Incidents and Changes.<br>**Outbound:** Posts approved triage suggestions as Work Notes (`/api/now/table/incident/{sys_id}`). |
| **LangChain4j / LLM** | In-Memory / HTTP (Ollama, OpenAI, or local model) | **Bidirectional:** Tool-augmented prompt dispatch with PII-masked incident description; receives validated structured JSON. |
| **Jira Software** | REST API v2 (`/rest/api/2/issue`) | **Outbound:** Auto-creates Bug issues when duplicate incident counts breach configured threshold $N$. |
| **SMTP Mail Server** | SMTP / TLS (Port 25 / 587 / 1025) | **Outbound:** Asynchronous email alerting to on-call engineers for P1/P2 incidents. |
| **PostgreSQL Database** | JDBC (PostgreSQL Wire Protocol) | **Internal:** Persistent storage of tickets, suggestions, audit logs, and reviewer feedback. |

---

## 4. Resilience, Security & Performance

### 4.1 ServiceNow Downtime Resilience (FR-4)
- **Exponential Backoff**: Configured with initial interval 1000ms, multiplier 2.0, max attempts 4.
- **Watermark Safety**: Watermark updates only after a successful batch commit. Failed syncs preserve the previous watermark, preventing data skips.
- **Idempotency**: Incidents and changes are keyed on their unique ServiceNow `sys_id`. Upserts guarantee duplicate runs do not produce duplicate records.

### 4.2 AI Model Graceful Degradation (AI-5)
- If the AI model execution exceeds timeout (default 5000ms), encounters a rate-limit, or fails schema validation:
  1. The incident is flagged with Stage A (Rule) suggestion.
  2. `agent_run_logs` records the failure (`TIMEOUT`, `VALIDATION_ERROR`, or `FAILED`) along with latency and stack trace.
  3. The reviewer continues uninterrupted with the Stage A recommendation.

### 4.3 PII Masking Implementation (AI-7)
- Raw input is scrubbed prior to model invocation:
  - Email: `(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}` $\rightarrow$ `[EMAIL_MASKED]`
  - IPv4: `\b(?:\d{1,3}\.){3}\d{1,3}\b` $\rightarrow$ `[IP_MASKED]`
  - IPv6: `\b(?:[0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}\b` $\rightarrow$ `[IP_MASKED]`
  - User/Employee ID: `\b(?:USR|EMP|CORP|EXT)[0-9]{4,8}\b` $\rightarrow$ `[USER_ID_MASKED]`
  - Phone: `\b(?:\+?\d{1,3}[-.\s]?)?\(?\d{3}\)?[-.\s]?\d{3}[-.\s]?\d{4}\b` $\rightarrow$ `[PHONE_MASKED]`

### 4.4 High Performance SLA (<2s for 10,000+ Records)
- Indexed queries on `sys_updated_at`, `priority`, `state`, and `incident_id`.
- Composite B-Tree index on `(state, priority)` optimized for triage queue filtering.
- Pagination at the database layer via SQL `LIMIT` / `OFFSET`.
