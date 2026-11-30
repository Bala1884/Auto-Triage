# Database Entity-Relationship (ER) Specification & Schema Design

**Incident & Change Auto-Triage Hub**  
**Database Engine:** PostgreSQL 15+ (Versioned via Flyway Migrations)

---

## 1. Visual Entity-Relationship Diagram (Mermaid)

```mermaid
erDiagram
    INCIDENTS ||--o{ TRIAGE_SUGGESTIONS : "receives"
    INCIDENTS ||--o{ REVIEWER_FEEDBACK : "evaluated_by"
    INCIDENTS ||--o{ AGENT_RUN_LOGS : "audited_in"
    TRIAGE_SUGGESTIONS ||--o| REVIEWER_FEEDBACK : "references"
    
    INCIDENTS {
        varchar(64) id PK "ServiceNow sys_id"
        varchar(32) number UK "e.g. INC0010045"
        text short_description "Brief ticket title"
        text description "Full issue description"
        varchar(16) priority "P1, P2, P3, P4"
        varchar(64) category "Hardware, Network, Software, Database"
        varchar(128) assignment_group "e.g. DBA Support, Network Team"
        varchar(32) state "New, In Progress, Resolved, Closed"
        timestamptz sys_created_at "ServiceNow created timestamp"
        timestamptz sys_updated_at "ServiceNow updated watermark"
        timestamptz synced_at "Ingestion timestamp"
    }

    CHANGE_REQUESTS {
        varchar(64) id PK "ServiceNow sys_id"
        varchar(32) number UK "e.g. CHG0030102"
        text short_description "Change overview"
        text description "Detailed plan"
        varchar(32) type "Normal, Standard, Emergency"
        varchar(32) risk "Low, Moderate, High"
        varchar(32) state "Draft, Assess, Authorize, Scheduled"
        timestamptz start_date "Planned start window"
        timestamptz end_date "Planned end window"
        timestamptz sys_updated_at "ServiceNow updated timestamp"
        timestamptz synced_at "Ingestion timestamp"
    }

    TRIAGE_SUGGESTIONS {
        bigserial id PK "Auto-incrementing ID"
        varchar(64) incident_id FK "References incidents(id)"
        varchar(64) suggested_category "Predicted category"
        varchar(16) suggested_priority "Predicted priority"
        varchar(128) suggested_assignment_group "Predicted group"
        numeric(3_2) confidence_score "Between 0.00 and 1.00"
        varchar(16) source "RULE or AI"
        text reasoning "Human-readable explanation"
        timestamptz created_at "Generation timestamp"
    }

    REVIEWER_FEEDBACK {
        bigserial id PK "Auto-incrementing ID"
        varchar(64) incident_id FK "References incidents(id)"
        bigint suggestion_id FK "References triage_suggestions(id)"
        varchar(16) status "APPROVED, REJECTED, EDITED"
        text rejection_reason "Mandatory if REJECTED"
        varchar(64) final_category "Final assigned category"
        varchar(16) final_priority "Final assigned priority"
        varchar(128) final_assignment_group "Final assigned team"
        varchar(64) reviewed_by "Reviewer username/email"
        timestamptz reviewed_at "Decision timestamp"
    }

    AGENT_RUN_LOGS {
        bigserial id PK "Auto-incrementing ID"
        varchar(64) incident_id FK "References incidents(id)"
        text input_prompt "PII-masked prompt sent to LLM"
        text tools_called "JSON array of invoked tools & params"
        text output_response "Raw or parsed JSON response"
        bigint latency_ms "Execution time in milliseconds"
        varchar(16) status "SUCCESS, TIMEOUT, VALIDATION_ERROR, FAILED"
        text error_message "Stack trace or validation failure details"
        timestamptz created_at "Run timestamp"
    }

    SYNC_JOB_AUDITS {
        bigserial id PK "Auto-incrementing ID"
        varchar(32) job_type "INCIDENT or CHANGE"
        varchar(16) status "SUCCESS, FAILED"
        int records_synced "Count of ingested/updated records"
        text error_details "Error message if failed"
        timestamptz started_at "Job start timestamp"
        timestamptz ended_at "Job completion timestamp"
    }
```

---

## 2. Table Specifications & Index Justifications

### 2.1 `incidents`
- **Primary Key:** `id` (`VARCHAR(64)` matching ServiceNow `sys_id`).
- **Unique Constraint:** `number` (`VARCHAR(32)` e.g., `INC0010045`).
- **Indexes:**
  - `idx_incidents_updated_at ON incidents(sys_updated_at)`: Critical for incremental sync queries (`WHERE sys_updated_at > :watermark ORDER BY sys_updated_at ASC`).
  - `idx_incidents_priority ON incidents(priority)`: Enables instantaneous filtering of critical P1/P2 tickets.
  - `idx_incidents_state ON incidents(state)`: Accelerates filtering for open triage queues.
  - `idx_incidents_state_prio ON incidents(state, priority)`: Composite B-tree index optimizing the primary reviewer dashboard query (`WHERE state = 'New' AND priority = 'P1'`) to meet the **NFR-Performance SLA of < 2 seconds for 10,000+ records**.

### 2.2 `change_requests`
- **Primary Key:** `id` (`VARCHAR(64)` matching ServiceNow `sys_id`).
- **Unique Constraint:** `number` (`VARCHAR(32)` e.g., `CHG0030102`).
- **Indexes:**
  - `idx_changes_updated_at ON change_requests(sys_updated_at)`: Used for incremental watermark ingestion.

### 2.3 `triage_suggestions`
- **Primary Key:** `id` (`BIGSERIAL`).
- **Foreign Key:** `incident_id` referencing `incidents(id)` with `ON DELETE CASCADE`.
- **Constraint:** `source IN ('RULE', 'AI')`.
- **Indexes:**
  - `idx_suggestions_incident_id ON triage_suggestions(incident_id)`: Speeds up fetching suggestions when loading incident details.
  - `idx_suggestions_created_at ON triage_suggestions(created_at)`: Optimizes triage accuracy trend queries.

### 2.4 `reviewer_feedback`
- **Primary Key:** `id` (`BIGSERIAL`).
- **Foreign Key:** `incident_id` referencing `incidents(id)` with `ON DELETE CASCADE`.
- **Foreign Key:** `suggestion_id` referencing `triage_suggestions(id)` with `ON DELETE SET NULL`.
- **Constraint:** `status IN ('APPROVED', 'REJECTED', 'EDITED')`.
- **Check Constraint:** `(status <> 'REJECTED' OR (rejection_reason IS NOT NULL AND length(trim(rejection_reason)) > 0))`.
- **Indexes:**
  - `idx_feedback_status ON reviewer_feedback(status)`: Enables rapid aggregation for accuracy metrics.
  - `idx_feedback_reviewed_at ON reviewer_feedback(reviewed_at)`: Enables time-series accuracy reporting.

### 2.5 `agent_run_logs`
- **Primary Key:** `id` (`BIGSERIAL`).
- **Foreign Key:** `incident_id` referencing `incidents(id)` with `ON DELETE SET NULL`.
- **Constraint:** `status IN ('SUCCESS', 'TIMEOUT', 'VALIDATION_ERROR', 'FAILED')`.
- **Indexes:**
  - `idx_agent_logs_status ON agent_run_logs(status)`: Rapid telemetry on LLM error rates and fallback frequencies.
  - `idx_agent_logs_created_at ON agent_run_logs(created_at)`: Audit timeline inspection.

### 2.6 `sync_job_audits`
- **Primary Key:** `id` (`BIGSERIAL`).
- **Constraint:** `status IN ('SUCCESS', 'FAILED')`.
- **Indexes:**
  - `idx_sync_audits_job_started ON sync_job_audits(job_type, started_at DESC)`: Fast watermark retrieval and health dashboard queries.
