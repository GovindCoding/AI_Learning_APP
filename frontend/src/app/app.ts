import { Component, OnInit, HostListener, effect, inject, PLATFORM_ID } from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { AuthService } from './services/auth.service';
import { ThemeService } from './services/theme.service';
import { NavbarComponent } from './components/navbar/navbar.component';
import { SidebarComponent } from './components/sidebar/sidebar.component';
import { ChatbotComponent } from './components/chatbot/chatbot.component';
import { LoginComponent } from './components/login/login.component';
import { ForgotPasswordComponent } from './pages/forgot-password/forgot-password.component';
import { IconComponent } from './components/icon/icon.component';

// Pages
import { DashboardComponent } from './pages/dashboard/dashboard.component';
import { RoadmapPageComponent } from './pages/roadmap/roadmap.component';
import { ToolsDirectoryComponent } from './pages/tools-directory/tools-directory.component';
import { NewsFeedComponent } from './pages/news-feed/news-feed.component';
import { CyberAttackIntelligenceComponent } from './pages/cyber-intelligence/cyber-intelligence.component';
import { GoogleAiHubComponent } from './pages/google-ai-hub/google-ai-hub.component';
import { SocialStudioComponent } from './pages/social-studio/social-studio.component';
import { LearningModulesComponent } from './pages/learning-modules/learning-modules.component';
import { ProfileComponent } from './pages/profile/profile.component';
import { SettingsComponent } from './pages/settings/settings.component';
import { AdminPanelComponent } from './pages/admin-panel/admin-panel.component';
import { UserManagementComponent } from './pages/user-management/user-management.component';
import { OnboardingComponent } from './pages/onboarding/onboarding.component';
import { LearningPlanPageComponent } from './pages/learning-plan-page/learning-plan-page.component';
import { DailyLearningComponent } from './pages/daily-learning/daily-learning.component';
import { MentorComponent } from './pages/mentor/mentor.component';
import { AssessmentsComponent } from './pages/assessments/assessments.component';
import { ProgressPageComponent } from './pages/progress-page/progress-page.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    CommonModule,
    NavbarComponent,
    SidebarComponent,
    ChatbotComponent,
    LoginComponent,
    ForgotPasswordComponent,
    IconComponent,
    DashboardComponent,
    RoadmapPageComponent,
    ToolsDirectoryComponent,
    NewsFeedComponent,
    CyberAttackIntelligenceComponent,
    GoogleAiHubComponent,
    SocialStudioComponent,
    LearningModulesComponent,
    ProfileComponent,
    SettingsComponent,
    AdminPanelComponent,
    UserManagementComponent,
    OnboardingComponent,
    LearningPlanPageComponent,
    DailyLearningComponent,
    MentorComponent,
    AssessmentsComponent,
    ProgressPageComponent
  ],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit {
  authService = inject(AuthService);
  themeService = inject(ThemeService);
  private platformId = inject(PLATFORM_ID);

  activePage: string = 'dashboard';
  sidebarOpen: boolean = false;
  private touchStartX: number | null = null;
  private touchStartY: number | null = null;

  private readonly guestAllowedPages = new Set(['dashboard', 'tools', 'news']);
  private readonly adminOnlyPages = new Set(['admin', 'user-management']);

  constructor() {
    effect(() => {
      // Reactively enforce access control when user logs in/out or changes role
      this.authService.user();
      if (!this.canAccessPage(this.activePage)) {
        this.activePage = 'dashboard';
      }
    });
  }

  canAccessPage(page: string): boolean {
    if (this.authService.isGuest()) {
      return this.guestAllowedPages.has(page);
    }
    if (this.adminOnlyPages.has(page)) {
      return this.authService.isAdmin();
    }
    return true;
  }

  @HostListener('window:keydown.escape')
  onEscapeKey(): void {
    this.setSidebarOpen(false);
  }

  @HostListener('window:resize')
  onWindowResize(): void {
    if (isPlatformBrowser(this.platformId) && window.innerWidth >= 1024 && this.sidebarOpen) {
      this.setSidebarOpen(false);
    }
  }

  @HostListener('document:touchstart', ['$event'])
  onTouchStart(event: TouchEvent): void {
    if (event.touches.length !== 1) return;
    const touch = event.touches[0];
    this.touchStartX = touch.clientX;
    this.touchStartY = touch.clientY;
  }

  @HostListener('document:touchend', ['$event'])
  onTouchEnd(event: TouchEvent): void {
    if (this.touchStartX === null || this.touchStartY === null || event.changedTouches.length !== 1) {
      this.touchStartX = null;
      this.touchStartY = null;
      return;
    }

    if (!isPlatformBrowser(this.platformId) || window.innerWidth >= 1024) {
      this.touchStartX = null;
      this.touchStartY = null;
      return;
    }

    const touch = event.changedTouches[0];
    const deltaX = touch.clientX - this.touchStartX;
    const deltaY = Math.abs(touch.clientY - this.touchStartY);

    // Swipe right from left edge opens the sliding menu; swipe left closes it
    if (deltaY < 50) {
      if (!this.sidebarOpen && this.touchStartX <= 36 && deltaX > 55) {
        this.setSidebarOpen(true);
      } else if (this.sidebarOpen && deltaX < -55) {
        this.setSidebarOpen(false);
      }
    }

    this.touchStartX = null;
    this.touchStartY = null;
  }

  toggleSidebar(): void {
    this.setSidebarOpen(!this.sidebarOpen);
  }

  setSidebarOpen(open: boolean): void {
    this.sidebarOpen = open;
    if (isPlatformBrowser(this.platformId)) {
      document.body.style.overflow = open ? 'hidden' : '';
    }
  }

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      const handleLocationChange = () => {
        const rawPath = window.location.pathname.replace(/^\/+|\/+$/g, '');
        if (rawPath === 'forgot-password') {
          this.authService.openForgotPassword();
          return;
        }
        this.authService.showForgotPasswordPage.set(false);
        if (rawPath === 'ai/google' || rawPath === 'ai/gemini' || rawPath === 'ai/deepmind') {
          this.activePage = 'google-ai';
          localStorage.setItem('google_ai_active_tab', rawPath === 'ai/google' ? 'google' : rawPath === 'ai/gemini' ? 'gemini' : 'deepmind');
        } else if (rawPath === 'news' || rawPath === 'ai-news') {
          this.activePage = 'news';
        } else if (rawPath === 'cyber-intelligence' || rawPath === 'cyber') {
          this.activePage = 'cyber-intelligence';
        } else if (rawPath === 'roadmap') {
          this.activePage = 'roadmap';
        } else if (rawPath === 'tools') {
          this.activePage = 'tools';
        } else if (rawPath === 'social') {
          this.activePage = 'social';
        } else if (rawPath === 'modules') {
          this.activePage = 'modules';
        } else if (rawPath === 'profile') {
          this.activePage = 'profile';
        } else if (rawPath === 'settings') {
          this.activePage = 'settings';
        } else if (rawPath === 'admin') {
          this.activePage = this.canAccessPage('admin') ? 'admin' : 'dashboard';
        } else if (rawPath === 'user-management') {
          this.activePage = this.canAccessPage('user-management') ? 'user-management' : 'dashboard';
        } else if (rawPath === 'google-ai') {
          this.activePage = 'google-ai';
        } else {
          this.activePage = 'dashboard';
        }
        if (!this.canAccessPage(this.activePage)) {
          this.activePage = 'dashboard';
        }
      };

      handleLocationChange();
      window.addEventListener('popstate', handleLocationChange);
    }
  }

  onPageChange(page: string): void {
    if (!this.canAccessPage(page)) {
      if (this.authService.isGuest()) {
        this.setSidebarOpen(false);
        this.authService.openLogin();
        return;
      }
      page = 'dashboard';
    }
    this.activePage = page;
    this.setSidebarOpen(false);
    if (isPlatformBrowser(this.platformId)) {
      const targetPath = page === 'dashboard' ? '/' : `/${page}`;
      if (window.location.pathname !== targetPath) {
        window.history.pushState(null, '', targetPath);
      }
    }
  }

  getPageTitle(): string {
    switch (this.activePage) {
      case 'dashboard': return 'Learning Dashboard';
      case 'roadmap': return 'AI Curriculum Pathway';
      case 'tools': return 'Centralized AI Tools';
      case 'news': return 'AI Aggregated News Feed';
      case 'cyber-intelligence': return 'Cyber Attack Intelligence';
      case 'google-ai': return 'Google AI Ecosystem Hub';
      case 'social': return 'AI Social Creator Studio';
      case 'modules': return 'Quizzes & Study materials';
      case 'profile': return 'User Progress & Badges';
      case 'settings': return 'System Configuration';
      case 'admin': return 'Catalog Hub Administration';
      case 'user-management': return 'User & Role Management';
      default: return 'AI Learning Tracker';
    }
  }
}
