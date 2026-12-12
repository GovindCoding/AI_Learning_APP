import { Component, OnInit, OnDestroy, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { InterestService } from '../../services/interest.service';
import { GlassCardComponent } from '../glass-card/glass-card.component';
import { IconComponent } from '../icon/icon.component';
import { SearchableMultiSelectComponent } from '../searchable-multi-select/searchable-multi-select.component';
import { evaluatePasswordPolicy } from '../../utils/password-policy';
import { environment } from '../../../environments/environment';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    GlassCardComponent,
    IconComponent,
    SearchableMultiSelectComponent
  ],
  template: `
    <div class="min-h-screen flex items-center justify-center p-4 sm:p-6 py-8 radial-bg relative overflow-y-auto overflow-x-hidden bg-background-light dark:bg-background-dark">
      <!-- Orbs -->
      <div class="absolute top-1/4 left-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-cyan/10 rounded-full blur-[120px] animate-pulse-glow"></div>
      <div class="absolute bottom-1/4 right-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-violet/10 rounded-full blur-[120px] animate-pulse-glow" style="animation-delay: 2s;"></div>

      <app-glass-card
        [customClass]="'w-full p-6 sm:p-8 relative z-10 border border-borderBg-light dark:border-borderBg-dark transition-all ' + (isLogin || pendingVerification ? 'max-w-md' : 'max-w-xl')"
      >
        <!-- Branding -->
        <div class="flex flex-col items-center justify-center space-y-2 mb-6">
          <div class="p-2.5 bg-gradient-to-br from-neon-cyan to-neon-violet rounded-2xl shadow-neon-cyan animate-bounce">
            <app-icon name="brain" className="w-8 h-8 text-white"></app-icon>
          </div>
          <h2 class="text-2xl font-bold bg-gradient-to-r from-neon-cyan to-neon-violet bg-clip-text text-transparent tracking-widest mt-2">
            AI TRACKER
          </h2>
          <p class="text-xs text-slate-500 dark:text-slate-400 text-center">
            @if (pendingVerification) {
              Verify your email address to activate your account
            } @else {
              {{ isLogin ? 'Sign in for full access & personalized roadmaps' : 'Create your AI Learning Platform account' }}
            }
          </p>
        </div>

        @if (errorMsg) {
          <div class="p-3 mb-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-xs text-neon-rose font-bold text-center">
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

        @if (pendingVerification) {
          <!-- EMAIL VERIFICATION STEP -->
          <form (submit)="handleVerifyEmail($event)" class="space-y-4">
            <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark text-xs text-slate-400 text-center">
              Verifying <span class="text-neon-cyan font-semibold">{{ verificationEmail }}</span>
            </div>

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
              {{ loading ? 'Verifying...' : 'Verify Email & Continue' }}
            </button>

            <div class="flex items-center justify-between text-xs pt-1">
              <button
                type="button"
                (click)="backToAuthForm()"
                class="text-slate-400 hover:text-neon-cyan"
              >
                Back to Sign In
              </button>
              <button
                type="button"
                [disabled]="resendCooldown > 0 || loading"
                (click)="handleResendVerification()"
                class="text-neon-cyan hover:underline font-semibold disabled:opacity-40 disabled:no-underline"
              >
                {{ resendCooldown > 0 ? 'Resend in ' + resendCooldown + 's' : 'Resend Verification Code' }}
              </button>
            </div>
          </form>
        } @else {
          <!-- LOGIN / SIGNUP FORM -->
          <form (submit)="handleSubmit($event)" class="space-y-4">
            @if (isLogin) {
              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">Email</label>
                <div class="relative">
                  <app-icon name="mail" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                  <input
                    type="text"
                    required
                    [(ngModel)]="loginIdentifier"
                    name="loginEmail"
                    placeholder="name@domain.com"
                    class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                  />
                </div>
              </div>
            } @else {
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div class="space-y-1">
                  <label class="text-xs font-semibold text-slate-400 block">First Name <span class="text-rose-400">*</span></label>
                  <div class="relative">
                    <app-icon name="user" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                    <input
                      type="text"
                      required
                      [(ngModel)]="firstName"
                      name="firstName"
                      placeholder="Alex"
                      class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                    />
                  </div>
                </div>

                <div class="space-y-1">
                  <label class="text-xs font-semibold text-slate-400 block">Last Name <span class="text-rose-400">*</span></label>
                  <div class="relative">
                    <app-icon name="user" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                    <input
                      type="text"
                      required
                      [(ngModel)]="lastName"
                      name="lastName"
                      placeholder="Morgan"
                      class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                    />
                  </div>
                </div>
              </div>

              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">Email Address <span class="text-rose-400">*</span></label>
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
            }

            <div class="grid grid-cols-1 gap-4" [class.sm:grid-cols-2]="!isLogin">
              <div class="space-y-1">
                <div class="flex items-center justify-between">
                  <label class="text-xs font-semibold text-slate-400 block">
                    Password @if (!isLogin) { <span class="text-rose-400">*</span> }
                  </label>
                  @if (isLogin) {
                    <button
                      type="button"
                      (click)="authService.openForgotPassword()"
                      class="text-[11px] font-semibold text-neon-cyan hover:underline"
                    >
                      Forgot password?
                    </button>
                  }
                </div>
                <div class="relative">
                  <app-icon name="lock" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-500"></app-icon>
                  <input
                    [type]="showPassword ? 'text' : 'password'"
                    required
                    [(ngModel)]="password"
                    name="password"
                    placeholder="••••••••"
                    class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-10 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
                  />
                  <button
                    type="button"
                    (click)="showPassword = !showPassword"
                    [attr.aria-label]="showPassword ? 'Hide password' : 'Show password'"
                    [title]="showPassword ? 'Hide password' : 'Show password'"
                    class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan transition-colors focus:outline-none"
                  >
                    <app-icon [name]="showPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                  </button>
                </div>
              </div>

              @if (!isLogin) {
                <div class="space-y-1">
                  <label class="text-xs font-semibold text-slate-400 block">Confirm Password <span class="text-rose-400">*</span></label>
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
                      [title]="showConfirmPassword ? 'Hide confirm password' : 'Show confirm password'"
                      class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan transition-colors focus:outline-none"
                    >
                      <app-icon [name]="showConfirmPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                    </button>
                  </div>
                  @if (confirmPassword && confirmPassword !== password) {
                    <span class="text-[11px] text-rose-400 font-medium block mt-1">Passwords do not match.</span>
                  }
                </div>
              }
            </div>

            @if (!isLogin) {
              <!-- Password Policy Live Checklist -->
              <div class="p-2.5 rounded-xl bg-slate-100/80 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark grid grid-cols-2 sm:grid-cols-4 gap-1.5 text-[11px]">
                <div [class]="policy.checks.minLength ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                  <app-icon [name]="policy.checks.minLength ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                  <span>8+ chars</span>
                </div>
                <div [class]="policy.checks.hasUpper ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                  <app-icon [name]="policy.checks.hasUpper ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                  <span>1 Capital</span>
                </div>
                <div [class]="policy.checks.hasLower ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                  <app-icon [name]="policy.checks.hasLower ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                  <span>1 Small</span>
                </div>
                <div [class]="policy.checks.hasSpecial ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                  <app-icon [name]="policy.checks.hasSpecial ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                  <span>1 Special</span>
                </div>
              </div>

              <!-- Searchable Multi-Select Interest Dropdown -->
              <app-searchable-multi-select
                label="Interested In"
                [required]="true"
                [options]="interestService.categories()"
                [(selectedIds)]="selectedInterestIds"
                placeholder="Search AI topics, Ollama, RAG, Free modules..."
              ></app-searchable-multi-select>
            }

            <button
              type="submit"
              [disabled]="loading"
              class="w-full flex items-center justify-center space-x-2 py-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-sm shadow-neon-cyan hover:scale-102 active:scale-98 transition-all disabled:opacity-50 mt-6"
            >
              <span>{{ loading ? 'Processing...' : isLogin ? 'Access Account' : 'Create Account & Verify Email' }}</span>
            </button>
          </form>

          <div class="flex flex-col items-center space-y-3 mt-6">
            <button
              type="button"
              (click)="toggleAuthMode()"
              class="text-xs text-neon-cyan hover:underline font-semibold"
            >
              {{ isLogin ? "Don't have an account? Register & Enroll" : 'Already registered? Sign In' }}
            </button>

            <button
              type="button"
              (click)="authService.continueAsGuest()"
              class="w-full py-2.5 px-4 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold text-slate-500 dark:text-slate-300 hover:border-neon-cyan/40 hover:text-neon-cyan transition-all"
            >
              Continue as Guest (Minimum Menus)
            </button>

            @if (!isProduction && isLogin) {
              <div class="w-full p-2.5 rounded-xl bg-slate-100/70 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark text-[11px] text-slate-400 space-y-1">
                <div class="font-semibold text-slate-300">Default Accounts:</div>
                <div class="flex items-center justify-between gap-2">
                  <span class="truncate">Admin: <code class="text-neon-violet">admin&#64;aitracker.io</code></span>
                  <button type="button" (click)="fillDemo('admin@aitracker.io', 'Admin@1234')" class="text-neon-cyan hover:underline font-semibold shrink-0">Use</button>
                </div>
                <div class="flex items-center justify-between gap-2">
                  <span class="truncate">User: <code class="text-neon-cyan">elora&#64;learningai.io</code></span>
                  <button type="button" (click)="fillDemo('elora@learningai.io', 'User@1234')" class="text-neon-cyan hover:underline font-semibold shrink-0">Use</button>
                </div>
              </div>
            }
          </div>
        }
      </app-glass-card>
    </div>
  `
})
export class LoginComponent implements OnInit, OnDestroy {
  authService = inject(AuthService);
  interestService = inject(InterestService);

  isLogin: boolean = true;
  pendingVerification: boolean = false;

  loginIdentifier: string = '';
  firstName: string = '';
  lastName: string = '';
  email: string = '';
  password: string = '';
  confirmPassword: string = '';
  selectedInterestIds: number[] = [];

  showPassword: boolean = false;
  showConfirmPassword: boolean = false;

  verificationEmail: string = '';
  verificationCode: string = '';
  devPreviewCode: string | null = null;

  errorMsg: string = '';
  infoMsg: string = '';
  loading: boolean = false;
  readonly isProduction = environment.production;

  resendCooldown: number = 0;
  private cooldownTimer: ReturnType<typeof setInterval> | null = null;

  get policy() {
    return evaluatePasswordPolicy(this.password);
  }

  async ngOnInit(): Promise<void> {
    await this.interestService.loadActiveInterests();
  }

  ngOnDestroy(): void {
    if (this.cooldownTimer) {
      clearInterval(this.cooldownTimer);
    }
  }

  toggleAuthMode(): void {
    this.isLogin = !this.isLogin;
    this.errorMsg = '';
    this.infoMsg = '';
    this.devPreviewCode = null;
    if (!this.isLogin) {
      void this.interestService.loadActiveInterests();
    }
  }

  backToAuthForm(): void {
    this.pendingVerification = false;
    this.isLogin = true;
    this.verificationCode = '';
    this.devPreviewCode = null;
    this.errorMsg = '';
    this.infoMsg = '';
  }

  fillDemo(emailOrUsername: string, password: string): void {
    this.loginIdentifier = emailOrUsername;
    this.password = password;
    this.errorMsg = '';
    this.infoMsg = '';
  }

  async handleSubmit(e: Event): Promise<void> {
    e.preventDefault();
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      if (this.isLogin) {
        const result = await this.authService.login(this.loginIdentifier, this.password);
        if (!result.success) {
          if (result.emailNotVerified && result.email) {
            this.verificationEmail = result.email;
            this.pendingVerification = true;
            this.infoMsg = result.message || 'Please verify your email address.';
            const resend = await this.authService.resendSignupVerification(result.email);
            this.devPreviewCode = resend.devPreviewCode || null;
            this.startResendCooldown();
          } else {
            this.errorMsg = result.message || 'Invalid credentials.';
          }
        }
      } else {
        if (!this.firstName.trim() || !this.lastName.trim() || !this.email.trim()) {
          this.errorMsg = 'First name, last name, and email address are required.';
          this.loading = false;
          return;
        }
        if (!this.policy.valid) {
          this.errorMsg = this.policy.error || 'Password does not meet security policy.';
          this.loading = false;
          return;
        }
        if (this.password !== this.confirmPassword) {
          this.errorMsg = 'Password and confirm password do not match.';
          this.loading = false;
          return;
        }
        if (this.selectedInterestIds.length === 0) {
          this.errorMsg = 'Please select at least one AI learning interest.';
          this.loading = false;
          return;
        }

        const selectedInterestNames = this.interestService.categories()
          .filter(c => this.selectedInterestIds.includes(c.id))
          .map(c => c.name);

        const result = await this.authService.signup({
          firstName: this.firstName,
          lastName: this.lastName,
          email: this.email,
          password: this.password,
          confirmPassword: this.confirmPassword,
          interestIds: this.selectedInterestIds,
          interestNames: selectedInterestNames
        });

        if (result.success) {
          if (result.requiresEmailVerification) {
            this.verificationEmail = result.email || this.email.trim();
            this.verificationCode = '';
            this.devPreviewCode = result.devPreviewCode || null;
            this.infoMsg = result.message || 'Verification code sent to your email.';
            this.pendingVerification = true;
            this.startResendCooldown();
          } else {
            const loginResult = await this.authService.login(this.email, this.password);
            if (!loginResult.success) {
              this.errorMsg = loginResult.message || 'Account created, please log in.';
              this.isLogin = true;
            }
          }
        } else {
          this.errorMsg = result.message || 'Signup failed. Please check your details.';
        }
      }
    } catch {
      this.errorMsg = 'An unexpected connection error occurred.';
    } finally {
      this.loading = false;
    }
  }

  async handleVerifyEmail(e: Event): Promise<void> {
    e.preventDefault();
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      const result = await this.authService.verifySignupEmail(this.verificationEmail, this.verificationCode);
      if (!result.verified) {
        this.errorMsg = result.message;
        return;
      }

      if (this.password) {
        const loginResult = await this.authService.login(this.verificationEmail, this.password);
        if (loginResult.success) {
          this.pendingVerification = false;
          return;
        }
      }

      this.pendingVerification = false;
      this.isLogin = true;
      this.loginIdentifier = this.verificationEmail;
      this.devPreviewCode = null;
      this.infoMsg = result.message || 'Email verified! You can now sign in.';
    } finally {
      this.loading = false;
    }
  }

  async handleResendVerification(): Promise<void> {
    if (this.resendCooldown > 0 || !this.verificationEmail) return;
    this.errorMsg = '';
    this.infoMsg = '';
    this.loading = true;

    try {
      const result = await this.authService.resendSignupVerification(this.verificationEmail);
      if (result.success) {
        this.infoMsg = result.message;
        this.devPreviewCode = result.devPreviewCode || null;
        this.startResendCooldown();
      } else {
        this.errorMsg = result.message;
      }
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
