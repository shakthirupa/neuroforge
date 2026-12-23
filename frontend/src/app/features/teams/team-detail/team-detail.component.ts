import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { TeamService } from '../../../core/services/team.service';
import { UserService } from '../../../core/services/user.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { Team, TeamMember, UserProfile } from '../../../core/models/models';

@Component({
  selector: 'app-team-detail',
  standalone: false,
  templateUrl: './team-detail.component.html',
  styleUrls: ['./team-detail.component.css']
})
export class TeamDetailComponent implements OnInit {
  team: Team | null = null;
  members: TeamMember[] = [];
  allUsers: UserProfile[] = [];
  loading = true;
  selectedUserId = '';

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public auth: AuthService,
    private teamService: TeamService,
    private userService: UserService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.teamService.getById(id).subscribe({
      next: t => { this.team = t; this.loading = false; },
      error: () => { this.loading = false; this.router.navigate(['/teams']); }
    });
    this.teamService.getMembers(id).subscribe(m => this.members = m);
    if (this.canManage) {
      this.userService.getAll().subscribe(u => this.allUsers = u);
    }
  }

  addMember(): void {
    if (!this.selectedUserId || !this.team) return;
    this.teamService.addMember(this.team.id, this.selectedUserId).subscribe({
      next: () => {
        this.notify.success('Member added.');
        this.selectedUserId = '';
        this.teamService.getMembers(this.team!.id).subscribe(m => this.members = m);
      },
      error: (e) => this.notify.error(e?.error?.detail || 'Failed to add member.')
    });
  }

  removeMember(userId: string): void {
    if (!confirm('Remove this member?') || !this.team) return;
    this.teamService.removeMember(this.team.id, userId).subscribe({
      next: () => {
        this.notify.success('Member removed.');
        this.members = this.members.filter(m => m.user.id !== userId);
      },
      error: () => this.notify.error('Failed to remove member.')
    });
  }

  get availableUsers(): UserProfile[] {
    const memberIds = new Set(this.members.map(m => m.user.id));
    return this.allUsers.filter(u => !memberIds.has(u.id));
  }

  get canManage(): boolean {
    return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER');
  }
}
