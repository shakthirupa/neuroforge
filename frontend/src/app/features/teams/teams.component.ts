import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { TeamService } from '../../core/services/team.service';
import { ProjectService } from '../../core/services/project.service';
import { UserService } from '../../core/services/user.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';
import { Team, Project, UserProfile } from '../../core/models/models';

@Component({
  selector: 'app-teams',
  standalone: false,
  templateUrl: './teams.component.html',
  styleUrls: ['./teams.component.css']
})
export class TeamsComponent implements OnInit {
  teams: Team[] = [];
  projects: Project[] = [];
  users: UserProfile[] = [];
  loading = true;
  showForm = false;
  editingTeam: Team | null = null;
  form!: FormGroup;

  constructor(
    public auth: AuthService,
    private teamService: TeamService,
    private projectService: ProjectService,
    private userService: UserService,
    private notify: NotificationService,
    private router: Router,
    private fb: FormBuilder
  ) {}

  ngOnInit(): void {
    this.initForm();
    this.load();
    if (this.canManage) {
      this.projectService.getAll().subscribe(p => this.projects = p);
      this.userService.getAll().subscribe(u => this.users = u);
    }
  }

  initForm(team?: Team): void {
    this.form = this.fb.group({
      name: [team?.name ?? '', Validators.required],
      description: [team?.description ?? ''],
      projectId: [team?.project?.id ?? ''],
      leadId: [team?.lead?.id ?? '']
    });
  }

  load(): void {
    this.loading = true;
    this.teamService.getAll().subscribe({
      next: t => { this.teams = t; this.loading = false; },
      error: () => this.loading = false
    });
  }

  openCreate(): void {
    this.editingTeam = null;
    this.initForm();
    this.showForm = true;
  }

  openEdit(team: Team): void {
    this.editingTeam = team;
    this.initForm(team);
    this.showForm = true;
  }

  submit(): void {
    if (this.form.invalid) return;
    const val = this.form.value;
    const req = {
      name: val.name,
      description: val.description,
      projectId: val.projectId || undefined,
      leadId: val.leadId || undefined
    };
    const op = this.editingTeam
      ? this.teamService.update(this.editingTeam.id, req)
      : this.teamService.create(req);
    op.subscribe({
      next: () => { this.notify.success(this.editingTeam ? 'Team updated.' : 'Team created.'); this.showForm = false; this.load(); },
      error: () => this.notify.error('Operation failed.')
    });
  }

  delete(team: Team): void {
    if (!confirm(`Delete team "${team.name}"?`)) return;
    this.teamService.delete(team.id).subscribe({
      next: () => { this.notify.success('Team deleted.'); this.load(); },
      error: () => this.notify.error('Failed to delete team.')
    });
  }

  viewDetail(id: string): void {
    this.router.navigate(['/teams', id]);
  }

  get canManage(): boolean {
    return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER');
  }
}
