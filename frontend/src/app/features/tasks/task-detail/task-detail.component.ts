import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TaskService } from '../../../core/services/task.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { Task, TaskComment, TaskActivity, TaskStatus } from '../../../core/models/models';

@Component({
  selector: 'app-task-detail',
  standalone: false,
  templateUrl: './task-detail.component.html',
  styleUrls: ['./task-detail.component.css']
})
export class TaskDetailComponent implements OnInit {
  task: Task | null = null;
  comments: TaskComment[] = [];
  activity: TaskActivity[] = [];
  loading = true;
  newComment = '';
  submittingComment = false;

  statuses: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'TESTING', 'DONE', 'BLOCKED'];

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public auth: AuthService,
    private taskService: TaskService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.taskService.getById(id).subscribe({
      next: t => { this.task = t; this.loading = false; },
      error: () => { this.loading = false; this.router.navigate(['/tasks']); }
    });
    this.taskService.getComments(id).subscribe(c => this.comments = c);
    this.taskService.getActivity(id).subscribe(a => this.activity = a);
  }

  changeStatus(status: TaskStatus): void {
    if (!this.task) return;
    this.taskService.updateStatus(this.task.id, status).subscribe({
      next: t => {
        this.task = t;
        this.notify.success('Status updated.');
        this.taskService.getActivity(t.id).subscribe(a => this.activity = a);
      },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to update status.')
    });
  }

  submitComment(): void {
    if (!this.newComment.trim() || !this.task) return;
    this.submittingComment = true;
    this.taskService.addComment(this.task.id, this.newComment).subscribe({
      next: c => {
        this.comments.push(c);
        this.newComment = '';
        this.submittingComment = false;
        this.taskService.getActivity(this.task!.id).subscribe(a => this.activity = a);
      },
      error: () => { this.notify.error('Failed to add comment.'); this.submittingComment = false; }
    });
  }

  priorityClass(p: string): string {
    return { LOW: 'low', MEDIUM: 'medium', HIGH: 'high', CRITICAL: 'critical' }[p] ?? '';
  }

  statusClass(s: string): string {
    const map: Record<string, string> = {
      TODO: 'planning', IN_PROGRESS: 'active', IN_REVIEW: 'review',
      TESTING: 'testing', DONE: 'completed', BLOCKED: 'blocked'
    };
    return map[s] ?? '';
  }

  canChangeStatus(): boolean {
    if (!this.task) return false;
    if (this.auth.hasRole('ADMIN', 'PROJECT_MANAGER')) return true;
    // Developers/Testers can only update their own tasks
    const userId = this.auth.userId;
    return !!userId && this.task.assignee?.id === userId;
  }

  actionLabel(action: string): string {
    const labels: Record<string, string> = {
      CREATED: '✨ Created', STATUS_CHANGED: '🔄 Status changed',
      ASSIGNED: '👤 Assigned', COMMENTED: '💬 Commented'
    };
    return labels[action] ?? action;
  }
}
