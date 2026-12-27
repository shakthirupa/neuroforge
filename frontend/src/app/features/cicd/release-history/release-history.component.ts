import { Component, OnInit } from '@angular/core';
import { CicdService } from '../../../core/services/cicd.service';
import { AuthService } from '../../../core/services/auth.service';
import { NotificationService } from '../../../core/services/notification.service';
import { PipelineRelease, PipelineStatus } from '../../../core/models/models';

@Component({
  selector: 'app-release-history',
  standalone: false,
  templateUrl: './release-history.component.html',
  styleUrls: ['./release-history.component.css']
})
export class ReleaseHistoryComponent implements OnInit {
  releases: PipelineRelease[] = [];
  loading = true;
  search = '';

  constructor(
    private cicd: CicdService,
    public auth: AuthService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.cicd.getAllReleases().subscribe({
      next: r => { this.releases = r; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  get filtered(): PipelineRelease[] {
    const q = this.search.toLowerCase();
    return q ? this.releases.filter(r =>
      r.pipelineName.toLowerCase().includes(q) ||
      r.version.toLowerCase().includes(q) ||
      (r.releaseName ?? '').toLowerCase().includes(q)
    ) : this.releases;
  }

  rollbackTo(r: PipelineRelease): void {
    if (!confirm(`Roll back ${r.pipelineName} to ${r.version}?`)) return;
    this.cicd.rollback(r.pipelineId, r.version, this.auth.userEmail || 'manual').subscribe({
      next: () => this.notify.success(`Rolled back ${r.pipelineName} to ${r.version}`),
      error: err => this.notify.error(err.error?.detail || 'Rollback failed.')
    });
  }

  statusClass(s: PipelineStatus): string {
    const map: Record<string, string> = { SUCCESS: 'success', FAILED: 'failed', RUNNING: 'running', PENDING: 'pending', CANCELLED: 'cancelled' };
    return map[s] ?? 'pending';
  }

  get canRollback(): boolean { return this.auth.hasRole('ADMIN', 'DEVOPS_ENGINEER'); }
}
