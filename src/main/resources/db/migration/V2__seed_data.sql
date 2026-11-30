-- =============================================================================
-- Migration V2: Seed Data for Auto-Triage Hub
-- Provides realistic historical incidents, change requests, suggestions, and feedback
-- =============================================================================

-- Seed Historical Incidents (Past resolved tickets for similarity & training history)
INSERT INTO incidents (id, number, short_description, description, priority, category, assignment_group, state, sys_created_at, sys_updated_at, synced_at)
VALUES
('inc_sys_101', 'INC0009101', 'PostgreSQL max_connections reached in production checkout', 'Checkout service experienced connection pool exhaustion. Scaled max_connections to 400 and tuned HikariCP.', 'P1', 'Database', 'DBA Support', 'Resolved', '2026-10-10 08:00:00+00', '2026-10-10 09:30:00+00', CURRENT_TIMESTAMP),
('inc_sys_102', 'INC0009102', 'PostgreSQL connection timeout during monthly billing job', 'Billing batch job spawned 100 concurrent workers exhausting pool on host 10.0.1.20.', 'P2', 'Database', 'DBA Support', 'Resolved', '2026-10-14 14:10:00+00', '2026-10-14 15:45:00+00', CURRENT_TIMESTAMP),
('inc_sys_103', 'INC0009103', 'Slow query on orders table causing DB CPU spike', 'Missing index on orders(created_at, customer_id). High CPU utilization on primary DB replica.', 'P2', 'Database', 'DBA Support', 'Resolved', '2026-10-20 11:20:00+00', '2026-10-20 12:15:00+00', CURRENT_TIMESTAMP),
('inc_sys_104', 'INC0009104', 'Core router BGP flapping in US-East datacenter', 'Intermittent packet loss and routing table reconvergence caused by faulty optical transceiver.', 'P1', 'Network', 'Network Operations', 'Resolved', '2026-10-25 04:00:00+00', '2026-10-25 05:10:00+00', CURRENT_TIMESTAMP),
('inc_sys_105', 'INC0009105', 'VPN gateway latency spike for remote employees', 'Client connections overloaded primary ASA firewall. Shifted remote pool to secondary gateway.', 'P2', 'Network', 'Network Operations', 'Resolved', '2026-10-28 09:05:00+00', '2026-10-28 10:15:00+00', CURRENT_TIMESTAMP),
('inc_sys_106', 'INC0009106', 'VPC peering packet drop between app and cache subnets', 'Security group rule change dropped UDP and TCP traffic on port 6379.', 'P2', 'Network', 'Network Operations', 'Resolved', '2026-11-02 16:30:00+00', '2026-11-02 17:00:00+00', CURRENT_TIMESTAMP),
('inc_sys_107', 'INC0009107', 'Payment microservice NullPointerException in stripe webhook', 'Null payload handling failed when customer billing address was empty. Patch v2.4.1 deployed.', 'P2', 'Software', 'Core Backend', 'Resolved', '2026-11-05 13:00:00+00', '2026-11-05 14:20:00+00', CURRENT_TIMESTAMP),
('inc_sys_108', 'INC0009108', 'Frontend SPA chunk load error after deployment', 'CloudFront CDN cache holding stale index.html pointing to expired Webpack chunk hashes.', 'P3', 'Software', 'Frontend Engineering', 'Resolved', '2026-11-08 10:00:00+00', '2026-11-08 10:30:00+00', CURRENT_TIMESTAMP),
('inc_sys_109', 'INC0009109', 'Memory leak in notification microservice', 'Heap space exhausted due to unbounded concurrent hashmap retention.', 'P2', 'Software', 'Core Backend', 'Resolved', '2026-11-12 18:00:00+00', '2026-11-12 19:15:00+00', CURRENT_TIMESTAMP),
('inc_sys_110', 'INC0009110', 'Primary server rack power supply failure in DC-West', 'PDU circuit breaker tripped; redundant power supply maintained server uptime.', 'P2', 'Hardware', 'Hardware Infrastructure', 'Resolved', '2026-11-15 02:00:00+00', '2026-11-15 03:00:00+00', CURRENT_TIMESTAMP),
-- Active Incidents Awaiting Triage Review
('inc_sys_201', 'INC0010001', 'Critical: Production Database connection pool exhausted', 'User john.doe@company.com reports checkout service throwing DB connection timeouts. Host 192.168.1.45 unreachable.', 'P1', 'Database', 'DBA Support', 'New', '2026-11-30 08:30:00+00', '2026-11-30 08:35:00+00', CURRENT_TIMESTAMP),
('inc_sys_202', 'INC0010002', 'Intermittent network latency and packet drops on gateway router', 'Network monitoring ping loss exceeding 35% between prod VPC and corporate WAN.', 'P2', 'Network', 'Network Operations', 'New', '2026-11-30 08:45:00+00', '2026-11-30 08:50:00+00', CURRENT_TIMESTAMP),
('inc_sys_203', 'INC0010003', 'Unhandled exception in auth login API', 'Employee EMP88421 reported 500 internal server error when logging into employee dashboard.', 'P3', 'Software', 'Core Backend', 'In Progress', '2026-11-30 09:00:00+00', '2026-11-30 09:05:00+00', CURRENT_TIMESTAMP),
('inc_sys_204', 'INC0010004', 'Laptop docking station dual monitor flicker', 'User reported Dell WD19 docking station display flickers when connecting HDMI.', 'P4', 'Hardware', 'Hardware Infrastructure', 'New', '2026-11-30 09:15:00+00', '2026-11-30 09:18:00+00', CURRENT_TIMESTAMP);

-- Seed Change Requests (FR-5)
INSERT INTO change_requests (id, number, short_description, description, type, risk, state, start_date, end_date, sys_updated_at, synced_at)
VALUES
('chg_sys_001', 'CHG0020001', 'Upgrade PostgreSQL production cluster to 16.2', 'Upgrade Aurora PostgreSQL engine from 15.4 to 16.2 with automated failover test.', 'Normal', 'High', 'Scheduled', '2026-12-05 01:00:00+00', '2026-12-05 04:00:00+00', '2026-11-28 10:00:00+00', CURRENT_TIMESTAMP),
('chg_sys_002', 'CHG0020002', 'Border Router BGP Firmware Patch', 'Install security patch CVE-2026-4401 on core edge routers in US-East.', 'Emergency', 'Moderate', 'Authorize', '2026-12-01 02:00:00+00', '2026-12-01 03:00:00+00', '2026-11-29 14:00:00+00', CURRENT_TIMESTAMP),
('chg_sys_003', 'CHG0020003', 'Deploy Payment Gateway Microservice v2.5.0', 'Add Apple Pay and Klarna direct checkout integration.', 'Standard', 'Low', 'Draft', '2026-12-08 05:00:00+00', '2026-12-08 06:00:00+00', '2026-11-30 07:00:00+00', CURRENT_TIMESTAMP);

-- Seed Triage Suggestions for active and past incidents
INSERT INTO triage_suggestions (incident_id, suggested_category, suggested_priority, suggested_assignment_group, confidence_score, source, reasoning, created_at)
VALUES
('inc_sys_201', 'Database', 'P1', 'DBA Support', 0.88, 'RULE', 'Matches keywords "Database", "connection pool", and "exhausted". Production scope warrants P1.', '2026-11-30 08:35:05+00'),
('inc_sys_201', 'Database', 'P1', 'DBA Support', 0.96, 'AI', 'Correlates strongly with INC0009101 (connection pool exhaustion). Recommended immediate dispatch to DBA Support with P1 priority.', '2026-11-30 08:35:08+00'),
('inc_sys_202', 'Network', 'P2', 'Network Operations', 0.82, 'RULE', 'Identified network terms: "packet drops", "router", "gateway". High impact warrants P2.', '2026-11-30 08:50:02+00'),
('inc_sys_202', 'Network', 'P2', 'Network Operations', 0.91, 'AI', 'Matches past ticket INC0009104. Suggests checking WAN router metrics and optical transceivers.', '2026-11-30 08:50:05+00'),
('inc_sys_203', 'Software', 'P3', 'Core Backend', 0.78, 'RULE', 'Keywords "auth", "login API", "Unhandled exception" map to Software category.', '2026-11-30 09:05:02+00'),
('inc_sys_204', 'Hardware', 'P4', 'Hardware Infrastructure', 0.85, 'RULE', 'Desktop peripheral issue ("docking station", "monitor"). Standard low priority P4.', '2026-11-30 09:18:03+00');

-- Seed Historical Feedback for Accuracy Metrics (FR-12, Section 4.5)
INSERT INTO reviewer_feedback (incident_id, suggestion_id, status, rejection_reason, final_category, final_priority, final_assignment_group, reviewed_by, reviewed_at)
VALUES
('inc_sys_101', 1, 'APPROVED', NULL, 'Database', 'P1', 'DBA Support', 'sarah.senior@company.com', '2026-10-10 08:05:00+00'),
('inc_sys_102', 1, 'APPROVED', NULL, 'Database', 'P2', 'DBA Support', 'alex.lead@company.com', '2026-10-14 14:15:00+00'),
('inc_sys_103', 1, 'EDITED', NULL, 'Database', 'P2', 'DBA Support', 'alex.lead@company.com', '2026-10-20 11:25:00+00'),
('inc_sys_104', 3, 'APPROVED', NULL, 'Network', 'P1', 'Network Operations', 'jason.net@company.com', '2026-10-25 04:05:00+00'),
('inc_sys_105', 3, 'APPROVED', NULL, 'Network', 'P2', 'Network Operations', 'jason.net@company.com', '2026-10-28 09:10:00+00'),
('inc_sys_106', 3, 'REJECTED', 'Initially flagged as Software but verified as VPC peering route table issue.', 'Network', 'P2', 'Network Operations', 'jason.net@company.com', '2026-11-02 16:35:00+00'),
('inc_sys_107', 5, 'APPROVED', NULL, 'Software', 'P2', 'Core Backend', 'emily.dev@company.com', '2026-11-05 13:05:00+00'),
('inc_sys_108', 5, 'APPROVED', NULL, 'Software', 'P3', 'Frontend Engineering', 'dave.ui@company.com', '2026-11-08 10:05:00+00'),
('inc_sys_109', 5, 'APPROVED', NULL, 'Software', 'P2', 'Core Backend', 'emily.dev@company.com', '2026-11-12 18:05:00+00'),
('inc_sys_110', 6, 'APPROVED', NULL, 'Hardware', 'P2', 'Hardware Infrastructure', 'mark.ops@company.com', '2026-11-15 02:05:00+00');

-- Seed Initial Sync Job Audit
INSERT INTO sync_job_audits (job_type, status, records_synced, error_details, started_at, ended_at)
VALUES
('INCIDENT', 'SUCCESS', 14, NULL, '2026-11-30 08:30:00+00', '2026-11-30 08:30:02+00'),
('CHANGE', 'SUCCESS', 3, NULL, '2026-11-30 08:30:02+00', '2026-11-30 08:30:03+00');
