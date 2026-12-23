import { Component, OnInit, OnDestroy, ElementRef, ViewChild } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { SprintService } from '../../../core/services/sprint.service';
import { AnalyticsService } from '../../../core/services/analytics.service';
import { ProjectService } from '../../../core/services/project.service';
import { AuthService } from '../../../core/services/auth.service';
import {
  Sprint, SprintAnalytics, BurndownChart, VelocityChart, Project
} from '../../../core/models/models';
import { Chart, registerables } from 'chart.js';

Chart.register(...registerables);

@Component({
  selector: 'app-sprint-analytics',
  standalone: false,
  templateUrl: './sprint-analytics.component.html',
  styleUrls: ['./sprint-analytics.component.css']
})
export class SprintAnalyticsComponent implements OnInit, OnDestroy {
  @ViewChild('burndownCanvas') burndownCanvas!: ElementRef<HTMLCanvasElement>;
  @ViewChild('velocityCanvas') velocityCanvas!: ElementRef<HTMLCanvasElement>;

  sprint: Sprint | null = null;
  analytics: SprintAnalytics | null = null;
  burndown: BurndownChart | null = null;
  velocity: VelocityChart | null = null;
  projects: Project[] = [];

  loading = true;
  error = '';

  private burndownChart: Chart | null = null;
  private velocityChart: Chart | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    public auth: AuthService,
    private sprintService: SprintService,
    private analyticsService: AnalyticsService,
    private projectService: ProjectService
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id')!;
    this.sprintService.getById(id).subscribe({
      next: s => {
        this.sprint = s;
        this.loadAnalytics(id, s.projectId);
      },
      error: () => { this.error = 'Sprint not found.'; this.loading = false; }
    });
  }

  private loadAnalytics(sprintId: string, projectId: string): void {
    let loaded = 0;
    const done = () => { if (++loaded === 3) { this.loading = false; this.renderCharts(); } };

    this.sprintService.getAnalytics(sprintId).subscribe({
      next: a => { this.analytics = a; done(); },
      error: () => done()
    });

    this.sprintService.getBurndown(sprintId).subscribe({
      next: b => { this.burndown = b; done(); },
      error: () => done()
    });

    this.analyticsService.getVelocity(projectId).subscribe({
      next: v => { this.velocity = v; done(); },
      error: () => done()
    });
  }

  private renderCharts(): void {
    // Use setTimeout to ensure ViewChild refs are available after loading=false
    setTimeout(() => {
      this.renderBurndown();
      this.renderVelocity();
    }, 50);
  }

  private renderBurndown(): void {
    if (!this.burndown || !this.burndownCanvas) return;
    const points = this.burndown.points;
    if (!points.length) return;

    const labels = points.map(p => p.date);
    const ideal = points.map(p => p.idealRemaining);
    // Only include actual data up to today (actualRemaining >= 0)
    const actualData = points
      .filter(p => p.actualRemaining >= 0)
      .map(p => ({ x: p.date, y: p.actualRemaining }));

    if (this.burndownChart) this.burndownChart.destroy();
    this.burndownChart = new Chart(this.burndownCanvas.nativeElement, {
      type: 'line',
      data: {
        labels,
        datasets: [
          {
            label: 'Ideal Burndown',
            data: ideal,
            borderColor: 'rgba(0,212,255,0.5)',
            borderDash: [6, 4],
            borderWidth: 2,
            pointRadius: 0,
            fill: false,
            tension: 0
          } as any,
          {
            label: 'Actual Remaining',
            data: actualData,
            borderColor: '#ff6b6b',
            backgroundColor: 'rgba(255,107,107,0.1)',
            borderWidth: 2,
            pointRadius: 3,
            pointBackgroundColor: '#ff6b6b',
            fill: true,
            tension: 0.3
          } as any
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { labels: { color: '#7ab3d4', font: { size: 12 } } },
          tooltip: { mode: 'index', intersect: false }
        },
        scales: {
          x: {
            ticks: { color: '#4a7a9b', maxTicksLimit: 8 },
            grid: { color: 'rgba(255,255,255,0.04)' }
          },
          y: {
            beginAtZero: true,
            ticks: { color: '#4a7a9b' },
            grid: { color: 'rgba(255,255,255,0.04)' },
            title: { display: true, text: 'Story Points', color: '#4a7a9b' }
          }
        }
      }
    });
  }

  private renderVelocity(): void {
    if (!this.velocity || !this.velocityCanvas) return;
    const sprints = this.velocity.sprints;
    if (!sprints.length) return;

    if (this.velocityChart) this.velocityChart.destroy();
    this.velocityChart = new Chart(this.velocityCanvas.nativeElement, {
      type: 'bar',
      data: {
        labels: sprints.map(s => s.sprintName),
        datasets: [
          {
            label: 'Committed',
            data: sprints.map(s => s.committedPoints),
            backgroundColor: 'rgba(0,119,182,0.6)',
            borderColor: '#0077b6',
            borderWidth: 1,
            borderRadius: 4
          },
          {
            label: 'Completed',
            data: sprints.map(s => s.completedPoints),
            backgroundColor: 'rgba(0,212,255,0.6)',
            borderColor: '#00d4ff',
            borderWidth: 1,
            borderRadius: 4
          }
        ]
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { labels: { color: '#7ab3d4', font: { size: 12 } } },
          tooltip: { mode: 'index', intersect: false }
        },
        scales: {
          x: {
            ticks: { color: '#4a7a9b' },
            grid: { color: 'rgba(255,255,255,0.04)' }
          },
          y: {
            beginAtZero: true,
            ticks: { color: '#4a7a9b' },
            grid: { color: 'rgba(255,255,255,0.04)' },
            title: { display: true, text: 'Story Points', color: '#4a7a9b' }
          }
        }
      }
    });
  }

  ngOnDestroy(): void {
    this.burndownChart?.destroy();
    this.velocityChart?.destroy();
  }

  statusClass(s: string): string {
    return { PLANNED: 'planning', ACTIVE: 'active', COMPLETED: 'completed', CANCELLED: 'cancelled' }[s] ?? '';
  }
}
