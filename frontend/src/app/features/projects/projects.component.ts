import { Component, OnInit } from '@angular/core';
import { ProjectService } from '../../core/services/project.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { Project, ProjectStatus } from '../../core/models/models';

@Component({
  selector: 'app-projects',
  standalone: false,
  templateUrl: './projects.component.html',
  styleUrls: ['./projects.component.css']
})
export class ProjectsComponent implements OnInit {
  projects: Project[] = [];
  filtered: Project[] = [];
  search = '';
  statusFilter = '';
  loading = true;
  statuses: ProjectStatus[] = ['PLANNING', 'ACTIVE', 'ON_HOLD', 'COMPLETED'];

  constructor(
    public auth: AuthService,
    private projectService: ProjectService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.projectService.getAll().subscribe({
      next: (projects: Project[]) => { this.projects = projects; this.applyFilter(); this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  applyFilter(): void {
    this.filtered = this.projects.filter(p => {
      const matchSearch = !this.search || p.name.toLowerCase().includes(this.search.toLowerCase());
      const matchStatus = !this.statusFilter || p.status === this.statusFilter;
      return matchSearch && matchStatus;
    });
  }

  delete(id: string): void {
    if (!confirm('Delete this project?')) return;
    this.projectService.delete(id).subscribe({
      next: () => {
        this.projects = this.projects.filter(p => p.id !== id);
        this.applyFilter();
        this.notify.success('Project deleted.');
      },
      error: () => this.notify.error('Failed to delete project.')
    });
  }

  get canCreate(): boolean {
    return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER');
  }

  get canDelete(): boolean {
    return this.auth.hasRole('ADMIN');
  }
}
