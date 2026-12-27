import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { LifecycleComponent } from './features/lifecycle/lifecycle.component';
import { OperationsComponent } from './features/operations/operations.component';
import { AuthGuard } from './core/guards/auth.guard';

import { LoginComponent } from './features/auth/login/login.component';
import { RegisterComponent } from './features/auth/register/register.component';
import { AdminLoginComponent } from './features/auth/admin-login/admin-login.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { ProjectsComponent } from './features/projects/projects.component';
import { ProjectCreateComponent } from './features/projects/project-create/project-create.component';
import { ProjectDetailComponent } from './features/projects/project-detail/project-detail.component';
import { TeamsComponent } from './features/teams/teams.component';
import { TeamDetailComponent } from './features/teams/team-detail/team-detail.component';
import { SprintsComponent } from './features/sprints/sprints.component';
import { SprintBoardComponent } from './features/sprints/sprint-board/sprint-board.component';
import { SprintDetailComponent } from './features/sprints/sprint-detail/sprint-detail.component';
import { SprintAnalyticsComponent } from './features/sprints/sprint-analytics/sprint-analytics.component';
import { TasksComponent } from './features/tasks/tasks.component';
import { TaskDetailComponent } from './features/tasks/task-detail/task-detail.component';
import { KanbanComponent } from './features/kanban/kanban.component';
import { UsersComponent } from './features/users/users.component';
import { RoleInformationComponent } from './features/role-information/role-information.component';
import { ProfilePermissionsComponent } from './features/profile/profile-permissions.component';
import { AuditLogComponent } from './features/admin/audit-log/audit-log.component';
import { RolesComponent } from './features/admin/roles/roles.component';
import { CicdComponent } from './features/admin/cicd/cicd.component';
import { CicdDashboardComponent } from './features/cicd/cicd-dashboard/cicd-dashboard.component';
import { PipelineListComponent } from './features/cicd/pipeline-list/pipeline-list.component';
import { ReleaseHistoryComponent } from './features/cicd/release-history/release-history.component';
import { ReportsComponent } from './features/admin/reports/reports.component';
import { SettingsComponent } from './features/admin/settings/settings.component';
import { SplashComponent } from './shared/components/splash/splash.component';

const routes: Routes = [
  { path: '', component: SplashComponent, pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'admin-login', component: AdminLoginComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'role-information', component: RoleInformationComponent },
  { path: 'dashboard', component: DashboardComponent, canActivate: [AuthGuard] },
  { path: 'projects', component: ProjectsComponent, canActivate: [AuthGuard] },
  { path: 'projects/new', component: ProjectCreateComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN', 'PROJECT_MANAGER'] } },
  { path: 'projects/:id/lifecycle', component: LifecycleComponent, canActivate: [AuthGuard] },
  { path: 'projects/:id', component: ProjectDetailComponent, canActivate: [AuthGuard] },
  { path: 'teams', component: TeamsComponent, canActivate: [AuthGuard] },
  { path: 'teams/:id', component: TeamDetailComponent, canActivate: [AuthGuard] },
  { path: 'sprints', component: SprintsComponent, canActivate: [AuthGuard] },
  { path: 'board', component: SprintBoardComponent, canActivate: [AuthGuard] },
  { path: 'sprints/:id', component: SprintDetailComponent, canActivate: [AuthGuard] },
  { path: 'sprints/:id/analytics', component: SprintAnalyticsComponent, canActivate: [AuthGuard] },
  { path: 'tasks', component: TasksComponent, canActivate: [AuthGuard] },
  { path: 'tasks/:id', component: TaskDetailComponent, canActivate: [AuthGuard] },
  { path: 'kanban', component: KanbanComponent, canActivate: [AuthGuard] },
  { path: 'users', component: UsersComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'admin/audit-log', component: AuditLogComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'admin/roles', component: RolesComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'admin/cicd', component: CicdComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN', 'DEVOPS_ENGINEER', 'PROJECT_MANAGER', 'DEVELOPER'] } },
  { path: 'cicd/dashboard', component: CicdDashboardComponent, canActivate: [AuthGuard] },
  { path: 'cicd/pipelines', component: PipelineListComponent, canActivate: [AuthGuard] },
  { path: 'cicd/releases',  component: ReleaseHistoryComponent, canActivate: [AuthGuard] },
  { path: 'admin/reports', component: ReportsComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'admin/settings', component: SettingsComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'profile/permissions', component: ProfilePermissionsComponent, canActivate: [AuthGuard] },
  { path: 'ops/health', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'health' } },
  { path: 'ops/resources', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'resources' } },
  { path: 'ops/slots', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'slots' } },
  { path: 'ops/alerts', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'alerts' } },
  { path: 'ops/stream', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'stream', roles: ['ADMIN', 'DEVOPS_ENGINEER'] } },
  { path: 'ops/deployments', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'deployments' } },
  { path: 'ops/rollbacks', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'rollbacks' } },
  { path: 'ops/events', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'events' } },
  { path: 'ops/logs', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'logs' , roles: ['ADMIN', 'DEVOPS_ENGINEER'] } },
  { path: 'ops/integrations', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'integrations' , roles: ['ADMIN', 'DEVOPS_ENGINEER'] } },
  { path: 'ops/approvals', component: OperationsComponent, canActivate: [AuthGuard], data: { page: 'approvals' } },
  { path: '**', redirectTo: 'login' }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}

