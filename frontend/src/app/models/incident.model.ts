export interface Incident {
  id: string;
  number: string;
  shortDescription: string;
  description?: string;
  priority: string;
  category: string;
  assignmentGroup: string;
  state: string;
  sysCreatedAt: string;
  sysUpdatedAt: string;
  syncedAt?: string;
  hasSuggestion: boolean;
  triageStatus?: string;
  highestConfidence?: number;
}

export interface TriageSuggestion {
  id: number;
  incidentId: string;
  suggestedCategory: string;
  suggestedPriority: string;
  suggestedAssignmentGroup: string;
  confidenceScore: number;
  source: 'RULE' | 'AI';
  reasoning: string;
  createdAt: string;
}

export interface SimilarIncident {
  id: string;
  number: string;
  shortDescription: string;
  category: string;
  priority: string;
  assignmentGroup: string;
  state: string;
  similarityScore: number;
}

export interface IncidentDetail {
  incident: Incident;
  suggestions: TriageSuggestion[];
  similarIncidents: SimilarIncident[];
  latestFeedback?: ReviewResult;
}

export interface Page<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface ChangeRequest {
  id: string;
  number: string;
  shortDescription: string;
  description?: string;
  type: string;
  risk: string;
  state: string;
  startDate?: string;
  endDate?: string;
  sysUpdatedAt: string;
  syncedAt?: string;
}

export interface CategoryMetric {
  category: string;
  total: number;
  approved: number;
  approvalRate: number;
}

export interface MonthlyTrendMetric {
  period: string;
  approvalRate: number;
  total: number;
}

export interface AccuracyMetrics {
  totalReviewed: number;
  totalApproved: number;
  totalEdited: number;
  totalRejected: number;
  overallApprovalRate: number;
  ruleApprovalRate: number;
  aiApprovalRate: number;
  categoryBreakdown: CategoryMetric[];
  monthlyTrend: MonthlyTrendMetric[];
}

export interface ReviewDecisionRequest {
  incidentId: string;
  suggestionId?: number;
  status: 'APPROVED' | 'REJECTED' | 'EDITED';
  rejectionReason?: string;
  finalCategory: string;
  finalPriority: string;
  finalAssignmentGroup: string;
  reviewedBy: string;
}

export interface ReviewResult {
  feedbackId: number;
  incidentId: string;
  suggestionId?: number;
  status: string;
  rejectionReason?: string;
  finalCategory: string;
  finalPriority: string;
  finalAssignmentGroup: string;
  reviewedBy: string;
  reviewedAt: string;
  writeBackStatus: string;
  serviceNowWorkNote?: string;
}

export interface SyncJobAudit {
  id: number;
  jobType: string;
  status: string;
  recordsSynced: number;
  errorDetails?: string;
  startedAt: string;
  endedAt: string;
}

export interface SyncResult {
  jobType: string;
  status: string;
  recordsSynced: number;
  durationMs: number;
  errorDetails?: string;
  watermark: string;
}
