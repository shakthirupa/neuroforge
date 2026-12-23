export type Role = 'ADMIN' | 'PROJECT_MANAGER' | 'SCRUM_MASTER' | 'TECH_LEAD' | 'DEVELOPER' | 'TESTER' | 'DEVOPS_ENGINEER' | 'BUSINESS_ANALYST';
export type ProjectStatus = 'PLANNING' | 'ACTIVE' | 'ON_HOLD' | 'COMPLETED' | 'CANCELLED';
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'IN_REVIEW' | 'TESTING' | 'DONE' | 'BLOCKED';
export type SprintStatus = 'PLANNED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED';

export interface UserProfile {
  id: string;
  keycloakUserId: string;
  fullName: string;
  email: string;
  role: Role;
  active: boolean;
  createdAt: string;
}

export interface ProjectTeamSummary {
  id: string;
  name: string;
  lead: UserProfile | null;
}

export interface Project {
  id: string;
  name: string;
  description: string;
  owner: UserProfile;
  status: ProjectStatus;
  priority: Priority;
  startDate: string;
  endDate: string;
  createdAt: string;
  updatedAt: string;
  team: ProjectTeamSummary | null;
}

export interface Team {
  id: string;
  name: string;
  description: string;
  project: Project | null;
  lead: UserProfile | null;
  createdAt: string;
  memberCount: number;
}

export interface TeamMember {
  id: string;
  user: UserProfile;
  joinedAt: string;
  taskCount: number;
}

export interface Sprint {
  id: string;
  name: string;
  description: string;
  goal: string;
  projectId: string;
  projectName: string;
  startDate: string;
  endDate: string;
  status: SprintStatus;
  createdAt: string;
  totalTasks: number;
  completedTasks: number;
  completionPercentage: number;
  totalStoryPoints: number;
  completedStoryPoints: number;
  remainingStoryPoints: number;
}

export interface Task {
  id: string;
  title: string;
  description: string;
  projectId: string;
  projectName: string;
  sprintId: string | null;
  sprintName: string | null;
  assignee: UserProfile | null;
  createdBy: UserProfile;
  priority: Priority;
  status: TaskStatus;
  dueDate: string | null;
  storyPoints: number | null;
  estimatedHours: number | null;
  actualHours: number | null;
  createdAt: string;
  updatedAt: string;
  overdue: boolean;
}

export interface TaskComment {
  id: string;
  author: UserProfile;
  content: string;
  createdAt: string;
}

export interface TaskActivity {
  id: string;
  actor: UserProfile;
  action: string;
  oldValue: string | null;
  newValue: string | null;
  createdAt: string;
}

export interface DashboardSummary {
  totalUsers: number;
  totalProjects: number;
  activeProjects: number;
  completedProjects: number;
  onHoldProjects: number;
  planningProjects: number;
  totalTeams: number;
  totalTasks: number;
  tasksTodo: number;
  tasksInProgress: number;
  tasksDone: number;
  tasksBlocked: number;
  recentProjects: Project[];
  isNewUser: boolean;
}

export interface ChartData {
  label: string;
  count: number;
}

export interface DistributionResponse {
  data: ChartData[];
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  password: string;
}

export interface ProjectRequest {
  name: string;
  description: string;
  status: ProjectStatus;
  priority: Priority;
  startDate?: string;
  endDate?: string;
}

export type MilestoneStatus = 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'OVERDUE';

export interface Milestone {
  id: string;
  projectId: string;
  name: string;
  dueDate: string | null;
  status: MilestoneStatus;
}

export interface MilestoneRequest {
  name: string;
  dueDate?: string;
  status?: MilestoneStatus;
}

export interface TeamRequest {
  name: string;
  description: string;
  projectId?: string;
  leadId?: string;
}

export interface SprintRequest {
  name: string;
  description: string;
  goal: string;
  projectId: string;
  startDate?: string;
  endDate?: string;
}

export interface TaskRequest {
  title: string;
  description: string;
  projectId: string;
  sprintId?: string;
  assigneeId?: string;
  priority: Priority;
  status?: TaskStatus;
  dueDate?: string;
  storyPoints?: number;
  estimatedHours?: number;
  actualHours?: number;
}

export interface RoleInformation {
  userId: string;
  fullName: string;
  email: string;
  assignedRole: Role;
  roleDisplayName: string;
  roleDescription: string;
  responsibilities: string[];
  accessibleModules: string[];
  permissions: string[];
  restrictions: string[];
  approvalRequirements: string[];
  workflowDescription: string;
  lastUpdated: string;
}

// CI/CD models
export type PipelineStatus = 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | 'CANCELLED';
export type DeploymentEnvironment = 'DEV' | 'QA' | 'STAGING' | 'PROD';

export interface PipelineSummary {
  id: string;
  name: string;
  repository: string;
  branch: string;
  jenkinsJobName: string | null;
  projectId: string | null;
  projectName: string | null;
  status: PipelineStatus;
  latestBuildNumber: number | null;
  latestRunStatus: PipelineStatus | null;
  latestTriggeredBy: string | null;
  latestStartedAt: string | null;
  latestDurationSeconds: number | null;
  createdAt: string;
  updatedAt: string;
}

export interface PipelineStage {
  id: string;
  name: string;
  stageOrder: number;
  status: PipelineStatus;
  durationSeconds: number | null;
  startedAt: string | null;
  finishedAt: string | null;
}

export interface PipelineRun {
  id: string;
  buildNumber: number;
  status: PipelineStatus;
  triggeredBy: string;
  commitSha: string | null;
  commitMessage: string | null;
  durationSeconds: number | null;
  ghRunId: number | null;
  ghRunUrl: string | null;
  startedAt: string | null;
  finishedAt: string | null;
  createdAt: string;
  stages: PipelineStage[];
}

export interface PipelineDeployment {
  id: string;
  environment: DeploymentEnvironment;
  version: string;
  deployedBy: string;
  status: PipelineStatus;
  rolledBackFrom: string | null;
  deployedAt: string | null;
  createdAt: string;
}

export interface PipelineRelease {
  id: string;
  pipelineId: string;
  pipelineName: string;
  version: string;
  releaseName: string | null;
  notes: string | null;
  status: PipelineStatus;
  releasedBy: string;
  rollbackTarget: boolean;
  releasedAt: string | null;
  createdAt: string;
}

export interface BuildHistoryPoint {
  date: string;
  total: number;
  success: number;
  failed: number;
}

export interface CicdDashboard {
  totalPipelines: number;
  totalBuilds: number;
  successfulBuilds: number;
  failedBuilds: number;
  runningBuilds: number;
  successRate: number;
  avgBuildSeconds: number | null;
  totalDeployments: number;
  totalReleases: number;
  buildHistory: BuildHistoryPoint[];
  pipelines: PipelineSummary[];
}

export interface PipelineDetail {
  id: string;
  name: string;
  repository: string;
  branch: string;
  jenkinsJobName: string | null;
  projectId: string | null;
  projectName: string | null;
  status: PipelineStatus;
  recentRuns: PipelineRun[];
  recentDeployments: PipelineDeployment[];
  createdAt: string;
  updatedAt: string;
}

// Analytics models
export interface SprintAnalytics {
  sprintId: string;
  sprintName: string;
  projectName: string;
  committedPoints: number;
  completedPoints: number;
  remainingPoints: number;
  velocity: number;
  completionPercentage: number;
  totalTasks: number;
  completedTasks: number;
  inProgressTasks: number;
  blockedTasks: number;
}

export interface BurndownPoint {
  date: string;
  idealRemaining: number;
  actualRemaining: number;
}

export interface BurndownChart {
  sprintId: string;
  sprintName: string;
  totalPoints: number;
  points: BurndownPoint[];
}

export interface VelocityEntry {
  sprintId: string;
  sprintName: string;
  committedPoints: number;
  completedPoints: number;
  remainingPoints: number;
  velocity: number;
  completionPercentage: number;
}

export interface VelocityChart {
  projectId: string;
  projectName: string;
  averageVelocity: number;
  sprints: VelocityEntry[];
}
