import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Sprint, SprintRequest, SprintAnalytics, BurndownChart } from '../models/models';

@Injectable({ providedIn: 'root' })
export class SprintService {
  private base = `${environment.apiUrl}/sprints`;
  constructor(private http: HttpClient) {}

  getAll(projectId?: string): Observable<Sprint[]> {
    const params: any = {};
    if (projectId) params['projectId'] = projectId;
    return this.http.get<Sprint[]>(this.base, { params });
  }

  getById(id: string): Observable<Sprint> {
    return this.http.get<Sprint>(`${this.base}/${id}`);
  }

  create(req: SprintRequest): Observable<Sprint> {
    return this.http.post<Sprint>(this.base, req);
  }

  update(id: string, req: SprintRequest): Observable<Sprint> {
    return this.http.put<Sprint>(`${this.base}/${id}`, req);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  start(id: string): Observable<Sprint> {
    return this.http.put<Sprint>(`${this.base}/${id}/start`, {});
  }

  complete(id: string): Observable<Sprint> {
    return this.http.put<Sprint>(`${this.base}/${id}/complete`, {});
  }

  cancel(id: string): Observable<Sprint> {
    return this.http.put<Sprint>(`${this.base}/${id}/cancel`, {});
  }

  getAnalytics(id: string): Observable<SprintAnalytics> {
    return this.http.get<SprintAnalytics>(`${this.base}/${id}/analytics`);
  }

  getBurndown(id: string): Observable<BurndownChart> {
    return this.http.get<BurndownChart>(`${this.base}/${id}/burndown`);
  }
}
