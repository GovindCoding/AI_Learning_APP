import { Component, Input, Output, EventEmitter, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../services/auth.service';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <!-- Mobile Backdrop Overlay -->
    <div
      (click)="close()"
      [class]="'fixed inset-0 bg-slate-950/60 backdrop-blur-sm z-40 lg:hidden transition-opacity duration-300 ' +
        (isOpen ? 'opacity-100 pointer-events-auto' : 'opacity-0 pointer-events-none')"
      aria-hidden="true"
    ></div>

    <!-- Sliding Sidebar Drawer -->
    <aside
      [class]="'fixed left-0 top-0 h-full w-72 max-w-[82vw] lg:w-64 glass-panel bg-white/95 dark:bg-slate-900/95 lg:bg-cardBg-light lg:dark:bg-cardBg-dark border-r border-borderBg-light dark:border-borderBg-dark flex flex-col z-50 lg:z-30 transform transition-transform duration-300 ease-out will-change-transform ' +
        (isOpen ? 'translate-x-0 shadow-2xl' : '-translate-x-full lg:translate-x-0')"
      aria-label="Primary Navigation"
    >
      <!-- Brand Header -->
      <div class="p-5 sm:p-6 border-b border-borderBg-light dark:border-borderBg-dark flex items-center justify-between">
        <div class="flex items-center space-x-3 min-w-0">
          <div class="p-2 bg-gradient-to-br from-neon-cyan to-neon-violet rounded-xl shadow-neon-cyan shrink-0">
            <app-icon name="brain" className="w-6 h-6 text-white"></app-icon>
          </div>
          <span class="text-xl font-bold bg-gradient-to-r from-neon-cyan to-neon-violet bg-clip-text text-transparent truncate">
            AI TRACKER
          </span>
        </div>

        <!-- Mobile Close Button -->
        <button
          type="button"
          (click)="close()"
          class="lg:hidden p-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-slate-500 hover:text-neon-cyan hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
          aria-label="Close navigation menu"
        >
          <app-icon name="x" className="w-5 h-5"></app-icon>
        </button>
      </div>

      <!-- Nav Links -->
      <nav class="flex-1 px-4 py-5 space-y-1.5 overflow-y-auto overscroll-contain">
        @for (item of navItems; track item.id) {
          <button
            type="button"
            (click)="selectPage(item.id)"
            [class]="'w-full flex items-center space-x-3 px-4 py-3 rounded-xl transition-all duration-300 text-left text-sm leading-snug ' + 
              (activePage === item.id 
                ? 'bg-gradient-to-r from-neon-cyan/10 to-neon-violet/10 border-l-4 border-neon-cyan text-neon-cyan font-medium' 
                : 'text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800/30')"
          >
            <app-icon 
              [name]="item.icon" 
              [className]="'w-5 h-5 shrink-0 ' + (activePage === item.id ? 'text-neon-cyan' : 'text-slate-500')"
            ></app-icon>
            <span class="truncate">{{ item.name }}</span>
          </button>
        }

        @if (authService.isGuest()) {
          <div class="mt-4 mx-1 p-3 rounded-xl bg-neon-cyan/5 border border-neon-cyan/20 text-[11px] text-slate-500 dark:text-slate-400 space-y-2">
            <p class="font-semibold text-neon-cyan">Guest Access (Minimum Menus)</p>
            <p>Sign in to unlock Roadmaps, Cyber Intelligence, Google AI Hub, Social Studio, Modules, Profile &amp; Settings.</p>
          </div>
        }
      </nav>

      <!-- User Session Footer -->
      <div class="p-4 border-t border-borderBg-light dark:border-borderBg-dark flex flex-col space-y-3">
        <div class="flex items-center space-x-3 px-2">
          <div class="w-10 h-10 rounded-full bg-gradient-to-tr from-neon-cyan/20 to-neon-violet/20 flex items-center justify-center border border-neon-cyan/30 text-neon-cyan font-bold shrink-0">
            {{ userInitials }}
          </div>
          <div class="flex-1 overflow-hidden">
            <div class="flex items-center gap-1.5">
              <h4 class="text-sm font-semibold truncate">{{ authService.user()?.username || 'Guest' }}</h4>
              <span
                [class]="'text-[10px] font-bold px-1.5 py-0.5 rounded-md shrink-0 ' +
                  (authService.isAdmin()
                    ? 'bg-neon-violet/20 text-neon-violet'
                    : authService.isGuest()
                      ? 'bg-slate-500/20 text-slate-400'
                      : 'bg-neon-cyan/20 text-neon-cyan')"
              >
                {{ roleLabel }}
              </span>
            </div>
            <span class="text-xs text-slate-500 truncate block">
              @if (authService.isGuest()) {
                Browse Mode
              } @else {
                Lvl {{ authService.user()?.level || 1 }} • {{ authService.user()?.xp || 0 }} XP
              }
            </span>
          </div>
        </div>

        @if (authService.isGuest()) {
          <button
            type="button"
            (click)="handleLogin()"
            class="w-full flex items-center justify-center space-x-2 py-2.5 px-3 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold hover:opacity-95 transition-all duration-300 text-sm shadow-neon-cyan"
          >
            <app-icon name="login" className="w-4 h-4"></app-icon>
            <span>Sign In / Register</span>
          </button>
        } @else {
          <button
            type="button"
            (click)="handleLogout()"
            class="w-full flex items-center justify-center space-x-2 py-2 px-3 rounded-xl border border-rose-500/20 text-rose-500 hover:bg-rose-500/10 hover:border-rose-500/40 transition-all duration-300 text-sm"
          >
            <app-icon name="logout" className="w-4 h-4"></app-icon>
            <span>Sign Out</span>
          </button>
        }
      </div>
    </aside>
  `
})
export class SidebarComponent {
  @Input() activePage: string = 'dashboard';
  @Input() isOpen: boolean = false;
  @Output() activePageChange = new EventEmitter<string>();
  @Output() closeSidebar = new EventEmitter<void>();

  authService = inject(AuthService);

  get isAdmin(): boolean {
    return this.authService.isAdmin();
  }

  get roleLabel(): string {
    if (this.authService.isAdmin()) return 'Admin';
    if (this.authService.isGuest()) return 'Guest';
    return 'User';
  }

  get userInitials(): string {
    const username = this.authService.user()?.username;
    return username ? username.substring(0, 2).toUpperCase() : 'GU';
  }

  get navItems() {
    // Guest: no login required, minimum menus
    if (this.authService.isGuest()) {
      return [
        { id: 'dashboard', name: 'Dashboard', icon: 'layout-dashboard' },
        { id: 'tools', name: 'Tools Directory', icon: 'grid' },
        { id: 'news', name: 'AI News Feed', icon: 'newspaper' }
      ];
    }

    // Authenticated User: all standard menus (no admin menus)
    const userItems = [
      { id: 'dashboard', name: 'Dashboard', icon: 'layout-dashboard' },
      { id: 'learning-plan', name: 'My Learning Plan', icon: 'map' },
      { id: 'daily-learning', name: 'Daily Learning', icon: 'sparkles' },
      { id: 'modules', name: 'Learning Modules', icon: 'book-open' },
      { id: 'mentor', name: 'AI Mentor', icon: 'brain' },
      { id: 'assessments', name: 'Assessments', icon: 'shield-alert' },
      { id: 'progress', name: 'My Progress', icon: 'layout-dashboard' },
      { id: 'roadmap', name: 'AI Roadmap', icon: 'map' },
      { id: 'tools', name: 'Tools Directory', icon: 'grid' },
      { id: 'news', name: 'AI News Feed', icon: 'newspaper' },
      { id: 'cyber-intelligence', name: 'Cyber Attack Intelligence', icon: 'shield-alert' },
      { id: 'google-ai', name: 'Google AI Hub', icon: 'sparkles' },
      { id: 'social', name: 'AI Social Studio', icon: 'share-2' },
      { id: 'profile', name: 'Profile & Settings', icon: 'user' },
      { id: 'settings', name: 'Settings', icon: 'settings' }
    ];

    // Admin: all access including Admin menus
    if (this.isAdmin) {
      return [
        ...userItems,
        { id: 'admin', name: 'Admin Panel', icon: 'shield-alert' },
        { id: 'user-management', name: 'User Management', icon: 'users' }
      ];
    }

    return userItems;
  }

  selectPage(id: string): void {
    this.activePageChange.emit(id);
    this.close();
  }

  close(): void {
    this.closeSidebar.emit();
  }

  handleLogin(): void {
    this.close();
    this.authService.openLogin();
  }

  handleLogout(): void {
    this.close();
    this.authService.logout();
  }
}
