import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { NotificationService } from '../../../core/services/notification.service';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-cicd',
  standalone: false,
  templateUrl: './cicd.component.html',
  styleUrls: ['./cicd.component.css']
})
export class CicdComponent implements OnInit {
  pipelines: any[] = [];
  loading = true;
  confirmAction: { pipeline: any; type: 'deploy' | 'rollback' | 'approve' } | null = null;

  constructor(private http: HttpClient, private notify: NotificationService) {}

  ngOnInit(): void {
    this.http.get<any[]>(`${environment.apiUrl}/admin/pipelines`).subscribe({
      next: p => { this.pipelines = p; this.loading = false; },
      error: () => this.loading = false
    });
  }

  openConfirm(pipeline: any, type: 'deploy' | 'rollback' | 'approve'): void {
    this.confirmAction = { pipeline, type };
  }

  executeAction(): void {
    if (!this.confirmAction) return;
    const { pipeline, type } = this.confirmAction;
    this.http.post(`${environment.apiUrl}/admin/pipelines/${pipeline.id}/${type}`, {}).subscribe({
      next: (updated: any) => {
        Object.assign(pipeline, updated);
        this.notify.success(`${type.charAt(0).toUpperCase() + type.slice(1)} triggered for ${pipeline.name}`);
        this.confirmAction = null;
      },
      error: () => { this.notify.error('Action failed.'); this.confirmAction = null; }
    });
  }

  statusClass(status: string): string {
    const map: Record<string, string> = { SUCCESS: 'success', RUNNING: 'running', FAILED: 'failed', PENDING: 'pending', APPROVED: 'success' };
    return map[status] ?? 'pending';
  }
}
