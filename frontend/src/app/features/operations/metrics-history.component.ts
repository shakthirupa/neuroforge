import { AfterViewInit, Component, ElementRef, OnDestroy, ViewChild } from '@angular/core';
import Chart from 'chart.js/auto';
import { Subscription, timer } from 'rxjs';
import { OperationsService } from '../../core/services/operations.service';

interface MetricPoint { timestamp: number; value: number; }
interface MetricSeries { name: string; unit: string; points: MetricPoint[]; }
interface MetricHistory { range: string; series: MetricSeries[]; }

@Component({
  selector: 'app-metrics-history',
  standalone: false,
  template: `
    <div class="history-panel">
      <div class="history-header">
        <div><h3>Resource History</h3><p>Prometheus measurements over time</p></div>
        <label>Time range
          <select [(ngModel)]="range" (ngModelChange)="load()">
            <option value="15m">Last 15 minutes</option>
            <option value="1h">Last hour</option>
            <option value="6h">Last 6 hours</option>
            <option value="24h">Last 24 hours</option>
          </select>
        </label>
      </div>
      <p class="history-error" role="status" *ngIf="error">{{ error }}</p>
      <div class="charts">
        <div><h4>Process CPU (%)</h4>
          <div class="plot"><canvas #cpu role="img" aria-label="Process CPU percentage over time" [hidden]="!cpuReady"></canvas>
            <p *ngIf="!cpuReady && !error">Waiting for CPU samples.</p></div></div>
        <div><h4>JVM heap (MiB)</h4>
          <div class="plot"><canvas #heap role="img" aria-label="JVM heap memory over time" [hidden]="!heapReady"></canvas>
            <p *ngIf="!heapReady && !error">Waiting for heap samples.</p></div></div>
      </div>
      <p class="updated" *ngIf="updated">Updated {{ updated | date:'medium' }} · Refreshes every 30 seconds</p>
    </div>
  `,
  styles: [`
    .history-panel { margin-top:16px; padding:20px; background:var(--bg-card); border:1px solid var(--border); border-radius:10px; }
    .history-header { display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap; }
    h3,h4 { color:var(--text-hi); margin:0 0 6px; } p,label { color:var(--text-mid); font-size:13px; }
    select { margin-left:8px; padding:8px; border:1px solid var(--border-hi); border-radius:6px; background:var(--bg-input); color:var(--text-hi); }
    .charts { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:20px; margin-top:20px; }
    .plot { position:relative; height:220px; } .history-error { color:var(--danger); }
    .updated { margin-top:10px; } @media(max-width:1100px) { .charts { grid-template-columns:1fr; } }
  `]
})
export class MetricsHistoryComponent implements AfterViewInit, OnDestroy {
  @ViewChild('cpu') private cpu!: ElementRef<HTMLCanvasElement>;
  @ViewChild('heap') private heap!: ElementRef<HTMLCanvasElement>;
  range = '1h';
  error = '';
  updated?: Date;
  cpuReady = false;
  heapReady = false;
  private charts = new Map<string, Chart<'line', number[], string>>();
  private refresh?: Subscription;
  private request?: Subscription;

  constructor(private api: OperationsService) {}
  ngAfterViewInit(): void {
    this.refresh = timer(0, 30000).subscribe(() => this.load());
  }
  load(): void {
    this.request?.unsubscribe();
    this.request = this.api.get<MetricHistory>('/ops/metrics/history', { range: this.range }).subscribe({
      next: data => {
        this.error = '';
        const cpu = data.series.find(s => s.name === 'Process CPU')?.points ?? [];
        const heap = data.series.find(s => s.name === 'JVM heap')?.points ?? [];
        this.cpuReady = cpu.length > 0; this.heapReady = heap.length > 0;
        this.draw('cpu', this.cpu.nativeElement, cpu, '#3b82f6', 100);
        this.draw('heap', this.heap.nativeElement, heap, '#16a99a');
        this.updated = new Date();
      },
      error: e => {
        this.error = e.error?.detail || 'Unable to load Prometheus history.';
        this.cpuReady = false; this.heapReady = false; this.updated = undefined;
        this.charts.forEach(c => c.destroy()); this.charts.clear();
      }
    });
  }
  private draw(key: string, canvas: HTMLCanvasElement, points: MetricPoint[], color: string, max?: number): void {
    const old = this.charts.get(key);
    if (!points.length) { old?.destroy(); this.charts.delete(key); return; }
    const labels = points.map(p => new Date(p.timestamp).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }));
    const values = points.map(p => p.value);
    if (old) {
      old.data.labels = labels; old.data.datasets[0].data = values; old.update('none'); return;
    }
    const chart = new Chart<'line', number[], string>(canvas, {
      type: 'line',
      data: { labels, datasets: [{ data: values, borderColor: color, backgroundColor: color + '25',
        fill: true, borderWidth: 2, pointRadius: 0, tension: 0.15 }] },
      options: { responsive: true, maintainAspectRatio: false, animation: false,
        plugins: { legend: { display: false } },
        scales: { x: { ticks: { maxTicksLimit: 5 } }, y: { beginAtZero: true, suggestedMax: max } } }
    });
    this.charts.set(key, chart);
  }
  ngOnDestroy(): void {
    this.refresh?.unsubscribe(); this.request?.unsubscribe();
    this.charts.forEach(c => c.destroy()); this.charts.clear();
  }
}
