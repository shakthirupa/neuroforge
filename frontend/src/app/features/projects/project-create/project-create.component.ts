import { Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ProjectService } from '../../../core/services/project.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ProjectStatus } from '../../../core/models/models';

@Component({
  selector: 'app-project-create',
  standalone: false,
  templateUrl: './project-create.component.html',
  styleUrls: ['./project-create.component.css']
})
export class ProjectCreateComponent {
  form: FormGroup;
  loading = false;
  statuses: ProjectStatus[] = ['PLANNING', 'ACTIVE', 'ON_HOLD', 'COMPLETED'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

  constructor(
    private fb: FormBuilder,
    private projectService: ProjectService,
    private notify: NotificationService,
    private router: Router
  ) {
    this.form = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(2)]],
      description: ['', Validators.required],
      status: ['PLANNING', Validators.required],
      priority: ['MEDIUM', Validators.required],
      startDate: [''],
      endDate: ['']
    });
  }

  submit(): void {
    if (this.form.invalid) return;
    this.loading = true;
    this.projectService.create(this.form.value).subscribe({
      next: (p) => {
        this.notify.success('Project created successfully.');
        this.router.navigate(['/projects', p.id]);
      },
      error: () => {
        this.loading = false;
        this.notify.error('Failed to create project.');
      }
    });
  }
}
