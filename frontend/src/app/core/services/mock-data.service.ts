import { Injectable } from '@angular/core';

const REGISTERED_KEY = 'mock_registered_users';
const STORE_KEYS = ['projects', 'teams', 'sprints', 'tasks', 'milestones', 'projectMembers', 'teamMembers'] as const;
type StoreKey = typeof STORE_KEYS[number];

@Injectable({ providedIn: 'root' })
export class MockDataService {

  private readonly credentials: Record<string, string> = {};

  readonly users: any[] = [];
  readonly projects: any[] = [];
  readonly teams: any[] = [];
  readonly sprints: any[] = [];
  readonly tasks: any[] = [];
  readonly milestones: any[] = [];
  readonly projectMembers: any[] = [];
  readonly teamMembers: any[] = [];

  constructor() {
    // Restore registered users
    const saved = localStorage.getItem(REGISTERED_KEY);
    if (saved) {
      const registered: Array<{ user: any; password: string }> = JSON.parse(saved);
      for (const entry of registered) {
        if (!this.users.find(u => u.email === entry.user.email)) this.users.push(entry.user);
        this.credentials[entry.user.email] = entry.password;
      }
    }
    // Restore all persisted store arrays
    for (const key of STORE_KEYS) {
      const raw = localStorage.getItem(`mock_${key}`);
      if (raw) (this[key] as any[]).push(...JSON.parse(raw));
    }
  }

  /** Call after any mutation to persist the array across page refreshes. */
  save(key: StoreKey): void {
    localStorage.setItem(`mock_${key}`, JSON.stringify(this[key]));
  }

  // ── Admin credentials ────────────────────────────────────────────────────
  private readonly ADMIN_EMAIL = 'admin@neuroforge.com';
  private readonly ADMIN_PASSWORD = 'Admin@123';
  private readonly DEACTIVATED_KEY = 'mock_deactivated_emails';

  private get deactivatedEmails(): Set<string> {
    const saved = localStorage.getItem(this.DEACTIVATED_KEY);
    return new Set(saved ? JSON.parse(saved) : []);
  }

  private saveDeactivatedEmails(set: Set<string>): void {
    localStorage.setItem(this.DEACTIVATED_KEY, JSON.stringify([...set]));
  }

  isDeactivated(email: string): boolean {
    return this.deactivatedEmails.has(email);
  }

  deactivateAndRemove(userId: string): void {
    const idx = this.users.findIndex(u => u.id === userId);
    if (idx === -1) return;
    const email = this.users[idx].email;
    if (email === this.ADMIN_EMAIL) return;

    const deactivated = this.deactivatedEmails;
    deactivated.add(email);
    this.saveDeactivatedEmails(deactivated);

    this.users.splice(idx, 1);

    const saved = localStorage.getItem(REGISTERED_KEY);
    if (saved) {
      const registered: Array<{ user: any; password: string }> = JSON.parse(saved);
      localStorage.setItem(REGISTERED_KEY, JSON.stringify(registered.filter(r => r.user.email !== email)));
    }
    delete (this.credentials as any)[email];
  }

  validateAdminCredential(email: string, password: string): boolean {
    return email === this.ADMIN_EMAIL && password === this.ADMIN_PASSWORD;
  }

  ensureAdminUser(email: string): any {
    let admin = this.users.find(u => u.email === email);
    if (!admin) {
      admin = { id: 'u-admin', keycloakUserId: 'kc-admin', fullName: 'System Admin', email, role: 'ADMIN', active: true, createdAt: new Date().toISOString() };
      this.users.push(admin);
    }
    return admin;
  }

  validateCredentials(email: string, password: string): boolean {
    return this.credentials[email] === password;
  }

  registerUser(email: string, fullName: string, password: string): void {
    this.credentials[email] = password;
    const saved = localStorage.getItem(REGISTERED_KEY);
    const registered: Array<{ user: any; password: string }> = saved ? JSON.parse(saved) : [];
    const user = this.users.find(u => u.email === email);
    if (user && !registered.find(r => r.user.email === email)) {
      registered.push({ user, password });
      localStorage.setItem(REGISTERED_KEY, JSON.stringify(registered));
    }
  }

  // ── Static mock data (CI/CD, settings) ──────────────────────────────────
  readonly auditLog: any[] = [
    { id: 'al1', actorName: 'System Admin', actorEmail: 'admin@neuroforge.com', action: 'LOGIN', description: 'Admin logged in via admin portal', ipAddress: '127.0.0.1', timestamp: new Date(Date.now() - 60000).toISOString() },
  ];

  readonly pipelines: any[] = [
    { id: 'pl1', name: 'neuroforge-backend',  branch: 'main',         buildNumber: 42, status: 'SUCCESS', duration: '3m 12s', triggeredBy: 'System Admin', triggeredAt: new Date(Date.now() - 3600000).toISOString(), uptime: 99.8 },
    { id: 'pl2', name: 'neuroforge-frontend', branch: 'main',         buildNumber: 38, status: 'RUNNING', duration: '1m 45s', triggeredBy: 'System Admin', triggeredAt: new Date(Date.now() - 300000).toISOString(),  uptime: 99.5 },
    { id: 'pl3', name: 'neuroforge-infra',    branch: 'release/1.2',  buildNumber: 15, status: 'PENDING', duration: '-',      triggeredBy: 'System Admin', triggeredAt: new Date(Date.now() - 120000).toISOString(),  uptime: 100  },
  ];

  readonly systemSettings: any = {
    keycloak:      { issuerUrl: 'http://localhost:8180/realms/neuroforge', realm: 'neuroforge', clientId: 'neuroforge-app', adminUsername: 'admin' },
    repository:    { provider: 'github', baseUrl: 'https://github.com', org: 'neuroforge', token: '' },
    notifications: { smtpHost: 'smtp.neuroforge.com', smtpPort: 587, fromEmail: 'noreply@neuroforge.com', slackWebhook: '', emailEnabled: true, slackEnabled: false }
  };

  // ── Computed dashboard data ──────────────────────────────────────────────
  get dashboardSummary() {
    const sc = (s: string) => this.projects.filter(p => p.status === s).length;
    const tc = (s: string) => this.tasks.filter(t => t.status === s).length;
    return {
      totalUsers: this.users.length,
      totalProjects: this.projects.length,
      activeProjects: sc('ACTIVE'), completedProjects: sc('COMPLETED'),
      onHoldProjects: sc('ON_HOLD'), planningProjects: sc('PLANNING'),
      totalTeams: this.teams.length,
      totalTasks: this.tasks.length,
      tasksTodo: tc('TODO'), tasksInProgress: tc('IN_PROGRESS'),
      tasksDone: tc('DONE'), tasksBlocked: tc('BLOCKED'),
      recentProjects: this.projects.slice(0, 5)
    };
  }

  get projectStatusChart() {
    const labels = ['ACTIVE', 'PLANNING', 'COMPLETED', 'ON_HOLD'];
    return { data: labels.map(s => ({ label: s.charAt(0) + s.slice(1).toLowerCase().replace('_', ' '), count: this.projects.filter(p => p.status === s).length })).filter(d => d.count > 0) };
  }

  get userDistributionChart() {
    const roleLabel: Record<string, string> = { ADMIN: 'Admin', PROJECT_MANAGER: 'Project Manager', DEVELOPER: 'Developer', TESTER: 'Tester', DEVOPS_ENGINEER: 'DevOps Engineer', SCRUM_MASTER: 'Scrum Master', BUSINESS_ANALYST: 'Business Analyst' };
    const counts: Record<string, number> = {};
    this.users.forEach(u => { counts[u.role] = (counts[u.role] || 0) + 1; });
    return { data: Object.entries(counts).map(([role, count]) => ({ label: roleLabel[role] || role, count })) };
  }

  get taskStatisticsChart() {
    const labels = ['DONE', 'IN_PROGRESS', 'IN_REVIEW', 'TODO', 'BLOCKED'];
    return { data: labels.map(s => ({ label: s.charAt(0) + s.slice(1).toLowerCase().replace('_', ' '), count: this.tasks.filter(t => t.status === s).length })).filter(d => d.count > 0) };
  }

  get reportsSummary() {
    return {
      totalProjects: this.projects.length,
      activeProjects: this.projects.filter(p => p.status === 'ACTIVE').length,
      totalUsers: this.users.length,
      activeUsers: this.users.filter(u => u.active).length,
      totalTeams: this.teams.length,
      totalSprints: this.sprints.length,
      totalTasks: this.tasks.length,
      completedTasks: this.tasks.filter(t => t.status === 'DONE').length,
      totalBuilds: 95, successRate: 94, uptime: 99.7, mttr: '12 min'
    };
  }

  // ── Token ────────────────────────────────────────────────────────────────
  buildFakeToken(role: string, email: string): string {
    const header  = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
    const now     = Math.floor(Date.now() / 1000);
    const payload = btoa(JSON.stringify({ sub: `mock-${role.toLowerCase()}`, email, roles: [role], exp: now + 86400, iat: now }));
    return `${header}.${payload}.mock-signature`;
  }

  // ── Lookups ──────────────────────────────────────────────────────────────
  getUserByEmail(email: string)  { return this.users.find(u => u.email === email) ?? null; }
  getProjectById(id: string)     { return this.projects.find(p => p.id === id) ?? null; }
  getTeamById(id: string)        { return this.teams.find(t => t.id === id) ?? null; }
  getSprintById(id: string)      { return this.sprints.find(s => s.id === id) ?? null; }
  getTaskById(id: string)        { return this.tasks.find(t => t.id === id) ?? null; }
}
