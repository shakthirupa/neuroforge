import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DashboardSummary, DistributionResponse } from '../models/models';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private base = `${environment.apiUrl}/dashboard`;

  constructor(private http: HttpClient) {}

  getOperations(): Observable<any> {
    return this.http.get<any>(this.base+'/operations');
  }

  getSummary(): Observable<DashboardSummary> {
    return this.http.get<DashboardSummary>(`${this.base}/summary`);
  }

  getProjectStatus(): Observable<DistributionResponse> {
    return this.http.get<DistributionResponse>(`${this.base}/project-status`);
  }

  getUserDistribution(): Observable<DistributionResponse> {
    return this.http.get<DistributionResponse>(`${this.base}/user-distribution`);
  }

  getTaskStatistics(): Observable<DistributionResponse> {
    return this.http.get<DistributionResponse>(`${this.base}/task-statistics`);
  }
}
