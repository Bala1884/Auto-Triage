import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { TriageApiService } from './services/triage-api.service';
import {
  Incident,
  IncidentDetail,
  TriageSuggestion,
  ChangeRequest,
  AccuracyMetrics,
  SyncJobAudit,
  ReviewDecisionRequest
} from './models/incident.model';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css'
})
export class AppComponent implements OnInit {
  title = 'Incident & Change Auto-Triage Hub';

  activeTab: 'incidents' | 'changes' | 'metrics' | 'sync' = 'incidents';

  // Incidents Queue State
  incidents: Incident[] = [];
  currentPage = 0;
  pageSize = 15;
  totalPages = 1;
  totalElements = 0;
  isIncidentsLoading = false;

  searchQuery = '';
  priorityFilter = '';
  stateFilter = '';
  groupFilter = '';
  private searchTimer: any;

  // Detail Modal State
  selectedDetail: IncidentDetail | null = null;
  primarySuggestion: TriageSuggestion | null = null;
  showDetailModal = false;

  // Reject Modal State
  showRejectModal = false;
  rejectionReason = '';

  // Edit Modal State
  showEditModal = false;
  editCategory = 'Database';
  editPriority = 'P1';
  editGroup = 'DBA Support';

  // Changes Tab State
  changes: ChangeRequest[] = [];
  changeTypeFilter = '';
  changeSearchQuery = '';
  isChangesLoading = false;

  // Metrics Tab State
  metrics: AccuracyMetrics | null = null;
  isMetricsLoading = false;

  // Sync Tab State
  audits: SyncJobAudit[] = [];
  isSyncing = false;

  // Toast Notification
  toastMessage = '';
  toastIsError = false;
  showToastBox = false;
  private toastTimer: any;

  constructor(private apiService: TriageApiService) {}

  ngOnInit(): void {
    this.loadIncidents();
    this.loadMetrics();
    this.loadSyncAudits();
  }

  switchTab(tab: 'incidents' | 'changes' | 'metrics' | 'sync'): void {
    this.activeTab = tab;
    if (tab === 'incidents') this.loadIncidents();
    if (tab === 'changes') this.loadChanges();
    if (tab === 'metrics') this.loadMetrics();
    if (tab === 'sync') this.loadSyncAudits();
  }

  // ---------------------------------------------------------------------------
  // Incidents Logic
  // ---------------------------------------------------------------------------
  onSearchInput(): void {
    clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => {
      this.currentPage = 0;
      this.loadIncidents();
    }, 300);
  }

  loadIncidents(): void {
    this.isIncidentsLoading = true;
    this.apiService.getIncidents(
      this.currentPage,
      this.pageSize,
      this.priorityFilter || undefined,
      this.stateFilter || undefined,
      this.groupFilter || undefined,
      this.searchQuery || undefined
    ).subscribe({
      next: (page) => {
        this.incidents = page.content;
        this.totalPages = page.totalPages;
        this.totalElements = page.totalElements;
        this.isIncidentsLoading = false;
      },
      error: (err) => {
        this.showToast('Failed to load incidents: ' + err.message, true);
        this.isIncidentsLoading = false;
      }
    });
  }

  changePage(dir: number): void {
    this.currentPage += dir;
    if (this.currentPage < 0) this.currentPage = 0;
    this.loadIncidents();
  }

  // ---------------------------------------------------------------------------
  // Detail Modal & Review Actions
  // ---------------------------------------------------------------------------
  openDetail(incidentId: string): void {
    this.selectedDetail = null;
    this.primarySuggestion = null;
    this.showDetailModal = true;

    this.apiService.getIncidentDetail(incidentId).subscribe({
      next: (detail) => {
        this.selectedDetail = detail;
        if (detail.suggestions && detail.suggestions.length > 0) {
          this.primarySuggestion = detail.suggestions.find(s => s.source === 'AI') || detail.suggestions[0];
          this.editCategory = this.primarySuggestion.suggestedCategory;
          this.editPriority = this.primarySuggestion.suggestedPriority;
          this.editGroup = this.primarySuggestion.suggestedAssignmentGroup;
        }
      },
      error: (err) => {
        this.showToast('Could not load ticket detail: ' + err.message, true);
        this.closeDetail();
      }
    });
  }

  closeDetail(): void {
    this.showDetailModal = false;
    this.selectedDetail = null;
    this.primarySuggestion = null;
  }

  approveSuggestion(): void {
    if (!this.selectedDetail) return;

    const request: ReviewDecisionRequest = {
      incidentId: this.selectedDetail.incident.id,
      suggestionId: this.primarySuggestion?.id,
      status: 'APPROVED',
      rejectionReason: undefined,
      finalCategory: this.primarySuggestion?.suggestedCategory || this.selectedDetail.incident.category,
      finalPriority: this.primarySuggestion?.suggestedPriority || this.selectedDetail.incident.priority,
      finalAssignmentGroup: this.primarySuggestion?.suggestedAssignmentGroup || this.selectedDetail.incident.assignmentGroup,
      reviewedBy: 'lead.reviewer@company.com'
    };

    this.apiService.submitReview(request).subscribe({
      next: (res) => {
        this.showToast(`✓ Suggestion Approved! ServiceNow Work Note Write-Back: ${res.writeBackStatus}`);
        this.closeDetail();
        this.loadIncidents();
        this.loadMetrics();
      },
      error: (err) => {
        this.showToast('Approval failed: ' + (err.error?.message || err.message), true);
      }
    });
  }

  // Reject Modal
  openReject(): void {
    this.rejectionReason = '';
    this.showRejectModal = true;
  }

  closeReject(): void {
    this.showRejectModal = false;
    this.rejectionReason = '';
  }

  confirmReject(): void {
    if (!this.rejectionReason.trim()) {
      alert('Validation Error: Rejection reason is mandatory when status is REJECTED.');
      return;
    }
    if (!this.selectedDetail) return;

    const request: ReviewDecisionRequest = {
      incidentId: this.selectedDetail.incident.id,
      suggestionId: this.primarySuggestion?.id,
      status: 'REJECTED',
      rejectionReason: this.rejectionReason.trim(),
      finalCategory: this.selectedDetail.incident.category || 'Software',
      finalPriority: this.selectedDetail.incident.priority || 'P3',
      finalAssignmentGroup: this.selectedDetail.incident.assignmentGroup || 'Core Backend',
      reviewedBy: 'lead.reviewer@company.com'
    };

    this.apiService.submitReview(request).subscribe({
      next: () => {
        this.showToast('✓ Suggestion Rejected & Human Feedback Saved.');
        this.closeReject();
        this.closeDetail();
        this.loadIncidents();
        this.loadMetrics();
      },
      error: (err) => {
        this.showToast('Rejection failed: ' + (err.error?.message || err.message), true);
      }
    });
  }

  // Edit Modal
  openEdit(): void {
    this.showEditModal = true;
  }

  closeEdit(): void {
    this.showEditModal = false;
  }

  confirmEdit(): void {
    if (!this.selectedDetail) return;

    const request: ReviewDecisionRequest = {
      incidentId: this.selectedDetail.incident.id,
      suggestionId: this.primarySuggestion?.id,
      status: 'EDITED',
      rejectionReason: undefined,
      finalCategory: this.editCategory,
      finalPriority: this.editPriority,
      finalAssignmentGroup: this.editGroup,
      reviewedBy: 'lead.reviewer@company.com'
    };

    this.apiService.submitReview(request).subscribe({
      next: (res) => {
        this.showToast(`✓ Edited Decision Saved! Work note write-back: ${res.writeBackStatus}`);
        this.closeEdit();
        this.closeDetail();
        this.loadIncidents();
        this.loadMetrics();
      },
      error: (err) => {
        this.showToast('Edit save failed: ' + (err.error?.message || err.message), true);
      }
    });
  }

  // ---------------------------------------------------------------------------
  // Change Requests
  // ---------------------------------------------------------------------------
  loadChanges(): void {
    this.isChangesLoading = true;
    this.apiService.getChangeRequests(
      0,
      50,
      this.changeTypeFilter || undefined,
      undefined,
      this.changeSearchQuery || undefined
    ).subscribe({
      next: (page) => {
        this.changes = page.content;
        this.isChangesLoading = false;
      },
      error: (err) => {
        this.showToast('Failed to load change requests: ' + err.message, true);
        this.isChangesLoading = false;
      }
    });
  }

  // ---------------------------------------------------------------------------
  // Metrics & Sync
  // ---------------------------------------------------------------------------
  loadMetrics(): void {
    this.isMetricsLoading = true;
    this.apiService.getAccuracyMetrics().subscribe({
      next: (metrics) => {
        this.metrics = metrics;
        this.isMetricsLoading = false;
      },
      error: (err) => {
        console.error('Failed to load metrics:', err);
        this.isMetricsLoading = false;
      }
    });
  }

  loadSyncAudits(): void {
    this.apiService.getSyncStatus().subscribe({
      next: (audits) => {
        this.audits = audits;
      },
      error: (err) => {
        console.error('Failed to load sync audits:', err);
      }
    });
  }

  triggerSync(): void {
    this.isSyncing = true;
    this.showToast('Starting incremental ServiceNow data sync...');
    this.apiService.triggerSync().subscribe({
      next: (res) => {
        this.isSyncing = false;
        this.showToast(`✓ Sync Finished! Synced ${res.recordsSynced} records in ${res.durationMs}ms`);
        this.loadIncidents();
        this.loadSyncAudits();
        this.loadMetrics();
      },
      error: (err) => {
        this.isSyncing = false;
        this.showToast('Sync trigger failed: ' + err.message, true);
      }
    });
  }

  showToast(msg: string, isError = false): void {
    clearTimeout(this.toastTimer);
    this.toastMessage = msg;
    this.toastIsError = isError;
    this.showToastBox = true;
    this.toastTimer = setTimeout(() => {
      this.showToastBox = false;
    }, 4500);
  }
}
