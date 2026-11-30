import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { UserProfile, Role, RegisterRequest } from '../models/models';

@Injectable({ providedIn: 'root' })
export class UserService {
  private base = `${environment.apiUrl}/users`;

  constructor(private http: HttpClient) {}

  register(req: { fullName: string; email: string; password: string; role?: string }): Observable<UserProfile> {
    return this.http.post<UserProfile>(`${environment.apiUrl}/auth/register`, req);
  }

  getAll(search?: string, role?: Role): Observable<UserProfile[]> {
    let params = new HttpParams();
    if (search) params = params.set('search', search);
    if (role) params = params.set('role', role);
    return this.http.get<UserProfile[]>(this.base, { params });
  }

  getById(id: string): Observable<UserProfile> {
    return this.http.get<UserProfile>(`${this.base}/${id}`);
  }

  updateRole(id: string, role: Role, reason?: string): Observable<UserProfile> {
    return this.http.put<UserProfile>(`${this.base}/${id}/role`, { role, reason });
  }

  updateStatus(id: string, active: boolean): Observable<UserProfile> {
    return this.http.patch<UserProfile>(`${this.base}/${id}/status`, { active });
  }
}
