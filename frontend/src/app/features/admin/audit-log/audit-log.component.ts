import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-audit-log',
  standalone: false,
  templateUrl: './audit-log.component.html',
  styleUrls: ['./audit-log.component.css']
})
export class AuditLogComponent implements OnInit {
  logs: any[] = [];
  filtered: any[] = [];
  search = '';
  actionFilter = '';
  loading = true;

  actions = ['LOGIN', 'LOGOUT', 'CREATE_PROJECT', 'UPDATE_PROJECT', 'DELETE_PROJECT',
    'CREATE_USER', 'UPDATE_ROLE', 'DEACTIVATE_USER', 'CREATE_SPRINT', 'CREATE_TASK',
    'UPDATE_TASK', 'DELETE_TASK', 'DEPLOY', 'ROLLBACK'];

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http.get<any[]>(`${environment.apiUrl}/admin/audit-log`).subscribe({
      next: logs => { this.logs = logs; this.applyFilter(); this.loading = false; },
      error: () => this.loading = false
    });
  }

  applyFilter(): void {
    this.filtered = this.logs.filter(l => {
      const matchSearch = !this.search ||
        l.actorName?.toLowerCase().includes(this.search.toLowerCase()) ||
        l.actorEmail?.toLowerCase().includes(this.search.toLowerCase()) ||
        l.description?.toLowerCase().includes(this.search.toLowerCase());
      const matchAction = !this.actionFilter || l.action === this.actionFilter;
      return matchSearch && matchAction;
    });
  }

  severityClass(action: string): string {
    if (['DELETE_PROJECT', 'DEACTIVATE_USER', 'ROLLBACK'].includes(action)) return 'high';
    if (['UPDATE_ROLE', 'DEPLOY', 'DELETE_TASK'].includes(action)) return 'medium';
    return 'low';
  }
}
