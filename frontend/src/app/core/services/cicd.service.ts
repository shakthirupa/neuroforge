import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  PipelineSummary, PipelineDetail, PipelineRun, PipelineStage,
  PipelineDeployment, PipelineRelease, CicdDashboard, DeploymentEnvironment
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class CicdService {
  private base = `${environment.apiUrl}/cicd`;

  constructor(private http: HttpClient) {}

  getDashboard(): Observable<CicdDashboard> {
    return this.http.get<CicdDashboard>(`${this.base}/dashboard`);
  }

  getPipelines(): Observable<PipelineSummary[]> {
    return this.http.get<PipelineSummary[]>(`${this.base}/pipelines`);
  }

  getPipeline(id: string): Observable<PipelineDetail> {
    return this.http.get<PipelineDetail>(`${this.base}/pipelines/${id}`);
  }

  createPipeline(req: { name: string; branch: string; ghOwner: string; ghRepo: string; ghWorkflowId: string; projectId?: string }): Observable<PipelineSummary> {
    return this.http.post<PipelineSummary>(`${this.base}/pipelines`, req);
  }

  deletePipeline(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/pipelines/${id}`);
  }

  getRuns(id: string): Observable<PipelineRun[]> {
    return this.http.get<PipelineRun[]>(`${this.base}/pipelines/${id}/runs`);
  }

  getStages(runId: string): Observable<PipelineStage[]> {
    return this.http.get<PipelineStage[]>(`${this.base}/runs/${runId}/stages`);
  }

  getDeployments(id: string): Observable<PipelineDeployment[]> {
    return this.http.get<PipelineDeployment[]>(`${this.base}/pipelines/${id}/deployments`);
  }

  getAllDeployments(): Observable<PipelineDeployment[]> {
    return this.http.get<PipelineDeployment[]>(`${this.base}/deployments`);
  }

  getReleases(id: string): Observable<PipelineRelease[]> {
    return this.http.get<PipelineRelease[]>(`${this.base}/pipelines/${id}/releases`);
  }

  getAllReleases(): Observable<PipelineRelease[]> {
    return this.http.get<PipelineRelease[]>(`${this.base}/releases`);
  }

  createRelease(pipelineId: string, req: { version: string; releaseName?: string; notes?: string; critical?: boolean; releasedBy?: string; deploymentId?: string }): Observable<PipelineRelease> {
    return this.http.post<PipelineRelease>(`${this.base}/pipelines/${pipelineId}/releases`, req);
  }

  trigger(id: string, triggeredBy: string): Observable<PipelineRun> {
    return this.http.post<PipelineRun>(`${this.base}/pipelines/${id}/trigger`, { triggeredBy });
  }

  deploy(id: string, environment: DeploymentEnvironment, version: string, deployedBy: string): Observable<PipelineDeployment> {
    return this.http.post<PipelineDeployment>(`${this.base}/pipelines/${id}/deploy`, { environment, version, deployedBy });
  }

  rollback(id: string, targetVersion: string, deployedBy: string): Observable<PipelineDeployment> {
    return this.http.post<PipelineDeployment>(`${this.base}/pipelines/${id}/rollback`, { targetVersion, deployedBy });
  }

  syncRun(pipelineId: string, runId: string): Observable<PipelineRun> {
    return this.http.post<PipelineRun>(`${this.base}/pipelines/${pipelineId}/runs/${runId}/sync`, {});
  }

  getConsole(runId: string): Observable<string> {
    return this.http.get(`${this.base}/runs/${runId}/console`, { responseType: 'text' });
  }
}
