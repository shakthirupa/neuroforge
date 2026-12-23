import { Component } from '@angular/core';
import { NotificationService } from '../../../core/services/notification.service';

interface Permission { action: string; description: string; }
interface RoleRow { role: string; label: string; permissions: Record<string, boolean>; }

@Component({
  selector: 'app-roles',
  standalone: false,
  templateUrl: './roles.component.html',
  styleUrls: ['./roles.component.css']
})
export class RolesComponent {
  permissions: Permission[] = [
    { action: 'CREATE_PROJECT',   description: 'Create new projects' },
    { action: 'UPDATE_PROJECT',   description: 'Edit project details' },
    { action: 'DELETE_PROJECT',   description: 'Delete projects' },
    { action: 'VIEW_ALL_PROJECTS',description: 'View all company projects' },
    { action: 'MANAGE_MEMBERS',   description: 'Add/remove project members' },
    { action: 'CREATE_SPRINT',    description: 'Create and manage sprints' },
    { action: 'CREATE_TASK',      description: 'Create tasks' },
    { action: 'UPDATE_TASK',      description: 'Edit any task' },
    { action: 'DELETE_TASK',      description: 'Delete tasks' },
    { action: 'MANAGE_USERS',     description: 'Create/deactivate user accounts' },
    { action: 'ASSIGN_ROLES',     description: 'Assign roles to users' },
    { action: 'VIEW_AUDIT_LOG',   description: 'View audit log' },
    { action: 'MANAGE_TEAMS',     description: 'Create and manage teams' },
    { action: 'VIEW_REPORTS',     description: 'View reports and analytics' },
    { action: 'MANAGE_CICD',      description: 'Trigger/rollback deployments' },
    { action: 'SYSTEM_SETTINGS',  description: 'Configure system settings' },
  ];

  roles: RoleRow[] = [
    { role: 'ADMIN',           label: 'System Administrator', permissions: this.allTrue() },
    { role: 'PROJECT_MANAGER', label: 'Project Manager',      permissions: { CREATE_PROJECT: true, UPDATE_PROJECT: true, DELETE_PROJECT: false, VIEW_ALL_PROJECTS: true, MANAGE_MEMBERS: true, CREATE_SPRINT: true, CREATE_TASK: true, UPDATE_TASK: true, DELETE_TASK: false, MANAGE_USERS: false, ASSIGN_ROLES: false, VIEW_AUDIT_LOG: false, MANAGE_TEAMS: true, VIEW_REPORTS: true, MANAGE_CICD: false, SYSTEM_SETTINGS: false } },
    { role: 'DEVELOPER',       label: 'Developer',            permissions: { CREATE_PROJECT: false, UPDATE_PROJECT: false, DELETE_PROJECT: false, VIEW_ALL_PROJECTS: false, MANAGE_MEMBERS: false, CREATE_SPRINT: false, CREATE_TASK: true, UPDATE_TASK: true, DELETE_TASK: false, MANAGE_USERS: false, ASSIGN_ROLES: false, VIEW_AUDIT_LOG: false, MANAGE_TEAMS: false, VIEW_REPORTS: false, MANAGE_CICD: false, SYSTEM_SETTINGS: false } },
    { role: 'TESTER',          label: 'Tester',               permissions: { CREATE_PROJECT: false, UPDATE_PROJECT: false, DELETE_PROJECT: false, VIEW_ALL_PROJECTS: false, MANAGE_MEMBERS: false, CREATE_SPRINT: false, CREATE_TASK: true, UPDATE_TASK: true, DELETE_TASK: false, MANAGE_USERS: false, ASSIGN_ROLES: false, VIEW_AUDIT_LOG: false, MANAGE_TEAMS: false, VIEW_REPORTS: false, MANAGE_CICD: false, SYSTEM_SETTINGS: false } },
    { role: 'DEVOPS_ENGINEER', label: 'DevOps Engineer',      permissions: { CREATE_PROJECT: false, UPDATE_PROJECT: false, DELETE_PROJECT: false, VIEW_ALL_PROJECTS: false, MANAGE_MEMBERS: false, CREATE_SPRINT: false, CREATE_TASK: true, UPDATE_TASK: true, DELETE_TASK: false, MANAGE_USERS: false, ASSIGN_ROLES: false, VIEW_AUDIT_LOG: false, MANAGE_TEAMS: false, VIEW_REPORTS: true, MANAGE_CICD: true, SYSTEM_SETTINGS: false } },
  ];

  editingRole: string | null = null;
  pendingChanges: Record<string, boolean> = {};

  constructor(private notify: NotificationService) {}

  private allTrue(): Record<string, boolean> {
    return Object.fromEntries(this.permissions.map(p => [p.action, true]));
  }

  startEdit(role: RoleRow): void {
    if (role.role === 'ADMIN') return; // Admin permissions are immutable
    this.editingRole = role.role;
    this.pendingChanges = { ...role.permissions };
  }

  saveEdit(role: RoleRow): void {
    role.permissions = { ...this.pendingChanges };
    this.editingRole = null;
    this.notify.success(`Permissions updated for ${role.label}`);
  }

  cancelEdit(): void { this.editingRole = null; }
}
