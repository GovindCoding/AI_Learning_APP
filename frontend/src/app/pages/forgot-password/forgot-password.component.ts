import { Component, OnInit, OnDestroy, inject, PLATFORM_ID } from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { evaluatePasswordPolicy } from '../../utils/password-policy';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, FormsModule, GlassCardComponent, IconComponent],
  template: `
    <div class="min-h-screen flex items-center justify-center p-4 sm:p-6 radial-bg relative overflow-hidden bg-background-light dark:bg-background-dark">
      <div class="absolute top-1/4 left-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-cyan/10 rounded-full blur-[120px] animate-pulse-glow"></div>
      <div class="absolute bottom-1/4 right-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-violet/10 rounded-full blur-[120px] animate-pulse-glow" style="animation-delay: 2s;"></div>

      <app-glass-card customClass="w-full max-w-md p-6 sm:p-8 relative z-10 border border-borderBg-light dark:border-borderBg-dark">
        <!-- Header -->
        <div class="flex flex-col items-center justify-center space-y-2 mb-6">
          <div class="p-2.5 bg-gradient-to-br from-neon-cyan to-neon-violet rounded-2xl shadow-neon-cyan">
            <app-icon name="key" className="w-7 h-7 text-white"></app-icon>
          </div>
          <h2 class="text-xl sm:text-2xl font-bold bg-gradient-to-r from-neon-cyan to-neon-violet bg-clip-text text-transparent tracking-wide mt-1">
            Reset Password
          </h2>
          <p class="text-xs text-slate-500 dark:text-slate-400 text-center">
            Email verification is required before creating a new password
          </p>
        </div>

        <!-- 3-Step Indicator -->
        <div class="flex items-center justify-between mb-6 px-2 text-[11px] font-semibold">
          <div [class]="step >= 1 ? 'text-neon-cyan flex items-center gap-1' : 'text-slate-400 flex items-center gap-1'">
            <span class="w-5 h-5 rounded-full flex items-center justify-center border border-current text-[10px]">1</span>
            <span>Email</span>
          </div>
          <div class="flex-1 h-px bg-borderBg-light dark:bg-borderBg-dark mx-2"></div>
          <div [class]="step >= 2 ? 'text-neon-cyan flex items-center gap-1' : 'text-slate-400 flex items-center gap-1'">
            <span class="w-5 h-5 rounded-full flex items-center justify-center border border-current text-[10px]">2</span>
            <span>Verify</span>
          </div>
          <div class="flex-1 h-px bg-borderBg-light dark:bg-borderBg-dark mx-2"></div>
          <div [class]="step >= 3 ? 'text-neon-cyan flex items-center gap-1' : 'text-slate-400 flex items-center gap-1'">
            <span class="w-5 h-5 rounded-full flex items-center justify-center border border-current text-[10px]">3</span>
            <span>Password</span>
          </div>
        </div>

        @if (errorMsg) {
          <div class="p-3 mb-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-xs text-rose-400 font-semibold text-center">
            {{ errorMsg }}
          </div>
        }

        @if (infoMsg) {
          <div class="p-3 mb-4 rounded-xl bg-neon-cyan/10 border border-neon-cyan/25 text-xs text-neon-cyan font-semibold text-center">
            {{ infoMsg }}
          </div>
        }

        @if (devPreviewCode) {
          <div class="p-3 mb-4 rounded-xl bg-amber-500/10 border border-amber-500/30 text-xs text-amber-400 text-center space-y-1">
            <div class="font-bold">Dev / Offline Email Preview</div>
            <div>
              Verification Code:
              <span class="font-mono font-bold tracking-widest text-sm text-white bg-slate-900 px-2 py-0.5 rounded">{{ devPreviewCode }}</span>
            </div>
          </div>
        }

        <!-- STEP 1: REQUEST EMAIL CODE -->
        @if (step === 1) {
          <form (submit)="handleSendCode($event)" class="space-y-4">
            <div class="space-y-1">
              <label class="text-xs font-semibold text-slate-400 block">Registered Email Address</label>
              <div class="relative">
                <app-icon name="mail" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                <input
                  type="email"
                  required
                  [(ngModel)]="email"
                  name="email"
                  placeholder="name@domain.com"
                  class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                />
              </div>
            </div>

            <button
              type="submit"
              [disabled]="loading"
              class="w-full py-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-sm shadow-neon-cyan hover:opacity-95 transition-all disabled:opacity-50"
            >
              {{ loading ? 'Sending Verification Code...' : 'Send Verification Code' }}
            </button>
          </form>
        }

        <!-- STEP 2: VERIFY 6-DIGIT EMAIL CODE -->
        @if (step === 2) {
          <form (submit)="handleVerifyCode($event)" class="space-y-4">
            <div class="space-y-1">
              <label class="text-xs font-semibold text-slate-400 block">6-Digit Email Verification Code</label>
              <input
                type="text"
                required
                maxlength="6"
                pattern="[0-9]{6}"
                [(ngModel)]="verificationCode"
                name="verificationCode"
                placeholder="123456"
                class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-4 py-2.5 text-center text-lg font-mono tracking-[0.5em] focus:outline-none focus:border-neon-cyan"
              />
            </div>

            <button
              type="submit"
              [disabled]="loading"
              class="w-full py-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-sm shadow-neon-cyan hover:opacity-95 transition-all disabled:opacity-50"
            >
              {{ loading ? 'Verifying Code...' : 'Verify Email Code' }}
            </button>

            <div class="flex items-center justify-between text-xs pt-1">
              <button
                type="button"
                (click)="step = 1; errorMsg = ''; infoMsg = ''"
                class="text-slate-400 hover:text-neon-cyan"
              >
                Change Email
              </button>
              <button
                type="button"
                [disabled]="resendCooldown > 0 || loading"
                (click)="handleResendCode()"
                class="text-neon-cyan hover:underline font-semibold disabled:opacity-40 disabled:no-underline"
              >
                {{ resendCooldown > 0 ? 'Resend in ' + resendCooldown + 's' : 'Resend Code' }}
              </button>
            </div>
          </form>
        }

        <!-- STEP 3: SET NEW PASSWORD -->
        @if (step === 3) {
          <form (submit)="handleResetPassword($event)" class="space-y-4">
            <div class="space-y-1">
              <label class="text-xs font-semibold text-slate-400 block">New Password</label>
              <div class="relative">
                <app-icon name="lock" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                <input
                  [type]="showNewPassword ? 'text' : 'password'"
                  required
                  [(ngModel)]="newPassword"
                  name="newPassword"
                  placeholder="••••••••"
                  class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-10 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                />
                <button
                  type="button"
                  (click)="showNewPassword = !showNewPassword"
                  [attr.aria-label]="showNewPassword ? 'Hide password' : 'Show password'"
                  class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan"
                >
                  <app-icon [name]="showNewPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                </button>
              </div>
            </div>

            <div class="space-y-1">
              <label class="text-xs font-semibold text-slate-400 block">Confirm New Password</label>
              <div class="relative">
                <app-icon name="lock" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                <input
                  [type]="showConfirmPassword ? 'text' : 'password'"
                  required
                  [(ngModel)]="confirmPassword"
                  name="confirmPassword"
                  placeholder="••••••••"
                  class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-10 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                />
                <button
                  type="button"
                  (click)="showConfirmPassword = !showConfirmPassword"
                  [attr.aria-label]="showConfirmPassword ? 'Hide confirm password' : 'Show confirm password'"
                  class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan"
                >
                  <app-icon [name]="showConfirmPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                </button>
              </div>
            </div>

            <div class="p-2.5 rounded-xl bg-slate-100/80 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark grid grid-cols-2 gap-1.5 text-[11px]">
              <div [class]="policy.checks.minLength ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                <app-icon [name]="policy.checks.minLength ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                <span>Min 8 characters</span>
              </div>
              <div [class]="policy.checks.hasUpper ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                <app-icon [name]="policy.checks.hasUpper ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                <span>1 Capital (A-Z)</span>
              </div>
              <div [class]="policy.checks.hasLower ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                <app-icon [name]="policy.checks.hasLower ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                <span>1 Small (a-z)</span>
              </div>
              <div [class]="policy.checks.hasSpecial ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                <app-icon [name]="policy.checks.hasSpecial ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                <span>1 Special (!&#64;#$...)</span>
              </div>
            </div>

            <button
              type="submit"
              [disabled]="loading"
              class="w-full py-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-sm shadow-neon-cyan hover:opacity-95 transition-all disabled:opacity-50"
            >
              {{ loading ? 'Updating Password...' : 'Update Password' }}
            </button>
          </form>
        }

        <!-- STEP 4: SUCCESS -->
        @if (step === 4) {
          <div class="text-center space-y-4 py-2">
            <div class="w-14 h-14 mx-auto rounded-full bg-neon-emerald/15 border border-neon-emerald/30 flex items-center justify-center text-neon-emerald">
              <app-icon name="check-circle-2" className="w-8 h-8"></app-icon>
            </div>
            <p class="text-sm font-semibold text-slate-200">
              Your password has been updated successfully.
            </p>
            <button
              type="button"
              (click)="authService.closeForgotPassword(true)"
              class="w-full py-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-sm shadow-neon-cyan"
            >
              Back to Sign In
            </button>
          </div>
        }

        <!-- Footer Navigation -->
        @if (step < 4) {
          <div class="flex flex-col items-center space-y-2.5 mt-6 pt-4 border-t border-borderBg-light dark:border-borderBg-dark">
            <button
              type="button"
              (click)="authService.closeForgotPassword(true)"
              class="text-xs text-neon-cyan hover:underline font-semibold"
            >
              Back to Sign In
            </button>
            <button
              type="button"
              (click)="authService.continueAsGuest()"
              class="text-xs text-slate-400 hover:text-slate-200"
            >
              Continue as Guest
            </button>
          </div>
        }
      </app-glass-card>
    </div>
  `
})
export class ForgotPasswordComponent implements OnInit, OnDestroy {
  authService = inject(AuthService);
  private platformId = inject(PLATFORM_ID);

  step: 1 | 2 | 3 | 4 = 1;
  email: string = '';
  verificationCode: string = '';
  newPassword: string = '';
  confirmPassword: string = '';

  showNewPassword: boolean = false;
  showConfirmPassword: boolean = false;
  loading: boolean = false;
  errorMsg: string = '';
  infoMsg: string = '';
  devPreviewCode: string | null = null;

  resendCooldown: number = 0;
  private cooldownTimer: ReturnType<typeof setInterval> | null = null;

  get policy() {
    return evaluatePasswordPolicy(this.newPassword);
  }

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      const params = new URLSearchParams(window.location.search);
      const emailParam = params.get('email');
      const codeParam = params.get('code');
      if (emailParam) {
        this.email = emailParam;
      }
      if (emailParam && codeParam && /^\d{6}$/.test(codeParam)) {
        this.verificationCode = codeParam;
        this.step = 2;
      }
    }
  }

  ngOnDestroy(): void {
    if (this.cooldownTimer) {
      clearInterval(this.cooldownTimer);
    }
  }

  async handleSendCode(e: Event): Promise<void> {
    e.preventDefault();
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      const result = await this.authService.requestPasswordReset(this.email);
      if (!result.success) {
        this.errorMsg = result.message;
        return;
      }
      this.infoMsg = result.message;
      this.devPreviewCode = result.devPreviewCode || null;
      this.step = 2;
      this.startResendCooldown();
    } finally {
      this.loading = false;
    }
  }

  async handleResendCode(): Promise<void> {
    if (this.resendCooldown > 0) return;
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      const result = await this.authService.requestPasswordReset(this.email);
      if (result.success) {
        this.infoMsg = 'A new verification code has been sent.';
        this.devPreviewCode = result.devPreviewCode || null;
        this.startResendCooldown();
      } else {
        this.errorMsg = result.message;
      }
    } finally {
      this.loading = false;
    }
  }

  async handleVerifyCode(e: Event): Promise<void> {
    e.preventDefault();
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      const result = await this.authService.verifyResetCode(this.email, this.verificationCode);
      if (!result.valid) {
        this.errorMsg = result.message;
        return;
      }
      this.infoMsg = result.message;
      this.devPreviewCode = null;
      this.step = 3;
    } finally {
      this.loading = false;
    }
  }

  async handleResetPassword(e: Event): Promise<void> {
    e.preventDefault();
    this.errorMsg = '';
    this.infoMsg = '';

    if (!this.policy.valid) {
      this.errorMsg = this.policy.error || 'Password does not meet security requirements.';
      return;
    }
    if (this.newPassword !== this.confirmPassword) {
      this.errorMsg = 'Passwords do not match.';
      return;
    }

    this.loading = true;
    try {
      const result = await this.authService.resetPassword(this.email, this.verificationCode, this.newPassword);
      if (!result.success) {
        this.errorMsg = result.message;
        return;
      }
      this.step = 4;
    } finally {
      this.loading = false;
    }
  }

  private startResendCooldown(): void {
    if (this.cooldownTimer) {
      clearInterval(this.cooldownTimer);
    }
    this.resendCooldown = 30;
    this.cooldownTimer = setInterval(() => {
      this.resendCooldown -= 1;
      if (this.resendCooldown <= 0 && this.cooldownTimer) {
        clearInterval(this.cooldownTimer);
        this.cooldownTimer = null;
      }
    }, 1000);
  }
}
