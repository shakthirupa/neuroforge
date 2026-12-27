import { Component, OnInit, OnDestroy } from '@angular/core';
import { interval, Subscription } from 'rxjs';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { CicdService } from '../../../core/services/cicd.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  PipelineSummary, PipelineDetail, PipelineRun,
  PipelineDeployment, PipelineStatus, DeploymentEnvironment
} from '../../../core/models/models';

type ModalType = 'create' | 'trigger' | 'deploy' | 'rollback' | 'release';

@Component({
  selector: 'app-pipeline-list',
  standalone: false,
  templateUrl: './pipeline-list.component.html',
  styleUrls: ['./pipeline-list.component.css']
})
export class PipelineListComponent implements OnInit, OnDestroy {
  pipelines: PipelineSummary[] = [];
  loading = true;

  // Detail panel
  selectedPipeline: PipelineDetail | null = null;
  detailLoading = false;
  detailTab: 'runs' | 'deployments' | 'logs' = 'runs';

  // Live logs
  logRun: PipelineRun | null = null;
  logText = '';
  logLoading = false;
  private pollSub: Subscription | null = null;
  private refreshSub: Subscription | null = null;

  // Modal
  modal: { type: ModalType; pipeline?: PipelineSummary } | null = null;
  deployEnv: DeploymentEnvironment = 'DEV';
  releaseVersion = '';
  releaseName = '';
  releaseNotes = '';
  critical = false;
  deployVersion = '';
  rollbackVersion = '';
  createForm: FormGroup;

  readonly envOptions: DeploymentEnvironment[] = ['DEV', 'QA', 'STAGING', 'PROD'];

  constructor(
    private cicd: CicdService,
    public auth: AuthService,
    private notify: NotificationService,
    private fb: FormBuilder
  ) {
    this.createForm = this.fb.group({
      name:           ['', Validators.required],
      ghOwner:        ['', Validators.required],
      ghRepo:         ['', Validators.required],
      ghWorkflowId:   ['', Validators.required],
      branch:         ['main', Validators.required],
      projectId:      [null]
    });
  }

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading = true;
    this.cicd.getPipelines().subscribe({
      next: p => {
        this.pipelines = p;
        this.loading = false;
        const hasRunning = p.some(pl => pl.status === 'RUNNING' || pl.status === 'PENDING');
        if (hasRunning && !this.refreshSub) {
          this.refreshSub = interval(10000).subscribe(() => this.silentRefresh());
        } else if (!hasRunning) {
          this.refreshSub?.unsubscribe();
          this.refreshSub = null;
        }
      },
      error: () => { this.loading = false; }
    });
  }

  private silentRefresh(): void {
    this.cicd.getPipelines().subscribe({
      next: p => {
        this.pipelines = p;
        const hasRunning = p.some(pl => pl.status === 'RUNNING' || pl.status === 'PENDING');
        if (!hasRunning) {
          this.refreshSub?.unsubscribe();
          this.refreshSub = null;
          if (this.selectedPipeline) this.openDetail({ id: this.selectedPipeline.id } as any);
        }
      }
    });
  }

  openDetail(p: PipelineSummary): void {
    this.detailLoading = true;
    this.selectedPipeline = null;
    this.detailTab = 'runs';
    this.cicd.getPipeline(p.id).subscribe({
      next: d => { this.selectedPipeline = d; this.detailLoading = false; },
      error: () => { this.detailLoading = false; }
    });
  }

  closeDetail(): void { this.selectedPipeline = null; this.stopPolling(); }

  syncRun(pipelineId: string, run: PipelineRun, event: Event): void {
    event.stopPropagation();
    this.cicd.syncRun(pipelineId, run.id).subscribe({
      next: () => {
        this.notify.success(`Build #${run.buildNumber} synced.`);
        if (this.selectedPipeline) this.openDetail({ id: pipelineId } as any);
      },
      error: () => this.notify.error('Sync failed.')
    });
  }

  openLogs(run: PipelineRun, event: Event): void {
    event.stopPropagation();
    this.logRun = run;
    this.detailTab = 'logs';
    this.logText = '';
    this.logLoading = true;
    this.fetchLogs(run);
    if (run.status === 'RUNNING') {
      this.stopPolling();
      this.pollSub = interval(5000).subscribe(() => this.fetchLogs(run));
    }
  }

  private fetchLogs(run: PipelineRun): void {
    this.cicd.getConsole(run.id).subscribe({
      next: text => {
        this.logText = text && text.trim() ? text : '(empty response from server)';
        this.logLoading = false;
      },
      error: err => {
        this.logText = 'HTTP ' + (err.status || '?') + ': ' + (err.error || err.message || 'Unknown error');
        this.logLoading = false;
      }
    });
  }

  private stopPolling(): void {
    this.pollSub?.unsubscribe();
    this.pollSub = null;
  }

  ngOnDestroy(): void { this.stopPolling(); this.refreshSub?.unsubscribe(); }

  openModal(type: ModalType, p?: PipelineSummary): void {
    this.modal = { type, pipeline: p };
    if (p) {
      this.deployVersion = p.latestBuildNumber ? `v1.0.${p.latestBuildNumber}` : 'v1.0.0';
      this.rollbackVersion = '';
      this.deployEnv = 'DEV';
    }
    if (type === 'create') this.createForm.reset({ branch: 'main' });
  }

  closeModal(): void { this.modal = null; }

  confirmCreate(): void {
    if (this.createForm.invalid) return;
    const v = this.createForm.value;
    this.cicd.createPipeline({ name: v.name, ghOwner: v.ghOwner, ghRepo: v.ghRepo, ghWorkflowId: v.ghWorkflowId, branch: v.branch, projectId: v.projectId || undefined }).subscribe({
      next: () => { this.notify.success('Pipeline created.'); this.load(); this.closeModal(); },
      error: () => this.notify.error('Failed to create pipeline.')
    });
  }

  confirmTrigger(): void {
    if (!this.modal?.pipeline) return;
    const p = this.modal.pipeline;
    this.cicd.trigger(p.id, this.auth.userEmail || 'manual').subscribe({
      next: run => {
        this.notify.success(`Build #${run.buildNumber} triggered for ${p.name}`);
        this.load();
        this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: (err) => this.notify.error(err?.error?.detail || 'Failed to trigger pipeline.')
    });
  }

  confirmRelease(): void {
    const p = this.modal?.pipeline;
    if (!p || !this.releaseVersion.trim()) return;
    this.cicd.createRelease(p.id, {version: this.releaseVersion.trim(), releaseName: this.releaseName.trim(),
      notes: this.releaseNotes.trim(), critical: this.critical}).subscribe({
      next: () => {
        this.notify.success('Release created.'); this.releaseVersion = ''; this.releaseName = '';
        this.releaseNotes = ''; this.critical = false; this.closeModal();
      },
      error: err => this.notify.error(err.error?.detail || 'Release creation failed.')
    });
  }

  confirmDeploy(): void {
    if (!this.modal?.pipeline || !this.deployVersion.trim()) return;
    const p = this.modal.pipeline;
    this.cicd.deploy(p.id, this.deployEnv, this.deployVersion.trim(), this.auth.userEmail || 'manual').subscribe({
      next: () => {
        this.notify.success(`Deployed ${p.name} ${this.deployVersion} → ${this.deployEnv}`);
        this.load(); this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: (err) => this.notify.error(err?.error?.detail || 'Deployment failed: no successful build exists.')
    });
  }

  confirmRollback(): void {
    if (!this.modal?.pipeline || !this.rollbackVersion.trim()) return;
    const p = this.modal.pipeline;
    this.cicd.rollback(p.id, this.rollbackVersion.trim(), this.auth.userEmail || 'manual').subscribe({
      next: () => {
        this.notify.success(`Rolled back ${p.name} to ${this.rollbackVersion}`);
        this.load(); this.closeModal();
        if (this.selectedPipeline?.id === p.id) this.openDetail(p);
      },
      error: () => this.notify.error('Rollback failed.')
    });
  }

  deletePipeline(p: PipelineSummary, e: Event): void {
    e.stopPropagation();
    if (!confirm(`Delete pipeline "${p.name}"?`)) return;
    this.cicd.deletePipeline(p.id).subscribe({
      next: () => { this.notify.success('Pipeline deleted.'); this.load(); if (this.selectedPipeline?.id === p.id) this.closeDetail(); },
      error: () => this.notify.error('Delete failed.')
    });
  }

  statusClass(s: PipelineStatus | null | undefined): string {
    const map: Record<string, string> = { SUCCESS: 'success', RUNNING: 'running', FAILED: 'failed', PENDING: 'pending', CANCELLED: 'cancelled' };
    return map[s ?? ''] ?? 'pending';
  }

  formatDuration(secs: number | null | undefined): string {
    if (!secs) return '—';
    return secs < 60 ? `${secs}s` : `${Math.floor(secs / 60)}m ${secs % 60}s`;
  }

  get canTrigger(): boolean { return this.auth.hasRole('ADMIN', 'DEVOPS_ENGINEER', 'PROJECT_MANAGER', 'DEVELOPER'); }
  get canDeploy(): boolean  { return this.auth.hasRole('ADMIN', 'DEVOPS_ENGINEER'); }
  get canCreate(): boolean  { return this.auth.hasRole('ADMIN', 'DEVOPS_ENGINEER'); }
}
