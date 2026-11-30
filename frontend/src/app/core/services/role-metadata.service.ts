import { Injectable } from '@angular/core';
import { Role } from '../models/models';

export interface ModuleAccess {
  name: string;
  description: string;
  actions: string[];
  status: 'available' | 'coming-soon';
}

export interface RoleMeta {
  role: Role;
  displayName: string;
  description: string;
  icon: string;
  accessLevel: string;
  responsibilities: string[];
  modules: ModuleAccess[];
  permissions: string[];
  restrictions: string[];
  approvalRequirements: string[];
  workflowDescription: string;
  workflowSteps: string[];
}

@Injectable({ providedIn: 'root' })
export class RoleMetadataService {

  private readonly metadata: Record<Role, RoleMeta> = {
    ADMIN: {
      role: 'ADMIN', displayName: 'System Administrator',
      description: 'Responsible for platform-wide administration, user management, and access governance.',
      icon: 'shield', accessLevel: 'Full Platform Access',
      responsibilities: [
        'Manage all user accounts and profiles',
        'Assign and change user roles',
        'Oversee all projects and teams',
        'Configure access policies',
        'Monitor platform activity',
        'Review audit logs'
      ],
      modules: [
        { name: 'Admin Dashboard', description: 'Platform-wide statistics and activity', actions: ['View all metrics', 'Monitor activity'], status: 'available' },
        { name: 'User Management', description: 'Manage users, roles, and account status', actions: ['View users', 'Change roles', 'Activate/Deactivate'], status: 'available' },
        { name: 'Project Management', description: 'Full access to all projects', actions: ['Create', 'Edit', 'Delete', 'Manage members'], status: 'available' },
        { name: 'Team Management', description: 'Manage all teams', actions: ['Create', 'Edit', 'Delete', 'Manage members'], status: 'available' },
        { name: 'Sprint Management', description: 'Manage all sprints', actions: ['Create', 'Start', 'Complete', 'Delete'], status: 'available' },
        { name: 'Task Management', description: 'Full task control', actions: ['Create', 'Assign', 'Update', 'Delete'], status: 'available' },
        { name: 'Audit Logs', description: 'Role change and activity audit trail', actions: ['View audit records'], status: 'available' }
      ],
      permissions: ['Manage all users', 'Assign roles', 'View all projects', 'Manage all projects', 'Manage teams', 'Manage sprints', 'Manage tasks', 'View audit logs'],
      restrictions: ['Sensitive operations are audited', 'ADMIN accounts cannot be created via public registration'],
      approvalRequirements: ['Critical system changes require confirmation dialog'],
      workflowDescription: 'Admin oversees the entire platform, managing users, roles, and all project resources.',
      workflowSteps: ['Admin', 'Project Manager', 'Developer / Tester', 'DevOps Engineer']
    },
    PROJECT_MANAGER: {
      role: 'PROJECT_MANAGER', displayName: 'Project Manager',
      description: 'Responsible for planning, coordinating, assigning, and monitoring software projects.',
      icon: 'briefcase', accessLevel: 'Project-Level Management',
      responsibilities: [
        'Create and manage authorized projects',
        'Organize and assign project teams',
        'Create and manage sprints',
        'Create and assign tasks to team members',
        'Monitor project progress and timelines',
        'Review team performance and deliverables'
      ],
      modules: [
        { name: 'Dashboard', description: 'Project and team overview', actions: ['View project stats', 'View team metrics'], status: 'available' },
        { name: 'Project Management', description: 'Create and manage projects', actions: ['Create', 'Edit', 'Manage members'], status: 'available' },
        { name: 'Team Management', description: 'Organize project teams', actions: ['Create teams', 'Add/Remove members', 'Assign leads'], status: 'available' },
        { name: 'Sprint Management', description: 'Plan and run sprints', actions: ['Create', 'Start', 'Complete sprints'], status: 'available' },
        { name: 'Task Management', description: 'Create and assign tasks', actions: ['Create', 'Assign', 'Update', 'Delete tasks'], status: 'available' },
        { name: 'Kanban Board', description: 'Visual task tracking', actions: ['View board', 'Move tasks', 'Filter by sprint'], status: 'available' }
      ],
      permissions: ['Create projects', 'Update authorized projects', 'Manage teams', 'Create sprints', 'Assign tasks', 'Monitor progress', 'View project reports'],
      restrictions: ['Cannot create or promote ADMIN accounts', 'Cannot modify global security settings', 'Cannot access unauthorized projects', 'Cannot delete projects (Admin only)'],
      approvalRequirements: ['Project deletion requires Admin approval'],
      workflowDescription: 'Project Manager creates projects, assigns teams, plans sprints, and monitors delivery.',
      workflowSteps: ['Project Manager creates project', 'Assigns team members', 'Creates sprint', 'Assigns tasks to Developers/Testers', 'Monitors progress']
    },
    DEVELOPER: {
      role: 'DEVELOPER', displayName: 'Developer',
      description: 'Responsible for developing software features and completing assigned implementation tasks.',
      icon: 'code', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Work on assigned implementation tasks',
        'Update task status and progress',
        'Participate in active sprints',
        'Add comments and updates to tasks',
        'Collaborate with testers on defect resolution',
        'Submit development updates'
      ],
      modules: [
        { name: 'Dashboard', description: 'Personal task and sprint overview', actions: ['View assigned tasks', 'View sprint status'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you are a member of', actions: ['View project details', 'View members'], status: 'available' },
        { name: 'My Tasks', description: 'Tasks assigned to you', actions: ['View tasks', 'Update status', 'Add comments'], status: 'available' },
        { name: 'Kanban Board', description: 'Visual task board', actions: ['View board', 'Update own task status'], status: 'available' },
        { name: 'Build & Deploy', description: 'CI/CD pipeline management', actions: [], status: 'coming-soon' }
      ],
      permissions: ['View assigned projects', 'View assigned tasks', 'Update own task status', 'Add task comments', 'View sprint information'],
      restrictions: ['Cannot create or delete projects', 'Cannot manage user accounts or roles', 'Cannot assign tasks to others', 'Cannot access Admin-only modules', 'Cannot modify unauthorized project data'],
      approvalRequirements: ['Task reassignment requires Project Manager approval', 'Sprint scope changes require Project Manager approval'],
      workflowDescription: 'Developer receives assigned tasks, implements features, updates status, and collaborates with testers.',
      workflowSteps: ['Project Manager assigns task', 'Developer implements', 'Updates status to In Review', 'Tester validates', 'Marked Done']
    },
    TESTER: {
      role: 'TESTER', displayName: 'Tester',
      description: 'Responsible for validating software functionality and maintaining product quality.',
      icon: 'clipboard-check', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Execute assigned test activities',
        'Validate developed features against requirements',
        'Report defects via task comments and status updates',
        'Update testing progress and outcomes',
        'Track and follow up on defect resolution',
        'Collaborate with developers on fixes'
      ],
      modules: [
        { name: 'Dashboard', description: 'Testing task and sprint overview', actions: ['View testing tasks', 'View sprint status'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you are assigned to', actions: ['View project details'], status: 'available' },
        { name: 'Testing Tasks', description: 'Tasks assigned for testing', actions: ['View tasks', 'Update testing status', 'Add comments', 'Report defects'], status: 'available' },
        { name: 'Kanban Board', description: 'Visual task board', actions: ['View board', 'Update own task status'], status: 'available' },
        { name: 'Defect Reports', description: 'Dedicated defect tracking', actions: [], status: 'coming-soon' }
      ],
      permissions: ['View assigned projects', 'View testing tasks', 'Update testing status', 'Submit defect reports via tasks', 'Add testing comments', 'View sprint information'],
      restrictions: ['Cannot create or delete projects', 'Cannot manage user roles', 'Cannot modify developer assignments', 'Cannot access Admin-only modules', 'Cannot access unauthorized projects'],
      approvalRequirements: ['Defect escalation may require Project Manager review'],
      workflowDescription: 'Tester validates developer work, reports defects, and confirms fixes before tasks are marked Done.',
      workflowSteps: ['Developer completes task', 'Task moves to Testing', 'Tester validates', 'Reports defects if found', 'Developer fixes', 'Tester confirms', 'Marked Done']
    },
    DEVOPS_ENGINEER: {
      role: 'DEVOPS_ENGINEER', displayName: 'DevOps Engineer',
      description: 'Responsible for build automation, deployment workflows, and operational monitoring.',
      icon: 'workflow', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Monitor assigned project deployments',
        'Review operational logs and metrics',
        'Track and resolve operational issues',
        'Support release management activities',
        'Monitor system health and performance'
      ],
      modules: [
        { name: 'Dashboard', description: 'Project and operational overview', actions: ['View assigned projects', 'View task status'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you are assigned to', actions: ['View project details', 'View tasks'], status: 'available' },
        { name: 'Task Management', description: 'DevOps-related tasks', actions: ['View tasks', 'Update own task status', 'Add comments'], status: 'available' },
        { name: 'Build Management', description: 'CI/CD build pipeline', actions: [], status: 'coming-soon' },
        { name: 'Deployment Management', description: 'Deployment workflows', actions: [], status: 'coming-soon' },
        { name: 'Monitoring', description: 'Operational metrics and alerts', actions: [], status: 'coming-soon' }
      ],
      permissions: ['View authorized projects', 'View and update assigned tasks', 'View sprint information', 'View deployment status (when implemented)'],
      restrictions: ['Cannot manage user roles', 'Cannot modify project ownership', 'Cannot access Admin-only modules', 'Cannot deploy to protected environments without authorization', 'Cannot access unauthorized projects'],
      approvalRequirements: ['Protected deployments require Admin or Project Manager authorization', 'Build & Deploy modules are planned for Milestone 3'],
      workflowDescription: 'DevOps Engineer manages the deployment pipeline and monitors operational health after development is complete.',
      workflowSteps: ['Project Manager plans release', 'Developer completes features', 'Tester validates', 'DevOps Engineer deploys', 'Monitors operational health']
    },
    SCRUM_MASTER: {
      role: 'SCRUM_MASTER', displayName: 'Scrum Master',
      description: 'Facilitates agile ceremonies, removes team blockers, and coaches the team on Scrum practices.',
      icon: 'scrum', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Facilitate sprint planning, reviews, and retrospectives',
        'Remove impediments blocking the team',
        'Coach team on agile best practices',
        'Track sprint velocity and burndown',
        'Shield team from external interruptions',
        'Coordinate with Project Manager on delivery'
      ],
      modules: [
        { name: 'Dashboard', description: 'Sprint and team overview', actions: ['View sprint metrics', 'View team velocity'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you facilitate', actions: ['View project details', 'View members'], status: 'available' },
        { name: 'Sprint Management', description: 'Manage sprint ceremonies', actions: ['View sprints', 'Update sprint progress'], status: 'available' },
        { name: 'Task Management', description: 'Track team tasks', actions: ['View tasks', 'Update status', 'Add comments'], status: 'available' },
        { name: 'Kanban Board', description: 'Visual sprint board', actions: ['View board', 'Move tasks'], status: 'available' }
      ],
      permissions: ['View assigned projects', 'View and update sprint info', 'View and update tasks', 'Add task comments', 'Track team velocity'],
      restrictions: ['Cannot create or delete projects', 'Cannot manage user roles or accounts', 'Cannot access Admin-only modules', 'Cannot access unauthorized projects'],
      approvalRequirements: ['Sprint scope changes require Project Manager approval'],
      workflowDescription: 'Scrum Master facilitates ceremonies, removes blockers, tracks velocity, and reports to Project Manager.',
      workflowSteps: ['Sprint Planning', 'Daily Standups', 'Remove Blockers', 'Sprint Review', 'Retrospective']
    },
    TECH_LEAD: {
      role: 'TECH_LEAD', displayName: 'Tech Lead',
      description: 'Senior developer responsible for technical direction, code quality, and architecture decisions.',
      icon: 'tech-lead', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Define technical architecture and standards',
        'Review and approve code changes',
        'Mentor developers on best practices',
        'Resolve complex technical blockers',
        'Coordinate on technical feasibility',
        'Manage technical debt'
      ],
      modules: [
        { name: 'Dashboard', description: 'Project and task overview', actions: ['View project metrics', 'View team tasks'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you lead technically', actions: ['View project details', 'View members'], status: 'available' },
        { name: 'Task Management', description: 'Create and assign tasks', actions: ['Create tasks', 'Assign tasks', 'Update status', 'Add comments'], status: 'available' },
        { name: 'Sprint Board', description: 'Sprint task tracking', actions: ['View sprint', 'Update tasks'], status: 'available' },
        { name: 'Kanban Board', description: 'Visual task board', actions: ['View board', 'Move tasks'], status: 'available' }
      ],
      permissions: ['View assigned projects', 'Create and assign tasks', 'Update task status', 'Add task comments', 'View sprint information', 'Code review authority'],
      restrictions: ['Cannot manage user roles or accounts', 'Cannot delete projects', 'Cannot access Admin-only modules', 'Cannot access unauthorized projects'],
      approvalRequirements: ['Architecture changes require Project Manager sign-off', 'Task reassignment outside team requires Project Manager approval'],
      workflowDescription: 'Tech Lead defines architecture, assigns tasks to Developers, reviews code, and ensures quality before Tester validation.',
      workflowSteps: ['Tech Lead defines architecture', 'Assigns tasks to Developers', 'Reviews code', 'Approves for testing', 'Tester validates']
    },
    BUSINESS_ANALYST: {
      role: 'BUSINESS_ANALYST', displayName: 'Business Analyst',
      description: 'Bridges business requirements and technical delivery by defining acceptance criteria and validating outcomes.',
      icon: 'analyst', accessLevel: 'Assigned Project Access',
      responsibilities: [
        'Gather and document business requirements',
        'Define acceptance criteria for tasks',
        'Validate delivered features against requirements',
        'Communicate with stakeholders',
        'Assist in sprint planning with requirement clarity',
        'Produce functional specifications'
      ],
      modules: [
        { name: 'Dashboard', description: 'Project and requirement overview', actions: ['View project stats', 'View task status'], status: 'available' },
        { name: 'Assigned Projects', description: 'Projects you analyse', actions: ['View project details', 'View members'], status: 'available' },
        { name: 'Task Management', description: 'Requirement and acceptance tasks', actions: ['View tasks', 'Add comments'], status: 'available' },
        { name: 'Sprint Board', description: 'Sprint requirement tracking', actions: ['View sprint', 'View tasks'], status: 'available' }
      ],
      permissions: ['View assigned projects', 'View tasks', 'Add task comments', 'View sprint information'],
      restrictions: ['Cannot create or delete projects', 'Cannot manage user roles or accounts', 'Cannot modify task assignments', 'Cannot access Admin-only modules', 'Cannot access unauthorized projects'],
      approvalRequirements: ['Requirement changes during active sprint require Project Manager approval'],
      workflowDescription: 'Business Analyst defines requirements, Project Manager plans sprint, Developers implement, BA validates acceptance criteria.',
      workflowSteps: ['BA defines requirements', 'Project Manager plans sprint', 'Developers implement', 'BA validates acceptance criteria', 'Marked Done']
    }
  };

  get(role: Role): RoleMeta {
    return this.metadata[role];
  }

  getPublicRoles(): RoleMeta[] {
    return (['PROJECT_MANAGER', 'SCRUM_MASTER', 'TECH_LEAD', 'DEVELOPER',
             'TESTER', 'DEVOPS_ENGINEER', 'BUSINESS_ANALYST'] as Role[]).map(r => this.metadata[r]);
  }
}
