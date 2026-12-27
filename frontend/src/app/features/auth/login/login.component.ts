import { Component } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-login',
  standalone: false,
  templateUrl: './login.component.html',
  styleUrls: ['./login.component.css']
})
export class LoginComponent {
  form: FormGroup;
  loading = false;
  showPassword = false;
  errorMessage = '';

  constructor(private fb: FormBuilder, private auth: AuthService, private router: Router) {
    if (this.auth.isLoggedIn) this.router.navigate(['/dashboard']);
    this.form = this.fb.group({
      email: ['', [Validators.required, Validators.email]],
      password: ['', Validators.required]
    });
  }

  async signInWithSso(): Promise<void> {
    this.loading = true; this.errorMessage = '';
    try { await this.auth.startSso(); }
    catch { this.loading = false; this.errorMessage = 'Cannot reach the identity server. Please try again.'; }
  }
  get ssoEnabled(): boolean { return this.auth.ssoEnabled; }

  async submit(): Promise<void> {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.loading = true;
    this.errorMessage = '';
    try {
      await this.auth.login(this.form.value.email, this.form.value.password);
      this.router.navigate(['/dashboard']);
    } catch (err: any) {
      this.loading = false;
      const status = err?.status;
      const errBody = err?.error?.error ?? '';
      if (status === 401 || errBody === 'invalid_grant' || errBody === 'invalid_credentials') {
        this.errorMessage = 'Invalid email or password.';
      } else if (status === 403 && errBody === 'account_deactivated') {
        this.errorMessage = 'Your account has been deactivated. Kindly contact the admin.';
      } else if (status === 0) {
        this.errorMessage = 'Cannot reach authentication server. Make sure Keycloak is running on port 8180.';
      } else {
        this.errorMessage = 'Login failed. Please try again.';
      }
    }
  }
}

