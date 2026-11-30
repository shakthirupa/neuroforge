import { NgModule, APP_INITIALIZER } from '@angular/core';
import { BrowserModule } from '@angular/platform-browser';
import { ReactiveFormsModule, FormsModule } from '@angular/forms';
import { HttpClientModule, HTTP_INTERCEPTORS } from '@angular/common/http';
import { DatePipe, DecimalPipe } from '@angular/common';
import { DragDropModule } from '@angular/cdk/drag-drop';

import { AppRoutingModule } from './app-routing-module';
import { App } from './app';

import { AuthService } from './core/services/auth.service';
import { AuthInterceptor } from './core/interceptors/auth.interceptor';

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
import { SidebarComponent } from './shared/components/sidebar/sidebar.component';
import { NotificationComponent } from './shared/components/notification/notification.component';
import { SplashComponent } from './shared/components/splash/splash.component';

function initAuth(authService: AuthService) {
  return () => authService.initialize();
}

@NgModule({
  declarations: [
    App,
    LoginComponent,
    RegisterComponent,
    DashboardComponent,
    ProjectsComponent,
    ProjectCreateComponent,
    ProjectDetailComponent,
    TeamsComponent,
    TeamDetailComponent,
    SprintsComponent,
    SprintDetailComponent,
    SprintAnalyticsComponent,
    TasksComponent,
    TaskDetailComponent,
    KanbanComponent,
    UsersComponent,
    RoleInformationComponent,
    ProfilePermissionsComponent,
    SidebarComponent,
    NotificationComponent,
    SplashComponent
  ],
  imports: [
    BrowserModule,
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
      useClass: AuthInterceptor,
      multi: true
    }
  ],
  bootstrap: [App]
})
export class AppModule {}
