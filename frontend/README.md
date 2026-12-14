# Incident & Change Auto-Triage Hub — Angular Frontend

This is the standalone **Angular 18** Single-Page Application (SPA) dashboard for the Incident & Change Auto-Triage Hub.

---

## 🚀 Features

- **Queue Management**: Paginated table with real-time multi-criteria filtering (Priority P1-P4, State New/In Progress/Resolved, Assignment Group) and debounced search.
- **Triage Review Modal**:
  - Displays ticket short description and full details.
  - Compares **Stage A (Rule-Based Heuristic)** vs **Stage B (LangChain4j AI Agent)** suggestions with confidence score percentages and human-readable reasoning.
  - Lists **Top 3 Similar Past Incidents** with Jaccard similarity percentage match.
  - Human Decision actions:
    - **Approve**: Dispatches write-back work note to ServiceNow Table API.
    - **Edit**: Allows fine-tuning category, priority, and assignment group before write-back.
    - **Reject**: Mandates a non-empty rejection reason (FR-10).
- **Change Requests**: Read-only explorer for change management visibility.
- **Accuracy & Metrics Analytics**: Live KPIs, overall approval rate gauge, AI vs Rule engine comparison, category breakdown with visual meters, and monthly trend tables.
- **Data Sync & Audits**: Manual "Sync Now" trigger with real-time spinner and ServiceNow sync audit log inspection.

---

## 🛠️ Development & Running

### Prerequisites
- Node.js `v18+` or `v20+` (Node 24 works with warnings)
- npm `10+`

### 1. Run Development Server (with Proxy)
```bash
cd frontend
npm install
npm start
```
The application will launch on [http://localhost:4200](http://localhost:4200).  
All `/api/*` calls will be proxied to the Spring Boot backend at `http://localhost:8080`.

### 2. Production Build
```bash
npm run build
```
Compiled production bundles are output to `dist/frontend/browser/` and can be copied to Spring Boot's `backend/src/main/resources/static/` directory to serve both backend and frontend from a single port (`8080`).
