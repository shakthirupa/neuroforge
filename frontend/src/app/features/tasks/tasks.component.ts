import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { TaskService } from '../../core/services/task.service';
import { ProjectService } from '../../core/services/project.service';
import { SprintService } from '../../core/services/sprint.service';
import { UserService } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { MockDataService } from '../../core/services/mock-data.service';
import { Task, Project, Sprint, UserProfile, TaskStatus, Priority } from '../../core/models/models';

@Component({
  selector: 'app-tasks',
  standalone: false,
  templateUrl: './tasks.component.html',
  styleUrls: ['./tasks.component.css']
})
export class TasksComponent implements OnInit {
  tasks: Task[] = [];
  projects: Project[] = [];
  sprints: Sprint[] = [];
  users: UserProfile[] = [];
  loading = true;
  showForm = false;
  editingTask: Task | null = null;
  form!: FormGroup;

  filterProjectId = '';
  filterSprintId = '';
  filterStatus = '';
  filterPriority = '';
  filterSearch = '';

  statuses: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'TESTING', 'DONE', 'BLOCKED'];
  priorities: Priority[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

  constructor(
    public auth: AuthService,
    private taskService: TaskService,
    private projectService: ProjectService,
    private sprintService: SprintService,
    private userService: UserService,
    private notify: NotificationService,
    private router: Router,
    private fb: FormBuilder,
    public mockData: MockDataService
  ) {}

  ngOnInit(): void {
    this.initForm();
    this.projectService.getAll().subscribe(p => this.projects = p);
    this.sprintService.getAll().subscribe(s => this.sprints = s);
    this.userService.getAll().subscribe(u => this.users = u);
    this.load();
  }

  initForm(task?: Task): void {
    this.form = this.fb.group({
      title: [task?.title ?? '', Validators.required],
      description: [task?.description ?? ''],
      projectId: [task?.projectId ?? '', Validators.required],
      sprintId: [task?.sprintId ?? ''],
      teamId: [''],
      assigneeId: [task?.assignee?.id ?? ''],
      priority: [task?.priority ?? 'MEDIUM', Validators.required],
      status: [task?.status ?? 'TODO'],
      dueDate: [task?.dueDate ?? ''],
      storyPoints: [task?.storyPoints ?? ''],
      estimatedHours: [task?.estimatedHours ?? ''],
      actualHours: [task?.actualHours ?? '']
    });
  }

  load(): void {
    this.loading = true;
    this.taskService.getAll({
      projectId: this.filterProjectId || undefined,
      sprintId: this.filterSprintId || undefined,
      status: (this.filterStatus as TaskStatus) || undefined,
      priority: (this.filterPriority as Priority) || undefined,
      search: this.filterSearch || undefined
    }).subscribe({
      next: t => { this.tasks = t; this.loading = false; },
      error: () => this.loading = false
    });
  }

  openCreate(): void {
    this.editingTask = null;
    this.initForm();
    this.showForm = true;
  }

  openEdit(task: Task): void {
    this.editingTask = task;
    this.initForm(task);
    this.showForm = true;
  }

  submit(): void {
    if (this.form.invalid) return;
    const val = this.form.value;
    const req = {
      title: val.title, description: val.description,
      projectId: val.projectId,
      sprintId: val.sprintId || undefined,
      assigneeId: val.assigneeId || undefined,
      priority: val.priority, status: val.status,
      dueDate: val.dueDate || undefined,
      storyPoints: val.storyPoints ? +val.storyPoints : undefined,
      estimatedHours: val.estimatedHours ? +val.estimatedHours : undefined,
      actualHours: val.actualHours ? +val.actualHours : undefined
    };
    const op = this.editingTask
      ? this.taskService.update(this.editingTask.id, req)
      : this.taskService.create(req);
    op.subscribe({
      next: () => { this.notify.success(this.editingTask ? 'Task updated.' : 'Task created.'); this.showForm = false; this.load(); },
      error: (e) => this.notify.error(e?.error?.detail || 'Operation failed.')
    });
  }

  delete(task: Task): void {
    if (!confirm(`Delete task "${task.title}"?`)) return;
    this.taskService.delete(task.id).subscribe({
      next: () => { this.notify.success('Task deleted.'); this.load(); },
      error: () => this.notify.error('Failed to delete task.')
    });
  }

  viewDetail(id: string): void { this.router.navigate(['/tasks', id]); }

  sprintsForProject(projectId: string): Sprint[] {
    return this.sprints.filter(s => s.projectId === projectId);
  }

  teamsForProject(projectId: string): any[] {
    if (!projectId) return this.mockData.teams;
    return this.mockData.teams.filter(t => t.projectId === projectId || !t.projectId);
  }

  usersForTeam(teamId: string): UserProfile[] {
    if (!teamId) return this.users;
    const members = this.mockData.teamMembers.filter(m => m.teamId === teamId).map(m => m.user.id);
    return this.users.filter(u => members.includes(u.id));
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

  get canManage(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER'); }
}
