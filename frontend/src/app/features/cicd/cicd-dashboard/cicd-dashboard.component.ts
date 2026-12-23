import { Component, OnInit } from '@angular/core';
import { CicdService } from '../../../core/services/cicd.service';
import { AuthService } from '../../../core/services/auth.service';
import { CicdDashboard, PipelineSummary, PipelineStatus } from '../../../core/models/models';

@Component({
  selector: 'app-cicd-dashboard',
  standalone: false,
  templateUrl: './cicd-dashboard.component.html',
  styleUrls: ['./cicd-dashboard.component.css']
})
export class CicdDashboardComponent implements OnInit {
  dashboard: CicdDashboard | null = null;
  loading = true;

  constructor(private cicd: CicdService, public auth: AuthService) {}

  ngOnInit(): void {
    this.cicd.getDashboard().subscribe({
      next: d => { this.dashboard = d; this.loading = false; },
      error: () => { this.loading = false; }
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

  get maxBarHeight(): number {
    if (!this.dashboard) return 1;
    return Math.max(...this.dashboard.buildHistory.map(h => h.total), 1);
  }

  barHeight(val: number): number {
    return Math.round((val / this.maxBarHeight) * 100);
  }
}
