import { Injectable, signal, computed, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { User, Badge, InterestCategory, LearningProfile } from '../types';
import { mockUser, mockBadges } from '../utils/mock-data';
import { SEED_INTEREST_CATEGORIES } from '../utils/curriculum-data';
import { environment } from '../../environments/environment';
import { evaluatePasswordPolicy } from '../utils/password-policy';

const API_BASE_URL = environment.apiBaseUrl;
export const MANAGED_USERS_STORAGE_KEY = 'ai_managed_users';
const OFFLINE_RESET_KEY = 'ai_offline_reset';
const OFFLINE_SIGNUP_VERIFY_KEY = 'ai_offline_signup_verify';

export interface ManagedLocalUser extends User {
  password?: string;
}

export const guestUser: User = {
  id: 0,
  username: 'Guest',
  firstName: 'Guest',
  lastName: 'Visitor',
  email: 'guest@aitracker.io',
  level: 1,
  xp: 0,
  streak: 0,
  currentStreak: 0,
  maxStreak: 0,
  onboardingDone: true,
  enabled: true,
  learningGoal: 'Explore AI Ecosystem',
  hoursPerDay: 1,
  createdAt: new Date().toISOString(),
  roles: [{ id: 3, name: 'ROLE_GUEST' }],
  badges: []
};

export function getSeedManagedUsers(): ManagedLocalUser[] {
  return [
    {
      id: 1,
      username: 'admin',
      firstName: 'System',
      lastName: 'Admin',
      email: 'admin@aitracker.io',
      password: 'Admin@1234',
      level: 5,
      xp: 4200,
      streak: 10,
      currentStreak: 10,
      maxStreak: 15,
      onboardingDone: true,
      enabled: true,
      emailVerified: true,
      skillLevel: 'Advanced',
      background: 'Platform Administrator',
      learningGoal: 'AI Systems Architecture',
      hoursPerDay: 2.0,
      learningStyle: 'hands-on projects',
      createdAt: '2026-05-01T10:00:00Z',
      roles: [
        { id: 2, name: 'ROLE_ADMIN' },
        { id: 1, name: 'ROLE_USER' }
      ],
      badges: [mockBadges[0], mockBadges[1], mockBadges[2], mockBadges[3]]
    },
    {
      ...mockUser,
      id: 2,
      username: 'AIElora',
      firstName: 'Elora',
      lastName: 'Learner',
      email: 'elora@learningai.io',
      password: 'User@1234',
      enabled: true,
      emailVerified: true,
      roles: [{ id: 1, name: 'ROLE_USER' }],
      interests: SEED_INTEREST_CATEGORIES.slice(0, 4)
    }
  ];
}

export function loadManagedUsersFromStorage(): ManagedLocalUser[] {
  try {
    const raw = localStorage.getItem(MANAGED_USERS_STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (Array.isArray(parsed) && parsed.length > 0) {
        return parsed;
      }
    }
  } catch {
    // ignore storage parse failure and re-seed
  }
  const seeded = getSeedManagedUsers();
  localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(seeded));
  return seeded;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private platformId = inject(PLATFORM_ID);

  readonly user = signal<User | null>(null);
  readonly loading = signal<boolean>(true);
  readonly token = signal<string | null>(null);
  readonly showLoginModal = signal<boolean>(false);
  readonly showForgotPasswordPage = signal<boolean>(false);

  readonly isGuest = computed(() => {
    const current = this.user();
    return !current || current.id === 0 || !!current.roles?.some(r => r.name === 'ROLE_GUEST');
  });

  readonly isAdmin = computed(() => {
    const current = this.user();
    return !this.isGuest() && !!current?.roles?.some(r => {
      const roleName = (typeof r === 'string' ? r : r?.name || '').toUpperCase();
      return roleName === 'ROLE_ADMIN' || roleName === 'ADMIN';
    });
  });

  readonly isAuthenticated = computed(() => !!this.user() && !this.isGuest());

  constructor() {
    this.initAuth();
  }

  private initAuth(): void {
    if (!isPlatformBrowser(this.platformId)) {
      this.user.set(guestUser);
      this.loading.set(false);
      return;
    }

    loadManagedUsersFromStorage();

    const savedUser = localStorage.getItem('ai_user');
    const savedToken = localStorage.getItem('ai_token');
    if (savedUser && savedToken) {
      try {
        const parsed = JSON.parse(savedUser) as User;
        if (parsed && parsed.id !== 0 && !parsed.roles?.some(r => r.name === 'ROLE_GUEST')) {
          this.user.set(this.normalizeUser(parsed));
          this.token.set(savedToken);
          this.loading.set(false);
          if (!savedToken.startsWith('mock-jwt-token-')) {
            void this.refreshProfileFromBackend(savedToken);
          }
          return;
        }
      } catch {
        localStorage.removeItem('ai_user');
        localStorage.removeItem('ai_token');
      }
    }

    // Default to Guest mode with no login required
    this.user.set(guestUser);
    this.token.set(null);
    this.showLoginModal.set(false);
    this.loading.set(false);
  }

  openLogin(): void {
    this.showForgotPasswordPage.set(false);
    this.showLoginModal.set(true);
  }

  openForgotPassword(): void {
    this.showLoginModal.set(false);
    this.showForgotPasswordPage.set(true);
    if (isPlatformBrowser(this.platformId) && window.location.pathname !== '/forgot-password') {
      window.history.pushState(null, '', '/forgot-password');
    }
  }

  closeForgotPassword(openLoginModal: boolean = true): void {
    this.showForgotPasswordPage.set(false);
    this.showLoginModal.set(openLoginModal);
    if (isPlatformBrowser(this.platformId) && window.location.pathname === '/forgot-password') {
      window.history.pushState(null, '', '/');
    }
  }

  continueAsGuest(): void {
    this.user.set(guestUser);
    this.token.set(null);
    this.showLoginModal.set(false);
    this.showForgotPasswordPage.set(false);
    if (isPlatformBrowser(this.platformId)) {
      localStorage.removeItem('ai_user');
      localStorage.removeItem('ai_token');
      if (window.location.pathname === '/forgot-password') {
        window.history.pushState(null, '', '/');
      }
    }
  }

  async login(username: string, password: string): Promise<{
    success: boolean;
    message?: string;
    emailNotVerified?: boolean;
    email?: string;
  }> {
    const trimmedIdentifier = username.trim();
    if (!trimmedIdentifier || !password) {
      return { success: false, message: 'Email and password are required.' };
    }

    try {
      const response = await fetch(`${API_BASE_URL}/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ username: trimmedIdentifier, password })
      });
      if (response.ok) {
        const data = await response.json();
        this.token.set(data.token);
        localStorage.setItem('ai_token', data.token);

        try {
          const profileRes = await fetch(`${API_BASE_URL}/users/profile`, {
            headers: { 'Authorization': `Bearer ${data.token}` }
          });
          if (profileRes.ok) {
            const profileData = await profileRes.json();
            const normalized = this.normalizeUser(profileData, data.roles);
            this.user.set(normalized);
            localStorage.setItem('ai_user', JSON.stringify(normalized));
            this.showLoginModal.set(false);
            return { success: true };
          }
        } catch {
          // Fall back to JWT payload user details if profile endpoint is temporarily unreachable
        }

        const jwtUser = this.normalizeUser({
          id: data.id,
          username: data.username,
          email: data.email,
          level: 1,
          xp: 0,
          streak: 0,
          currentStreak: 0,
          maxStreak: 0,
          onboardingDone: data.onboardingDone ?? false,
          enabled: true,
          emailVerified: true,
          hoursPerDay: 1,
          createdAt: new Date().toISOString(),
          roles: [],
          badges: []
        }, data.roles);
        this.user.set(jwtUser);
        localStorage.setItem('ai_user', JSON.stringify(jwtUser));
        this.showLoginModal.set(false);
        return { success: true };
      } else if (response.status < 500) {
        const errData = await response.json().catch(() => ({}));
        return {
          success: false,
          message: errData.message || 'Invalid credentials or account is disabled.',
          emailNotVerified: !!errData.emailNotVerified,
          email: errData.email
        };
      }
    } catch (e) {
      console.warn('Backend unavailable, checking local managed users...', e);
    }

    // Offline Simulation Fallback against managed users (supports Email or Username)
    const localUsers = loadManagedUsersFromStorage();
    const matched = localUsers.find(
      u =>
        (u.email.toLowerCase() === trimmedIdentifier.toLowerCase() ||
          u.username.toLowerCase() === trimmedIdentifier.toLowerCase()) &&
        u.password === password
    );

    if (!matched) {
      return { success: false, message: 'Invalid credentials. Check email and password.' };
    }
    if (matched.enabled === false) {
      return { success: false, message: 'This account has been disabled by an Administrator.' };
    }
    if (matched.emailVerified === false) {
      return {
        success: false,
        message: 'Please verify your email address before signing in.',
        emailNotVerified: true,
        email: matched.email
      };
    }

    const { password: _pw, ...safeUser } = matched;
    this.user.set(safeUser);
    this.token.set(`mock-jwt-token-${safeUser.id}`);
    localStorage.setItem('ai_user', JSON.stringify(safeUser));
    localStorage.setItem('ai_token', `mock-jwt-token-${safeUser.id}`);
    this.showLoginModal.set(false);
    return { success: true };
  }

  async signup(form: {
    firstName: string;
    lastName: string;
    email: string;
    password: string;
    confirmPassword: string;
    interestIds: number[];
    interestNames?: string[];
    username?: string;
  }): Promise<{
    success: boolean;
    message?: string;
    requiresEmailVerification?: boolean;
    email?: string;
    emailDispatched?: boolean;
    devPreviewCode?: string;
  }> {
    const firstName = (form.firstName || '').trim();
    const lastName = (form.lastName || '').trim();
    const trimmedEmail = (form.email || '').trim();
    const emailRegex = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

    if (!firstName || !lastName) {
      return { success: false, message: 'First name and last name are required.' };
    }
    if (!trimmedEmail || !emailRegex.test(trimmedEmail)) {
      return { success: false, message: 'Please enter a valid email address.' };
    }

    const policy = evaluatePasswordPolicy(form.password);
    if (!policy.valid) {
      return { success: false, message: policy.error || 'Password does not meet security requirements.' };
    }
    if (form.password !== form.confirmPassword) {
      return { success: false, message: 'Password and confirm password do not match.' };
    }
    if (!form.interestIds || form.interestIds.length === 0) {
      return { success: false, message: 'Please select at least one AI learning interest.' };
    }

    const uniqueInterestIds = Array.from(new Set(form.interestIds));

    try {
      const response = await fetch(`${API_BASE_URL}/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          firstName,
          lastName,
          username: form.username?.trim(),
          email: trimmedEmail,
          password: form.password,
          confirmPassword: form.confirmPassword,
          interestIds: uniqueInterestIds,
          interestNames: form.interestNames || []
        })
      });
      const payload = await response.json().catch(() => ({}));
      if (response.ok) {
        sessionStorage.removeItem(OFFLINE_SIGNUP_VERIFY_KEY);
        return {
          success: true,
          message: payload.message || 'Account registered! Please verify your email.',
          requiresEmailVerification: payload.requiresEmailVerification ?? true,
          email: payload.email || trimmedEmail,
          emailDispatched: payload.emailDispatched,
          devPreviewCode: payload.devPreviewCode
        };
      }
      if (response.status < 500 && response.status !== 404) {
        return { success: false, message: payload.message || 'Registration failed.' };
      }
      if (response.status === 500 && payload?.message) {
        return { success: false, message: payload.message };
      }
    } catch (e) {
      console.warn('Backend unavailable, simulating signup locally...', e);
    }

    // Offline Simulation Fallback
    const localUsers = loadManagedUsersFromStorage();
    if (localUsers.some(u => u.email.toLowerCase() === trimmedEmail.toLowerCase())) {
      return { success: false, message: 'Email is already in use.' };
    }

    let baseUsername = (form.username?.trim() || `${firstName}.${lastName}`.toLowerCase().replace(/[^a-z0-9._-]/g, ''));
    if (!baseUsername) baseUsername = trimmedEmail.split('@')[0];
    let candidateUsername = baseUsername;
    let suffix = 1;
    while (localUsers.some(u => u.username.toLowerCase() === candidateUsername.toLowerCase())) {
      candidateUsername = `${baseUsername}${suffix++}`;
    }

    const availableInterests = this.getAvailableLocalInterests();
    const selectedInterests = availableInterests.filter(i => uniqueInterestIds.includes(i.id));

    const nextId = localUsers.reduce((max, u) => Math.max(max, u.id), 0) + 1;
    const newUser: ManagedLocalUser = {
      id: nextId,
      username: candidateUsername,
      firstName,
      lastName,
      email: trimmedEmail,
      password: form.password,
      level: 1,
      xp: 0,
      streak: 0,
      currentStreak: 0,
      maxStreak: 0,
      onboardingDone: false,
      enabled: true,
      emailVerified: false,
      hoursPerDay: 1.0,
      createdAt: new Date().toISOString(),
      roles: [{ id: 1, name: 'ROLE_USER' }],
      badges: [],
      interests: selectedInterests
    };

    localUsers.push(newUser);
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(localUsers));

    const code = Math.floor(100000 + Math.random() * 900000).toString();
    sessionStorage.setItem(
      OFFLINE_SIGNUP_VERIFY_KEY,
      JSON.stringify({ email: trimmedEmail, code, expiresAt: Date.now() + 15 * 60 * 1000, attempts: 0, offlineMode: true })
    );

    return {
      success: true,
      requiresEmailVerification: true,
      email: trimmedEmail,
      emailDispatched: false,
      devPreviewCode: code,
      message: 'Account created! Enter the 6-digit verification code to activate your account.'
    };
  }

  private getAvailableLocalInterests(): InterestCategory[] {
    try {
      const raw = localStorage.getItem('ai_interest_categories');
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed) && parsed.length > 0) return parsed;
      }
    } catch {
      // Fallback to seed list
    }
    return SEED_INTEREST_CATEGORIES;
  }

  async verifySignupEmail(email: string, code: string): Promise<{ verified: boolean; message: string }> {
    const trimmedEmail = email.trim();
    const trimmedCode = code.trim();
    if (!trimmedEmail || !/^\d{6}$/.test(trimmedCode)) {
      return { verified: false, message: 'Please enter a valid 6-digit verification code.' };
    }

    const offlineRaw = sessionStorage.getItem(OFFLINE_SIGNUP_VERIFY_KEY);
    const offlineState = offlineRaw ? (JSON.parse(offlineRaw) as { email: string; code: string; expiresAt: number; attempts: number; offlineMode?: boolean }) : null;
    const isOfflineSignup = !!(offlineState?.offlineMode && offlineState.email.toLowerCase() === trimmedEmail.toLowerCase());

    if (!isOfflineSignup) {
      try {
        const response = await fetch(`${API_BASE_URL}/auth/verify-email`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ email: trimmedEmail, code: trimmedCode })
        });
        const data = await response.json().catch(() => ({}));
        if (response.ok) {
          return { verified: true, message: data.message || 'Email verified successfully!' };
        }
        if (response.status < 500 && response.status !== 404) {
          return { verified: false, message: data.message || 'Invalid or expired verification code.' };
        }
      } catch {
        // Offline fallback
      }
    }

    const raw = sessionStorage.getItem(OFFLINE_SIGNUP_VERIFY_KEY);
    if (!raw) {
      return { verified: false, message: 'No active verification code found. Please click Resend Code.' };
    }
    const stored = JSON.parse(raw) as { email: string; code: string; expiresAt: number; attempts: number };
    if (stored.email.toLowerCase() !== trimmedEmail.toLowerCase() || Date.now() > stored.expiresAt || stored.attempts >= 5) {
      sessionStorage.removeItem(OFFLINE_SIGNUP_VERIFY_KEY);
      return { verified: false, message: 'Verification code expired or invalid. Please resend.' };
    }
    if (stored.code !== trimmedCode) {
      stored.attempts += 1;
      sessionStorage.setItem(OFFLINE_SIGNUP_VERIFY_KEY, JSON.stringify(stored));
      return { verified: false, message: 'Invalid verification code.' };
    }

    const users = loadManagedUsersFromStorage();
    const idx = users.findIndex(u => u.email.toLowerCase() === trimmedEmail.toLowerCase());
    if (idx !== -1) {
      users[idx] = { ...users[idx], emailVerified: true };
      localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(users));
    }
    sessionStorage.removeItem(OFFLINE_SIGNUP_VERIFY_KEY);
    return { verified: true, message: 'Email verified successfully! Signing you in...' };
  }

  async resendSignupVerification(email: string): Promise<{
    success: boolean;
    message: string;
    devPreviewCode?: string;
  }> {
    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      return { success: false, message: 'Email address is required.' };
    }

    const offlineRaw = sessionStorage.getItem(OFFLINE_SIGNUP_VERIFY_KEY);
    const offlineState = offlineRaw ? (JSON.parse(offlineRaw) as { email: string; offlineMode?: boolean }) : null;
    const isOfflineSignup = !!(offlineState?.offlineMode && offlineState.email.toLowerCase() === trimmedEmail.toLowerCase());

    if (!isOfflineSignup) {
      try {
        const response = await fetch(`${API_BASE_URL}/auth/resend-verification`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ email: trimmedEmail })
        });
        const data = await response.json().catch(() => ({}));
        if (response.ok) {
          return {
            success: true,
            message: data.message || 'A new verification code has been sent.',
            devPreviewCode: data.devPreviewCode
          };
        }
        if (response.status < 500 && response.status !== 404) {
          return { success: false, message: data.message || 'Unable to resend verification code.' };
        }
      } catch {
        // Offline fallback
      }
    }

    const users = loadManagedUsersFromStorage();
    const matched = users.find(u => u.email.toLowerCase() === trimmedEmail.toLowerCase());
    if (!matched) {
      return { success: true, message: 'If that account awaits verification, a code has been sent.' };
    }

    const code = Math.floor(100000 + Math.random() * 900000).toString();
    sessionStorage.setItem(
      OFFLINE_SIGNUP_VERIFY_KEY,
      JSON.stringify({ email: matched.email, code, expiresAt: Date.now() + 15 * 60 * 1000, attempts: 0 })
    );
    return {
      success: true,
      devPreviewCode: code,
      message: 'New verification code generated (Local Simulation Mode).'
    };
  }

  logout(): void {
    this.continueAsGuest();
  }

  async requestPasswordReset(email: string): Promise<{
    success: boolean;
    message: string;
    emailDispatched?: boolean;
    devPreviewCode?: string;
  }> {
    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      return { success: false, message: 'Email address is required.' };
    }

    try {
      const response = await fetch(`${API_BASE_URL}/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: trimmedEmail })
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok) {
        return {
          success: true,
          message: data.message || 'Verification code sent if the email exists.',
          emailDispatched: data.emailDispatched,
          devPreviewCode: data.devPreviewCode
        };
      }
      if (response.status < 500 && response.status !== 404) {
        return { success: false, message: data.message || 'Unable to process password reset request.' };
      }
    } catch {
      // Offline simulation fallback
    }

    const users = loadManagedUsersFromStorage();
    const matched = users.find(u => u.email.toLowerCase() === trimmedEmail.toLowerCase());
    if (!matched) {
      return {
        success: true,
        emailDispatched: false,
        message: 'If an account with that email exists, a 6-digit verification code has been generated.'
      };
    }

    const code = Math.floor(100000 + Math.random() * 900000).toString();
    sessionStorage.setItem(
      OFFLINE_RESET_KEY,
      JSON.stringify({
        email: matched.email,
        code,
        expiresAt: Date.now() + 15 * 60 * 1000,
        attempts: 0
      })
    );

    return {
      success: true,
      emailDispatched: false,
      devPreviewCode: code,
      message: 'Verification code generated (Local Simulation Mode).'
    };
  }

  async verifyResetCode(email: string, code: string): Promise<{ valid: boolean; message: string }> {
    const trimmedEmail = email.trim();
    const trimmedCode = code.trim();
    if (!trimmedEmail || !/^\d{6}$/.test(trimmedCode)) {
      return { valid: false, message: 'Please enter a valid 6-digit verification code.' };
    }

    try {
      const response = await fetch(`${API_BASE_URL}/auth/verify-reset-code`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: trimmedEmail, code: trimmedCode })
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok) {
        return { valid: true, message: data.message || 'Verification code confirmed.' };
      }
      if (response.status < 500 && response.status !== 404) {
        return { valid: false, message: data.message || 'Invalid or expired verification code.' };
      }
    } catch {
      // Offline fallback
    }

    const raw = sessionStorage.getItem(OFFLINE_RESET_KEY);
    if (!raw) {
      return { valid: false, message: 'No active reset request found. Please request a new code.' };
    }

    const stored = JSON.parse(raw) as { email: string; code: string; expiresAt: number; attempts: number };
    if (stored.email.toLowerCase() !== trimmedEmail.toLowerCase() || Date.now() > stored.expiresAt || stored.attempts >= 5) {
      sessionStorage.removeItem(OFFLINE_RESET_KEY);
      return { valid: false, message: 'Verification code expired or invalid. Please request a new code.' };
    }
    if (stored.code !== trimmedCode) {
      stored.attempts += 1;
      sessionStorage.setItem(OFFLINE_RESET_KEY, JSON.stringify(stored));
      return { valid: false, message: 'Invalid verification code.' };
    }

    return { valid: true, message: 'Verification code confirmed.' };
  }

  async resetPassword(email: string, code: string, newPassword: string): Promise<{ success: boolean; message: string }> {
    const policy = evaluatePasswordPolicy(newPassword);
    if (!policy.valid) {
      return { success: false, message: policy.error || 'Password does not meet security policy.' };
    }

    const trimmedEmail = email.trim();
    const trimmedCode = code.trim();

    try {
      const response = await fetch(`${API_BASE_URL}/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email: trimmedEmail, code: trimmedCode, newPassword })
      });
      const data = await response.json().catch(() => ({}));
      if (response.ok) {
        return { success: true, message: data.message || 'Password reset successfully.' };
      }
      if (response.status < 500 && response.status !== 404) {
        return { success: false, message: data.message || 'Unable to reset password.' };
      }
    } catch {
      // Offline fallback
    }

    const verify = await this.verifyResetCode(trimmedEmail, trimmedCode);
    if (!verify.valid) {
      return { success: false, message: verify.message };
    }

    const users = loadManagedUsersFromStorage();
    const idx = users.findIndex(u => u.email.toLowerCase() === trimmedEmail.toLowerCase());
    if (idx === -1) {
      return { success: false, message: 'Account not found.' };
    }

    users[idx] = { ...users[idx], password: newPassword };
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(users));
    sessionStorage.removeItem(OFFLINE_RESET_KEY);
    return { success: true, message: 'Password reset successfully (Simulation Mode).' };
  }

  async saveLearningProfile(profile: LearningProfile & { interestIds?: number[] }): Promise<void> {
    const currentUser = this.user();
    if (!currentUser || this.isGuest()) return;

    const hoursPerDay = this.parseDailyAvailabilityHours(profile.dailyAvailability);
    const summaryPatch = {
      skillLevel: profile.currentLevel,
      background: profile.programmingExperience || 'None',
      learningGoal: profile.learningObjectives?.[0] || 'Understand AI from scratch',
      hoursPerDay,
      learningStyle: profile.preferredLearningStyle || 'Mixed',
      learningProfile: profile,
      onboardingDone: true
    };

    try {
      const token = this.token();
      const response = await fetch(`${API_BASE_URL}/learning-profile`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(profile)
      });
      if (response.ok) {
        const available = this.getAvailableLocalInterests();
        const updatedInterests = profile.interestIds?.length
          ? available.filter(i => profile.interestIds!.includes(i.id))
          : currentUser.interests;
        const updatedUser: User = { ...currentUser, ...summaryPatch, interests: updatedInterests };
        this.user.set(updatedUser);
        localStorage.setItem('ai_user', JSON.stringify(updatedUser));
        return;
      }
    } catch (e) {
      console.warn('Backend learning-profile endpoint unavailable, persisting locally...', e);
    }

    const available = this.getAvailableLocalInterests();
    const updatedInterests = profile.interestIds?.length
      ? available.filter(i => profile.interestIds!.includes(i.id))
      : currentUser.interests;

    const updatedUser: User = { ...currentUser, ...summaryPatch, interests: updatedInterests };
    this.user.set(updatedUser);
    localStorage.setItem('ai_user', JSON.stringify(updatedUser));

    const localUsers = loadManagedUsersFromStorage();
    const idx = localUsers.findIndex(u => u.id === currentUser.id);
    if (idx !== -1) {
      localUsers[idx] = { ...localUsers[idx], ...summaryPatch, interests: updatedInterests };
      localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(localUsers));
    }
  }

  private parseDailyAvailabilityHours(dailyAvailability: string): number {
    const lower = (dailyAvailability || '').toLowerCase();
    if (lower.includes('15')) return 0.25;
    if (lower.includes('30')) return 0.5;
    if (lower.includes('more than 2')) return 3.0;
    if (lower.includes('2')) return 2.0;
    return 1.0;
  }

  async submitOnboarding(answers: {
    skillLevel: string;
    background: string;
    learningGoal: string;
    hoursPerDay: number;
    learningStyle: string;
  }): Promise<void> {
    const currentUser = this.user();
    if (!currentUser || this.isGuest()) return;

    try {
      const token = this.token();
      const response = await fetch(`${API_BASE_URL}/users/onboarding`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(answers)
      });
      if (response.ok) {
        const updatedUser: User = { ...currentUser, ...answers, onboardingDone: true };
        this.user.set(updatedUser);
        localStorage.setItem('ai_user', JSON.stringify(updatedUser));
        return;
      }
    } catch (e) {
      console.warn('Backend onboarding endpoint error, simulating client side...', e);
    }

    const updatedUser: User = {
      ...currentUser,
      ...answers,
      onboardingDone: true
    };
    this.user.set(updatedUser);
    localStorage.setItem('ai_user', JSON.stringify(updatedUser));

    const localUsers = loadManagedUsersFromStorage();
    const idx = localUsers.findIndex(u => u.id === currentUser.id);
    if (idx !== -1) {
      localUsers[idx] = { ...localUsers[idx], ...answers, onboardingDone: true };
      localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(localUsers));
    }
  }

  async gainXp(amount: number): Promise<{ leveledUp: boolean; badgesUnlocked: string[] }> {
    const currentUser = this.user();
    if (!currentUser || this.isGuest()) return { leveledUp: false, badgesUnlocked: [] };

    try {
      const token = this.token();
      const response = await fetch(`${API_BASE_URL}/users/xp`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify({ xp: amount })
      });
      if (response.ok) {
        const result = await response.json();
        const profileRes = await fetch(`${API_BASE_URL}/users/profile`, {
          headers: { 'Authorization': `Bearer ${token}` }
        });
        if (profileRes.ok) {
          const profileData = await profileRes.json();
          this.user.set(profileData);
          localStorage.setItem('ai_user', JSON.stringify(profileData));
          return {
            leveledUp: result.leveledUp,
            badgesUnlocked: result.badgesUnlocked ? ['New Badge Unlocked!'] : []
          };
        }
      }
    } catch (e) {
      console.warn('Backend XP sync error, updating client state...', e);
    }

    const currentXp = currentUser.xp + amount;
    const newLevel = 1 + Math.floor(currentXp / 1000);
    const leveledUp = newLevel > currentUser.level;

    const newlyUnlockedBadges: Badge[] = [];
    const updatedBadges = [...currentUser.badges];

    mockBadges.forEach(badge => {
      const alreadyEarned = updatedBadges.some(b => b.id === badge.id);
      if (!alreadyEarned && currentXp >= badge.xpRequirement) {
        updatedBadges.push(badge);
        newlyUnlockedBadges.push(badge);
      }
    });

    const updatedUser: User = {
      ...currentUser,
      xp: currentXp,
      level: newLevel,
      badges: updatedBadges
    };

    this.user.set(updatedUser);
    localStorage.setItem('ai_user', JSON.stringify(updatedUser));

    return {
      leveledUp,
      badgesUnlocked: newlyUnlockedBadges.map(b => b.name)
    };
  }

  private async refreshProfileFromBackend(token: string): Promise<void> {
    try {
      const profileRes = await fetch(`${API_BASE_URL}/users/profile`, {
        headers: { 'Authorization': `Bearer ${token}` }
      });
      if (profileRes.ok) {
        const profileData = await profileRes.json();
        const normalized = this.normalizeUser(profileData);
        this.user.set(normalized);
        localStorage.setItem('ai_user', JSON.stringify(normalized));
      } else if (profileRes.status === 401 || profileRes.status === 403) {
        this.continueAsGuest();
      }
    } catch {
      // Keep cached session if backend is offline
    }
  }

  private normalizeUser(raw: User, fallbackRoles?: string[]): User {
    const rawRoles: Array<string | { id?: number; name?: string }> =
      Array.isArray(raw.roles) && raw.roles.length > 0
        ? raw.roles
        : (fallbackRoles || ['ROLE_USER']);

    const roles = rawRoles.map((r, idx) => {
      if (typeof r === 'string') {
        const name = r.startsWith('ROLE_') ? r : `ROLE_${r.toUpperCase()}`;
        return { id: name === 'ROLE_ADMIN' ? 2 : idx + 1, name };
      }
      return { id: r.id ?? idx + 1, name: r.name || 'ROLE_USER' };
    });

    return {
      ...raw,
      roles,
      badges: Array.isArray(raw.badges) ? raw.badges : [],
      onboardingDone: raw.onboardingDone ?? true,
      enabled: raw.enabled ?? true
    };
  }
}
