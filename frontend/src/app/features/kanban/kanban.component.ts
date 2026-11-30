import { Component, OnInit } from '@angular/core';
import { CdkDragDrop, moveItemInArray, transferArrayItem } from '@angular/cdk/drag-drop';
import { Router } from '@angular/router';
import { TaskService } from '../../core/services/task.service';
import { ProjectService } from '../../core/services/project.service';
import { SprintService } from '../../core/services/sprint.service';
import { UserService } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { Task, TaskStatus, Project, Sprint, UserProfile } from '../../core/models/models';

interface KanbanColumn {
  status: TaskStatus;
  label: string;
  tasks: Task[];
  colorClass: string;
}

@Component({
  selector: 'app-kanban',
  standalone: false,
  templateUrl: './kanban.component.html',
  styleUrls: ['./kanban.component.css']
})
export class KanbanComponent implements OnInit {
  columns: KanbanColumn[] = [
    { status: 'TODO',      label: 'To Do',      tasks: [], colorClass: 'col-todo' },
    { status: 'IN_PROGRESS', label: 'In Progress', tasks: [], colorClass: 'col-inprogress' },
    { status: 'IN_REVIEW', label: 'In Review',  tasks: [], colorClass: 'col-review' },
    { status: 'TESTING',   label: 'Testing',    tasks: [], colorClass: 'col-testing' },
    { status: 'DONE',      label: 'Done',       tasks: [], colorClass: 'col-done' },
    { status: 'BLOCKED',   label: 'Blocked',    tasks: [], colorClass: 'col-blocked' }
  ];

  projects: Project[] = [];
  sprints: Sprint[] = [];
  users: UserProfile[] = [];

  filterProjectId = '';
  filterSprintId = '';
  filterAssigneeId = '';
  filterPriority = '';
  filterSearch = '';

  loading = true;
  selectedTask: Task | null = null;

  get columnIds(): string[] { return this.columns.map(c => c.status); }

  constructor(
    public auth: AuthService,
    private taskService: TaskService,
    private projectService: ProjectService,
    private sprintService: SprintService,
    private userService: UserService,
    private notify: NotificationService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.projectService.getAll().subscribe(p => this.projects = p);
    this.sprintService.getAll().subscribe(s => this.sprints = s);
    this.userService.getAll().subscribe(u => this.users = u);
    this.load();
  }

  load(): void {
    this.loading = true;
    this.taskService.getAll({
      projectId: this.filterProjectId || undefined,
      sprintId: this.filterSprintId || undefined,
      assigneeId: this.filterAssigneeId || undefined,
      priority: (this.filterPriority as any) || undefined,
      search: this.filterSearch || undefined
    }).subscribe({
      next: tasks => {
        this.columns.forEach(col => col.tasks = []);
        tasks.forEach(task => {
          const col = this.columns.find(c => c.status === task.status);
          if (col) col.tasks.push(task);
        });
        this.loading = false;
      },
      error: () => this.loading = false
    });
  }

  drop(event: CdkDragDrop<Task[]>, targetColumn: KanbanColumn): void {
    if (event.previousContainer === event.container) {
      moveItemInArray(event.container.data, event.previousIndex, event.currentIndex);
      return;
    }

    const task = event.previousContainer.data[event.previousIndex];
    const previousStatus = task.status;
    const newStatus = targetColumn.status;

    // Optimistic update
    transferArrayItem(event.previousContainer.data, event.container.data, event.previousIndex, event.currentIndex);
    task.status = newStatus;

    this.taskService.updateStatus(task.id, newStatus).subscribe({
      next: updated => {
        const idx = targetColumn.tasks.findIndex(t => t.id === updated.id);
        if (idx !== -1) targetColumn.tasks[idx] = updated;
        this.notify.success(`Task moved to ${targetColumn.label}`);
      },
      error: (e) => {
        // Rollback
        const targetIdx = targetColumn.tasks.findIndex(t => t.id === task.id);
        const sourceCol = this.columns.find(c => c.status === previousStatus);
        if (targetIdx !== -1 && sourceCol) {
          transferArrayItem(targetColumn.tasks, sourceCol.tasks, targetIdx, event.previousIndex);
          task.status = previousStatus;
        }
        this.notify.error(e?.error?.detail || 'Failed to update task status.');
      }
    });
  }

  openTask(task: Task): void {
    this.router.navigate(['/tasks', task.id]);
  }

  priorityClass(p: string): string {
    return { LOW: 'low', MEDIUM: 'medium', HIGH: 'high', CRITICAL: 'critical' }[p] ?? '';
  }

  sprintsForProject(projectId: string): Sprint[] {
    return this.sprints.filter(s => s.projectId === projectId);
  }
}
