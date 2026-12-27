import { Injectable } from '@angular/core';
import { HttpInterceptor, HttpRequest, HttpHandler, HttpEvent, HttpResponse, HttpErrorResponse } from '@angular/common/http';
import { Observable, of, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MockDataService } from '../services/mock-data.service';

const TOKEN_KEY = 'kc_access_token';
const REFRESH_KEY = 'kc_refresh_token';

@Injectable()
export class MockInterceptor implements HttpInterceptor {
  constructor(private mock: MockDataService) {}

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (!environment.mockMode) return next.handle(req);

    const isApi = req.url.startsWith(environment.apiUrl);
    const isKeycloak = req.url.includes('localhost:8180');

    if (!isApi && !isKeycloak) return next.handle(req);

    // Strip base URL and query string for path matching
    const fullPath = req.url.replace(environment.apiUrl, '');
    const path = fullPath.split('?')[0];   // e.g. "/projects" even if "?search=foo"
    const method = req.method;

    // ── Keycloak token ───────────────────────────────────────────────────────
    if (req.url.includes('/protocol/openid-connect/token')) {
      const body = req.body as string ?? '';
      const grantType = (body.match(/grant_type=([^&]+)/) ?? [])[1] ?? '';

      if (grantType === 'refresh_token') {
        const existing = localStorage.getItem(TOKEN_KEY) ?? '';
        return ok({ access_token: existing, refresh_token: 'mock-refresh', expires_in: 86400 });
      }

      const email = decodeURIComponent((body.match(/username=([^&]+)/) ?? [])[1] ?? '');
      const password = decodeURIComponent((body.match(/password=([^&]+)/) ?? [])[1] ?? '');
      const isAdminPortal = (body.match(/scope=([^&]+)/) ?? [])[1]?.includes('admin_portal') ?? false;

      // Deactivated account check (email removed from users but tracked)
      if (this.mock.isDeactivated(email) && !this.mock.validateAdminCredential(email, password)) {
        return throwError(() => new HttpErrorResponse({ status: 403, error: { error: 'account_deactivated' } }));
      }

      const user = this.mock.getUserByEmail(email);

      if (!user || !this.mock.validateCredentials(email, password)) {
        // Check hardcoded admin credential
        if (!this.mock.validateAdminCredential(email, password)) {
          return throwError(() => new HttpErrorResponse({ status: 401, error: { error: 'invalid_credentials' } }));
        }
        // Admin credential matched — ensure admin user exists
        const adminUser = this.mock.ensureAdminUser(email);
        if (isAdminPortal && adminUser.role !== 'ADMIN') {
          return throwError(() => new HttpErrorResponse({ status: 403, error: { error: 'access_denied' } }));
        }
        const token = this.mock.buildFakeToken(adminUser.role, adminUser.email);
        localStorage.setItem(TOKEN_KEY, token);
        localStorage.setItem(REFRESH_KEY, 'mock-refresh');
        return ok({ access_token: token, refresh_token: 'mock-refresh', expires_in: 86400 });
      }

      if (isAdminPortal && user.role !== 'ADMIN') {
        return throwError(() => new HttpErrorResponse({ status: 403, error: { error: 'access_denied' } }));
      }
      const token = this.mock.buildFakeToken(user.role, user.email);
      localStorage.setItem(TOKEN_KEY, token);
      localStorage.setItem(REFRESH_KEY, 'mock-refresh');
      return ok({ access_token: token, refresh_token: 'mock-refresh', expires_in: 86400 });
    }

    // ── Auth ─────────────────────────────────────────────────────────────────
    if (path === '/auth/sync' && method === 'POST') {
      const token = localStorage.getItem(TOKEN_KEY) ?? '';
      const email = this.getEmailFromToken(token);
      const user = this.mock.users.find(u => u.email === email);
      if (!user) return throwError(() => new HttpErrorResponse({ status: 401, error: { error: 'user_not_found' } }));
      return ok(user);
    }
    if (path === '/auth/register') {
      const { email, fullName, password, role } = req.body ?? {};
      if (this.mock.getUserByEmail(email)) {
        return throwError(() => new HttpErrorResponse({ status: 409, error: { message: 'Email already registered' } }));
      }
      const newUser: any = {
        id: `u${Date.now()}`, keycloakUserId: `kc-${Date.now()}`,
        fullName, email, role: role ?? 'DEVELOPER', active: true,
        createdAt: new Date().toISOString()
      };
      (this.mock.users as any[]).push(newUser);
      this.mock.registerUser(email, fullName, password);
      return ok(newUser, 201);
    }

    // ── Admin ─────────────────────────────────────────────────────────────
    if (path === '/admin/audit-log' && method === 'GET') return ok(this.mock.auditLog);
    if (path === '/admin/pipelines' && method === 'GET') return ok(this.mock.pipelines);
    if (path.match(/^\/admin\/pipelines\/[^/]+\/(deploy|rollback|approve)$/) && method === 'POST') {
      const [, , , id, action] = path.split('/');
      const p = this.mock.pipelines.find((x: any) => x.id === id);
      if (p) p.status = action === 'rollback' ? 'RUNNING' : action === 'approve' ? 'APPROVED' : 'RUNNING';
      return ok(p);
    }
    if (path === '/admin/reports/summary' && method === 'GET') return ok(this.mock.reportsSummary);
    if (path === '/admin/settings' && method === 'GET') return ok(this.mock.systemSettings);
    if (path === '/admin/settings' && method === 'PUT') {
      Object.assign(this.mock.systemSettings, req.body);
      return ok(this.mock.systemSettings);
    }

    // ── Dashboard ────────────────────────────────────────────────────────────
    if (path === '/dashboard/summary') return ok(this.mock.dashboardSummary);
    if (path === '/dashboard/project-status') return ok(this.mock.projectStatusChart);
    if (path === '/dashboard/user-distribution') return ok(this.mock.userDistributionChart);
    if (path === '/dashboard/task-statistics') return ok(this.mock.taskStatisticsChart);

    // ── Users ────────────────────────────────────────────────────────────────
    if (path === '/users' && method === 'GET') return ok(this.mock.users);
    if (path.match(/^\/users\/[^/]+\/role$/) && method === 'PUT') {
      const id = path.split('/')[2];
      const user = this.mock.users.find(u => u.id === id);
      if (user) (user as any).role = req.body?.role ?? user.role;
      return ok(user);
    }
    if (path.match(/^\/users\/[^/]+\/status$/) && method === 'PATCH') {
      const id = path.split('/')[2];
      const user = this.mock.users.find(u => u.id === id);
      const newActive = req.body?.active ?? (user ? !user.active : false);
      if (user && !newActive) {
        this.mock.deactivateAndRemove(id);
        return ok({ id, active: false });
      }
      if (user) (user as any).active = newActive;
      return ok(user);
    }
    if (path === '/users/me/role-information') {
      const token = localStorage.getItem(TOKEN_KEY) ?? '';
      const email = this.getEmailFromToken(token);
      const user = this.mock.users.find(u => u.email === email) ?? this.mock.users[0];
      return ok(this.buildRoleInfo(user));
    }

    // ── Projects ─────────────────────────────────────────────────────────────
    if (path === '/projects' && method === 'GET') {
      const params = this.parseParams(req.urlWithParams);
      const search = (params['search'] ?? '').toLowerCase();
      const status = params['status'] ?? '';
      let result = [...this.mock.projects];
      if (search) result = result.filter(p => p.name.toLowerCase().includes(search));
      if (status) result = result.filter(p => p.status === status);
      return ok(result);
    }
    if (path === '/projects' && method === 'POST') {
      const token = localStorage.getItem(TOKEN_KEY) ?? '';
      const email = this.getEmailFromToken(token);
      const owner = this.mock.users.find(u => u.email === email) ?? this.mock.users[0];
      const p: any = { id: `p${Date.now()}`, ...req.body, owner, createdAt: new Date().toISOString(), updatedAt: new Date().toISOString(), team: null };
      (this.mock.projects as any[]).push(p);
      this.mock.save('projects');
      return ok(p, 201);
    }
    if (path.match(/^\/projects\/[^/]+\/velocity$/)) {
      const pid = path.split('/')[2];
      const project = this.mock.getProjectById(pid);
      const projectSprints = this.mock.sprints.filter(s => s.projectId === pid && s.status === 'COMPLETED');
      const sprintData = projectSprints.map(s => {
        const sprintTasks = this.mock.tasks.filter(t => t.sprintId === s.id);
        const committed = sprintTasks.reduce((sum, t) => sum + (t.storyPoints || 0), 0);
        const completed = sprintTasks.filter(t => t.status === 'DONE').reduce((sum, t) => sum + (t.storyPoints || 0), 0);
        return { sprintId: s.id, sprintName: s.name, committedPoints: committed, completedPoints: completed, remainingPoints: committed - completed, velocity: completed, completionPercentage: committed > 0 ? Math.round((completed / committed) * 100) : 0 };
      });
      const avgVelocity = sprintData.length > 0 ? sprintData.reduce((s, x) => s + x.velocity, 0) / sprintData.length : 0;
      return ok({ projectId: pid, projectName: project?.name ?? '', averageVelocity: Math.round(avgVelocity * 10) / 10, sprints: sprintData });
    }
    if (path.match(/^\/projects\/[^/]+\/milestones$/) && method === 'GET') {
      const pid = path.split('/')[2];
      return ok(this.mock.milestones.filter(m => m.projectId === pid));
    }
    if (path.match(/^\/projects\/[^/]+\/milestones$/) && method === 'POST') {
      const pid = path.split('/')[2];
      const m: any = { id: `m${Date.now()}`, projectId: pid, ...req.body };
      (this.mock.milestones as any[]).push(m);
      this.mock.save('milestones');
      return ok(m, 201);
    }
    if (path.match(/^\/projects\/[^/]+\/milestones\/[^/]+$/) && method === 'DELETE') {
      const mid = path.split('/')[4];
      const idx = this.mock.milestones.findIndex(m => m.id === mid);
      if (idx >= 0) (this.mock.milestones as any[]).splice(idx, 1);
      this.mock.save('milestones');
      return ok(null, 204);
    }
    if (path.match(/^\/projects\/[^/]+\/members$/) && method === 'GET') {
      const pid = path.split('/')[2];
      return ok(this.mock.projectMembers.filter(m => m.projectId === pid).map(m => m.user));
    }
    if (path.match(/^\/projects\/[^/]+\/members$/) && method === 'POST') {
      const pid = path.split('/')[2];
      const userId = req.body?.userId;
      const user = this.mock.users.find(u => u.id === userId);
      if (user && !this.mock.projectMembers.find(m => m.projectId === pid && m.user.id === userId)) {
        (this.mock.projectMembers as any[]).push({ projectId: pid, user });
        this.mock.save('projectMembers');
      }
      return ok(null, 201);
    }
    if (path.match(/^\/projects\/[^/]+\/members\/[^/]+$/) && method === 'DELETE') {
      const [, , pid, , uid] = path.split('/');
      const idx = this.mock.projectMembers.findIndex(m => m.projectId === pid && m.user.id === uid);
      if (idx >= 0) (this.mock.projectMembers as any[]).splice(idx, 1);
      this.mock.save('projectMembers');
      return ok(null, 204);
    }
    if (path.match(/^\/projects\/[^/]+$/) && method === 'GET') {
      return ok(this.mock.getProjectById(path.split('/')[2]));
    }
    if (path.match(/^\/projects\/[^/]+$/) && method === 'PUT') {
      const idx = this.mock.projects.findIndex(p => p.id === path.split('/')[2]);
      if (idx >= 0) Object.assign(this.mock.projects[idx], req.body);
      this.mock.save('projects');
      return ok(this.mock.projects[idx]);
    }
    if (path.match(/^\/projects\/[^/]+$/) && method === 'DELETE') {
      const idx = this.mock.projects.findIndex(p => p.id === path.split('/')[2]);
      if (idx >= 0) (this.mock.projects as any[]).splice(idx, 1);
      this.mock.save('projects');
      return ok(null, 204);
    }

    // ── Teams ────────────────────────────────────────────────────────────────
    if (path === '/teams' && method === 'GET') return ok(this.mock.teams);
    if (path === '/teams' && method === 'POST') {
      const t: any = { id: `t${Date.now()}`, ...req.body, createdAt: new Date().toISOString(), memberCount: 0, project: null, lead: null };
      (this.mock.teams as any[]).push(t);
      this.mock.save('teams');
      return ok(t, 201);
    }
    if (path.match(/^\/teams\/[^/]+\/members$/) && method === 'POST') {
      const tid = path.split('/')[2];
      const userId = req.body?.userId;
      const user = this.mock.users.find(u => u.id === userId);
      if (user && !this.mock.teamMembers.find(m => m.teamId === tid && m.user.id === userId)) {
        (this.mock.teamMembers as any[]).push({ teamId: tid, user, joinedAt: new Date().toISOString(), taskCount: 0 });
        const team = this.mock.teams.find(t => t.id === tid);
        if (team) team.memberCount = (team.memberCount || 0) + 1;
        this.mock.save('teamMembers');
        this.mock.save('teams');
      }
      return ok(null, 201);
    }
    if (path.match(/^\/teams\/[^/]+\/members\/[^/]+$/) && method === 'DELETE') {
      const [, , tid, , uid] = path.split('/');
      const idx = this.mock.teamMembers.findIndex(m => m.teamId === tid && m.user.id === uid);
      if (idx >= 0) {
        (this.mock.teamMembers as any[]).splice(idx, 1);
        const team = this.mock.teams.find(t => t.id === tid);
        if (team && team.memberCount > 0) team.memberCount--;
        this.mock.save('teamMembers');
        this.mock.save('teams');
      }
      return ok(null, 204);
    }
    if (path.match(/^\/teams\/[^/]+\/members$/)) {
      const tid = path.split('/')[2];
      return ok(this.mock.teamMembers.filter(m => m.teamId === tid).map(m => ({ id: `tm-${m.user.id}`, user: m.user, joinedAt: m.joinedAt, taskCount: m.taskCount })));
    }
    if (path.match(/^\/teams\/[^/]+$/) && method === 'GET') return ok(this.mock.getTeamById(path.split('/')[2]));
    if (path.match(/^\/teams\/[^/]+$/) && method === 'PUT') {
      const idx = this.mock.teams.findIndex(t => t.id === path.split('/')[2]);
      if (idx >= 0) Object.assign(this.mock.teams[idx], req.body);
      this.mock.save('teams');
      return ok(this.mock.teams[idx]);
    }
    if (path.match(/^\/teams\/[^/]+$/) && method === 'DELETE') {
      const idx = this.mock.teams.findIndex(t => t.id === path.split('/')[2]);
      if (idx >= 0) (this.mock.teams as any[]).splice(idx, 1);
      this.mock.save('teams');
      return ok(null, 204);
    }

    // ── Sprints ──────────────────────────────────────────────────────────────
    if (path === '/sprints' && method === 'GET') return ok(this.mock.sprints);
    if (path === '/sprints' && method === 'POST') {
      const s: any = { id: `s${Date.now()}`, ...req.body, status: 'PLANNED', createdAt: new Date().toISOString(), totalTasks: 0, completedTasks: 0, completionPercentage: 0, totalStoryPoints: 0, completedStoryPoints: 0, remainingStoryPoints: 0 };
      (this.mock.sprints as any[]).push(s);
      this.mock.save('sprints');
      return ok(s, 201);
    }
    if (path.match(/^\/sprints\/[^/]+\/analytics$/)) {
      const sid = path.split('/')[2];
      const sprint = this.mock.sprints.find(s => s.id === sid);
      if (!sprint) return ok(null, 404);
      const sprintTasks = this.mock.tasks.filter(t => t.sprintId === sid);
      const completed = sprintTasks.filter(t => t.status === 'DONE');
      const inProgress = sprintTasks.filter(t => t.status === 'IN_PROGRESS');
      const blocked = sprintTasks.filter(t => t.status === 'BLOCKED');
      const totalPoints = sprintTasks.reduce((s, t) => s + (t.storyPoints || 0), 0);
      const completedPoints = completed.reduce((s, t) => s + (t.storyPoints || 0), 0);
      return ok({
        sprintId: sid,
        sprintName: sprint.name,
        projectName: sprint.projectName,
        committedPoints: totalPoints,
        completedPoints,
        remainingPoints: totalPoints - completedPoints,
        velocity: completedPoints,
        completionPercentage: totalPoints > 0 ? Math.round((completedPoints / totalPoints) * 100) : 0,
        totalTasks: sprintTasks.length,
        completedTasks: completed.length,
        inProgressTasks: inProgress.length,
        blockedTasks: blocked.length
      });
    }
    if (path.match(/^\/sprints\/[^/]+\/burndown$/)) {
      const sid = path.split('/')[2];
      const sprint = this.mock.sprints.find(s => s.id === sid);
      if (!sprint) return ok(null, 404);
      const sprintTasks = this.mock.tasks.filter(t => t.sprintId === sid);
      const totalPoints = sprintTasks.reduce((s, t) => s + (t.storyPoints || 0), 0);
      const start = new Date(sprint.startDate);
      const end = new Date(sprint.endDate);
      const days = Math.max(1, Math.round((end.getTime() - start.getTime()) / 86400000));
      const points = Array.from({ length: days + 1 }, (_, i) => ({
        date: new Date(start.getTime() + i * 86400000).toISOString().split('T')[0],
        idealRemaining: Math.round(totalPoints - (totalPoints / days) * i),
        actualRemaining: i === 0 ? totalPoints : null
      }));
      return ok({ sprintId: sid, sprintName: sprint.name, totalPoints, points });
    }
    if (path.match(/^\/sprints\/[^/]+\/start$/)) return ok({ ...this.mock.sprints[1], status: 'ACTIVE' });
    if (path.match(/^\/sprints\/[^/]+\/complete$/)) return ok({ ...this.mock.sprints[0], status: 'COMPLETED' });
    if (path.match(/^\/sprints\/[^/]+\/cancel$/)) return ok({ ...this.mock.sprints[0], status: 'CANCELLED' });
    if (path.match(/^\/sprints\/[^/]+$/) && method === 'GET') return ok(this.mock.getSprintById(path.split('/')[2]));
    if (path.match(/^\/sprints\/[^/]+$/) && method === 'PUT') {
      const idx = this.mock.sprints.findIndex(s => s.id === path.split('/')[2]);
      if (idx >= 0) Object.assign(this.mock.sprints[idx], req.body);
      this.mock.save('sprints');
      return ok(this.mock.sprints[idx]);
    }
    if (path.match(/^\/sprints\/[^/]+$/) && method === 'DELETE') {
      const idx = this.mock.sprints.findIndex(s => s.id === path.split('/')[2]);
      if (idx >= 0) (this.mock.sprints as any[]).splice(idx, 1);
      this.mock.save('sprints');
      return ok(null, 204);
    }

    // ── Tasks ────────────────────────────────────────────────────────────────
    if (path === '/tasks' && method === 'GET') return ok(this.mock.tasks);
    if (path === '/tasks' && method === 'POST') {
      const token = localStorage.getItem(TOKEN_KEY) ?? '';
      const email = this.getEmailFromToken(token);
      const creator = this.mock.users.find(u => u.email === email) ?? this.mock.users[0];
      const assignee = req.body?.assigneeId ? this.mock.users.find(u => u.id === req.body.assigneeId) ?? null : null;
      const sprint = req.body?.sprintId ? this.mock.sprints.find(s => s.id === req.body.sprintId) ?? null : null;
      const project = req.body?.projectId ? this.mock.getProjectById(req.body.projectId) : null;
      const t: any = {
        id: `tk${Date.now()}`, ...req.body,
        projectName: project?.name ?? '',
        sprintName: sprint?.name ?? null,
        assignee,
        createdBy: creator,
        createdAt: new Date().toISOString(), updatedAt: new Date().toISOString(), overdue: false
      };
      (this.mock.tasks as any[]).push(t);
      this.mock.save('tasks');
      return ok(t, 201);
    }
    if (path.match(/^\/tasks\/[^/]+\/comments$/)) return ok([]);
    if (path.match(/^\/tasks\/[^/]+\/activity$/)) return ok([]);
    if (path.match(/^\/tasks\/[^/]+$/) && method === 'GET') return ok(this.mock.getTaskById(path.split('/')[2]));
    if (path.match(/^\/tasks\/[^/]+$/) && (method === 'PUT' || method === 'PATCH')) {
      const idx = this.mock.tasks.findIndex(t => t.id === path.split('/')[2]);
      if (idx >= 0) {
        const assignee = req.body?.assigneeId ? this.mock.users.find(u => u.id === req.body.assigneeId) ?? null : null;
        const sprint = req.body?.sprintId ? this.mock.sprints.find(s => s.id === req.body.sprintId) ?? null : null;
        Object.assign(this.mock.tasks[idx], req.body, {
          assignee,
          sprintName: sprint?.name ?? this.mock.tasks[idx].sprintName,
          updatedAt: new Date().toISOString()
        });
        this.mock.save('tasks');
      }
      return ok(this.mock.tasks[idx]);
    }
    if (path.match(/^\/tasks\/[^/]+$/) && method === 'DELETE') {
      const idx = this.mock.tasks.findIndex(t => t.id === path.split('/')[2]);
      if (idx >= 0) (this.mock.tasks as any[]).splice(idx, 1);
      this.mock.save('tasks');
      return ok(null, 204);
    }

    // ── CI/CD ─────────────────────────────────────────────────────────────────
    if (path === '/cicd/dashboard' && method === 'GET') return ok(this.mock.cicdDashboard);

    if (path === '/cicd/pipelines' && method === 'GET') return ok(this.mock.cicdPipelines);
    if (path === '/cicd/pipelines' && method === 'POST') {
      const p: any = { id: `pl${Date.now()}`, ...req.body, status: 'PENDING', latestBuildNumber: null, latestRunStatus: null, latestTriggeredBy: null, latestStartedAt: null, latestDurationSeconds: null, createdAt: new Date().toISOString(), updatedAt: new Date().toISOString() };
      this.mock.cicdPipelines.push(p);
      this.mock.saveCicd();
      return ok(p, 201);
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+$/) && method === 'DELETE') {
      const pid = path.split('/')[3];
      const idx = this.mock.cicdPipelines.findIndex((p: any) => p.id === pid);
      if (idx >= 0) this.mock.cicdPipelines.splice(idx, 1);
      this.mock.saveCicd();
      return ok(null, 204);
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+$/) && method === 'GET') {
      const pid = path.split('/')[3];
      const p = this.mock.cicdPipelines.find((x: any) => x.id === pid);
      const runs = this.mock.cicdRuns.filter((r: any) => r.pipelineId === pid).slice(0, 10);
      const deployments = this.mock.cicdDeployments.filter((d: any) => d.pipelineId === pid).slice(0, 10);
      return ok({ ...p, recentRuns: runs, recentDeployments: deployments });
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/runs$/) && method === 'GET') {
      const pid = path.split('/')[3];
      return ok(this.mock.cicdRuns.filter((r: any) => r.pipelineId === pid));
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/trigger$/) && method === 'POST') {
      const pid = path.split('/')[3];
      const p = this.mock.cicdPipelines.find((x: any) => x.id === pid);
      const buildNum = (p?.latestBuildNumber ?? 0) + 1;
      const run: any = { id: `run${Date.now()}`, pipelineId: pid, buildNumber: buildNum, status: 'RUNNING', triggeredBy: req.body?.triggeredBy ?? 'manual', commitSha: Math.random().toString(36).slice(2, 10), commitMessage: 'Triggered via NeuroForge Nexus', durationSeconds: null, logUrl: null, startedAt: new Date().toISOString(), finishedAt: null, createdAt: new Date().toISOString(), stages: this.mock.defaultStages() };
      this.mock.cicdRuns.unshift(run);
      if (p) { p.status = 'RUNNING'; p.latestBuildNumber = buildNum; p.latestRunStatus = 'RUNNING'; p.latestTriggeredBy = run.triggeredBy; p.latestStartedAt = run.startedAt; }
      this.mock.saveCicd();
      return ok(run);
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/deploy$/) && method === 'POST') {
      const pid = path.split('/')[3];
      const d: any = { id: `dep${Date.now()}`, pipelineId: pid, ...req.body, status: 'SUCCESS', rolledBackFrom: null, deployedAt: new Date().toISOString(), createdAt: new Date().toISOString() };
      this.mock.cicdDeployments.unshift(d);
      this.mock.saveCicd();
      return ok(d);
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/rollback$/) && method === 'POST') {
      const pid = path.split('/')[3];
      const current = this.mock.cicdDeployments.find((d: any) => d.pipelineId === pid && d.environment === 'PROD');
      const d: any = { id: `dep${Date.now()}`, pipelineId: pid, environment: 'PROD', version: req.body?.targetVersion, deployedBy: req.body?.deployedBy ?? 'manual', status: 'SUCCESS', rolledBackFrom: current?.version ?? null, deployedAt: new Date().toISOString(), createdAt: new Date().toISOString() };
      this.mock.cicdDeployments.unshift(d);
      this.mock.saveCicd();
      return ok(d);
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/deployments$/) && method === 'GET') {
      const pid = path.split('/')[3];
      return ok(this.mock.cicdDeployments.filter((d: any) => d.pipelineId === pid));
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/releases$/) && method === 'GET') {
      const pid = path.split('/')[3];
      return ok(this.mock.cicdReleases.filter((r: any) => r.pipelineId === pid));
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/releases$/) && method === 'POST') {
      const pid = path.split('/')[3];
      const p = this.mock.cicdPipelines.find((x: any) => x.id === pid);
      const r: any = { id: `rel${Date.now()}`, pipelineId: pid, pipelineName: p?.name ?? '', ...req.body, status: 'PENDING', approvalStatus: req.body?.critical ? 'PENDING' : 'NOT_REQUIRED', requestedBy: 'demo', rollbackTarget: false, releasedAt: null, createdAt: new Date().toISOString() };
      this.mock.cicdReleases.unshift(r);
      this.mock.saveCicd();
      return ok(r, 201);
    }
    if (path === '/cicd/deployments' && method === 'GET') return ok(this.mock.cicdDeployments);
    if (path === '/cicd/releases'    && method === 'GET') return ok(this.mock.cicdReleases);
    if (path.match(/^\/cicd\/runs\/[^/]+\/stages$/) && method === 'GET') {
      const runId = path.split('/')[3];
      const run = this.mock.cicdRuns.find((r: any) => r.id === runId);
      return ok(run?.stages ?? []);
    }
    if (path.match(/^\/cicd\/runs\/[^/]+\/console$/) && method === 'GET') {
      const runId = path.split('/')[3];
      const run = this.mock.cicdRuns.find((r: any) => r.id === runId);
      const status = run?.status ?? 'UNKNOWN';
      const lines = [
        `=== Mock CI/CD Run: ${runId} ===`,
        `Status     : ${status}`,
        ``,
        `▶ Job: Build → Test → Docker Push [completed/${status.toLowerCase()}]`,
        `  ✔ Set up job  started: 2024-01-01T00:00:00Z  completed: 2024-01-01T00:00:05Z`,
        `  ✔ Checkout    started: 2024-01-01T00:00:05Z  completed: 2024-01-01T00:00:10Z`,
        `  ✔ Build       started: 2024-01-01T00:00:10Z  completed: 2024-01-01T00:01:00Z`,
        `  ✔ Test        started: 2024-01-01T00:01:00Z  completed: 2024-01-01T00:02:00Z`,
        `  ${status === 'SUCCESS' ? '✔' : '✘'} Docker Push  started: 2024-01-01T00:02:00Z  completed: 2024-01-01T00:02:30Z`,
      ].join('\n');
      return of(new HttpResponse({ status: 200, body: lines }));
    }
    if (path.match(/^\/cicd\/pipelines\/[^/]+\/runs\/[^/]+\/sync$/) && method === 'POST') {
      const parts = path.split('/');
      const runId = parts[5];
      const run = this.mock.cicdRuns.find((r: any) => r.id === runId);
      if (run && run.status === 'RUNNING') {
        run.status = 'SUCCESS';
        run.finishedAt = new Date().toISOString();
        run.durationSeconds = 150;
        const p = this.mock.cicdPipelines.find((x: any) => x.id === run.pipelineId);
        if (p) { p.status = 'SUCCESS'; p.latestRunStatus = 'SUCCESS'; }
        this.mock.saveCicd();
      }
      return ok(run);
    }
    if (path === '/cicd/webhook' && method === 'POST') {
      const payload = req.body;
      const p = this.mock.cicdPipelines.find((x: any) => x.id === payload?.pipelineId);
      if (p) { p.status = payload.status; p.latestBuildNumber = payload.buildNumber; p.latestRunStatus = payload.status; }
      this.mock.saveCicd();
      return ok({ buildNumber: payload?.buildNumber, status: payload?.status });
    }

    // Catch-all: return empty 200 so nothing leaks to the real server
    console.warn(`[MockInterceptor] Unhandled: ${method} ${path}`);
    return ok(null);
  }

  private parseParams(urlWithParams: string): Record<string, string> {
    const qIndex = urlWithParams.indexOf('?');
    if (qIndex === -1) return {};
    return Object.fromEntries(new URLSearchParams(urlWithParams.slice(qIndex + 1)));
  }

  private getEmailFromToken(token: string): string {
    try {
      return JSON.parse(atob(token.split('.')[1])).email ?? '';
    } catch { return ''; }
  }

  private getRoleFromToken(token: string): string {
    try {
      return (JSON.parse(atob(token.split('.')[1])).roles ?? ['ADMIN'])[0];
    } catch { return 'ADMIN'; }
  }

  private buildRoleInfo(user: any) {
    const info: Record<string, any> = {
      ADMIN: { roleDisplayName: 'System Administrator', roleDescription: 'Full system access with all privileges.', responsibilities: ['Manage users', 'Configure system', 'Oversee all projects'], accessibleModules: ['Dashboard', 'Projects', 'Teams', 'Sprints', 'Tasks', 'Users', 'Kanban'], permissions: ['CREATE_PROJECT', 'DELETE_PROJECT', 'MANAGE_USERS', 'VIEW_ALL_PROJECTS'], restrictions: [], approvalRequirements: [], workflowDescription: 'Admins have unrestricted access to all system features.' },
      PROJECT_MANAGER: { roleDisplayName: 'Project Manager', roleDescription: 'Manages projects, teams, and sprints.', responsibilities: ['Create and manage projects', 'Assign team members', 'Plan sprints'], accessibleModules: ['Dashboard', 'Projects', 'Teams', 'Sprints', 'Tasks', 'Kanban'], permissions: ['CREATE_PROJECT', 'UPDATE_PROJECT', 'MANAGE_MEMBERS', 'CREATE_SPRINT'], restrictions: ['Cannot delete projects', 'Cannot manage users'], approvalRequirements: [], workflowDescription: 'Project Managers oversee project lifecycle and team coordination.' },
      DEVELOPER: { roleDisplayName: 'Developer', roleDescription: 'Implements features and fixes bugs.', responsibilities: ['Implement assigned tasks', 'Write unit tests', 'Code reviews'], accessibleModules: ['Dashboard', 'Projects', 'Sprints', 'Tasks', 'Kanban'], permissions: ['VIEW_ASSIGNED_PROJECTS', 'UPDATE_TASK_STATUS', 'CREATE_COMMENTS'], restrictions: ['Cannot create projects', 'Cannot manage users'], approvalRequirements: ['Task completion requires review'], workflowDescription: 'Developers work on tasks within assigned sprints.' },
    };
    const roleInfo = info[user.role] ?? info['DEVELOPER'];
    return { userId: user.id, fullName: user.fullName, email: user.email, assignedRole: user.role, ...roleInfo, lastUpdated: new Date().toISOString() };
  }
}

function ok(body: any, status = 200): Observable<HttpEvent<any>> {
  return of(new HttpResponse({ status, body }));
}
