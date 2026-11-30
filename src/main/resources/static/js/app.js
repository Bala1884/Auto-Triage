// Auto-Triage Hub Frontend Application JavaScript
let currentPage = 0;
const pageSize = 15;
let currentDetailIncident = null;
let currentPrimarySuggestion = null;
let searchDebounceTimer = null;

document.addEventListener('DOMContentLoaded', () => {
    loadIncidents();
    loadAccuracyMetrics();
    loadSyncAudits();
});

// Tab Switching
function switchTab(tabId) {
    document.querySelectorAll('.tab-pane').forEach(el => el.classList.remove('active'));
    document.querySelectorAll('.nav-tab-btn').forEach(el => el.classList.remove('active'));

    const targetTab = document.getElementById(tabId);
    if (targetTab) {
        targetTab.classList.add('active');
    }

    const clickedBtn = Array.from(document.querySelectorAll('.nav-tab-btn')).find(b => b.getAttribute('onclick')?.includes(tabId));
    if (clickedBtn) {
        clickedBtn.classList.add('active');
    }

    if (tabId === 'incidents-tab') loadIncidents();
    if (tabId === 'changes-tab') loadChangeRequests();
    if (tabId === 'metrics-tab') loadAccuracyMetrics();
    if (tabId === 'sync-tab') loadSyncAudits();
}

// -----------------------------------------------------------------------------
// TAB 1: INCIDENTS QUEUE
// -----------------------------------------------------------------------------
function debounceSearch() {
    clearTimeout(searchDebounceTimer);
    searchDebounceTimer = setTimeout(() => {
        currentPage = 0;
        loadIncidents();
    }, 300);
}

async function loadIncidents() {
    const search = document.getElementById('searchInput').value.trim();
    const priority = document.getElementById('priorityFilter').value;
    const state = document.getElementById('stateFilter').value;
    const group = document.getElementById('groupFilter').value;

    const params = new URLSearchParams({
        page: currentPage,
        size: pageSize
    });
    if (search) params.append('search', search);
    if (priority) params.append('priority', priority);
    if (state) params.append('state', state);
    if (group) params.append('group', group);

    const tbody = document.getElementById('incidentsTableBody');
    try {
        const res = await fetch(`/api/v1/incidents?${params.toString()}`);
        if (!res.ok) throw new Error('Failed to fetch incidents');
        const data = await res.json();

        tbody.innerHTML = '';
        if (!data.content || data.content.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: var(--text-muted); padding: 2rem;">No incidents found matching criteria.</td></tr>';
            document.getElementById('paginationInfo').innerText = 'Showing 0 items';
            document.getElementById('prevPageBtn').disabled = true;
            document.getElementById('nextPageBtn').disabled = true;
            return;
        }

        data.content.forEach(inc => {
            const tr = document.createElement('tr');
            
            const prioClass = inc.priority ? `badge-${inc.priority.toLowerCase()}` : 'badge-p3';
            const stateClass = inc.state === 'New' ? 'badge-new' : (inc.state === 'Resolved' ? 'badge-resolved' : 'badge-inprogress');

            let suggestionPill = '<span style="color: var(--text-muted);">None</span>';
            if (inc.hasSuggestion) {
                const confPercent = inc.highestConfidence ? Math.round(inc.highestConfidence * 100) : 85;
                suggestionPill = `<span class="badge badge-ai">🤖 AI (${confPercent}%)</span>`;
            }

            tr.innerHTML = `
                <td style="font-weight: 700; color: var(--accent-blue);">${escapeHtml(inc.number)}</td>
                <td><span class="badge ${prioClass}">${escapeHtml(inc.priority || 'P3')}</span></td>
                <td style="max-width: 380px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(inc.shortDescription)}">
                    ${escapeHtml(inc.shortDescription)}
                </td>
                <td><span style="background: rgba(255,255,255,0.06); padding: 0.2rem 0.5rem; border-radius: 4px;">${escapeHtml(inc.category || 'N/A')}</span></td>
                <td>${escapeHtml(inc.assignmentGroup || 'Unassigned')}</td>
                <td><span class="badge ${stateClass}">${escapeHtml(inc.state)}</span></td>
                <td>${suggestionPill}</td>
                <td>
                    <button class="btn-primary" style="padding: 0.35rem 0.75rem; font-size: 0.8125rem;" onclick="openDetailModal('${inc.id}')">
                        Review & Triage
                    </button>
                </td>
            `;
            tbody.appendChild(tr);
        });

        document.getElementById('paginationInfo').innerText = `Page ${data.pageNumber + 1} of ${data.totalPages || 1} (${data.totalElements} total incidents)`;
        document.getElementById('prevPageBtn').disabled = data.pageNumber <= 0;
        document.getElementById('nextPageBtn').disabled = data.last;

    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: var(--accent-rose); padding: 2rem;">Error loading incidents: ${e.message}</td></tr>`;
    }
}

function changePage(direction) {
    currentPage += direction;
    if (currentPage < 0) currentPage = 0;
    loadIncidents();
}

// -----------------------------------------------------------------------------
// DETAIL & REVIEW MODAL
// -----------------------------------------------------------------------------
async function openDetailModal(incidentId) {
    const modal = document.getElementById('detailModal');
    modal.classList.add('active');

    const suggestionsContainer = document.getElementById('modalSuggestionsContainer');
    const similarTableBody = document.getElementById('modalSimilarTableBody');
    suggestionsContainer.innerHTML = '<div style="color: var(--text-muted); padding: 1rem;">Loading triage suggestions...</div>';
    similarTableBody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--text-muted);">Finding top 3 similar past tickets...</td></tr>';

    try {
        const res = await fetch(`/api/v1/incidents/${incidentId}`);
        if (!res.ok) throw new Error('Could not fetch ticket details');
        const detail = await res.json();
        currentDetailIncident = detail.incident;

        document.getElementById('modalIncidentNumber').innerText = detail.incident.number;
        document.getElementById('modalIncidentTitle').innerText = detail.incident.shortDescription;
        document.getElementById('modalIncidentDescription').innerText = detail.incident.description || 'No extended description provided.';
        
        const prioBadge = document.getElementById('modalIncidentPriority');
        prioBadge.className = `badge badge-${(detail.incident.priority || 'p3').toLowerCase()}`;
        prioBadge.innerText = detail.incident.priority || 'P3';

        const stateBadge = document.getElementById('modalIncidentState');
        stateBadge.className = `badge ${detail.incident.state === 'New' ? 'badge-new' : 'badge-inprogress'}`;
        stateBadge.innerText = detail.incident.state || 'New';

        // Suggestions Rendering
        suggestionsContainer.innerHTML = '';
        currentPrimarySuggestion = null;

        if (detail.suggestions && detail.suggestions.length > 0) {
            // Find AI suggestion or fallback to first
            currentPrimarySuggestion = detail.suggestions.find(s => s.source === 'AI') || detail.suggestions[0];

            detail.suggestions.forEach(sug => {
                const isAi = sug.source === 'AI';
                const card = document.createElement('div');
                card.className = 'suggestion-card';
                card.style.borderColor = isAi ? 'rgba(168, 85, 247, 0.4)' : 'rgba(56, 189, 248, 0.4)';

                const confPercent = Math.round(sug.confidenceScore * 100);
                card.innerHTML = `
                    <div class="suggestion-header">
                        <span class="badge ${isAi ? 'badge-ai' : 'badge-rule'}">
                            ${isAi ? '🤖 Stage B: AI Agent' : '📏 Stage A: Rule Heuristic'}
                        </span>
                        <span style="font-weight: 700; color: ${isAi ? '#c084fc' : '#7dd3fc'}; font-size: 0.875rem;">
                            ${confPercent}% Confidence
                        </span>
                    </div>
                    <div style="display: grid; grid-template-columns: repeat(3, 1fr); gap: 0.75rem; margin-bottom: 0.75rem; background: rgba(0,0,0,0.25); padding: 0.75rem; border-radius: 6px;">
                        <div>
                            <span style="font-size: 0.75rem; color: var(--text-muted); display: block;">Suggested Category</span>
                            <strong style="color: var(--text-primary);">${escapeHtml(sug.suggestedCategory)}</strong>
                        </div>
                        <div>
                            <span style="font-size: 0.75rem; color: var(--text-muted); display: block;">Suggested Priority</span>
                            <strong style="color: var(--text-primary);">${escapeHtml(sug.suggestedPriority)}</strong>
                        </div>
                        <div>
                            <span style="font-size: 0.75rem; color: var(--text-muted); display: block;">Recommended Team</span>
                            <strong style="color: var(--text-primary);">${escapeHtml(sug.suggestedAssignmentGroup)}</strong>
                        </div>
                    </div>
                    <div style="font-size: 0.8125rem; color: var(--text-secondary);">
                        <strong style="color: var(--text-primary);">Reasoning:</strong> ${escapeHtml(sug.reasoning)}
                    </div>
                `;
                suggestionsContainer.appendChild(card);
            });
        } else {
            suggestionsContainer.innerHTML = '<div style="color: var(--text-muted); padding: 1rem;">No triage suggestions generated for this ticket.</div>';
        }

        // Top 3 Similar Historical Incidents (FR-9)
        similarTableBody.innerHTML = '';
        if (detail.similarIncidents && detail.similarIncidents.length > 0) {
            detail.similarIncidents.forEach(sim => {
                const tr = document.createElement('tr');
                const matchPct = Math.round(sim.similarityScore * 100);
                tr.innerHTML = `
                    <td style="color: var(--accent-blue); font-weight: 600;">${escapeHtml(sim.number)}</td>
                    <td style="max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">${escapeHtml(sim.shortDescription)}</td>
                    <td>${escapeHtml(sim.category)}</td>
                    <td>${escapeHtml(sim.assignmentGroup)}</td>
                    <td><span class="badge" style="background: rgba(16, 185, 129, 0.15); color: #34d399;">${matchPct}% Match</span></td>
                `;
                similarTableBody.appendChild(tr);
            });
        } else {
            similarTableBody.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--text-muted);">No similar historical tickets found.</td></tr>';
        }

    } catch (e) {
        showToast('Error loading ticket details: ' + e.message, true);
    }
}

function closeDetailModal() {
    document.getElementById('detailModal').classList.remove('active');
    currentDetailIncident = null;
    currentPrimarySuggestion = null;
}

// -----------------------------------------------------------------------------
// REVIEW DECISIONS & WRITE-BACK (FR-10, FR-11, FR-12)
// -----------------------------------------------------------------------------
async function approveCurrentSuggestion() {
    if (!currentDetailIncident) return;

    const payload = {
        incidentId: currentDetailIncident.id,
        suggestionId: currentPrimarySuggestion ? currentPrimarySuggestion.id : null,
        status: 'APPROVED',
        rejectionReason: null,
        finalCategory: currentPrimarySuggestion ? currentPrimarySuggestion.suggestedCategory : currentDetailIncident.category,
        finalPriority: currentPrimarySuggestion ? currentPrimarySuggestion.suggestedPriority : currentDetailIncident.priority,
        finalAssignmentGroup: currentPrimarySuggestion ? currentPrimarySuggestion.suggestedAssignmentGroup : currentDetailIncident.assignmentGroup,
        reviewedBy: 'lead.support@company.com'
    };

    try {
        const res = await fetch('/api/v1/triage/review', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.text();
            throw new Error(err);
        }

        const data = await res.json();
        showToast(`✓ Suggestion Approved! Posted Work Note to ServiceNow (${data.writeBackStatus})`);
        closeDetailModal();
        loadIncidents();
        loadAccuracyMetrics();
    } catch (e) {
        showToast('Approval failed: ' + e.message, true);
    }
}

// Reject Modal
function openRejectModal() {
    document.getElementById('rejectionReasonInput').value = '';
    document.getElementById('rejectModal').classList.add('active');
}

function closeRejectModal() {
    document.getElementById('rejectModal').classList.remove('active');
}

async function confirmRejection() {
    const reason = document.getElementById('rejectionReasonInput').value.trim();
    if (!reason) {
        alert('Validation Error: Rejection reason is mandatory when status is REJECTED.');
        return;
    }

    const payload = {
        incidentId: currentDetailIncident.id,
        suggestionId: currentPrimarySuggestion ? currentPrimarySuggestion.id : null,
        status: 'REJECTED',
        rejectionReason: reason,
        finalCategory: currentDetailIncident.category || 'Software',
        finalPriority: currentDetailIncident.priority || 'P3',
        finalAssignmentGroup: currentDetailIncident.assignmentGroup || 'Core Backend',
        reviewedBy: 'lead.support@company.com'
    };

    try {
        const res = await fetch('/api/v1/triage/review', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.text();
            throw new Error(err);
        }

        showToast('✓ Suggestion Rejected & Feedback Recorded.');
        closeRejectModal();
        closeDetailModal();
        loadIncidents();
        loadAccuracyMetrics();
    } catch (e) {
        showToast('Rejection failed: ' + e.message, true);
    }
}

// Edit Modal
function openEditModal() {
    if (currentPrimarySuggestion) {
        document.getElementById('editCategorySelect').value = currentPrimarySuggestion.suggestedCategory;
        document.getElementById('editPrioritySelect').value = currentPrimarySuggestion.suggestedPriority;
        document.getElementById('editGroupSelect').value = currentPrimarySuggestion.suggestedAssignmentGroup;
    }
    document.getElementById('editModal').classList.add('active');
}

function closeEditModal() {
    document.getElementById('editModal').classList.remove('active');
}

async function confirmEditDecision() {
    const cat = document.getElementById('editCategorySelect').value;
    const prio = document.getElementById('editPrioritySelect').value;
    const grp = document.getElementById('editGroupSelect').value;

    const payload = {
        incidentId: currentDetailIncident.id,
        suggestionId: currentPrimarySuggestion ? currentPrimarySuggestion.id : null,
        status: 'EDITED',
        rejectionReason: null,
        finalCategory: cat,
        finalPriority: prio,
        finalAssignmentGroup: grp,
        reviewedBy: 'lead.support@company.com'
    };

    try {
        const res = await fetch('/api/v1/triage/review', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        if (!res.ok) {
            const err = await res.text();
            throw new Error(err);
        }

        const data = await res.json();
        showToast(`✓ Edited Decision Saved! Work note write-back: ${data.writeBackStatus}`);
        closeEditModal();
        closeDetailModal();
        loadIncidents();
        loadAccuracyMetrics();
    } catch (e) {
        showToast('Edit save failed: ' + e.message, true);
    }
}

// -----------------------------------------------------------------------------
// TAB 2: CHANGE REQUESTS (FR-5)
// -----------------------------------------------------------------------------
function debounceChangeSearch() {
    clearTimeout(searchDebounceTimer);
    searchDebounceTimer = setTimeout(loadChangeRequests, 300);
}

async function loadChangeRequests() {
    const search = document.getElementById('changeSearchInput')?.value.trim();
    const type = document.getElementById('changeTypeFilter')?.value;

    const params = new URLSearchParams({ page: 0, size: 50 });
    if (search) params.append('search', search);
    if (type) params.append('type', type);

    const tbody = document.getElementById('changesTableBody');
    try {
        const res = await fetch(`/api/v1/changes?${params.toString()}`);
        if (!res.ok) throw new Error('Failed to load changes');
        const data = await res.json();

        tbody.innerHTML = '';
        if (!data.content || data.content.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: var(--text-muted); padding: 2rem;">No change requests found.</td></tr>';
            return;
        }

        data.content.forEach(chg => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td style="color: var(--accent-blue); font-weight: 700;">${escapeHtml(chg.number)}</td>
                <td><span class="badge" style="background: rgba(99, 102, 241, 0.15); color: #818cf8;">${escapeHtml(chg.type)}</span></td>
                <td><span class="badge ${chg.risk === 'High' ? 'badge-p1' : (chg.risk === 'Moderate' ? 'badge-p2' : 'badge-p3')}">${escapeHtml(chg.risk)}</span></td>
                <td>${escapeHtml(chg.shortDescription)}</td>
                <td><span class="badge badge-new">${escapeHtml(chg.state)}</span></td>
                <td style="color: var(--text-secondary);">${chg.startDate ? chg.startDate.substring(0, 16).replace('T', ' ') : 'N/A'}</td>
                <td style="color: var(--text-secondary);">${chg.endDate ? chg.endDate.substring(0, 16).replace('T', ' ') : 'N/A'}</td>
            `;
            tbody.appendChild(tr);
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--accent-rose); padding: 2rem;">Error: ${e.message}</td></tr>`;
    }
}

// -----------------------------------------------------------------------------
// TAB 3: ACCURACY & METRICS (Section 4.5)
// -----------------------------------------------------------------------------
async function loadAccuracyMetrics() {
    try {
        const res = await fetch('/api/v1/metrics/accuracy');
        if (!res.ok) throw new Error('Failed to fetch accuracy metrics');
        const metrics = await res.json();

        const overallPct = Math.round(metrics.overallApprovalRate * 100);
        const aiPct = Math.round(metrics.aiApprovalRate * 100);
        const rulePct = Math.round(metrics.ruleApprovalRate * 100);

        document.getElementById('kpiApprovalRate').innerText = `${overallPct}%`;
        document.getElementById('kpiReviewedCount').innerText = `Based on ${metrics.totalReviewed} human reviews`;

        document.getElementById('kpiAiAccuracy').innerText = `${aiPct}%`;
        document.getElementById('kpiRuleAccuracy').innerText = `${rulePct}%`;

        document.getElementById('kpiApprovedCount').innerText = `${metrics.totalApproved} Appr`;
        document.getElementById('kpiEditedCount').innerText = `${metrics.totalEdited} Edit`;
        document.getElementById('kpiRejectedCount').innerText = `${metrics.totalRejected} Rej`;

        // Category breakdown table
        const catBody = document.getElementById('categoryMetricsBody');
        catBody.innerHTML = '';
        if (metrics.categoryBreakdown && metrics.categoryBreakdown.length > 0) {
            metrics.categoryBreakdown.forEach(cat => {
                const tr = document.createElement('tr');
                const ratePct = Math.round(cat.approvalRate * 100);
                tr.innerHTML = `
                    <td style="font-weight: 600;">${escapeHtml(cat.category)}</td>
                    <td>${cat.total}</td>
                    <td style="color: var(--accent-emerald);">${cat.approved}</td>
                    <td>
                        <div style="display: flex; align-items: center; gap: 0.5rem;">
                            <div style="flex: 1; height: 6px; background: rgba(255,255,255,0.1); border-radius: 3px; overflow: hidden;">
                                <div style="width: ${ratePct}%; height: 100%; background: var(--accent-emerald);"></div>
                            </div>
                            <span style="font-weight: 700; font-size: 0.75rem;">${ratePct}%</span>
                        </div>
                    </td>
                `;
                catBody.appendChild(tr);
            });
        }

        // Monthly trends table
        const trendBody = document.getElementById('trendMetricsBody');
        trendBody.innerHTML = '';
        if (metrics.monthlyTrend && metrics.monthlyTrend.length > 0) {
            metrics.monthlyTrend.forEach(t => {
                const tr = document.createElement('tr');
                const ratePct = Math.round(t.approvalRate * 100);
                tr.innerHTML = `
                    <td style="color: var(--accent-blue); font-weight: 600;">${escapeHtml(t.period)}</td>
                    <td>${t.total}</td>
                    <td><strong style="color: var(--accent-emerald);">${ratePct}%</strong></td>
                `;
                trendBody.appendChild(tr);
            });
        }
    } catch (e) {
        console.error('Metrics fetch error:', e);
    }
}

// -----------------------------------------------------------------------------
// TAB 4: DATA SYNC & AUDITS (FR-1, FR-4)
// -----------------------------------------------------------------------------
async function triggerManualSync() {
    showToast('Starting incremental ServiceNow data sync...');
    try {
        const res = await fetch('/api/v1/sync/trigger', { method: 'POST' });
        if (!res.ok) throw new Error('Sync failed');
        const data = await res.json();

        showToast(`✓ Sync Finished! Processed ${data.recordsSynced} records in ${data.durationMs}ms`);
        loadIncidents();
        loadSyncAudits();
        loadAccuracyMetrics();
    } catch (e) {
        showToast('Sync trigger failed: ' + e.message, true);
    }
}

async function loadSyncAudits() {
    const tbody = document.getElementById('syncAuditsTableBody');
    try {
        const res = await fetch('/api/v1/sync/status');
        if (!res.ok) throw new Error('Failed to load audits');
        const audits = await res.json();

        tbody.innerHTML = '';
        if (audits.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: var(--text-muted); padding: 2rem;">No sync audits recorded.</td></tr>';
            return;
        }

        audits.forEach(aud => {
            const tr = document.createElement('tr');
            const isSuccess = aud.status === 'SUCCESS';
            tr.innerHTML = `
                <td style="font-weight: 600;">${escapeHtml(aud.jobType)}</td>
                <td><span class="badge ${isSuccess ? 'badge-resolved' : 'badge-p1'}">${escapeHtml(aud.status)}</span></td>
                <td style="font-weight: 700;">${aud.recordsSynced}</td>
                <td style="color: var(--text-secondary); font-size: 0.8125rem;">${aud.startedAt ? aud.startedAt.substring(0, 19).replace('T', ' ') : 'N/A'}</td>
                <td style="color: var(--text-secondary); font-size: 0.8125rem;">${aud.endedAt ? aud.endedAt.substring(0, 19).replace('T', ' ') : 'N/A'}</td>
                <td style="color: var(--text-muted); font-size: 0.8125rem;">${escapeHtml(aud.errorDetails || 'None')}</td>
            `;
            tbody.appendChild(tr);
        });
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--accent-rose); padding: 2rem;">Error: ${e.message}</td></tr>`;
    }
}

// Utility Toast & Escape
function showToast(message, isError = false) {
    const toast = document.getElementById('toast');
    const msg = document.getElementById('toastMessage');
    msg.innerText = message;
    toast.style.borderColor = isError ? 'var(--accent-rose)' : 'var(--accent-emerald)';
    toast.style.display = 'block';
    setTimeout(() => {
        toast.style.display = 'none';
    }, 4000);
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}
