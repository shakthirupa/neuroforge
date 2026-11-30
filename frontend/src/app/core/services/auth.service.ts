import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Role } from '../models/models';

interface LoginResponse {
  token: string;
  user: { id: string; fullName: string; email: string; role: Role; active: boolean; createdAt: string };
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly TOKEN_KEY = 'nf_token';
  private readonly USER_KEY = 'nf_user';

  constructor(private http: HttpClient, private router: Router) {}

  initialize(): Promise<void> {
    return Promise.resolve();
  }

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${environment.apiUrl}/auth/login`, { email, password }).pipe(
      tap(res => {
        localStorage.setItem(this.TOKEN_KEY, res.token);
        localStorage.setItem(this.USER_KEY, JSON.stringify(res.user));
      })
    );
  }

  logout(): void {
    localStorage.removeItem(this.TOKEN_KEY);
    localStorage.removeItem(this.USER_KEY);
    this.router.navigate(['/login']);
  }

  get isLoggedIn(): boolean {
    const token = this.accessToken;
    if (!token) return false;
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return payload.exp * 1000 > Date.now();
    } catch {
      return false;
    }
  }

  get accessToken(): string {
    return localStorage.getItem(this.TOKEN_KEY) ?? '';
  }

  private get storedUser(): LoginResponse['user'] | null {
    const raw = localStorage.getItem(this.USER_KEY);
    return raw ? JSON.parse(raw) : null;
  }

  get userRoles(): Role[] {
    const token = this.accessToken;
    if (!token) return [];
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return (payload['roles'] ?? []) as Role[];
    } catch {
      return [];
    }
  }

  get primaryRole(): Role | null {
    const priority: Role[] = ['ADMIN', 'PROJECT_MANAGER', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER'];
    const roles = this.userRoles;
    return priority.find(r => roles.includes(r)) ?? null;
  }

  get userId(): string {
    return this.storedUser?.id ?? '';
  }

  get userEmail(): string {
    return this.storedUser?.email ?? '';
  }

  get userFullName(): string {
    return this.storedUser?.fullName ?? '';
  }

  hasRole(...roles: Role[]): boolean {
    return roles.some(r => this.userRoles.includes(r));
  }
}
