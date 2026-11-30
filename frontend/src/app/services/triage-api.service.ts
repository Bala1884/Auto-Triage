import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Incident,
  IncidentDetail,
  Page,
  ChangeRequest,
  AccuracyMetrics,
  ReviewDecisionRequest,
  ReviewResult,
  SyncJobAudit,
  SyncResult
} from '../models/incident.model';

@Injectable({
  providedIn: 'root'
})
export class TriageApiService {
  private readonly baseUrl = '/api/v1';

  constructor(private http: HttpClient) {}

  getIncidents(
    page: number = 0,
    size: number = 15,
    priority?: string,
    state?: string,
    group?: string,
    search?: string
  ): Observable<Page<Incident>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (priority) params = params.set('priority', priority);
    if (state) params = params.set('state', state);
    if (group) params = params.set('group', group);
    if (search) params = params.set('search', search);

    return this.http.get<Page<Incident>>(`${this.baseUrl}/incidents`, { params });
  }

  getIncidentDetail(id: string): Observable<IncidentDetail> {
    return this.http.get<IncidentDetail>(`${this.baseUrl}/incidents/${id}`);
  }

  submitReview(decision: ReviewDecisionRequest): Observable<ReviewResult> {
    return this.http.post<ReviewResult>(`${this.baseUrl}/triage/review`, decision);
  }

  getAccuracyMetrics(): Observable<AccuracyMetrics> {
    return this.http.get<AccuracyMetrics>(`${this.baseUrl}/metrics/accuracy`);
  }

  getChangeRequests(
    page: number = 0,
    size: number = 20,
    type?: string,
    state?: string,
    search?: string
  ): Observable<Page<ChangeRequest>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (type) params = params.set('type', type);
    if (state) params = params.set('state', state);
    if (search) params = params.set('search', search);

    return this.http.get<Page<ChangeRequest>>(`${this.baseUrl}/changes`, { params });
  }

  triggerSync(): Observable<SyncResult> {
    return this.http.post<SyncResult>(`${this.baseUrl}/sync/trigger`, {});
  }

  getSyncStatus(): Observable<SyncJobAudit[]> {
    return this.http.get<SyncJobAudit[]>(`${this.baseUrl}/sync/status`);
  }
}
