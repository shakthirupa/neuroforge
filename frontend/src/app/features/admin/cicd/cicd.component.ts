import { Component, OnInit } from '@angular/core';
import { CicdService } from '../../../core/services/cicd.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  PipelineSummary, PipelineDetail, PipelineRun,
  PipelineDeployment, PipelineStatus, DeploymentEnvironment
} from '../../../core/models/models';

type ModalType = 'trigger' | 'deploy' | 'rollback' | 'detail' | 'create';

@Component({
  selector: 'app-cicd',
  standalone: false,
  templateUrl: './cicd.component.html',
  styleUrls: ['./cicd.component.css']
})
export class CicdComponent implements OnInit {
  pipelines: PipelineSummary[] = [];
  loading = true;
  activeTab: 'pipelines' | 'deployments' = 'pipelines';

  // Detail panel
  selectedPipeline: PipelineDetail | null = null;
  detailLoading = false;
  detailTab: 'runs' | 'deployments' = 'runs';

  // Modals
  modal: { type: ModalType; pipeline: PipelineSummary } | null = null;

  // Create form
  createName = '';
  createRepo = '';
  createBranch = 'main';
  createGhOwner = '';
  createGhRepo = '';
  createGhWorkflowId = '';

  // Deploy form
  deployEnv: DeploymentEnvironment = 'DEV';
  deployVersion = '';

  // Rollback form
  rollbackVersion = '';

  // All deployments tab
  allDeployments: PipelineDeployment[] = [];
  deploymentsLoading = false;

  readonly envOptions: DeploymentEnvironment[] = ['DEV', 'QA', 'STAGING', 'PROD'];

  constructor(
    private cicd: CicdService,
    public auth: AuthService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.loadPipelines();
  }

  loadPipelines(): void {
    this.loading = true;
    this.cicd.getPipelines().subscribe({
      next: p => { this.pipelines = p; this.loading = false; },
      error: () => this.loading = false
    });
  }

  setTab(tab: 'pipelines' | 'deployments'): void {
    this.activeTab = tab;
    if (tab === 'deployments' && this.allDeployments.length === 0) {
      this.deploymentsLoading = true;
      this.cicd.getAllDeployments().subscribe({
        next: d => { this.allDeployments = d; this.deploymentsLoading = false; },
        error: () => this.deploymentsLoading = false
      });
    }
  }

  openDetail(p: PipelineSummary): void {
    this.selectedPipeline = null;
    this.detailLoading = true;
    this.detailTab = 'runs';
    this.cicd.getPipeline(p.id).subscribe({
      next: d => { this.selectedPipeline = d; this.detailLoading = false; },
      error: () => this.detailLoading = false
    });
  }

  closeDetail(): void {
    this.selectedPipeline = null;
    this.selectedRun = null;
    this.logContent = null;
  }

  openCreateModal(): void {
    this.createName = ''; this.createRepo = ''; this.createBranch = 'main';
    this.createGhOwner = ''; this.createGhRepo = ''; this.createGhWorkflowId = '';
    this.modal = { type: 'create', pipeline: null! };
  }

  confirmCreate(): void {
    if (!this.createName.trim() || !this.createGhOwner.trim() || !this.createGhRepo.trim() || !this.createGhWorkflowId.trim()) return;
    this.cicd.createPipeline({
      name: this.createName.trim(),
      branch: this.createBranch.trim() || 'main',
      ghOwner: this.createGhOwner.trim(),
      ghRepo: this.createGhRepo.trim(),
      ghWorkflowId: this.createGhWorkflowId.trim()
    }).subscribe({
      next: () => { this.notify.success(`Pipeline "${this.createName}" created.`); this.loadPipelines(); this.closeModal(); },
      error: () => this.notify.error('Failed to create pipeline.')
    });
  }

  openModal(type: ModalType, p: PipelineSummary): void {
    this.modal = { type, pipeline: p };
    this.deployEnv = 'DEV';
    this.deployVersion = p.latestBuildNumber ? `v1.0.${p.latestBuildNumber}` : 'v1.0.0';
    this.rollbackVersion = '';
  }

  closeModal(): void { this.modal = null; }

  confirmTrigger(): void {
    if (!this.modal) return;
    const p = this.modal.pipeline;
    this.cicd.trigger(p.id, this.auth.userEmail || 'manual').subscribe({
      next: run => {
        this.notify.success(`Pipeline ${p.name} triggered — Build #${run.buildNumber}`);
        this.loadPipelines();
        this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: () => this.notify.error('Failed to trigger pipeline.')
    });
  }

  confirmDeploy(): void {
    if (!this.modal || !this.deployVersion.trim()) return;
    const p = this.modal.pipeline;
    this.cicd.deploy(p.id, this.deployEnv, this.deployVersion.trim(), this.auth.userEmail || 'manual').subscribe({
      next: () => {
        this.notify.success(`Deployed ${p.name} ${this.deployVersion} to ${this.deployEnv}`);
        this.loadPipelines();
        this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: (err: any) => this.notify.error(err?.error?.detail || 'Deployment failed: no successful build exists.')
    });
  }

  confirmRollback(): void {
    if (!this.modal || !this.rollbackVersion.trim()) return;
    const p = this.modal.pipeline;
    this.cicd.rollback(p.id, this.rollbackVersion.trim(), this.auth.userEmail || 'manual').subscribe({
      next: () => {
        this.notify.success(`Rolled back ${p.name} to ${this.rollbackVersion}`);
        this.loadPipelines();
        this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: () => this.notify.error('Rollback failed.')
    });
  }

  // Log panel
  selectedRun: PipelineRun | null = null;
  logContent: string | null = null;
  logLoading = false;

  selectRun(r: PipelineRun): void {
    if (this.selectedRun?.id === r.id) { this.selectedRun = null; this.logContent = null; return; }
    this.selectedRun = r;
    this.logContent = null;
    this.logLoading = true;
    this.cicd.getConsole(r.id).subscribe({
      next: log => {
        this.logContent = log && log.trim() ? log : '(empty response from server)';
        this.logLoading = false;
      },
      error: (err) => {
        this.logContent = 'HTTP ' + (err.status || '?') + ': ' + (err.error || err.message || 'Unknown error');
        this.logLoading = false;
      }
    });
  }

  statusClass(status: PipelineStatus | null | undefined): string {
    const map: Record<string, string> = {
      SUCCESS: 'success', RUNNING: 'running', FAILED: 'failed',
      PENDING: 'pending', CANCELLED: 'cancelled'
    };
    return map[status ?? ''] ?? 'pending';
  }

  formatDuration(secs: number | null | undefined): string {
    if (!secs) return '—';
    if (secs < 60) return `${secs}s`;
    return `${Math.floor(secs / 60)}m ${secs % 60}s`;
  }

  deletePipeline(p: PipelineSummary, e: Event): void {
    e.stopPropagation();
    if (!confirm(`Delete pipeline "${p.name}"?`)) return;
    this.cicd.deletePipeline(p.id).subscribe({
      next: () => {
        this.notify.success('Pipeline deleted.');
        this.loadPipelines();
        if (this.selectedPipeline?.id === p.id) this.closeDetail();
      },
      error: () => this.notify.error('Delete failed.')
    });
  }

  get canCreate(): boolean {
    const r = this.auth.primaryRole ?? '';
    return ['ADMIN', 'DEVOPS_ENGINEER'].includes(r);
  }

  get canTrigger(): boolean {
    const r = this.auth.primaryRole ?? '';
    return ['ADMIN', 'DEVOPS_ENGINEER', 'PROJECT_MANAGER', 'DEVELOPER'].includes(r);
  }

  get canDeploy(): boolean {
    const r = this.auth.primaryRole ?? '';
    return ['ADMIN', 'DEVOPS_ENGINEER'].includes(r);
  }
}
