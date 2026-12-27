import { NgModule, APP_INITIALIZER } from '@angular/core';
import { OAuthModule } from 'angular-oauth2-oidc';
import { BrowserModule } from '@angular/platform-browser';
import { ReactiveFormsModule, FormsModule } from '@angular/forms';
import { HttpClientModule, HTTP_INTERCEPTORS } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { DragDropModule } from '@angular/cdk/drag-drop';

import { LifecycleComponent } from './features/lifecycle/lifecycle.component';
import { OperationsComponent } from './features/operations/operations.component';
import { MetricsHistoryComponent } from './features/operations/metrics-history.component';
import { AppRoutingModule } from './app-routing-module';
import { App } from './app';

import { AuthService } from './core/services/auth.service';
import { AuthInterceptor } from './core/interceptors/auth.interceptor';
import { MockInterceptor } from './core/interceptors/mock.interceptor';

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
import { SidebarComponent } from './shared/components/sidebar/sidebar.component';
import { NotificationComponent } from './shared/components/notification/notification.component';
import { SplashComponent } from './shared/components/splash/splash.component';

function initAuth(authService: AuthService) {
  return () => authService.initialize();
}

@NgModule({
  declarations: [
    App,
    OperationsComponent,
    MetricsHistoryComponent,
    LifecycleComponent,
    LoginComponent,
    RegisterComponent,
    AdminLoginComponent,
    DashboardComponent,
    ProjectsComponent,
    ProjectCreateComponent,
    ProjectDetailComponent,
    TeamsComponent,
    TeamDetailComponent,
    SprintsComponent,
    SprintBoardComponent,
    SprintDetailComponent,
    SprintAnalyticsComponent,
    TasksComponent,
    TaskDetailComponent,
    KanbanComponent,
    UsersComponent,
    RoleInformationComponent,
    ProfilePermissionsComponent,
    AuditLogComponent,
    RolesComponent,
    CicdComponent,
    CicdDashboardComponent,
    PipelineListComponent,
    ReleaseHistoryComponent,
    ReportsComponent,
    SettingsComponent,
    SidebarComponent,
    NotificationComponent,
    SplashComponent
  ],
  imports: [
    BrowserModule,
    OAuthModule.forRoot(),
    ReactiveFormsModule,
    FormsModule,
    HttpClientModule,
    DragDropModule,
    AppRoutingModule
  ],
  providers: [
    DatePipe,
    DecimalPipe,
    {
      provide: APP_INITIALIZER,
      useFactory: initAuth,
      deps: [AuthService],
      multi: true
    },
    {
      provide: HTTP_INTERCEPTORS,
      useClass: MockInterceptor,
      multi: true
    },
    {
      provide: HTTP_INTERCEPTORS,
      useClass: AuthInterceptor,
      multi: true
    }
  ],
  bootstrap: [App]
})
export class AppModule {}

