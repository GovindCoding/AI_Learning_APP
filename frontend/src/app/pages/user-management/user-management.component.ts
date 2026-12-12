import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { User } from '../../types';
import { AuthService } from '../../services/auth.service';
import { UserManagementService } from '../../services/user-management.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { evaluatePasswordPolicy } from '../../utils/password-policy';

@Component({
  selector: 'app-user-management',
  standalone: true,
  imports: [CommonModule, FormsModule, GlassCardComponent, IconComponent],
  template: `
    <div class="space-y-6 animate-in fade-in duration-300">

      <!-- Header -->
      <div class="flex flex-col md:flex-row md:items-center justify-between pb-4 border-b border-borderBg-light dark:border-borderBg-dark gap-4">
        <div>
          <h2 class="text-xl font-bold flex items-center gap-2">
            <app-icon name="users" className="text-neon-cyan w-6 h-6"></app-icon>
            User &amp; Role Management
          </h2>
          <p class="text-xs text-slate-400">
            Create accounts, assign Admin or User roles, enforce password security policy, and manage user status.
          </p>
        </div>

        <div class="flex items-center gap-2">
          <button
            type="button"
            (click)="loadUsers()"
            class="flex items-center gap-1.5 text-xs font-semibold px-3.5 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/50 text-slate-500 dark:text-slate-300 transition-all"
          >
            <app-icon name="refresh-cw" className="w-3.5 h-3.5"></app-icon>
            <span>Refresh</span>
          </button>

          <button
            type="button"
            (click)="openCreateModal()"
            class="flex items-center gap-1.5 text-xs font-semibold px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white shadow-neon-cyan hover:opacity-95 transition-all"
          >
            <app-icon name="plus" className="w-4 h-4"></app-icon>
            <span>Add User</span>
          </button>
        </div>
      </div>

      <!-- Status Toast -->
      @if (toast) {
        <div
          [class]="'p-3 rounded-xl border text-xs font-bold text-center ' +
            (toast.type === 'success'
              ? 'bg-neon-emerald/10 border-neon-emerald/30 text-neon-emerald'
              : 'bg-rose-500/10 border-rose-500/30 text-neon-rose')"
        >
          {{ toast.message }}
        </div>
      }

      <!-- Summary KPI Cards -->
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <app-glass-card customClass="p-4">
          <span class="text-[11px] font-semibold text-slate-400">Total Users</span>
          <p class="text-2xl font-bold mt-1 text-neon-cyan">{{ users.length }}</p>
        </app-glass-card>
        <app-glass-card customClass="p-4">
          <span class="text-[11px] font-semibold text-slate-400">Administrators</span>
          <p class="text-2xl font-bold mt-1 text-neon-violet">{{ adminCount }}</p>
        </app-glass-card>
        <app-glass-card customClass="p-4">
          <span class="text-[11px] font-semibold text-slate-400">Standard Users</span>
          <p class="text-2xl font-bold mt-1 text-sky-400">{{ standardUserCount }}</p>
        </app-glass-card>
        <app-glass-card customClass="p-4">
          <span class="text-[11px] font-semibold text-slate-400">Active Accounts</span>
          <p class="text-2xl font-bold mt-1 text-neon-emerald">{{ activeCount }}</p>
        </app-glass-card>
      </div>

      <!-- Role Permissions Overview -->
      <app-glass-card customClass="p-4 grid grid-cols-1 md:grid-cols-3 gap-4 text-xs">
        <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark">
          <span class="font-bold text-slate-500 dark:text-slate-300">Guest (No Login)</span>
          <p class="text-[11px] text-slate-400 mt-1">Minimum menus: Dashboard, Tools Directory, AI News Feed.</p>
        </div>
        <div class="p-3 rounded-xl bg-neon-cyan/5 border border-neon-cyan/20">
          <span class="font-bold text-neon-cyan">User (Login Required)</span>
          <p class="text-[11px] text-slate-400 mt-1">All learning &amp; hub menus except Admin Panel and User Management.</p>
        </div>
        <div class="p-3 rounded-xl bg-neon-violet/5 border border-neon-violet/20">
          <span class="font-bold text-neon-violet">Admin (Full Access)</span>
          <p class="text-[11px] text-slate-400 mt-1">Unrestricted access including Admin Panel, Catalog Management &amp; User Management.</p>
        </div>
      </app-glass-card>

      <!-- Search & Filter -->
      <app-glass-card customClass="p-4 space-y-4">
        <div class="flex flex-col sm:flex-row gap-3 items-stretch sm:items-center justify-between">
          <div class="relative flex-1 max-w-md">
            <app-icon name="search" className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2"></app-icon>
            <input
              type="text"
              [(ngModel)]="searchQuery"
              placeholder="Search by username or email..."
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-9 pr-4 py-2 text-xs focus:outline-none focus:border-neon-cyan"
            />
          </div>

          <div class="flex items-center gap-2">
            @for (roleOption of roleFilters; track roleOption.value) {
              <button
                type="button"
                (click)="roleFilter = roleOption.value"
                [class]="'px-3 py-1.5 rounded-xl text-xs font-semibold border transition-all ' +
                  (roleFilter === roleOption.value
                    ? 'bg-neon-cyan/15 border-neon-cyan text-neon-cyan'
                    : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-slate-500')"
              >
                {{ roleOption.label }}
              </button>
            }
          </div>
        </div>

        <!-- Users Table -->
        <div class="overflow-x-auto">
          <table class="w-full text-left border-collapse">
            <thead>
              <tr class="border-b border-borderBg-light dark:border-borderBg-dark text-[11px] uppercase tracking-wider text-slate-400">
                <th class="py-3 px-3">User</th>
                <th class="py-3 px-3">Email</th>
                <th class="py-3 px-3">Role</th>
                <th class="py-3 px-3">Level / XP</th>
                <th class="py-3 px-3">Status</th>
                <th class="py-3 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-borderBg-light dark:divide-borderBg-dark text-xs">
              @for (u of filteredUsers; track u.id) {
                <tr class="hover:bg-slate-100/50 dark:hover:bg-slate-800/30 transition-colors">
                  <td class="py-3 px-3">
                    <div class="flex items-center gap-2.5">
                      <div class="w-8 h-8 rounded-full bg-gradient-to-tr from-neon-cyan/20 to-neon-violet/20 border border-neon-cyan/30 flex items-center justify-center font-bold text-neon-cyan text-[11px] shrink-0">
                        {{ u.username.substring(0, 2).toUpperCase() }}
                      </div>
                      <div class="font-semibold flex items-center gap-1.5">
                        <span>{{ u.username }}</span>
                        @if (isSelf(u)) {
                          <span class="text-[10px] px-1.5 py-0.5 rounded bg-slate-500/20 text-slate-400">You</span>
                        }
                      </div>
                    </div>
                  </td>
                  <td class="py-3 px-3 text-slate-400 font-mono">{{ u.email }}</td>
                  <td class="py-3 px-3">
                    <span
                      [class]="'px-2.5 py-1 rounded-lg text-[10px] font-bold ' +
                        (hasAdminRole(u)
                          ? 'bg-neon-violet/15 text-neon-violet border border-neon-violet/30'
                          : 'bg-neon-cyan/15 text-neon-cyan border border-neon-cyan/30')"
                    >
                      {{ hasAdminRole(u) ? 'ADMIN' : 'USER' }}
                    </span>
                  </td>
                  <td class="py-3 px-3 text-slate-400">
                    Lvl {{ u.level || 1 }} • {{ u.xp || 0 }} XP
                  </td>
                  <td class="py-3 px-3">
                    <span
                      [class]="'px-2.5 py-1 rounded-lg text-[10px] font-bold ' +
                        (u.enabled !== false
                          ? 'bg-neon-emerald/15 text-neon-emerald'
                          : 'bg-rose-500/15 text-rose-400')"
                    >
                      {{ u.enabled !== false ? 'Active' : 'Disabled' }}
                    </span>
                  </td>
                  <td class="py-3 px-3">
                    <div class="flex items-center justify-end gap-1.5">
                      <button
                        type="button"
                        (click)="openEditModal(u)"
                        title="Edit user & role"
                        class="p-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:text-neon-cyan hover:border-neon-cyan/40 transition-colors"
                      >
                        <app-icon name="edit" className="w-3.5 h-3.5"></app-icon>
                      </button>
                      <button
                        type="button"
                        (click)="openResetPasswordModal(u)"
                        title="Reset password"
                        class="p-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:text-neon-violet hover:border-neon-violet/40 transition-colors"
                      >
                        <app-icon name="key" className="w-3.5 h-3.5"></app-icon>
                      </button>
                      <button
                        type="button"
                        [disabled]="isSelf(u)"
                        (click)="handleToggleStatus(u)"
                        [title]="u.enabled !== false ? 'Disable user' : 'Enable user'"
                        class="p-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:text-amber-400 hover:border-amber-400/40 transition-colors disabled:opacity-35 disabled:cursor-not-allowed"
                      >
                        <app-icon name="shield" className="w-3.5 h-3.5"></app-icon>
                      </button>
                      <button
                        type="button"
                        [disabled]="isSelf(u)"
                        (click)="handleDeleteUser(u)"
                        title="Delete user"
                        class="p-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:text-rose-500 hover:border-rose-500/40 transition-colors disabled:opacity-35 disabled:cursor-not-allowed"
                      >
                        <app-icon name="trash-2" className="w-3.5 h-3.5"></app-icon>
                      </button>
                    </div>
                  </td>
                </tr>
              } @empty {
                <tr>
                  <td colspan="6" class="py-8 text-center text-slate-400 text-xs">
                    No matching users found.
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </app-glass-card>

      <!-- Create / Edit User Modal -->
      @if (showUserModal) {
        <div class="fixed inset-0 bg-slate-950/70 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <app-glass-card customClass="w-full max-w-md p-6 space-y-4 border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between border-b border-borderBg-light dark:border-borderBg-dark pb-3">
              <h3 class="font-bold text-base">
                {{ editingUser ? 'Edit User: ' + editingUser.username : 'Create New User' }}
              </h3>
              <button
                type="button"
                (click)="closeModals()"
                class="p-1.5 rounded-lg text-slate-400 hover:text-neon-cyan"
              >
                <app-icon name="x" className="w-4 h-4"></app-icon>
              </button>
            </div>

            @if (modalError) {
              <div class="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-xs text-rose-400 font-semibold">
                {{ modalError }}
              </div>
            }

            <form (submit)="handleSaveUser($event)" class="space-y-3">
              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">Username</label>
                <input
                  type="text"
                  required
                  [(ngModel)]="form.username"
                  name="username"
                  placeholder="johndoe"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3.5 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>

              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">Email</label>
                <input
                  type="email"
                  required
                  [(ngModel)]="form.email"
                  name="email"
                  placeholder="john@domain.com"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3.5 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>

              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">Assigned Role</label>
                <select
                  [(ngModel)]="form.role"
                  name="role"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3.5 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                >
                  <option value="ROLE_USER">User (All access except Admin menus)</option>
                  <option value="ROLE_ADMIN">Admin (All access including Admin menus)</option>
                </select>
              </div>

              @if (!editingUser) {
                <div class="space-y-1">
                  <label class="text-xs font-semibold text-slate-400 block">Password</label>
                  <div class="relative">
                    <input
                      [type]="showModalPassword ? 'text' : 'password'"
                      required
                      [(ngModel)]="form.password"
                      name="password"
                      placeholder="Min 8 chars, Aa1!"
                      class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-3.5 pr-10 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                    />
                    <button
                      type="button"
                      (click)="showModalPassword = !showModalPassword"
                      [attr.aria-label]="showModalPassword ? 'Hide password' : 'Show password'"
                      class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan"
                    >
                      <app-icon [name]="showModalPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                    </button>
                  </div>

                  <div class="mt-2 p-2.5 rounded-xl bg-slate-100/80 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark grid grid-cols-2 gap-1.5 text-[11px]">
                    <div [class]="formPolicy.checks.minLength ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                      <app-icon [name]="formPolicy.checks.minLength ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                      <span>Min 8 characters</span>
                    </div>
                    <div [class]="formPolicy.checks.hasUpper ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                      <app-icon [name]="formPolicy.checks.hasUpper ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                      <span>1 Capital (A-Z)</span>
                    </div>
                    <div [class]="formPolicy.checks.hasLower ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                      <app-icon [name]="formPolicy.checks.hasLower ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                      <span>1 Small (a-z)</span>
                    </div>
                    <div [class]="formPolicy.checks.hasSpecial ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                      <app-icon [name]="formPolicy.checks.hasSpecial ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                      <span>1 Special (!&#64;#$...)</span>
                    </div>
                  </div>
                </div>
              }

              <div class="flex items-center justify-end gap-2 pt-3 border-t border-borderBg-light dark:border-borderBg-dark">
                <button
                  type="button"
                  (click)="closeModals()"
                  class="px-4 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold shadow-neon-cyan"
                >
                  {{ editingUser ? 'Save Changes' : 'Create User' }}
                </button>
              </div>
            </form>
          </app-glass-card>
        </div>
      }

      <!-- Reset Password Modal -->
      @if (resetPasswordUser) {
        <div class="fixed inset-0 bg-slate-950/70 backdrop-blur-sm z-50 flex items-center justify-center p-4">
          <app-glass-card customClass="w-full max-w-md p-6 space-y-4 border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between border-b border-borderBg-light dark:border-borderBg-dark pb-3">
              <h3 class="font-bold text-base">Reset Password: {{ resetPasswordUser.username }}</h3>
              <button
                type="button"
                (click)="closeModals()"
                class="p-1.5 rounded-lg text-slate-400 hover:text-neon-cyan"
              >
                <app-icon name="x" className="w-4 h-4"></app-icon>
              </button>
            </div>

            @if (modalError) {
              <div class="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/20 text-xs text-rose-400 font-semibold">
                {{ modalError }}
              </div>
            }

            <form (submit)="handleResetPassword($event)" class="space-y-3">
              <div class="space-y-1">
                <label class="text-xs font-semibold text-slate-400 block">New Password</label>
                <div class="relative">
                  <input
                    [type]="showResetPassword ? 'text' : 'password'"
                    required
                    [(ngModel)]="newResetPassword"
                    name="newResetPassword"
                    placeholder="Min 8 chars, Aa1!"
                    class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-3.5 pr-10 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                  />
                  <button
                    type="button"
                    (click)="showResetPassword = !showResetPassword"
                    [attr.aria-label]="showResetPassword ? 'Hide password' : 'Show password'"
                    class="absolute right-3 top-1/2 -translate-y-1/2 text-slate-500 hover:text-neon-cyan"
                  >
                    <app-icon [name]="showResetPassword ? 'eye-off' : 'eye'" className="w-4 h-4"></app-icon>
                  </button>
                </div>

                <div class="mt-2 p-2.5 rounded-xl bg-slate-100/80 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark grid grid-cols-2 gap-1.5 text-[11px]">
                  <div [class]="resetPolicy.checks.minLength ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                    <app-icon [name]="resetPolicy.checks.minLength ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                    <span>Min 8 characters</span>
                  </div>
                  <div [class]="resetPolicy.checks.hasUpper ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                    <app-icon [name]="resetPolicy.checks.hasUpper ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                    <span>1 Capital (A-Z)</span>
                  </div>
                  <div [class]="resetPolicy.checks.hasLower ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                    <app-icon [name]="resetPolicy.checks.hasLower ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                    <span>1 Small (a-z)</span>
                  </div>
                  <div [class]="resetPolicy.checks.hasSpecial ? 'text-neon-emerald flex items-center gap-1 font-medium' : 'text-slate-400 flex items-center gap-1'">
                    <app-icon [name]="resetPolicy.checks.hasSpecial ? 'check-circle-2' : 'alert-circle'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                    <span>1 Special (!&#64;#$...)</span>
                  </div>
                </div>
              </div>

              <div class="flex items-center justify-end gap-2 pt-3 border-t border-borderBg-light dark:border-borderBg-dark">
                <button
                  type="button"
                  (click)="closeModals()"
                  class="px-4 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold shadow-neon-cyan"
                >
                  Update Password
                </button>
              </div>
            </form>
          </app-glass-card>
        </div>
      }

    </div>
  `
})
export class UserManagementComponent implements OnInit {
  private userService = inject(UserManagementService);
  private authService = inject(AuthService);

  users: User[] = [];
  searchQuery: string = '';
  roleFilter: string = 'ALL';

  readonly roleFilters = [
    { label: 'All', value: 'ALL' },
    { label: 'Admin', value: 'ROLE_ADMIN' },
    { label: 'User', value: 'ROLE_USER' }
  ];

  showUserModal: boolean = false;
  editingUser: User | null = null;
  resetPasswordUser: User | null = null;

  showModalPassword: boolean = false;
  showResetPassword: boolean = false;
  newResetPassword: string = '';
  modalError: string = '';
  toast: { type: 'success' | 'error'; message: string } | null = null;

  form = {
    username: '',
    email: '',
    role: 'ROLE_USER',
    password: ''
  };

  async ngOnInit(): Promise<void> {
    await this.loadUsers();
  }

  get formPolicy() {
    return evaluatePasswordPolicy(this.form.password);
  }

  get resetPolicy() {
    return evaluatePasswordPolicy(this.newResetPassword);
  }

  get adminCount(): number {
    return this.users.filter(u => this.hasAdminRole(u)).length;
  }

  get standardUserCount(): number {
    return this.users.filter(u => !this.hasAdminRole(u)).length;
  }

  get activeCount(): number {
    return this.users.filter(u => u.enabled !== false).length;
  }

  get filteredUsers(): User[] {
    const q = this.searchQuery.trim().toLowerCase();
    return this.users.filter(u => {
      const matchesSearch = !q || u.username.toLowerCase().includes(q) || u.email.toLowerCase().includes(q);
      const isAdmin = this.hasAdminRole(u);
      const matchesRole =
        this.roleFilter === 'ALL' ||
        (this.roleFilter === 'ROLE_ADMIN' && isAdmin) ||
        (this.roleFilter === 'ROLE_USER' && !isAdmin);
      return matchesSearch && matchesRole;
    });
  }

  hasAdminRole(user: User): boolean {
    return !!user.roles?.some(r => r.name === 'ROLE_ADMIN');
  }

  isSelf(user: User): boolean {
    const current = this.authService.user();
    return !!current && (current.id === user.id || current.username === user.username);
  }

  async loadUsers(): Promise<void> {
    const result = await this.userService.listUsers();
    this.users = result.users;
  }

  openCreateModal(): void {
    this.editingUser = null;
    this.resetPasswordUser = null;
    this.form = { username: '', email: '', role: 'ROLE_USER', password: '' };
    this.showModalPassword = false;
    this.modalError = '';
    this.showUserModal = true;
  }

  openEditModal(user: User): void {
    this.editingUser = user;
    this.resetPasswordUser = null;
    this.form = {
      username: user.username,
      email: user.email,
      role: this.hasAdminRole(user) ? 'ROLE_ADMIN' : 'ROLE_USER',
      password: ''
    };
    this.modalError = '';
    this.showUserModal = true;
  }

  openResetPasswordModal(user: User): void {
    this.showUserModal = false;
    this.editingUser = null;
    this.resetPasswordUser = user;
    this.newResetPassword = '';
    this.showResetPassword = false;
    this.modalError = '';
  }

  closeModals(): void {
    this.showUserModal = false;
    this.editingUser = null;
    this.resetPasswordUser = null;
    this.modalError = '';
  }

  async handleSaveUser(e: Event): Promise<void> {
    e.preventDefault();
    this.modalError = '';

    if (this.editingUser) {
      const result = await this.userService.updateUser(this.editingUser.id, {
        username: this.form.username,
        email: this.form.email,
        roles: [this.form.role]
      });
      if (!result.success) {
        this.modalError = result.message;
        return;
      }
      this.closeModals();
      this.showToast('success', result.message);
      await this.loadUsers();
      return;
    }

    if (!this.formPolicy.valid) {
      this.modalError = this.formPolicy.error || 'Password does not meet requirements.';
      return;
    }

    const result = await this.userService.createUser({
      username: this.form.username,
      email: this.form.email,
      password: this.form.password,
      roles: [this.form.role],
      onboardingDone: true,
      enabled: true
    });
    if (!result.success) {
      this.modalError = result.message;
      return;
    }

    this.closeModals();
    this.showToast('success', result.message);
    await this.loadUsers();
  }

  async handleResetPassword(e: Event): Promise<void> {
    e.preventDefault();
    if (!this.resetPasswordUser) return;
    this.modalError = '';

    if (!this.resetPolicy.valid) {
      this.modalError = this.resetPolicy.error || 'Password does not meet requirements.';
      return;
    }

    const result = await this.userService.resetPassword(this.resetPasswordUser.id, this.newResetPassword);
    if (!result.success) {
      this.modalError = result.message;
      return;
    }
    this.closeModals();
    this.showToast('success', result.message);
  }

  async handleToggleStatus(user: User): Promise<void> {
    const nextEnabled = user.enabled === false;
    const result = await this.userService.updateUser(user.id, { enabled: nextEnabled });
    this.showToast(result.success ? 'success' : 'error', result.message);
    if (result.success) {
      await this.loadUsers();
    }
  }

  async handleDeleteUser(user: User): Promise<void> {
    if (!confirm(`Delete user "${user.username}"? This action cannot be undone.`)) {
      return;
    }
    const result = await this.userService.deleteUser(user.id);
    this.showToast(result.success ? 'success' : 'error', result.message);
    if (result.success) {
      await this.loadUsers();
    }
  }

  private showToast(type: 'success' | 'error', message: string): void {
    this.toast = { type, message };
    setTimeout(() => {
      this.toast = null;
    }, 4000);
  }
}
