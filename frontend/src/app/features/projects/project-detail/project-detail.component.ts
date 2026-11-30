import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ProjectService } from '../../../core/services/project.service';
import { UserService } from '../../../core/services/user.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { Project, UserProfile, ProjectStatus } from '../../../core/models/models';

@Component({
  selector: 'app-project-detail',
  standalone: false,
  templateUrl: './project-detail.component.html',
  styleUrls: ['./project-detail.component.css']
})
export class ProjectDetailComponent implements OnInit {
  project: Project | null = null;
  members: UserProfile[] = [];
  allUsers: UserProfile[] = [];
  loading = true;
  editMode = false;
  addingMember = false;
  selectedUserId = '';
  editForm!: FormGroup;
  statuses: ProjectStatus[] = ['PLANNING', 'ACTIVE', 'ON_HOLD', 'COMPLETED'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private fb: FormBuilder,
    public auth: AuthService,
    private projectService: ProjectService,
    private userService: UserService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.projectService.getById(id).subscribe({
      next: (p) => {
        this.project = p;
        this.loading = false;
        this.initForm(p);
        this.loadMembers(id);
        if (this.canManage) {
          this.userService.getAll().subscribe(users => this.allUsers = users);
        }
      },
      error: () => { this.loading = false; this.notify.error('Project not found.'); }
    });
  }

  initForm(p: Project): void {
    this.editForm = this.fb.group({
      name: [p.name, [Validators.required, Validators.minLength(2)]],
      description: [p.description, Validators.required],
      status: [p.status, Validators.required],
      priority: [p.priority ?? 'MEDIUM', Validators.required],
      startDate: [p.startDate ? p.startDate.substring(0, 10) : ''],
      endDate: [p.endDate ? p.endDate.substring(0, 10) : '']
    });
  }

  loadMembers(id: string): void {
    this.projectService.getMembers(id).subscribe(m => this.members = m);
  }

  saveEdit(): void {
    if (this.editForm.invalid || !this.project) return;
    this.projectService.update(this.project.id, this.editForm.value).subscribe({
      next: (p) => {
        this.project = p;
        this.editMode = false;
        this.notify.success('Project updated.');
      },
      error: () => this.notify.error('Failed to update project.')
    });
  }

  addMember(): void {
    if (!this.selectedUserId || !this.project) return;
    this.projectService.addMember(this.project.id, this.selectedUserId).subscribe({
      next: () => {
        this.loadMembers(this.project!.id);
        this.selectedUserId = '';
        this.addingMember = false;
        this.notify.success('Member added.');
      },
      error: () => this.notify.error('Failed to add member.')
    });
  }

  removeMember(userId: string): void {
    if (!this.project) return;
    this.projectService.removeMember(this.project.id, userId).subscribe({
      next: () => {
        this.members = this.members.filter(m => m.id !== userId);
        this.notify.success('Member removed.');
      },
      error: () => this.notify.error('Failed to remove member.')
    });
  }

  get canManage(): boolean {
    return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER');
  }

  get canDelete(): boolean {
    return this.auth.hasRole('ADMIN');
  }

  get nonMembers(): UserProfile[] {
    const memberIds = new Set(this.members.map(m => m.id));
    return this.allUsers.filter(u => !memberIds.has(u.id));
  }
}
