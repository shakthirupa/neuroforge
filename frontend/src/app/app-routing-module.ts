import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { AuthGuard } from './core/guards/auth.guard';

import { LoginComponent } from './features/auth/login/login.component';
import { RegisterComponent } from './features/auth/register/register.component';
import { DashboardComponent } from './features/dashboard/dashboard.component';
import { ProjectsComponent } from './features/projects/projects.component';
import { ProjectCreateComponent } from './features/projects/project-create/project-create.component';
import { ProjectDetailComponent } from './features/projects/project-detail/project-detail.component';
import { TeamsComponent } from './features/teams/teams.component';
import { TeamDetailComponent } from './features/teams/team-detail/team-detail.component';
import { SprintsComponent } from './features/sprints/sprints.component';
import { SprintDetailComponent } from './features/sprints/sprint-detail/sprint-detail.component';
import { SprintAnalyticsComponent } from './features/sprints/sprint-analytics/sprint-analytics.component';
import { TasksComponent } from './features/tasks/tasks.component';
import { TaskDetailComponent } from './features/tasks/task-detail/task-detail.component';
import { KanbanComponent } from './features/kanban/kanban.component';
import { UsersComponent } from './features/users/users.component';
import { RoleInformationComponent } from './features/role-information/role-information.component';
import { ProfilePermissionsComponent } from './features/profile/profile-permissions.component';
import { SplashComponent } from './shared/components/splash/splash.component';

const routes: Routes = [
  { path: '', component: SplashComponent, pathMatch: 'full' },
  { path: 'login', component: LoginComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'role-information', component: RoleInformationComponent },
  { path: 'dashboard', component: DashboardComponent, canActivate: [AuthGuard] },
  { path: 'projects', component: ProjectsComponent, canActivate: [AuthGuard] },
  { path: 'projects/new', component: ProjectCreateComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN', 'PROJECT_MANAGER'] } },
  { path: 'projects/:id', component: ProjectDetailComponent, canActivate: [AuthGuard] },
  { path: 'teams', component: TeamsComponent, canActivate: [AuthGuard] },
  { path: 'teams/:id', component: TeamDetailComponent, canActivate: [AuthGuard] },
  { path: 'sprints', component: SprintsComponent, canActivate: [AuthGuard] },
  { path: 'sprints/:id', component: SprintDetailComponent, canActivate: [AuthGuard] },
  { path: 'sprints/:id/analytics', component: SprintAnalyticsComponent, canActivate: [AuthGuard] },
  { path: 'tasks', component: TasksComponent, canActivate: [AuthGuard] },
  { path: 'tasks/:id', component: TaskDetailComponent, canActivate: [AuthGuard] },
  { path: 'kanban', component: KanbanComponent, canActivate: [AuthGuard] },
  { path: 'users', component: UsersComponent, canActivate: [AuthGuard], data: { roles: ['ADMIN'] } },
  { path: 'profile/permissions', component: ProfilePermissionsComponent, canActivate: [AuthGuard] },
  { path: '**', redirectTo: 'login' }
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}
