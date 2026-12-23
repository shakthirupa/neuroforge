import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Router } from '@angular/router';
import { environment } from '../../../environments/environment';
import { Role } from '../models/models';
import { firstValueFrom } from 'rxjs';

const TOKEN_KEY = 'kc_access_token';
const REFRESH_KEY = 'kc_refresh_token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private _user: { id: string; fullName: string; email: string; role: Role; active: boolean; createdAt: string } | null = null;
  private _refreshTimer: any;

  constructor(private http: HttpClient, private router: Router) {}

  initialize(): Promise<void> {
    if (this.accessToken && !this.isTokenExpired()) {
      return this.syncProfile().catch(() => { this.clearTokens(); });
    }
    this.clearTokens();
    return Promise.resolve();
  }

  async login(email: string, password: string, adminPortal = false): Promise<void> {
    const body = new URLSearchParams({
      grant_type: 'password',
      client_id: environment.keycloak.clientId,
      username: email,
      password,
      scope: adminPortal ? 'openid profile email admin_portal' : 'openid profile email'
    });
    const tokenUrl = `${environment.keycloak.issuer}/protocol/openid-connect/token`;
    const res = await firstValueFrom(
      this.http.post<any>(tokenUrl, body.toString(), {
        headers: new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' })
      })
    );
    localStorage.setItem(TOKEN_KEY, res.access_token);
    localStorage.setItem(REFRESH_KEY, res.refresh_token);
    this.scheduleRefresh(res.expires_in);
    await this.syncProfile();
  }

  private scheduleRefresh(expiresIn: number): void {
    clearTimeout(this._refreshTimer);
    this._refreshTimer = setTimeout(() => this.refreshToken(), (expiresIn - 30) * 1000);
  }

  private async refreshToken(): Promise<void> {
    const refresh = localStorage.getItem(REFRESH_KEY);
    if (!refresh) return;
    try {
      const body = new URLSearchParams({
        grant_type: 'refresh_token',
        client_id: environment.keycloak.clientId,
        refresh_token: refresh
      });
      const tokenUrl = `${environment.keycloak.issuer}/protocol/openid-connect/token`;
      const res = await firstValueFrom(
        this.http.post<any>(tokenUrl, body.toString(), {
          headers: new HttpHeaders({ 'Content-Type': 'application/x-www-form-urlencoded' })
        })
      );
      localStorage.setItem(TOKEN_KEY, res.access_token);
      localStorage.setItem(REFRESH_KEY, res.refresh_token);
      this.scheduleRefresh(res.expires_in);
    } catch { this.clearTokens(); }
  }

  private syncProfile(): Promise<void> {
    return firstValueFrom(this.http.post<any>(`${environment.apiUrl}/auth/sync`, {}))
      .then(user => { this._user = user; });
  }

  logout(): void {
    this._user = null;
    this.clearTokens();
    this.router.navigate(['/login']);
  }

  private clearTokens(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_KEY);
    clearTimeout(this._refreshTimer);
  }

  get isLoggedIn(): boolean { return !!this.accessToken && !this.isTokenExpired(); }

  get accessToken(): string { return localStorage.getItem(TOKEN_KEY) ?? ''; }

  private isTokenExpired(): boolean {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return true;
    try {
      const exp = JSON.parse(atob(token.split('.')[1]))?.exp;
      return !exp || Date.now() / 1000 > exp;
    } catch { return true; }
  }

  get userRoles(): Role[] {
    const token = this.accessToken;
    if (!token) return [];
    try {
      const payload = JSON.parse(atob(token.split('.')[1]));
      return (payload['roles'] ?? []) as Role[];
    } catch { return []; }
  }

  get primaryRole(): Role | null {
    const priority: Role[] = ['ADMIN', 'PROJECT_MANAGER', 'SCRUM_MASTER', 'TECH_LEAD', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER', 'BUSINESS_ANALYST'];
    return priority.find(r => this.userRoles.includes(r)) ?? null;
  }

  get primaryRoleDisplay(): string {
    const labels: Record<string, string> = {
      ADMIN: 'Admin', PROJECT_MANAGER: 'Project Manager', SCRUM_MASTER: 'Scrum Master',
      TECH_LEAD: 'Tech Lead', DEVELOPER: 'Developer', TESTER: 'Tester',
      DEVOPS_ENGINEER: 'DevOps Engineer', BUSINESS_ANALYST: 'Business Analyst'
    };
    return labels[this.primaryRole ?? ''] ?? (this.primaryRole ?? '');
  }

  get userId(): string { return this._user?.id ?? ''; }
  get userEmail(): string { return this._user?.email ?? ''; }
  get userFullName(): string { return this._user?.fullName ?? ''; }

  hasRole(...roles: Role[]): boolean {
    return roles.some(r => this.userRoles.includes(r));
  }
}
