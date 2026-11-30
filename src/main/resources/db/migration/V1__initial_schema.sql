-- =============================================================================
-- Migration V1: Initial Schema for Incident & Change Auto-Triage Hub
-- PostgreSQL 15+ & H2 Compatible SQL
-- =============================================================================

CREATE TABLE incidents (
    id VARCHAR(64) PRIMARY KEY, -- ServiceNow sys_id
    number VARCHAR(32) UNIQUE NOT NULL,
    short_description TEXT NOT NULL,
    description TEXT,
    priority VARCHAR(16) NOT NULL,
    category VARCHAR(64),
    assignment_group VARCHAR(128),
    state VARCHAR(32) NOT NULL,
    sys_created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    sys_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    synced_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_incidents_updated_at ON incidents(sys_updated_at);
CREATE INDEX idx_incidents_priority ON incidents(priority);
CREATE INDEX idx_incidents_state ON incidents(state);
CREATE INDEX idx_incidents_state_prio ON incidents(state, priority);

CREATE TABLE change_requests (
    id VARCHAR(64) PRIMARY KEY, -- ServiceNow sys_id
    number VARCHAR(32) UNIQUE NOT NULL,
    short_description TEXT NOT NULL,
    description TEXT,
    type VARCHAR(32),
    risk VARCHAR(32),
    state VARCHAR(32) NOT NULL,
    start_date TIMESTAMP WITH TIME ZONE,
    end_date TIMESTAMP WITH TIME ZONE,
    sys_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    synced_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_changes_updated_at ON change_requests(sys_updated_at);

CREATE TABLE triage_suggestions (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    suggested_category VARCHAR(64) NOT NULL,
    suggested_priority VARCHAR(16) NOT NULL,
    suggested_assignment_group VARCHAR(128) NOT NULL,
    confidence_score NUMERIC(3, 2) NOT NULL,
    source VARCHAR(16) NOT NULL CHECK (source IN ('RULE', 'AI')),
    reasoning TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_suggestions_incident_id ON triage_suggestions(incident_id);
CREATE INDEX idx_suggestions_created_at ON triage_suggestions(created_at);

CREATE TABLE reviewer_feedback (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    suggestion_id BIGINT REFERENCES triage_suggestions(id) ON DELETE SET NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('APPROVED', 'REJECTED', 'EDITED')),
    rejection_reason TEXT,
    final_category VARCHAR(64) NOT NULL,
    final_priority VARCHAR(16) NOT NULL,
    final_assignment_group VARCHAR(128) NOT NULL,
    reviewed_by VARCHAR(64) NOT NULL,
    reviewed_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_feedback_status ON reviewer_feedback(status);
CREATE INDEX idx_feedback_reviewed_at ON reviewer_feedback(reviewed_at);

CREATE TABLE agent_run_logs (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) REFERENCES incidents(id) ON DELETE SET NULL,
    input_prompt TEXT NOT NULL,
    tools_called TEXT, -- JSON array of tools and arguments
    output_response TEXT,
    latency_ms BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('SUCCESS', 'TIMEOUT', 'VALIDATION_ERROR', 'FAILED')),
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_agent_logs_status ON agent_run_logs(status);
CREATE INDEX idx_agent_logs_created_at ON agent_run_logs(created_at);

CREATE TABLE sync_job_audits (
    id BIGSERIAL PRIMARY KEY,
    job_type VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    records_synced INT DEFAULT 0,
    error_details TEXT,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_sync_audits_job_started ON sync_job_audits(job_type, started_at DESC);
