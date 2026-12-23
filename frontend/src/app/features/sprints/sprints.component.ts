import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { SprintService } from '../../core/services/sprint.service';
import { ProjectService } from '../../core/services/project.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { Sprint, Project, SprintStatus } from '../../core/models/models';

@Component({
  selector: 'app-sprints',
  standalone: false,
  templateUrl: './sprints.component.html',
  styleUrls: ['./sprints.component.css']
})
export class SprintsComponent implements OnInit {
  sprints: Sprint[] = [];
  projects: Project[] = [];
  loading = true;
  showForm = false;
  editingSprint: Sprint | null = null;
  filterProjectId = '';
  form!: FormGroup;

  constructor(
    public auth: AuthService,
    private sprintService: SprintService,
    private projectService: ProjectService,
    private notify: NotificationService,
    private router: Router,
    private fb: FormBuilder
  ) {}

  ngOnInit(): void {
    this.initForm();
    this.projectService.getAll().subscribe(p => this.projects = p);
    this.load();
  }

  initForm(sprint?: Sprint): void {
    this.form = this.fb.group({
      name: [sprint?.name ?? '', Validators.required],
      description: [sprint?.description ?? ''],
      goal: [sprint?.goal ?? ''],
      projectId: [sprint?.projectId ?? '', Validators.required],
      startDate: [sprint?.startDate ?? ''],
      endDate: [sprint?.endDate ?? '']
    });
  }

  load(): void {
    this.loading = true;
    this.sprintService.getAll(this.filterProjectId || undefined).subscribe({
      next: s => { this.sprints = s; this.loading = false; },
      error: () => this.loading = false
    });
  }

  openCreate(): void {
    this.editingSprint = null;
    this.initForm();
    this.showForm = true;
  }

  openEdit(sprint: Sprint): void {
    this.editingSprint = sprint;
    this.initForm(sprint);
    this.showForm = true;
  }

  submit(): void {
    if (this.form.invalid) return;
    const val = this.form.value;
    const req = {
      name: val.name, description: val.description, goal: val.goal,
      projectId: val.projectId,
      startDate: val.startDate || undefined,
      endDate: val.endDate || undefined
    };
    const op = this.editingSprint
      ? this.sprintService.update(this.editingSprint.id, req)
      : this.sprintService.create(req);
    op.subscribe({
      next: () => { this.notify.success(this.editingSprint ? 'Sprint updated.' : 'Sprint created.'); this.showForm = false; this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Operation failed.')
    });
  }

  startSprint(sprint: Sprint): void {
    this.sprintService.start(sprint.id).subscribe({
      next: () => { this.notify.success('Sprint started.'); this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to start sprint.')
    });
  }

  completeSprint(sprint: Sprint): void {
    if (!confirm('Mark this sprint as completed?')) return;
    this.sprintService.complete(sprint.id).subscribe({
      next: () => { this.notify.success('Sprint completed.'); this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to complete sprint.')
    });
  }

  cancelSprint(sprint: Sprint): void {
    if (!confirm(`Cancel sprint "${sprint.name}"?`)) return;
    this.sprintService.cancel(sprint.id).subscribe({
      next: () => { this.notify.success('Sprint cancelled.'); this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to cancel sprint.')
    });
  }

  delete(sprint: Sprint): void {
    if (!confirm(`Delete sprint "${sprint.name}"?`)) return;
    this.sprintService.delete(sprint.id).subscribe({
      next: () => { this.notify.success('Sprint deleted.'); this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to delete sprint.')
    });
  }

  viewDetail(id: string): void { this.router.navigate(['/sprints', id]); }

  viewAnalytics(id: string): void { this.router.navigate(['/sprints', id, 'analytics']); }

  statusClass(s: SprintStatus): string {
    return { PLANNED: 'planning', ACTIVE: 'active', COMPLETED: 'completed', CANCELLED: 'cancelled' }[s] ?? '';
  }

  get canManage(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER', 'SCRUM_MASTER'); }
}
