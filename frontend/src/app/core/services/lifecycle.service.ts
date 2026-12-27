import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, of } from 'rxjs';
import { environment } from '../../../environments/environment';
export interface Requirement { id:string; title:string; description:string; priority:string; status:string; }
export interface TestCase { id:string; title:string; steps:string; expected:string; requirementId:string|null; }
export interface Execution { id:string; result:string; notes:string; executedBy:string; executedAt:string; }
@Injectable({providedIn:'root'})
export class LifecycleService {
  private demo: Record<string,any[]> = {};
  constructor(private http:HttpClient){}
  private url(project:string,path:string){return environment.apiUrl+'/projects/'+project+'/lifecycle/'+path;}
  get<T>(project:string,path:string):Observable<T[]> {
    if(environment.mockMode) return of((this.demo[project+'/'+path] ?? []) as T[]);
    return this.http.get<T[]>(this.url(project,path));
  }
  save<T>(project:string,path:string,body:unknown,id?:string):Observable<T> {
    if(environment.mockMode){
      const key=project+'/'+path, list=this.demo[key] ??= [];
      const value={...(body as object),id:id ?? crypto.randomUUID(),executedAt:new Date().toISOString(),executedBy:'demo'};
      const index=list.findIndex(x=>x.id===id);
      if(index>=0) list[index]=value; else list.unshift(value);
      return of(value as T);
    }
    return id ? this.http.put<T>(this.url(project,path+'/'+id),body) : this.http.post<T>(this.url(project,path),body);
  }
}
