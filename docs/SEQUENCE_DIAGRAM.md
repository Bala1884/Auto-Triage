# End-to-End Sequence Diagrams: Incident & Change Auto-Triage Hub

This document illustrates the message exchanges and control flow across system components and external platforms.

---

## 1. Incremental ServiceNow Ingestion & Idempotent Sync

```mermaid
sequenceDiagram
    autonumber
    participant Sch as DataSyncScheduler
    participant Clt as ServiceNowClient
    participant R4j as Resilience4j Retry
    participant SN as ServiceNow Table API
    participant DB as PostgreSQL DB
    participant Aud as SyncJobAuditRepo

    Sch->>Aud: Query latest watermark (job_type='INCIDENT')
    Aud-->>Sch: Returns last_watermark timestamp
    Sch->>Clt: fetchIncidentsIncremental(last_watermark, pageSize)
    
    loop Paginated Fetch with Exponential Backoff
        Clt->>R4j: Execute HTTP GET /api/now/table/incident?sysparm_query=sys_updated_on>watermark
        alt Normal Response
            R4j->>SN: HTTP GET request
            SN-->>R4j: 200 OK (JSON incident array)
            R4j-->>Clt: Incidents payload
        else ServiceNow 429/5xx Failure
            R4j->>SN: Retry with Exponential Backoff (1s, 2s, 4s...)
            SN-->>R4j: 200 OK (Recovered)
            R4j-->>Clt: Incidents payload
        end
    end

    Sch->>DB: Idempotent Upsert (INSERT ... ON CONFLICT (id) DO UPDATE)
    DB-->>Sch: Upsert completed (records count)
    Sch->>Aud: Insert SYNC_JOB_AUDIT (status='SUCCESS', count, new_watermark)
    Aud-->>Sch: Audit recorded
```

---

## 2. Two-Stage Triage Pipeline (Stage A $\rightarrow$ Stage B with Tool Calling & Fallback)

```mermaid
sequenceDiagram
    autonumber
    participant Orch as TriageOrchestrator
    participant Rule as Stage A: RuleEngine
    participant Mask as DataMaskingService
    participant Agent as Stage B: LangChain4j Agent
    participant Tools as TriageTools
    participant LLM as Language Model (Local/Cloud)
    participant Log as AgentRunLogRepo
    participant Sugg as TriageSuggestionRepo

    Orch->>Rule: evaluate(incident)
    Rule-->>Orch: Return Stage A Suggestion (Category, Prio, Group, Conf: 0.70)
    
    Orch->>Mask: maskSensitivePii(incident.description)
    Mask-->>Orch: Masked text (emails, IPs, phones, IDs redacted)
    
    Orch->>Agent: triageIncident(maskedTicket, ruleBaseline)
    Agent->>LLM: Prompt with available tools
    
    opt Tool Execution
        LLM-->>Agent: Call Tool findSimilarIncidents(query)
        Agent->>Tools: findSimilarIncidents(query)
        Tools-->>Agent: Top 3 past incidents
        
        LLM-->>Agent: Call Tool getAssignmentGroupHistory(category)
        Agent->>Tools: getAssignmentGroupHistory(category)
        Tools-->>Agent: Historical team resolution distribution
        
        Agent->>LLM: Tool results payload
    end

    alt Successful LLM Output & Schema Validation
        LLM-->>Agent: JSON recommendation
        Agent->>Agent: Validate schema (allowed categories, priorities, groups)
        Agent-->>Orch: Stage B Suggestion (source='AI', Conf: 0.92)
        Orch->>Log: Save run log (status='SUCCESS', latency, tools_called)
        Orch->>Sugg: Persist AI suggestion
    else Timeout / Schema Error / Model Failure
        Agent--xOrch: Exception (Timeout or Validation Error)
        Orch->>Log: Save run log (status='TIMEOUT' or 'VALIDATION_ERROR', errorMsg)
        Note over Orch: Gracefully fallback to Stage A baseline
        Orch->>Sugg: Persist Stage A Rule suggestion (source='RULE')
    end
```

---

## 3. Human Review Workflow & ServiceNow Work Note Write-Back

```mermaid
sequenceDiagram
    autonumber
    actor Reviewer as Support Reviewer
    participant UI as Review Dashboard (Web)
    participant Ctrl as TriageReviewController
    participant Svc as ReviewService
    participant DB as PostgreSQL
    participant SN as ServiceNowClient
    participant SN_API as ServiceNow Table API

    Reviewer->>UI: Selects incident, reviews suggestions & top 3 similar past tickets
    
    alt Rejection Attempt without Reason
        Reviewer->>UI: Clicks "Reject" with empty reason
        UI-->>Reviewer: Block submission (Validation Error: "Rejection reason is mandatory")
    else Valid Decision (Approve / Edit)
        Reviewer->>UI: Submits decision (Status=APPROVED, Notes)
        UI->>Ctrl: POST /api/v1/triage/review (ReviewDecisionRequest)
        Ctrl->>Svc: processDecision(request)
        Svc->>DB: Save to reviewer_feedback (status, category, priority, reviewer)
        
        opt When Status is APPROVED or EDITED
            Svc->>SN: postWorkNote(sys_id, workNoteContent)
            SN->>SN_API: POST /api/now/table/incident/{sys_id} {"work_notes": "..."}
            SN_API-->>SN: 200 OK (Work note appended)
            SN-->>Svc: Write-back confirmed
        end
        
        Svc-->>Ctrl: ReviewResultDTO (feedbackId, writeBackStatus='SUCCESS')
        Ctrl-->>UI: 200 OK
        UI-->>Reviewer: Display green confirmation toast & update status
    end
```

---

## 4. Notification & Jira Integration Flows

```mermaid
sequenceDiagram
    autonumber
    participant Sync as DataSyncScheduler
    participant Mail as NotificationService
    participant SMTP as SMTP Mail Server (Mailhog)
    participant JiraSvc as JiraIntegrationService
    participant JiraAPI as Jira REST API (/rest/api/2/issue)

    Note over Sync: New incident ingested into database
    
    opt Incident Priority is P1 or P2 (Critical/High)
        Sync->>Mail: sendP1P2Alert(incident)
        Mail->>SMTP: Async SMTP Send (Subject: "[ALERT P1] Database Outage - INC0010045")
        SMTP-->>Mail: 250 Message accepted
    end

    opt Recurring Issue Detection
        Sync->>JiraSvc: evaluateRecurringIncidents(incident)
        JiraSvc->>JiraSvc: Count matching issues within sliding window (e.g. 60m >= 3)
        alt Threshold Breached & No Open Jira Bug Exists
            JiraSvc->>JiraAPI: POST /rest/api/2/issue (Create Bug with summary & incident links)
            JiraAPI-->>JiraSvc: 201 Created (Issue Key: "ITSM-104")
            Note over JiraSvc: Mark incident batch with Jira Key
        end
    end
```
