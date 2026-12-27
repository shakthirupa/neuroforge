import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { LifecycleService, Requirement, TestCase, Execution } from '../../core/services/lifecycle.service';
import { AuthService } from '../../core/services/auth.service';
@Component({selector:'app-lifecycle',standalone:false,templateUrl:'./lifecycle.component.html',styleUrls:['./lifecycle.component.css']})
export class LifecycleComponent implements OnInit {
  project=''; requirements:Requirement[]=[]; tests:TestCase[]=[]; history:Execution[]=[];
  selected=''; error=''; notice='';
  requirement:Omit<Requirement,'id'>={title:'',description:'',priority:'MEDIUM',status:'DRAFT'};
  test:Omit<TestCase,'id'>={title:'',steps:'',expected:'',requirementId:null};
  requirementId?:string; testId?:string;
  constructor(private route:ActivatedRoute,private api:LifecycleService,public auth:AuthService){}
  get manageRequirements(){return this.auth.hasRole('ADMIN','PROJECT_MANAGER','TECH_LEAD');}
  get manageTests(){return this.auth.hasRole('ADMIN','PROJECT_MANAGER','TECH_LEAD','TESTER');}
  get executeTests(){return this.auth.hasRole('ADMIN','TECH_LEAD','TESTER','DEVELOPER');}
  ngOnInit(){this.project=this.route.snapshot.paramMap.get('id')!;this.load();}
  load(){
    this.api.get<Requirement>(this.project,'requirements').subscribe({next:r=>this.requirements=r,error:e=>this.fail(e)});
    this.api.get<TestCase>(this.project,'tests').subscribe({next:r=>this.tests=r,error:e=>this.fail(e)});
  }
  fail(e:any){this.error=e.error?.detail || 'Request failed.';this.notice='';}
  saveRequirement(){
    this.api.save<Requirement>(this.project,'requirements',this.requirement,this.requirementId).subscribe({
      next:()=>{this.requirement={title:'',description:'',priority:'MEDIUM',status:'DRAFT'};this.requirementId=undefined;this.error='';this.notice='Requirement saved.';this.load();},error:e=>this.fail(e)});
  }
  editRequirement(r:Requirement){this.requirement={...r};this.requirementId=r.id;}
  saveTest(){
    this.api.save<TestCase>(this.project,'tests',this.test,this.testId).subscribe({
      next:()=>{this.test={title:'',steps:'',expected:'',requirementId:null};this.testId=undefined;this.error='';this.notice='Test case saved.';this.load();},error:e=>this.fail(e)});
  }
  editTest(t:TestCase){this.test={...t};this.testId=t.id;}
  showHistory(id:string){this.selected=id;this.api.get<Execution>(this.project,'tests/'+id+'/executions').subscribe({next:r=>this.history=r,error:e=>this.fail(e)});}
  record(id:string,result:string){
    const notes=prompt('Execution notes') ?? '';
    this.api.save<Execution>(this.project,'tests/'+id+'/executions',{result,notes}).subscribe({
      next:()=>{this.notice='Test result recorded.';this.error='';this.showHistory(id);},error:e=>this.fail(e)});
  }
}
