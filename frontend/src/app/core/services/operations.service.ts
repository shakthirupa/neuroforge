import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, of, throwError } from 'rxjs';
import { MockDataService } from './mock-data.service';
import { environment } from '../../../environments/environment';

export interface Slot { slot: string; version: string; trafficPercent: number; state: string; health: string; updatedBy: string; updatedAt: string; }
export interface Health { overall: string; uptimeSeconds: number; apiStatus: string; dbStatus: string; dbLatencyMs: number; streamMode: string; streamEvents: number; openAlerts: number; criticalAlerts: number; slots: Slot[]; matrix: { component: string; status: string; details: string }[]; checkedAt: string; }
export interface Resources { collectedAt: string; processCpuPercent: number; systemCpuPercent: number; heapUsedMb: number; heapMaxMb: number; heapCommittedMb: number; nonHeapUsedMb: number; peakThreads: number; heapPercent: number; liveThreads: number; cpuCount: number; dbReachable: boolean; dbLatencyMs: number; osTotalMb: number; osFreeMb: number; osMemoryPercent: number; telemetry: { metric: string; value: string; notes: string }[]; }
export interface Alert { id: string; title: string; message: string; severity: string; source: string; status: string; createdAt: string; }
export interface EventRow { id: number; topic: string; type: string; severity: string; actor: string; payload: string; createdAt: string; }
export interface LogRow { kind: string; reference: string; timestamp: string; level: string; category: string; detail: string; actor: string; outcome: string; }
export interface Tool { id: string; tool: string; status: string; details: Record<string,string>; }
export interface Approval { id: string; pipelineName: string; version: string; releaseName: string; critical: boolean; approvalStatus: string; requestedBy: string; createdAt: string; }

@Injectable({ providedIn: 'root' })
export class OperationsService {
  private base = environment.apiUrl;
  private mockSlots: Slot[] = [
    { slot: 'BLUE', version: 'v1.0.0', trafficPercent: 100, state: 'ACTIVE', health: 'HEALTHY', updatedBy: 'system', updatedAt: new Date().toISOString() },
    { slot: 'GREEN', version: 'none', trafficPercent: 0, state: 'STANDBY', health: 'HEALTHY', updatedBy: 'system', updatedAt: new Date().toISOString() }
  ];
  private mockAlerts: Alert[] = [{ id: 'demo-alert', title: 'Example deployment warning', message: 'Demonstration alert', severity: 'WARN', source: 'demo', status: 'OPEN', createdAt: new Date().toISOString() }];
  private mockApprovals: Approval[] = [{ id: 'demo-release', pipelineName: 'Nexus API', version: 'v1.1.0', releaseName: 'API release', critical: true, approvalStatus: 'PENDING', requestedBy: 'demo', createdAt: new Date().toISOString() }];
  constructor(private http: HttpClient, private mock: MockDataService) {}
  private demoReleases(): Approval[] {
    if (!this.mock.cicdReleases.some(x => x.id === 'demo-release')) {
      this.mock.cicdReleases.push(...this.mockApprovals);
      this.mock.saveCicd();
    }
    return this.mock.cicdReleases;
  }
  get<T>(path: string, params: Record<string,string> = {}): Observable<T> {
    if (environment.mockMode) return of(this.demo(path) as T);
    return this.http.get<T>(this.base + path, { params: new HttpParams({ fromObject: params }) });
  }
  post<T>(path: string, body: unknown = {}): Observable<T> {
    if (environment.mockMode) {
      const now = new Date().toISOString();
      if (path === '/ops/slots/load') {
        const s = this.mockSlots.find(x => x.state === 'STANDBY')!;
        s.version = (body as {version:string}).version; s.updatedAt = now; return of(s as T);
      }
      if (path === '/ops/slots/switch') {
        const s = this.mockSlots.find(x => x.state === 'STANDBY')!;
        if (s.version === 'none') return throwError(() => new Error('Load a version first.'));
        this.mockSlots.forEach(x => { x.state = x === s ? 'ACTIVE' : 'STANDBY'; x.trafficPercent = x === s ? 100 : 0; x.updatedAt = now; });
        return of(s as T);
      }
      const alert = this.mockAlerts.find(x => path.startsWith('/ops/alerts/' + x.id + '/'));
      if (alert) { alert.status = path.endsWith('/resolve') ? 'RESOLVED' : 'ACKNOWLEDGED'; return of(alert as T); }
      const release = this.demoReleases().find(x => path.startsWith('/cicd/releases/' + x.id + '/'));
      if (release) { release.approvalStatus = path.endsWith('/approve') ? 'APPROVED' : 'REJECTED'; this.mock.saveCicd(); return of(release as T); }
      return of({ message: 'Demo action completed' } as T);
    }
    return this.http.post<T>(this.base + path, body);
  }
  private demo(path: string): unknown {
    const now = new Date().toISOString();
    switch (path) {
      case '/ops/health': return { overall: 'UP', uptimeSeconds: 3600, apiStatus: 'UP', dbStatus: 'UP', dbLatencyMs: 4, streamMode: 'DB_POLL_FALLBACK', streamEvents: 12, openAlerts: this.mockAlerts.filter(x => x.status !== 'RESOLVED').length, criticalAlerts: 0, slots: this.mockSlots, checkedAt: now, matrix: [{ component: 'HTTP API', status: 'UP', details: 'Demo API' }, { component: 'PostgreSQL', status: 'CONNECTED', details: '4 ms' }] };
      case '/ops/resources': return { collectedAt: now, processCpuPercent: 12, systemCpuPercent: 24, heapUsedMb: 256, heapMaxMb: 1024, heapPercent: 25, liveThreads: 32, cpuCount: 8, dbReachable: true, dbLatencyMs: 4, osTotalMb: 16384, osFreeMb: 8192, osMemoryPercent: 50, telemetry: [] };
      case '/ops/slots': return this.mockSlots;
      case '/cicd/rollback-history': return [];
      case '/ops/alerts': return this.mockAlerts;
      case '/ops/events': return [{ id: 1, topic: 'neuroforge.release.v1', type: 'SLOT_PROMOTED', severity: 'INFO', actor: 'demo', payload: '{}', createdAt: now }];
      case '/ops/logs': return [{ kind: 'EVENT', reference: 'EVT-1', timestamp: now, level: 'INFO', category: 'SLOT_PROMOTED', detail: '{}', actor: 'demo' }];
      case '/ops/integrations': return { tokenConfigured: false, checkedAt: now, tools: ['Git','Docker','GitHub Actions','Jenkins','SonarQube','PostgreSQL'].map(tool => ({ id: tool, tool, status: 'DEMO', details: { summary: 'Example integration' } })) };
      case '/cicd/releases': return this.demoReleases();
      default: return [];
    }
  }
}


