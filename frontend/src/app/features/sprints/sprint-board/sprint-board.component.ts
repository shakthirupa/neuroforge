import { Component, OnInit, OnDestroy, ElementRef, ViewChild } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { CdkDragDrop, moveItemInArray, transferArrayItem } from '@angular/cdk/drag-drop';
import { SprintService } from '../../../core/services/sprint.service';
import { TaskService } from '../../../core/services/task.service';
import { ProjectService } from '../../../core/services/project.service';
import { UserService } from '../../../core/services/user.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { Sprint, Task, TaskStatus, Project, UserProfile, BurndownChart } from '../../../core/models/models';
import { Chart, registerables } from 'chart.js';

Chart.register(...registerables);

interface KanbanCol { status: TaskStatus; label: string; tasks: Task[]; color: string; }

@Component({
  selector: 'app-sprint-board',
  standalone: false,
  templateUrl: './sprint-board.component.html',
  styleUrls: ['./sprint-board.component.css']
})
export class SprintBoardComponent implements OnInit, OnDestroy {
  @ViewChild('burndownCanvas') burndownCanvas!: ElementRef<HTMLCanvasElement>;

  projects: Project[] = [];
  sprints: Sprint[] = [];
  users: UserProfile[] = [];
  activeSprint: Sprint | null = null;
  burndown: BurndownChart | null = null;

  columns: KanbanCol[] = [
    { status: 'TODO',        label: 'To Do',      tasks: [], color: '#4a7a9b' },
    { status: 'IN_PROGRESS', label: 'In Progress', tasks: [], color: '#00d4ff' },
    { status: 'IN_REVIEW',   label: 'In Review',   tasks: [], color: '#b388ff' },
    { status: 'DONE',        label: 'Done',        tasks: [], color: '#00c896' }
  ];

  filterProjectId = '';
  filterSprintId  = '';
  filterSearch    = '';
  filterPriority  = '';
  filterAssignee  = '';

  view: 'kanban' | 'list' = 'kanban';
  loading = true;
  showSprintForm = false;
  showTaskForm   = false;
  editingSprint: Sprint | null = null;
  editingTask: Task | null = null;

  sprintForm!: FormGroup;
  taskForm!: FormGroup;

  private burndownChart: Chart | null = null;

  get columnIds(): string[] { return this.columns.map(c => c.status); }
  get allTasks(): Task[] { return this.columns.flatMap(c => c.tasks); }
  get canManage(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER', 'SCRUM_MASTER'); }
  get sprintProgress(): number {
    if (!this.activeSprint?.totalStoryPoints) return 0;
    return Math.round(this.activeSprint.completedStoryPoints / this.activeSprint.totalStoryPoints * 100);
  }
  get daysLeft(): number {
    if (!this.activeSprint?.endDate) return 0;
    return Math.max(0, Math.ceil((new Date(this.activeSprint.endDate).getTime() - Date.now()) / 86400000));
  }

  constructor(
    public auth: AuthService,
    private fb: FormBuilder,
    private sprintService: SprintService,
    private taskService: TaskService,
    private projectService: ProjectService,
    private userService: UserService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.initForms();
    this.projectService.getAll().subscribe(p => { this.projects = p; });
    this.userService.getAll().subscribe(u => this.users = u);
    this.loadSprints();
  }

  private initForms(): void {
    this.sprintForm = this.fb.group({
      name: ['', Validators.required], goal: [''], description: [''],
      projectId: ['', Validators.required], startDate: [''], endDate: ['']
    });
    this.taskForm = this.fb.group({
      title: ['', Validators.required], description: [''],
      projectId: ['', Validators.required], sprintId: [''],
      assigneeId: [''], priority: ['MEDIUM', Validators.required],
      status: ['TODO'], storyPoints: [null], dueDate: ['']
    });
  }

  loadSprints(): void {
    this.sprintService.getAll(this.filterProjectId || undefined).subscribe(sprints => {
      this.sprints = sprints;
      const active = sprints.find(s => s.status === 'ACTIVE');
      if (active) {
        this.activeSprint = active;
        if (!this.filterSprintId) this.filterSprintId = active.id;
        this.loadBurndown(active.id);
      }
      this.loadTasks();
    });
  }

  loadTasks(): void {
    this.loading = true;
    this.taskService.getAll({
      projectId:  this.filterProjectId || undefined,
      sprintId:   this.filterSprintId  || undefined,
      assigneeId: this.filterAssignee  || undefined,
      priority:   (this.filterPriority as any) || undefined,
      search:     this.filterSearch    || undefined
    }).subscribe({
      next: tasks => {
        this.columns.forEach(c => c.tasks = []);
        tasks.forEach(t => { const col = this.columns.find(c => c.status === t.status); if (col) col.tasks.push(t); });
        this.loading = false;
      },
      error: () => this.loading = false
    });
  }

  private loadBurndown(sprintId: string): void {
    this.sprintService.getBurndown(sprintId).subscribe({
      next: b => { this.burndown = b; setTimeout(() => this.renderBurndown(), 150); },
      error: () => {}
    });
  }

  private renderBurndown(): void {
    if (!this.burndown?.points?.length || !this.burndownCanvas) return;
    const pts = this.burndown.points;
    if (this.burndownChart) this.burndownChart.destroy();
    this.burndownChart = new Chart(this.burndownCanvas.nativeElement, {
      type: 'line',
      data: {
        labels: pts.map(p => p.date),
        datasets: [
          { label: 'Ideal', data: pts.map(p => p.idealRemaining), borderColor: 'rgba(0,212,255,0.35)',
            borderDash: [5, 4], borderWidth: 1.5, pointRadius: 0, fill: false, tension: 0 } as any,
          { label: 'Actual', data: pts.filter(p => p.actualRemaining >= 0).map(p => ({ x: p.date, y: p.actualRemaining })),
            borderColor: '#ff6b6b', backgroundColor: 'rgba(255,107,107,0.07)', borderWidth: 2,
            pointRadius: 3, pointBackgroundColor: '#ff6b6b', fill: true, tension: 0.3 } as any
        ]
      },
      options: {
        responsive: true, maintainAspectRatio: false,
        plugins: { legend: { labels: { color: '#4a7a9b', font: { size: 11 } } } },
        scales: {
          x: { ticks: { color: '#4a7a9b', maxTicksLimit: 7 }, grid: { color: 'rgba(255,255,255,0.03)' } },
          y: { beginAtZero: true, ticks: { color: '#4a7a9b' }, grid: { color: 'rgba(255,255,255,0.03)' } }
        }
      }
    });
  }

  openCreateSprint(): void {
    this.editingSprint = null;
    this.sprintForm.reset({ projectId: this.filterProjectId || '' });
    this.showSprintForm = true;
  }

  openEditSprint(s: Sprint, e: Event): void {
    e.stopPropagation();
    this.editingSprint = s;
    this.sprintForm.patchValue({ name: s.name, goal: s.goal, description: s.description,
      projectId: s.projectId, startDate: s.startDate ?? '', endDate: s.endDate ?? '' });
    this.showSprintForm = true;
  }

  submitSprint(): void {
    if (this.sprintForm.invalid) return;
    const v = this.sprintForm.value;
    const req = { name: v.name, goal: v.goal, description: v.description,
      projectId: v.projectId, startDate: v.startDate || undefined, endDate: v.endDate || undefined };
    const op = this.editingSprint ? this.sprintService.update(this.editingSprint.id, req) : this.sprintService.create(req);
    op.subscribe({
      next: () => { this.notify.success(this.editingSprint ? 'Sprint updated.' : 'Sprint created.'); this.showSprintForm = false; this.loadSprints(); },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  startSprint(s: Sprint, e: Event): void {
    e.stopPropagation();
    this.sprintService.start(s.id).subscribe({
      next: () => { this.notify.success('Sprint started.'); this.loadSprints(); },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  completeSprint(s: Sprint, e: Event): void {
    e.stopPropagation();
    if (!confirm('Complete this sprint?')) return;
    this.sprintService.complete(s.id).subscribe({
      next: () => { this.notify.success('Sprint completed.'); this.loadSprints(); },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  deleteSprint(s: Sprint, e: Event): void {
    e.stopPropagation();
    if (!confirm(`Delete "${s.name}"?`)) return;
    this.sprintService.delete(s.id).subscribe({
      next: () => {
        this.notify.success('Sprint deleted.');
        if (this.activeSprint?.id === s.id) { this.activeSprint = null; this.filterSprintId = ''; }
        this.loadSprints();
      },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  selectSprint(s: Sprint): void {
    this.activeSprint = s;
    this.filterSprintId = s.id;
    this.filterProjectId = s.projectId;
    this.loadBurndown(s.id);
    this.loadTasks();
  }

  openAddTask(status: TaskStatus = 'TODO'): void {
    this.editingTask = null;
    this.taskForm.reset({
      priority: 'MEDIUM', status,
      projectId: this.filterProjectId || (this.activeSprint?.projectId ?? ''),
      sprintId: this.filterSprintId || ''
    });
    this.showTaskForm = true;
  }

  openEditTask(task: Task, e: Event): void {
    e.stopPropagation();
    this.editingTask = task;
    this.taskForm.patchValue({
      title: task.title, description: task.description, projectId: task.projectId,
      sprintId: task.sprintId ?? '', assigneeId: task.assignee?.id ?? '',
      priority: task.priority, status: task.status,
      storyPoints: task.storyPoints, dueDate: task.dueDate ?? ''
    });
    this.showTaskForm = true;
  }

  submitTask(): void {
    if (this.taskForm.invalid) return;
    const v = this.taskForm.value;
    const req = {
      title: v.title, description: v.description, projectId: v.projectId,
      sprintId: v.sprintId || undefined, assigneeId: v.assigneeId || undefined,
      priority: v.priority, status: v.status,
      storyPoints: v.storyPoints ? +v.storyPoints : undefined,
      dueDate: v.dueDate || undefined
    };
    const op = this.editingTask ? this.taskService.update(this.editingTask.id, req) : this.taskService.create(req);
    op.subscribe({
      next: () => { this.notify.success(this.editingTask ? 'Task updated.' : 'Task created.'); this.showTaskForm = false; this.loadTasks(); this.loadSprints(); },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  deleteTask(task: Task, e: Event): void {
    e.stopPropagation();
    if (!confirm(`Delete "${task.title}"?`)) return;
    this.taskService.delete(task.id).subscribe({
      next: () => { this.notify.success('Task deleted.'); this.loadTasks(); this.loadSprints(); },
      error: e => this.notify.error(e?.error?.detail || 'Failed.')
    });
  }

  drop(event: CdkDragDrop<Task[]>, target: KanbanCol): void {
    if (event.previousContainer === event.container) {
      moveItemInArray(event.container.data, event.previousIndex, event.currentIndex);
      return;
    }
    const task = event.previousContainer.data[event.previousIndex];
    const prev = task.status;
    transferArrayItem(event.previousContainer.data, event.container.data, event.previousIndex, event.currentIndex);
    task.status = target.status;
    this.taskService.updateStatus(task.id, target.status).subscribe({
      next: updated => {
        const i = target.tasks.findIndex(t => t.id === updated.id);
        if (i !== -1) target.tasks[i] = updated;
        this.loadSprints();
      },
      error: e => {
        const i = target.tasks.findIndex(t => t.id === task.id);
        const src = this.columns.find(c => c.status === prev);
        if (i !== -1 && src) { transferArrayItem(target.tasks, src.tasks, i, event.previousIndex); task.status = prev; }
        this.notify.error(e?.error?.detail || 'Failed.');
      }
    });
  }

  sprintsForProject(pid: string): Sprint[] { return this.sprints.filter(s => s.projectId === pid); }
  priorityClass(p: string): string { return { LOW: 'low', MEDIUM: 'medium', HIGH: 'high', CRITICAL: 'critical' }[p] ?? ''; }
  statusClass(s: string): string { return { PLANNED: 'planned', ACTIVE: 'active', COMPLETED: 'completed', CANCELLED: 'cancelled' }[s] ?? ''; }
  initials(name: string): string { return name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase(); }

  ngOnDestroy(): void { this.burndownChart?.destroy(); }
}
