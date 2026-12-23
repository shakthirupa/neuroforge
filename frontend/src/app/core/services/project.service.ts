import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Project, ProjectRequest, ProjectStatus, UserProfile } from '../models/models';

@Injectable({ providedIn: 'root' })
export class ProjectService {
  private base = `${environment.apiUrl}/projects`;

  constructor(private http: HttpClient) {}

  getAll(search?: string, status?: ProjectStatus): Observable<Project[]> {
    let params = new HttpParams();
    if (search) params = params.set('search', search);
    if (status) params = params.set('status', status);
    return this.http.get<Project[]>(this.base, { params });
  }

  getById(id: string): Observable<Project> {
    return this.http.get<Project>(`${this.base}/${id}`);
  }

  create(req: ProjectRequest): Observable<Project> {
    return this.http.post<Project>(this.base, req);
  }

  update(id: string, req: ProjectRequest): Observable<Project> {
    return this.http.put<Project>(`${this.base}/${id}`, req);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  getMembers(id: string): Observable<UserProfile[]> {
    return this.http.get<UserProfile[]>(`${this.base}/${id}/members`);
  }

  addMember(id: string, userId: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/members`, { userId });
  }

  removeMember(id: string, userId: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}/members/${userId}`);
  }
}
