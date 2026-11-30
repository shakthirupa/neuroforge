import { Component, OnInit } from '@angular/core';
import { UserService } from '../../core/services/user.service';
import { NotificationService } from '../../core/services/notification.service';
import { UserProfile, Role } from '../../core/models/models';

@Component({
  selector: 'app-users',
  standalone: false,
  templateUrl: './users.component.html',
  styleUrls: ['./users.component.css']
})
export class UsersComponent implements OnInit {
  users: UserProfile[] = [];
  filtered: UserProfile[] = [];
  search = '';
  roleFilter = '';
  loading = true;
  roles: Role[] = ['ADMIN', 'PROJECT_MANAGER', 'SCRUM_MASTER', 'TECH_LEAD', 'DEVELOPER', 'TESTER', 'DEVOPS_ENGINEER', 'BUSINESS_ANALYST'];

  // Role change dialog
  showRoleDialog = false;
  dialogUser: UserProfile | null = null;
  dialogNewRole: Role | null = null;
  dialogReason = '';
  savingRole = false;

  constructor(private userService: UserService, private notify: NotificationService) {}

  ngOnInit(): void { this.loadUsers(); }

  loadUsers(): void {
    this.loading = true;
    this.userService.getAll().subscribe({
      next: (users) => { this.users = users; this.applyFilter(); this.loading = false; },
      error: () => this.loading = false
    });
  }

  applyFilter(): void {
    this.filtered = this.users.filter(u => {
      const matchSearch = !this.search ||
        u.fullName.toLowerCase().includes(this.search.toLowerCase()) ||
        u.email.toLowerCase().includes(this.search.toLowerCase());
      const matchRole = !this.roleFilter || u.role === this.roleFilter;
      return matchSearch && matchRole;
    });
  }

  openRoleDialog(user: UserProfile): void {
    this.dialogUser = user;
    this.dialogNewRole = user.role;
    this.dialogReason = '';
    this.showRoleDialog = true;
  }

  confirmRoleChange(): void {
    if (!this.dialogUser || !this.dialogNewRole) return;
    if (this.dialogNewRole === this.dialogUser.role) { this.showRoleDialog = false; return; }
    this.savingRole = true;
    this.userService.updateRole(this.dialogUser.id, this.dialogNewRole, this.dialogReason).subscribe({
      next: (updated) => {
        const u = this.users.find(x => x.id === updated.id);
        if (u) u.role = updated.role;
        this.applyFilter();
        this.notify.success(`Role updated to ${updated.role}`);
        this.showRoleDialog = false;
        this.savingRole = false;
      },
      error: () => { this.notify.error('Failed to update role.'); this.savingRole = false; }
    });
  }

  toggleStatus(user: UserProfile): void {
    if (!confirm(`${user.active ? 'Deactivate' : 'Activate'} account for ${user.fullName}?`)) return;
    this.userService.updateStatus(user.id, !user.active).subscribe({
      next: (updated) => {
        user.active = updated.active;
        this.notify.success(`User ${user.active ? 'activated' : 'deactivated'}`);
      },
      error: () => this.notify.error('Failed to update status.')
    });
  }

  roleLabel(role: Role): string {
    const labels: Record<Role, string> = {
      ADMIN: 'System Administrator', PROJECT_MANAGER: 'Project Manager',
      SCRUM_MASTER: 'Scrum Master', TECH_LEAD: 'Tech Lead',
      DEVELOPER: 'Developer', TESTER: 'Tester',
      DEVOPS_ENGINEER: 'DevOps Engineer', BUSINESS_ANALYST: 'Business Analyst'
    };
    return labels[role] ?? role;
  }
}
