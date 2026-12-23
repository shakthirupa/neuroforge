import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { SprintService } from '../../../core/services/sprint.service';
import { TaskService } from '../../../core/services/task.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { Sprint, Task } from '../../../core/models/models';

@Component({
  selector: 'app-sprint-detail',
  standalone: false,
  templateUrl: './sprint-detail.component.html',
  styleUrls: ['./sprint-detail.component.css']
})
export class SprintDetailComponent implements OnInit {
  sprint: Sprint | null = null;
  tasks: Task[] = [];
  loading = true;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public auth: AuthService,
    private sprintService: SprintService,
    private taskService: TaskService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.sprintService.getById(id).subscribe({
      next: s => { this.sprint = s; this.loading = false; },
      error: () => { this.loading = false; this.router.navigate(['/sprints']); }
    });
    this.taskService.getAll({ sprintId: id }).subscribe(t => this.tasks = t);
  }

  startSprint(): void {
    if (!this.sprint) return;
    this.sprintService.start(this.sprint.id).subscribe({
      next: s => { this.sprint = s; this.notify.success('Sprint started.'); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to start sprint.')
    });
  }

  completeSprint(): void {
    if (!this.sprint || !confirm('Mark this sprint as completed?')) return;
    this.sprintService.complete(this.sprint.id).subscribe({
      next: s => { this.sprint = s; this.notify.success('Sprint completed.'); },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to complete sprint.')
    });
  }

  get overdueTasks(): Task[] {
    return this.tasks.filter(t => t.overdue);
  }

  get totalStoryPoints(): number {
    return this.tasks.reduce((sum, t) => sum + (t.storyPoints ?? 0), 0);
  }

  get completedStoryPoints(): number {
    return this.tasks
      .filter(t => t.status === 'DONE')
      .reduce((sum, t) => sum + (t.storyPoints ?? 0), 0);
  }

  statusClass(s: string): string {
    return { PLANNED: 'planning', ACTIVE: 'active', COMPLETED: 'completed', CANCELLED: 'cancelled' }[s] ?? '';
  }

  priorityClass(p: string): string {
    return { LOW: 'low', MEDIUM: 'medium', HIGH: 'high', CRITICAL: 'critical' }[p] ?? '';
  }

  get canManage(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER', 'SCRUM_MASTER'); }
}
