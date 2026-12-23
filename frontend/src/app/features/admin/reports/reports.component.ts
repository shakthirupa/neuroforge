import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-reports',
  standalone: false,
  templateUrl: './reports.component.html',
  styleUrls: ['./reports.component.css']
})
export class ReportsComponent implements OnInit {
  summary: any = null;
  loading = true;
  exporting = false;

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http.get<any>(`${environment.apiUrl}/admin/reports/summary`).subscribe({
      next: s => { this.summary = s; this.loading = false; },
      error: () => this.loading = false
    });
  }

  exportReport(type: string): void {
    this.exporting = true;
    setTimeout(() => {
      const data = JSON.stringify(this.summary, null, 2);
      const blob = new Blob([data], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url; a.download = `neuroforge-${type}-report.json`; a.click();
      URL.revokeObjectURL(url);
      this.exporting = false;
    }, 600);
  }
}
