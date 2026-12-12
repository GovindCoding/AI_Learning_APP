import { Component, Input, Output, EventEmitter, HostListener, ElementRef, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../services/auth.service';
import { ThemeService } from '../../services/theme.service';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <header class="fixed top-0 right-0 left-0 lg:left-64 h-16 sm:h-20 glass-panel border-b border-borderBg-light dark:border-borderBg-dark flex items-center justify-between gap-3 px-4 sm:px-6 lg:px-8 z-20">
      <!-- Left: Hamburger Menu (mobile/tablet) + Page Title -->
      <div class="flex items-center gap-3 min-w-0 flex-1">
        <button
          type="button"
          (click)="toggleSidebar.emit()"
          class="lg:hidden p-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors text-slate-600 dark:text-slate-300 hover:text-neon-cyan shrink-0"
          aria-label="Open navigation menu"
          [attr.aria-expanded]="sidebarOpen"
        >
          <app-icon name="menu" className="w-5 h-5"></app-icon>
        </button>

        <h1 class="text-base sm:text-xl lg:text-2xl font-bold tracking-tight bg-gradient-to-r from-slate-900 to-slate-700 dark:from-white dark:to-slate-300 bg-clip-text text-transparent truncate">
          {{ pageTitle }}
        </h1>
      </div>

      <!-- User Stats & Actions -->
      <div class="flex items-center space-x-2 sm:space-x-4 lg:space-x-6 shrink-0">
        
        <!-- Streak Counter -->
        <div class="flex items-center space-x-1 sm:space-x-1.5 px-2.5 py-1 sm:px-3.5 sm:py-1.5 rounded-full bg-orange-500/10 border border-orange-500/20 text-orange-500 font-semibold text-xs sm:text-sm shadow-[0_0_10px_rgba(249,115,22,0.1)]">
          <app-icon name="flame" className="w-4 h-4 sm:w-5 sm:h-5 fill-current animate-pulse"></app-icon>
          <span>{{ authService.user()?.streak || 0 }}<span class="hidden sm:inline"> Days</span><span class="sm:hidden">d</span></span>
        </div>

        <!-- Compact Level Pill (mobile only) -->
        <div class="flex md:hidden items-center space-x-1 px-2.5 py-1 rounded-full bg-neon-cyan/10 border border-neon-cyan/20 text-neon-cyan font-semibold text-xs">
          <app-icon name="award" className="w-3.5 h-3.5"></app-icon>
          <span>Lv {{ authService.user()?.level || 1 }}</span>
        </div>

        <!-- Level & XP Progress bar (tablet/desktop) -->
        <div class="hidden md:flex flex-col w-40 lg:w-48 space-y-1">
          <div class="flex items-center justify-between text-xs font-semibold">
            <span class="text-neon-cyan flex items-center gap-1">
              <app-icon name="award" className="w-3.5 h-3.5"></app-icon> Level {{ authService.user()?.level || 1 }}
            </span>
            <span class="text-slate-400">{{ currentXpInLevel }}/{{ nextLevelXp }} XP</span>
          </div>
          <div class="w-full h-2 bg-slate-200 dark:bg-slate-800 rounded-full overflow-hidden">
            <div 
              class="h-full bg-gradient-to-r from-neon-cyan to-neon-violet rounded-full transition-all duration-500 shadow-neon-cyan"
              [style.width.%]="progressPercent"
            ></div>
          </div>
        </div>

        <!-- Theme Toggle -->
        <button
          type="button"
          (click)="themeService.toggleTheme()"
          class="p-2 sm:p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100 dark:hover:bg-slate-800 transition-all duration-300 text-slate-500 hover:text-neon-cyan"
          aria-label="Toggle theme"
        >
          @if (themeService.theme() === 'dark') {
            <app-icon name="sun" className="w-4 h-4 sm:w-5 sm:h-5"></app-icon>
          } @else {
            <app-icon name="moon" className="w-4 h-4 sm:w-5 sm:h-5"></app-icon>
          }
        </button>

        @if (authService.isGuest()) {
          <button
            type="button"
            (click)="authService.openLogin()"
            class="flex items-center space-x-1.5 px-3 py-1.5 sm:px-4 sm:py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-xs shadow-neon-cyan hover:opacity-95 transition-all"
          >
            <app-icon name="login" className="w-3.5 h-3.5"></app-icon>
            <span>Sign In</span>
          </button>
        }

        <!-- Notification center -->
        <div class="relative">
          <button
            type="button"
            (click)="showNotifications = !showNotifications"
            class="p-2 sm:p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100 dark:hover:bg-slate-800 transition-all duration-300 text-slate-500 hover:text-neon-cyan relative"
            aria-label="Notifications"
          >
            <app-icon name="bell" className="w-4 h-4 sm:w-5 sm:h-5"></app-icon>
            <span class="absolute top-1.5 right-1.5 w-2 h-2 bg-rose-500 rounded-full"></span>
          </button>

          @if (showNotifications) {
            <div class="fixed sm:absolute left-4 right-4 sm:left-auto sm:right-0 top-[4.25rem] sm:top-auto sm:mt-3 sm:w-80 glass-panel bg-white/95 dark:bg-slate-900/95 rounded-2xl p-4 border border-borderBg-light dark:border-borderBg-dark shadow-2xl z-50">
              <div class="flex items-center justify-between pb-3 border-b border-borderBg-light dark:border-borderBg-dark mb-2">
                <span class="font-semibold text-sm">Notifications</span>
                <app-icon name="sparkles" className="w-4 h-4 text-neon-cyan"></app-icon>
              </div>
              <div class="space-y-2">
                @for (notif of notifications; track notif.id) {
                  <div 
                    class="p-2.5 rounded-xl hover:bg-slate-100 dark:hover:bg-slate-800/40 text-xs transition-colors duration-300 cursor-pointer border border-transparent hover:border-neon-cyan/10"
                  >
                    {{ notif.text }}
                  </div>
                }
              </div>
            </div>
          }
        </div>

      </div>
    </header>
  `
})
export class NavbarComponent {
  @Input() pageTitle: string = 'AI Learning Tracker';
  @Input() sidebarOpen: boolean = false;
  @Output() toggleSidebar = new EventEmitter<void>();

  authService = inject(AuthService);
  themeService = inject(ThemeService);
  private elementRef = inject(ElementRef);

  showNotifications: boolean = false;
  readonly nextLevelXp = 1000;

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (this.showNotifications && !this.elementRef.nativeElement.contains(event.target)) {
      this.showNotifications = false;
    }
  }

  get currentXpInLevel(): number {
    const user = this.authService.user();
    return user ? user.xp % this.nextLevelXp : 0;
  }

  get progressPercent(): number {
    return Math.min((this.currentXpInLevel / this.nextLevelXp) * 100, 100);
  }

  get notifications() {
    const user = this.authService.user();
    return [
      { id: 1, text: '🎉 New Roadmap Generated for ' + (user?.learningGoal || 'Generative AI') },
      { id: 2, text: '🔥 5 Day Streak reached! Keep it up!' },
      { id: 3, text: '💡 Suggestion: Check out Claude 3.5 Sonnet in Tools!' }
    ];
  }
}
