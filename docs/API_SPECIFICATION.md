# REST API Specification (OpenAPI 3.0)

**Service:** Incident & Change Auto-Triage Hub  
**Base URL:** `/api/v1`  
**Contact:** IT Operations & Platform Engineering  
**Version:** 1.0.0

---

## 1. Endpoints Overview

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/api/v1/incidents` | Fetch paginated, filtered list of incidents |
| `GET` | `/api/v1/incidents/{id}` | Fetch single incident detail, suggestions, and top 3 similar past tickets |
| `GET` | `/api/v1/changes` | Fetch paginated list of change requests (read-only) |
| `POST` | `/api/v1/triage/review` | Submit human review decision (Approve / Edit / Reject) with write-back |
| `GET` | `/api/v1/metrics/accuracy` | Fetch triage accuracy KPIs, approval rates, and comparison data |
| `POST` | `/api/v1/sync/trigger` | Admin trigger for manual ServiceNow data synchronization |
| `GET` | `/api/v1/sync/status` | Fetch status of recent sync runs and audit logs |

---

## 2. API Contract Details

### 2.1 `GET /api/v1/incidents`
Retrieve a paginated list of incidents with filtering and keyword search.

#### Query Parameters:
- `page` (integer, default: `0`): Page index.
- `size` (integer, default: `20`): Page size (max: `100`).
- `priority` (string, optional): Filter by `P1`, `P2`, `P3`, `P4`.
- `state` (string, optional): Filter by `New`, `In Progress`, `Resolved`, `Closed`.
- `group` (string, optional): Filter by assignment group.
- `search` (string, optional): Full-text keyword search across short description and description.

#### Response: `200 OK`
```json
{
  "content": [
    {
      "id": "inc_sys_001",
      "number": "INC0010045",
      "shortDescription": "Production PostgreSQL connection pool exhausted",
      "description": "User reported high latency and connection pool timeout on checkout DB",
      "priority": "P1",
      "category": "Database",
      "assignmentGroup": "DBA Support",
      "state": "New",
      "sysCreatedAt": "2026-11-30T09:15:00Z",
      "sysUpdatedAt": "2026-11-30T09:20:00Z",
      "syncedAt": "2026-11-30T09:22:00Z",
      "hasSuggestion": true,
      "triageStatus": "PENDING_REVIEW"
    }
  ],
  "pageNumber": 0,
  "pageSize": 20,
  "totalElements": 1,
  "totalPages": 1,
  "last": true
}
```

---

### 2.2 `GET /api/v1/incidents/{id}`
Fetch incident details alongside Stage A (Rule) & Stage B (AI) suggestions and top 3 similar historical incidents.

#### Response: `200 OK`
```json
{
  "incident": {
    "id": "inc_sys_001",
    "number": "INC0010045",
    "shortDescription": "Production PostgreSQL connection pool exhausted",
    "description": "User john.doe@company.com reported high latency and DB connection timeouts",
    "priority": "P1",
    "category": "Database",
    "assignmentGroup": "DBA Support",
    "state": "New",
    "sysCreatedAt": "2026-11-30T09:15:00Z",
    "sysUpdatedAt": "2026-11-30T09:20:00Z"
  },
  "suggestions": [
    {
      "id": 101,
      "source": "RULE",
      "suggestedCategory": "Database",
      "suggestedPriority": "P1",
      "suggestedAssignmentGroup": "DBA Support",
      "confidenceScore": 0.85,
      "reasoning": "Keyword match on 'PostgreSQL', 'connection pool', and 'Production'",
      "createdAt": "2026-11-30T09:22:05Z"
    },
    {
      "id": 102,
      "source": "AI",
      "suggestedCategory": "Database",
      "suggestedPriority": "P1",
      "suggestedAssignmentGroup": "DBA Support",
      "confidenceScore": 0.94,
      "reasoning": "Matches recurring database saturation pattern; similar to INC0009821. Critical business impact.",
      "createdAt": "2026-11-30T09:22:08Z"
    }
  ],
  "similarIncidents": [
    {
      "id": "inc_sys_past_01",
      "number": "INC0009821",
      "shortDescription": "PostgreSQL max_connections limit reached during batch run",
      "category": "Database",
      "priority": "P1",
      "assignmentGroup": "DBA Support",
      "state": "Resolved",
      "similarityScore": 0.88
    },
    {
      "id": "inc_sys_past_02",
      "number": "INC0008540",
      "shortDescription": "Database connection timeout during flash sale",
      "category": "Database",
      "priority": "P2",
      "assignmentGroup": "DBA Support",
      "state": "Resolved",
      "similarityScore": 0.76
    },
    {
      "id": "inc_sys_past_03",
      "number": "INC0007119",
      "shortDescription": "Connection leak in payment microservice pool",
      "category": "Software",
      "priority": "P2",
      "assignmentGroup": "Core Backend",
      "state": "Resolved",
      "similarityScore": 0.69
    }
  ],
  "reviewFeedback": null
}
```

---

### 2.3 `POST /api/v1/triage/review`
Submit a human review decision (Approve, Edit, or Reject). Rejection requires a mandatory non-empty reason.

#### Request Body:
```json
{
  "incidentId": "inc_sys_001",
  "suggestionId": 102,
  "status": "APPROVED",
  "rejectionReason": null,
  "finalCategory": "Database",
  "finalPriority": "P1",
  "finalAssignmentGroup": "DBA Support",
  "reviewedBy": "lead.engineer@company.com"
}
```

#### Rejection Example (Must include `rejectionReason`):
```json
{
  "incidentId": "inc_sys_001",
  "suggestionId": 102,
  "status": "REJECTED",
  "rejectionReason": "Incorrect routing; this is caused by network VPC peering latency, not the database.",
  "finalCategory": "Network",
  "finalPriority": "P2",
  "finalAssignmentGroup": "Network Operations",
  "reviewedBy": "lead.engineer@company.com"
}
```

#### Response: `200 OK`
```json
{
  "feedbackId": 501,
  "incidentId": "inc_sys_001",
  "status": "APPROVED",
  "writeBackStatus": "SUCCESS",
  "serviceNowWorkNote": "[Auto-Triage Hub] Suggestion approved by lead.engineer@company.com. Category: Database, Priority: P1, Group: DBA Support. Reasoning: Matches recurring database saturation pattern."
}
```

#### Error Response: `400 Bad Request` (When rejecting without reason)
```json
{
  "timestamp": "2026-11-30T10:40:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Rejection reason is mandatory when status is REJECTED."
}
```

---

### 2.4 `GET /api/v1/metrics/accuracy`
Provides aggregate metrics for triage accuracy, human review feedback, and rule vs AI comparison.

#### Response: `200 OK`
```json
{
  "totalReviewed": 128,
  "totalApproved": 106,
  "totalEdited": 14,
  "totalRejected": 8,
  "overallApprovalRate": 0.828,
  "ruleApprovalRate": 0.745,
  "aiApprovalRate": 0.892,
  "categoryBreakdown": [
    {
      "category": "Database",
      "total": 42,
      "approved": 39,
      "approvalRate": 0.928
    },
    {
      "category": "Network",
      "total": 36,
      "approved": 31,
      "approvalRate": 0.861
    },
    {
      "category": "Software",
      "total": 30,
      "approved": 24,
      "approvalRate": 0.800
    },
    {
      "category": "Hardware",
      "total": 20,
      "approved": 12,
      "approvalRate": 0.600
    }
  ],
  "monthlyTrend": [
    { "period": "2026-09", "approvalRate": 0.78 },
    { "period": "2026-10", "approvalRate": 0.82 },
    { "period": "2026-11", "approvalRate": 0.86 }
  ]
}
```

---

### 2.5 `POST /api/v1/sync/trigger`
Forces an immediate out-of-band incremental sync job execution.

#### Response: `200 OK`
```json
{
  "jobType": "INCIDENT",
  "status": "SUCCESS",
  "recordsSynced": 5,
  "durationMs": 420,
  "watermark": "2026-11-30T10:35:00Z"
}
```
