import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Team, TeamMember, TeamRequest } from '../models/models';

@Injectable({ providedIn: 'root' })
export class TeamService {
  private base = `${environment.apiUrl}/teams`;
  constructor(private http: HttpClient) {}

  getAll(projectId?: string): Observable<Team[]> {
    const params: any = {};
    if (projectId) params['projectId'] = projectId;
    return this.http.get<Team[]>(this.base, { params });
  }

  getById(id: string): Observable<Team> {
    return this.http.get<Team>(`${this.base}/${id}`);
  }

  create(req: TeamRequest): Observable<Team> {
    return this.http.post<Team>(this.base, req);
  }

  update(id: string, req: TeamRequest): Observable<Team> {
    return this.http.put<Team>(`${this.base}/${id}`, req);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  getMembers(id: string): Observable<TeamMember[]> {
    return this.http.get<TeamMember[]>(`${this.base}/${id}/members`);
  }

  addMember(id: string, userId: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/members`, { userId });
  }

  removeMember(id: string, userId: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}/members/${userId}`);
  }
}
