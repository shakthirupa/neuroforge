import { Component, ChangeDetectionStrategy, ChangeDetectorRef } from '@angular/core';
import { FormBuilder, FormGroup, Validators, AbstractControl } from '@angular/forms';
import { Router } from '@angular/router';
import { UserService } from '../../../core/services/user.service';
import { NotificationService } from '../../../core/services/notification.service';
import { RoleMetadataService, RoleMeta } from '../../../core/services/role-metadata.service';
import { Role } from '../../../core/models/models';

@Component({
  selector: 'app-register',
  standalone: false,
  templateUrl: './register.component.html',
  styleUrls: ['./register.component.css'],
  changeDetection: ChangeDetectionStrategy.Default
})
export class RegisterComponent {
  form: FormGroup;
  loading = false;
  showPassword = false;
  showConfirm = false;
  selectedRole: Role | null = null;
  roleError = false;
  termsError = false;
  errorMessage = '';

  publicRoles: RoleMeta[];

  constructor(
    private fb: FormBuilder,
    private userService: UserService,
    private notify: NotificationService,
    private router: Router,
    private roleMeta: RoleMetadataService,
    private cdr: ChangeDetectorRef
  ) {
    this.publicRoles = roleMeta.getPublicRoles();
    this.form = this.fb.group({
      fullName: ['', [Validators.required, Validators.minLength(2)]],
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(8), this.passwordStrength]],
      confirmPassword: ['', Validators.required],
      terms: [false, Validators.requiredTrue]
    }, { validators: this.passwordMatch });
  }

  passwordMatch(g: AbstractControl) {
    return g.get('password')?.value === g.get('confirmPassword')?.value ? null : { mismatch: true };
  }

  passwordStrength(c: AbstractControl) {
    const v = c.value as string;
    if (!v) return null;
    const hasUpper = /[A-Z]/.test(v);
    const hasLower = /[a-z]/.test(v);
    const hasDigit = /\d/.test(v);
    return hasUpper && hasLower && hasDigit ? null : { weak: true };
  }

  get passwordStrengthLevel(): number {
    const v = this.form.get('password')?.value as string ?? '';
    let score = 0;
    if (v.length >= 8) score++;
    if (/[A-Z]/.test(v)) score++;
    if (/[a-z]/.test(v)) score++;
    if (/\d/.test(v)) score++;
    if (/[^A-Za-z0-9]/.test(v)) score++;
    return score;
  }

  get strengthLabel(): string {
    const s = this.passwordStrengthLevel;
    if (s <= 2) return 'Weak';
    if (s <= 3) return 'Fair';
    if (s === 4) return 'Good';
    return 'Strong';
  }

  selectRole(role: Role): void {
    this.selectedRole = role;
    this.roleError = false;
  }
  get selectedRoleDetails(): RoleMeta | null {
  return this.publicRoles.find(
    r => r.role === this.selectedRole
  ) ?? null;
}

  submit(): void {
    this.roleError = !this.selectedRole;
    this.termsError = !this.form.get('terms')?.value;
    if (this.form.invalid || !this.selectedRole) return;

    this.loading = true;
    this.errorMessage = '';
    const { fullName, email, password } = this.form.value;
    this.userService.register({ fullName, email, password, role: this.selectedRole }).subscribe({
      next: (user) => {
        this.notify.success('Account created successfully!');
        this.router.navigate(['/role-information'], {
          state: { role: user.role, fullName: user.fullName, email: user.email }
        });
      },
      error: (err) => {
        this.loading = false;
        if (err.status === 409) {
          const detail: string = err.error?.detail || '';
          if (detail.startsWith('SAME_ROLE:')) {
            const role = detail.split(':')[1];
            this.errorMessage = `You have already registered as ${role}. Please login instead.`;
          } else if (detail.startsWith('DIFF_ROLE:')) {
            const role = detail.split(':')[1];
            this.errorMessage = `This email is already registered as ${role}. You are not permitted to register with a different role.`;
          } else {
            this.errorMessage = 'This email is already registered.';
          }
        } else if (err.status === 400) {
          this.errorMessage = 'Invalid registration details. Please check your input.';
        } else {
          this.errorMessage = 'Registration failed. Please try again.';
        }
        this.cdr.detectChanges();
      }
    });
  }
}
