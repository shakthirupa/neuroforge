import { Component } from '@angular/core';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { ThemeService } from '../../../core/services/theme.service';

@Component({
  selector: 'app-sidebar',
  standalone: false,
  templateUrl: './sidebar.component.html',
  styleUrls: ['./sidebar.component.css']
})
export class SidebarComponent {
  constructor(public auth: AuthService, public theme: ThemeService, private router: Router) {}

  logout(): void { this.auth.logout(); }

  get isAdmin(): boolean { return this.auth.hasRole('ADMIN'); }
  get isPM(): boolean { return this.auth.hasRole('PROJECT_MANAGER'); }
  get isDevOps(): boolean { return this.auth.hasRole('DEVOPS_ENGINEER'); }
  get canManageProjects(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER'); }
}
