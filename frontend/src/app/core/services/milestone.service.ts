import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Milestone, MilestoneRequest } from '../models/models';

@Injectable({ providedIn: 'root' })
export class MilestoneService {
  constructor(private http: HttpClient) {}

  private base(projectId: string) {
    return `${environment.apiUrl}/projects/${projectId}/milestones`;
  }

  getAll(projectId: string): Observable<Milestone[]> {
    return this.http.get<Milestone[]>(this.base(projectId));
  }

  create(projectId: string, req: MilestoneRequest): Observable<Milestone> {
    return this.http.post<Milestone>(this.base(projectId), req);
  }

  update(projectId: string, id: string, req: MilestoneRequest): Observable<Milestone> {
    return this.http.put<Milestone>(`${this.base(projectId)}/${id}`, req);
  }

  delete(projectId: string, id: string): Observable<void> {
    return this.http.delete<void>(`${this.base(projectId)}/${id}`);
  }
}
