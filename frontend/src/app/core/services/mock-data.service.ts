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
    this.initCicd();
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

  // ── CI/CD mock store ──────────────────────────────────────────────────────
  readonly cicdPipelines: any[] = [];
  readonly cicdRuns: any[] = [];
  readonly cicdDeployments: any[] = [];
  readonly cicdReleases: any[] = [];
  private readonly CICD_KEY = 'mock_cicd';

  private initCicd(): void {
    const saved = localStorage.getItem(this.CICD_KEY);
    if (saved) {
      const data = JSON.parse(saved);
      this.cicdPipelines.push(...(data.pipelines ?? []));
      this.cicdRuns.push(...(data.runs ?? []));
      this.cicdDeployments.push(...(data.deployments ?? []));
      this.cicdReleases.push(...(data.releases ?? []));
      return;
    }
    const defs = [
      { name: 'neuroforge-backend',  repo: 'github.com/neuroforge/backend',  branch: 'main',        job: 'neuroforge-backend-pipeline',  finalStatus: 'SUCCESS', runCount: 12 },
      { name: 'neuroforge-frontend', repo: 'github.com/neuroforge/frontend', branch: 'main',        job: 'neuroforge-frontend-pipeline', finalStatus: 'FAILED',  runCount: 8  },
      { name: 'neuroforge-infra',    repo: 'github.com/neuroforge/infra',    branch: 'release/1.0', job: 'neuroforge-infra-pipeline',    finalStatus: 'RUNNING', runCount: 5  },
    ];
    const statuses = ['SUCCESS','SUCCESS','FAILED','SUCCESS','RUNNING'];
    const stageNames = ['Checkout','Build','Test','Package','Deploy'];
    const users = ['admin@neuroforge.com','dev1@neuroforge.com','devops@neuroforge.com'];
    const msgs = ['feat: add pipeline monitoring','fix: resolve build timeout','chore: update dependencies','feat: improve test coverage','fix: docker image tag','refactor: optimize build steps'];
    for (const def of defs) {
      const pid = `pl-${def.name}`;
      this.cicdPipelines.push({ id: pid, name: def.name, repository: def.repo, branch: def.branch, jenkinsJobName: def.job, projectId: null, projectName: null, status: def.finalStatus, latestBuildNumber: def.runCount, latestRunStatus: def.finalStatus, latestTriggeredBy: users[0], latestStartedAt: new Date(Date.now() - 3600000).toISOString(), latestDurationSeconds: 240, createdAt: new Date(Date.now() - 86400000 * 30).toISOString(), updatedAt: new Date().toISOString() });
      let lastSuccessRunId: string | null = null;
      for (let i = 1; i <= def.runCount; i++) {
        const s = i === def.runCount ? def.finalStatus : statuses[i % statuses.length];
        const startedAt = new Date(Date.now() - (def.runCount - i + 1) * 3600000);
        const dur = 180 + (i % 5) * 60;
        const stages = stageNames.map((sn, si) => {
          let ss: string;
          if (s === 'RUNNING') ss = si < 2 ? 'SUCCESS' : si === 2 ? 'RUNNING' : 'PENDING';
          else if (s === 'FAILED') ss = si < 3 ? 'SUCCESS' : si === 3 ? 'FAILED' : 'CANCELLED';
          else ss = 'SUCCESS';
          return { id: `stg-${pid}-${i}-${si}`, name: sn, stageOrder: si + 1, status: ss, durationSeconds: 20 + si * 15, startedAt: new Date(startedAt.getTime() + si * 45000).toISOString(), finishedAt: ss !== 'PENDING' && ss !== 'RUNNING' ? new Date(startedAt.getTime() + si * 45000 + (20 + si * 15) * 1000).toISOString() : null };
        });
        const run: any = { id: `run-${pid}-${i}`, pipelineId: pid, buildNumber: i, status: s, triggeredBy: users[i % users.length], commitSha: Math.random().toString(36).slice(2, 10), commitMessage: msgs[i % msgs.length], durationSeconds: s !== 'RUNNING' ? dur : null, logUrl: `https://jenkins.neuroforge.internal/job/${def.job}/${i}/console`, startedAt: startedAt.toISOString(), finishedAt: s !== 'RUNNING' ? new Date(startedAt.getTime() + dur * 1000).toISOString() : null, createdAt: startedAt.toISOString(), stages };
        this.cicdRuns.push(run);
        if (s === 'SUCCESS') lastSuccessRunId = run.id;
      }
      const envs = ['DEV','QA','PROD'];
      for (let e = 0; e < envs.length; e++) {
        this.cicdDeployments.push({ id: `dep-${pid}-${e}`, pipelineId: pid, environment: envs[e], version: `v1.${def.runCount}.${e}`, deployedBy: 'devops@neuroforge.com', status: e === 2 && def.finalStatus === 'FAILED' ? 'FAILED' : 'SUCCESS', rolledBackFrom: null, deployedAt: new Date(Date.now() - (e + 1) * 3600000).toISOString(), createdAt: new Date(Date.now() - (e + 1) * 3600000).toISOString() });
      }
      const relCount = Math.min(Math.floor(def.runCount / 3), 4);
      for (let rv = 1; rv <= relCount; rv++) {
        this.cicdReleases.push({ id: `rel-${pid}-${rv}`, pipelineId: pid, pipelineName: def.name, version: `v1.${rv}.0`, releaseName: `${def.name} Release ${rv}.0`, notes: `Automated release from build #${rv * 3}`, status: 'SUCCESS', releasedBy: 'devops@neuroforge.com', rollbackTarget: true, releasedAt: new Date(Date.now() - rv * 86400000).toISOString(), createdAt: new Date(Date.now() - rv * 86400000).toISOString() });
      }
    }
    this.saveCicd();
  }

  saveCicd(): void {
    localStorage.setItem(this.CICD_KEY, JSON.stringify({ pipelines: this.cicdPipelines, runs: this.cicdRuns, deployments: this.cicdDeployments, releases: this.cicdReleases }));
  }

  defaultStages(): any[] {
    return ['Checkout','Build','Test','Package','Deploy'].map((n, i) => ({ id: `stg-new-${i}`, name: n, stageOrder: i + 1, status: i === 0 ? 'RUNNING' : 'PENDING', durationSeconds: null, startedAt: i === 0 ? new Date().toISOString() : null, finishedAt: null }));
  }

  get cicdDashboard(): any {
    const runs = this.cicdRuns;
    const total = runs.length;
    const success = runs.filter((r: any) => r.status === 'SUCCESS').length;
    const failed  = runs.filter((r: any) => r.status === 'FAILED').length;
    const running = runs.filter((r: any) => r.status === 'RUNNING').length;
    const rate = total > 0 ? Math.round(success * 1000 / total) / 10 : 0;
    const durations = runs.filter((r: any) => r.durationSeconds).map((r: any) => r.durationSeconds as number);
    const avg = durations.length > 0 ? durations.reduce((a, b) => a + b, 0) / durations.length : null;
    const history: any[] = [];
    for (let i = 13; i >= 0; i--) {
      const d = new Date(); d.setDate(d.getDate() - i);
      const day = d.toISOString().split('T')[0];
      const dayRuns = runs.filter((r: any) => r.createdAt?.startsWith(day));
      history.push({ date: day, total: dayRuns.length, success: dayRuns.filter((r: any) => r.status === 'SUCCESS').length, failed: dayRuns.filter((r: any) => r.status === 'FAILED').length });
    }
    return { totalPipelines: this.cicdPipelines.length, totalBuilds: total, successfulBuilds: success, failedBuilds: failed, runningBuilds: running, successRate: rate, avgBuildSeconds: avg, totalDeployments: this.cicdDeployments.length, totalReleases: this.cicdReleases.length, buildHistory: history, pipelines: this.cicdPipelines };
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
