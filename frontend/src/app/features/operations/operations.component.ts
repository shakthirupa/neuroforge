import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Subscription, timer } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { OperationsService, Health, Resources, Slot, Alert, EventRow, LogRow, Tool, Approval } from '../../core/services/operations.service';
import { OpsStreamService } from '../../core/services/ops-stream.service';

interface RollbackRow { id: string; pipelineName: string; fromVersion: string; toVersion: string; environment: string; kind: string; validated: boolean | null; validationSummary: string; createdAt: string; }
interface StreamStatus { mode: string; kafkaStatus: string; received: number; lastReceivedAt: string | null; pendingOutbox: number; }
interface Validation { rollbackId: string; passed: boolean; summary: string; checks: { name: string; passed: boolean; detail: string }[]; validatedAt: string; }
interface Deployment { id: string; pipelineName: string; version: string; environment: string; status: string; deployedAt: string; deployedBy: string; }

@Component({
  selector: 'app-operations',
  standalone: false,
  templateUrl: './operations.component.html',
  styleUrls: ['./operations.component.css']
})
export class OperationsComponent implements OnInit, OnDestroy {
  page = 'health';
  titles: Record<string,string> = { health: 'Service Health & Blue/Green Readiness', resources: 'Resource Monitoring',
    slots: 'Blue/Green Releases', alerts: 'Alert Management', events: 'Event Stream', stream: 'Kafka Stream',
    logs: 'Log Analysis', integrations: 'Integrations', approvals: 'Release Approvals',
    rollbacks: 'Rollback Validation', deployments: 'Deployment Tracking' };
  descriptions: Record<string,string> = { health: 'Live API, database, event delivery and release readiness.',
    resources: 'Live JVM and operating system telemetry.', slots: 'Manage production traffic between release slots.',
    alerts: 'Review and resolve operational alerts.', events: 'Recent platform events.',
    stream: 'Live event delivery with a durable PostgreSQL fallback and optional Kafka publishing.',
    logs: 'Search and filter event and audit records.', integrations: 'DevOps toolchain status.',
    approvals: 'Review critical release requests.', rollbacks: 'Inspect rollback history and validation checks.',
    deployments: 'Recorded deployments across environments.' };
  health?: Health;
  resources?: Resources;
  slots: Slot[] = [];
  rollbacks: RollbackRow[] = [];
  deployments: Deployment[] = [];
  alerts: Alert[] = [];
  events: EventRow[] = [];
  logs: LogRow[] = [];
  tools: Tool[] = [];
  approvals: Approval[] = [];
  validation?: Validation;
  tokenConfigured = false;
  loading = false;
  error = '';
  notice = '';
  version = '';
  query = '';
  actor = '';
  level = 'ALL';
  kind = 'ALL';
  alertStatus = 'ALL';
  streamState = 'Disconnected';
  streamMode = '';
  streamStatus?: StreamStatus;
  private cursor = 0;
  private subs = new Subscription();
  private streamSub?: Subscription;
  private retry?: ReturnType<typeof setTimeout>;
  private generation = 0;
  constructor(private route: ActivatedRoute, private api: OperationsService, public auth: AuthService,
              private stream: OpsStreamService) {}
  get canOperate(): boolean { return this.auth.hasRole('ADMIN', 'DEVOPS_ENGINEER'); }
  get canApprove(): boolean { return this.auth.hasRole('ADMIN', 'PROJECT_MANAGER'); }
  ngOnInit(): void {
    this.subs.add(this.route.data.subscribe(d => {
      this.generation++;
      this.stopStream();
      this.page = d['page'] || 'health'; this.error = ''; this.notice = ''; this.validation = undefined;
      this.load();
    }));
    this.subs.add(timer(30000, 30000).subscribe(() => {
      if (['health','resources','alerts'].includes(this.page) && !this.loading) this.load();
      if (this.page === 'stream') this.refreshStreamStatus();
    }));
  }
  ngOnDestroy(): void { this.generation++; this.stopStream(); this.subs.unsubscribe(); }
  private stopStream(): void {
    this.streamSub?.unsubscribe(); this.streamSub = undefined;
    if (this.retry) clearTimeout(this.retry);
    this.retry = undefined;
  }
  private refreshStreamStatus(): void {
    this.subs.add(this.api.get<StreamStatus>('/ops/stream/status').subscribe({
      next: status => this.streamStatus = status, error: () => this.streamStatus = undefined
    }));
  }
  private connect(): void {
    this.stopStream();
    if (this.page !== 'stream') return;
    this.streamState = 'Connecting';
    this.streamSub = this.stream.connect(this.cursor).subscribe({
      next: frame => {
        if (frame.type === 'connected') {
          this.streamState = 'Connected'; this.streamMode = frame.mode; this.cursor = frame.cursor;
        } else {
          this.cursor = Math.max(this.cursor, frame.event.id);
          this.events = [frame.event, ...this.events.filter(e => e.id !== frame.event.id)].slice(0, 200);
        }
      },
      error: () => {
        this.streamState = 'Reconnecting';
        this.retry = setTimeout(() => this.connect(), 3000);
      }
    });
  }
  load(): void {
    this.loading = true; this.error = '';
    const page = this.page;
    const generation = this.generation;
    const receive = <T>(path: string, assign: (v: T) => void, params: Record<string,string> = {}) => {
      this.subs.add(this.api.get<T>(path, params).subscribe({
        next: v => { if (this.generation === generation && this.page === page) { assign(v); this.loading = false; } },
        error: e => { if (this.generation === generation && this.page === page) {
          this.loading = false; this.error = e.error?.detail || 'Unable to load data.';
        } }
      }));
    };
    switch (page) {
      case 'health':
        receive<Health>('/ops/health', v => { this.health = v; this.slots = v.slots || []; }); break;
      case 'resources': receive<Resources>('/ops/resources', v => this.resources = v); break;
      case 'slots':
        receive<Slot[]>('/ops/slots', v => this.slots = v);
        this.subs.add(this.api.get<RollbackRow[]>('/cicd/rollback-history').subscribe({
          next: v => this.rollbacks = v, error: () => this.error = 'Unable to load rollback history.'
        })); break;
      case 'rollbacks': receive<RollbackRow[]>('/cicd/rollback-history', v => this.rollbacks = v); break;
      case 'deployments': receive<Deployment[]>('/cicd/deployments', v => this.deployments = v); break;
      case 'alerts': receive<Alert[]>('/ops/alerts', v => this.alerts = v, {status: this.alertStatus}); break;
      case 'events': receive<EventRow[]>('/ops/events', v => this.events = v, {limit: '100'}); break;
      case 'stream':
        this.stopStream(); this.streamState = 'Connecting'; this.refreshStreamStatus();
        receive<EventRow[]>('/ops/events', v => {
          this.events = v; this.cursor = v[0]?.id || 0; this.connect();
        }, {limit: '100'}); break;
      case 'logs': receive<LogRow[]>('/ops/logs', v => this.logs = v,
        {q: this.query, level: this.level, type: this.kind, actor: this.actor}); break;
      case 'integrations': receive<{tools: Tool[]; tokenConfigured: boolean}>('/ops/integrations',
        v => { this.tools = v.tools; this.tokenConfigured = v.tokenConfigured; }); break;
      case 'approvals': receive<Approval[]>('/cicd/releases', v => this.approvals = v); break;
      default: this.loading = false;
    }
  }
  exportMetrics(): void {
    if (!this.resources) return;
    const blob = new Blob([JSON.stringify(this.resources, null, 2)], {type: 'application/json'});
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url; link.download = 'nexus-metrics-' + new Date().toISOString().replace(/[:.]/g, '-') + '.json';
    link.click(); setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  validate(id: string): void {
    this.error = ''; this.validation = undefined;
    this.subs.add(this.api.post<Validation>('/cicd/rollbacks/' + id + '/validate').subscribe({
      next: v => { this.validation = v; this.notice = v.summary; this.load(); },
      error: e => this.error = e.error?.detail || 'Rollback validation failed.'
    }));
  }
  action(path: string, body: unknown = {}): void {
    this.error = ''; this.notice = '';
    this.subs.add(this.api.post<any>(path, body).subscribe({
      next: result => { this.notice = result?.summary || 'Action completed.'; this.version = ''; this.load(); },
      error: e => this.error = e.error?.detail || e.message || 'Action failed.'
    }));
  }
  loadSlot(): void {
    if (!/^[A-Za-z0-9][A-Za-z0-9._-]{0,39}$/.test(this.version)) { this.error = 'Enter a valid version tag.'; return; }
    this.action('/ops/slots/load', {version: this.version});
  }
  promote(): void { if (confirm('Switch production traffic to the standby slot?')) this.action('/ops/slots/switch'); }
  reject(id: string): void {
    const reason = prompt('Reason for rejection');
    if (reason?.trim()) this.action('/cicd/releases/' + id + '/reject', {reason});
  }
  good(status: string): boolean { return ['UP','HEALTHY','CONNECTED','ONLINE','CONFIGURED','APPROVED','RESOLVED','PASSED','SUCCESS'].includes(status); }
  bad(status: string): boolean { return ['DOWN','UNHEALTHY','FAILED','CRITICAL','REJECTED','OFFLINE'].includes(status); }
  get pendingCount(): number { return this.approvals.filter(x => x.approvalStatus === 'PENDING').length; }
}

