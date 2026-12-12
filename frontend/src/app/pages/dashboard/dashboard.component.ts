import { Component, OnInit, Output, EventEmitter, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../../services/auth.service';
import { LearningService } from '../../services/learning.service';
import { InterestService } from '../../services/interest.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { SearchableMultiSelectComponent } from '../../components/searchable-multi-select/searchable-multi-select.component';
import { LearningModule, LearningNode, LearningProgressItem, Tool, NewsArticle } from '../../types';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, GlassCardComponent, IconComponent, SearchableMultiSelectComponent],
  template: `
    <div class="space-y-8 animate-in fade-in duration-300">

      <!-- Top Banner Message -->
      <div class="relative overflow-hidden rounded-3xl p-5 sm:p-8 bg-gradient-to-r from-neon-cyan/10 via-neon-violet/5 to-transparent border border-neon-cyan/20 shadow-glass">
        <div class="relative z-10 max-w-2xl">
          <div class="flex flex-wrap items-center gap-2 mb-2">
            <span class="text-[10px] uppercase font-bold tracking-widest px-2.5 py-1 rounded-full bg-neon-cyan/15 text-neon-cyan border border-neon-cyan/25">
              {{ currentLevel }}
            </span>
            @if (!authService.isGuest() && dailyTargetLabel) {
              <span class="text-[10px] uppercase font-bold tracking-widest px-2.5 py-1 rounded-full bg-neon-violet/15 text-neon-violet border border-neon-violet/25">
                Target: {{ dailyTargetLabel }}
              </span>
            }
          </div>

          <h2 class="text-2xl sm:text-3xl font-extrabold tracking-tight mb-2">
            Welcome back,
            <span class="bg-gradient-to-r from-neon-cyan to-neon-violet bg-clip-text text-transparent">
              {{ displayFirstName }}
            </span>!
          </h2>
          <p class="text-slate-500 dark:text-slate-400 text-sm leading-relaxed mb-4">
            @if (learningService.learningPlan(); as plan) {
              <span class="font-semibold text-slate-300">{{ plan.title }}</span> — {{ moduleProgressPercent }}% modules completed.
            } @else {
              Your customized path to <span class="text-neon-cyan font-bold">{{ authService.user()?.learningGoal || 'AI Mastery' }}</span> is {{ round(analytics.progressPercentage) }}% completed.
            }
          </p>

          <div class="flex flex-wrap items-center gap-3">
            <button
              type="button"
              (click)="continueLearning()"
              class="flex items-center space-x-2 bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-xs px-5 py-2.5 rounded-xl hover:scale-105 active:scale-95 transition-all duration-300 shadow-neon-cyan"
            >
              <span>Continue Learning</span>
              <app-icon name="arrow-right" className="w-3.5 h-3.5"></app-icon>
            </button>

            @if (!authService.isGuest()) {
              <button
                type="button"
                (click)="navigateTo('roadmap')"
                class="flex items-center space-x-2 px-4 py-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold hover:border-neon-cyan/40 hover:text-neon-cyan transition-all"
              >
                <app-icon name="map" className="w-3.5 h-3.5"></app-icon>
                <span>View 6-Phase Roadmap</span>
              </button>
            }
          </div>
        </div>
        <div class="absolute top-1/2 right-12 -translate-y-1/2 w-40 h-40 bg-neon-cyan/20 rounded-full blur-3xl animate-pulse-glow"></div>
      </div>

      <!-- Analytics Stats Grid -->
      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        <!-- Total & Completed Modules -->
        <app-glass-card customClass="flex items-center space-x-4">
          <div class="p-3 bg-neon-emerald/15 text-neon-emerald rounded-2xl border border-neon-emerald/20">
            <app-icon name="check-circle" className="w-6 h-6"></app-icon>
          </div>
          <div>
            <span class="text-xs text-slate-400 block font-medium">Completed Modules</span>
            <h3 class="text-2xl font-extrabold mt-0.5">{{ completedModulesCount }} / {{ totalModulesCount }}</h3>
            <div class="w-28 h-1.5 bg-slate-200 dark:bg-slate-800 rounded-full mt-1.5 overflow-hidden">
              <div
                class="h-full bg-neon-emerald rounded-full transition-all duration-500"
                [style.width.%]="moduleProgressPercent"
              ></div>
            </div>
          </div>
        </app-glass-card>

        <!-- Free vs Paid Modules Availability -->
        <app-glass-card customClass="flex items-center space-x-4">
          <div class="p-3 bg-neon-cyan/15 text-neon-cyan rounded-2xl border border-neon-cyan/20">
            <app-icon name="layers" className="w-6 h-6"></app-icon>
          </div>
          <div>
            <span class="text-xs text-slate-400 block font-medium">Module Catalog</span>
            <h3 class="text-2xl font-extrabold mt-0.5">{{ freeModulesCount }} Free</h3>
            <span class="text-[10px] text-neon-violet font-semibold block mt-0.5">
              + {{ paidModulesCount }} Paid / Premium tracks
            </span>
          </div>
        </app-glass-card>

        <!-- Current Streak -->
        <app-glass-card customClass="flex items-center space-x-4">
          <div class="p-3 bg-orange-500/15 text-orange-500 rounded-2xl border border-orange-500/20">
            <app-icon name="flame" className="w-6 h-6 animate-pulse"></app-icon>
          </div>
          <div>
            <span class="text-xs text-slate-400 block font-medium">Learning Streak</span>
            <h3 class="text-2xl font-extrabold mt-0.5">{{ authService.user()?.streak || 0 }} Days</h3>
            <span class="text-[10px] text-slate-400 mt-0.5 block">Max streak: {{ authService.user()?.maxStreak || 0 }} days</span>
          </div>
        </app-glass-card>

        <!-- Progress & Readiness -->
        <app-glass-card customClass="flex items-center space-x-4">
          <div class="p-3 bg-neon-violet/15 text-neon-violet rounded-2xl border border-neon-violet/20">
            <app-icon name="award" className="w-6 h-6"></app-icon>
          </div>
          <div>
            <span class="text-xs text-slate-400 block font-medium">Learning Progress</span>
            <h3 class="text-2xl font-extrabold mt-0.5">{{ moduleProgressPercent }}%</h3>
            <span class="text-[10px] text-neon-cyan font-semibold mt-0.5 block">
              {{ analytics.totalHours.toFixed(1) }} hrs logged
            </span>
          </div>
        </app-glass-card>
      </div>

      <!-- Selected Interests + Personalized Learning Plan -->
      @if (!authService.isGuest()) {
        <app-glass-card customClass="space-y-4">
          <div class="flex flex-wrap items-center justify-between gap-3 border-b border-borderBg-light dark:border-borderBg-dark pb-3">
            <div>
              <h3 class="font-bold text-base flex items-center gap-2">
                <app-icon name="sparkles" className="w-4 h-4 text-neon-cyan"></app-icon>
                Your AI Learning Interests
              </h3>
              <p class="text-[11px] text-slate-400">Add or remove interests anytime to tailor your recommended modules.</p>
            </div>
            <button
              type="button"
              (click)="toggleEditInterests()"
              class="text-xs font-semibold px-3 py-1.5 rounded-xl border border-neon-cyan/40 text-neon-cyan hover:bg-neon-cyan/10 transition-colors"
            >
              {{ editingInterests ? 'Cancel' : 'Edit Interests' }}
            </button>
          </div>

          @if (interestNotice) {
            <div class="p-2.5 rounded-xl bg-neon-emerald/10 border border-neon-emerald/30 text-xs text-neon-emerald font-semibold">
              {{ interestNotice }}
            </div>
          }

          @if (editingInterests) {
            <div class="space-y-3">
              <app-searchable-multi-select
                label="Update Interests"
                [required]="true"
                [options]="interestService.categories()"
                [(selectedIds)]="editableInterestIds"
              ></app-searchable-multi-select>
              <div class="flex justify-end">
                <button
                  type="button"
                  (click)="saveDashboardInterests()"
                  class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold shadow-neon-cyan"
                >
                  Save Updated Interests
                </button>
              </div>
            </div>
          } @else {
            <div class="flex flex-wrap gap-2">
              @for (interest of userInterests; track interest.id) {
                <span class="px-3 py-1 rounded-xl bg-neon-cyan/10 border border-neon-cyan/25 text-neon-cyan text-xs font-semibold">
                  {{ interest.name }}
                </span>
              } @empty {
                <span class="text-xs text-slate-400">No interests selected yet. Click "Edit Interests" to choose your topics.</span>
              }
            </div>
          }
        </app-glass-card>
      }

      <!-- Charts & Recommended Next Module Section -->
      <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <!-- Weekly Study Chart -->
        <app-glass-card customClass="lg:col-span-2 flex flex-col justify-between">
          <div class="flex flex-wrap items-center justify-between gap-2 mb-6">
            <div>
              <h3 class="font-bold text-lg">Study Distribution</h3>
              <p class="text-xs text-slate-400">Your total learning hours recorded daily over the past week</p>
            </div>
            <div class="px-3 py-1 rounded-lg bg-slate-100 dark:bg-slate-800 text-xs font-semibold text-neon-cyan border border-borderBg-light dark:border-borderBg-dark shrink-0">
              Weekly view
            </div>
          </div>

          <div class="h-52 sm:h-64 w-full relative">
            <svg class="w-full h-full overflow-visible" viewBox="0 0 500 200" preserveAspectRatio="none">
              <defs>
                <linearGradient id="areaGradient" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stop-color="#06b6d4" stop-opacity="0.25" />
                  <stop offset="95%" stop-color="#06b6d4" stop-opacity="0" />
                </linearGradient>
              </defs>
              <line x1="0" y1="50" x2="500" y2="50" stroke="#334155" stroke-dasharray="3 3" stroke-opacity="0.2" />
              <line x1="0" y1="100" x2="500" y2="100" stroke="#334155" stroke-dasharray="3 3" stroke-opacity="0.2" />
              <line x1="0" y1="150" x2="500" y2="150" stroke="#334155" stroke-dasharray="3 3" stroke-opacity="0.2" />
              <path [attr.d]="svgAreaPath" fill="url(#areaGradient)" />
              <path [attr.d]="svgLinePath" fill="none" stroke="#06b6d4" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />

              @for (point of chartCoordinates; track point.day) {
                <circle
                  [attr.cx]="point.x"
                  [attr.cy]="point.y"
                  r="4"
                  fill="#06b6d4"
                  stroke="#ffffff"
                  stroke-width="2"
                  class="cursor-pointer transition-transform hover:scale-150"
                  (mouseenter)="activeHoverPoint = point"
                  (mouseleave)="activeHoverPoint = null"
                />
              }
            </svg>

            @if (activeHoverPoint) {
              <div
                class="absolute bg-slate-900/90 text-white text-xs px-3 py-1.5 rounded-xl border border-white/10 shadow-xl pointer-events-none -translate-x-1/2 -translate-y-full"
                [style.left.%]="activeHoverPoint.pctX"
                [style.top.px]="activeHoverPoint.pxY - 10"
              >
                <span class="font-bold">{{ activeHoverPoint.day }}:</span> {{ activeHoverPoint.hours }} hrs
              </div>
            }

            <div class="flex justify-between text-[11px] text-slate-400 mt-2 px-2">
              @for (item of chartData; track item.name) {
                <span>{{ item.name }}</span>
              }
            </div>
          </div>
        </app-glass-card>

        <!-- Recommended Next Module Widget -->
        <app-glass-card customClass="flex flex-col justify-between border-l-4 border-neon-cyan">
          <div>
            <div class="flex items-center justify-between mb-4">
              <span class="text-[10px] uppercase font-bold tracking-widest text-neon-cyan bg-neon-cyan/10 px-2.5 py-1 rounded-full border border-neon-cyan/20">
                Recommended Next Module
              </span>
              @if (recommendedNextModule) {
                <span class="text-[10px] font-bold px-2 py-0.5 rounded bg-neon-emerald/15 text-neon-emerald">
                  {{ recommendedNextModule.accessType }}
                </span>
              }
            </div>

            @if (recommendedNextModule) {
              <span class="text-[11px] font-semibold text-neon-violet block mb-1">{{ recommendedNextModule.phaseName }}</span>
              <h3 class="text-lg font-bold mb-2 leading-snug">{{ recommendedNextModule.title }}</h3>
              <p class="text-slate-400 text-xs leading-relaxed mb-4">
                {{ recommendedNextModule.description }}
              </p>
              <div class="space-y-2 mb-4">
                <div class="flex justify-between text-xs">
                  <span class="text-slate-400">Estimated duration:</span>
                  <span class="font-semibold">{{ recommendedNextModule.estimatedDuration }}</span>
                </div>
                <div class="flex justify-between text-xs">
                  <span class="text-slate-400">Level:</span>
                  <span class="font-semibold text-neon-cyan">{{ recommendedNextModule.difficultyLevel.replace('_', ' ') }}</span>
                </div>
              </div>
            } @else if (nextNode) {
              <h3 class="text-xl font-bold mb-2 leading-snug">{{ nextNode.title }}</h3>
              <p class="text-slate-400 text-xs leading-relaxed mb-4">{{ nextNode.description }}</p>
            }
          </div>

          <button
            type="button"
            (click)="continueLearning()"
            class="w-full flex items-center justify-center space-x-2 py-3 rounded-xl border border-neon-cyan/30 text-neon-cyan hover:bg-neon-cyan/15 hover:border-neon-cyan/60 transition-all duration-300 text-sm font-semibold"
          >
            <span>Continue Learning</span>
            <app-icon name="arrow-right" className="w-4 h-4"></app-icon>
          </button>
        </app-glass-card>
      </div>

      <!-- Recently Accessed Materials + Trending Tools & News -->
      <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <!-- Recently Accessed Materials -->
        <app-glass-card customClass="space-y-4">
          <div class="flex items-center justify-between border-b border-borderBg-light dark:border-borderBg-dark pb-3">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="book-open" className="text-neon-emerald w-4 h-4"></app-icon> Recently Accessed
            </h3>
            <button (click)="navigateTo('modules')" class="text-xs text-neon-cyan hover:underline font-semibold">
              All modules
            </button>
          </div>
          <div class="space-y-2.5">
            @for (item of recentlyAccessed; track item.id) {
              <div
                (click)="navigateTo('modules')"
                class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/30 cursor-pointer transition-all"
              >
                <div class="flex items-center justify-between text-[10px] mb-1">
                  <span class="text-neon-violet font-semibold">{{ item.module.phaseName }}</span>
                  <span class="text-neon-emerald font-bold">{{ item.progressPercentage }}%</span>
                </div>
                <div class="text-xs font-bold truncate">{{ item.module.title }}</div>
              </div>
            } @empty {
              <div class="text-xs text-slate-400 py-4 text-center">
                Start your first free module in Phase 1 to see your recent activity here.
              </div>
            }
          </div>
        </app-glass-card>

        <!-- Trending AI Tools Widget -->
        <app-glass-card customClass="space-y-4">
          <div class="flex flex-wrap items-center justify-between gap-2 border-b border-borderBg-light dark:border-borderBg-dark pb-3 mb-2">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="sparkles" className="text-neon-cyan w-4 h-4"></app-icon> Trending AI Tools
            </h3>
            <button
              (click)="navigateTo('tools')"
              class="text-xs text-neon-cyan hover:underline flex items-center gap-1 font-semibold"
            >
              Explore <app-icon name="arrow-up-right" className="w-3.5 h-3.5"></app-icon>
            </button>
          </div>

          <div class="space-y-3">
            @for (tool of trendingTools; track tool.id) {
              <div class="flex items-center justify-between gap-3 p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/20 transition-all">
                <div class="min-w-0">
                  <h4 class="font-bold text-sm truncate">{{ tool.name }}</h4>
                  <span class="text-[10px] text-slate-400 bg-slate-100 dark:bg-slate-800 px-2 py-0.5 rounded-md mt-1 inline-block">
                    {{ tool.category }}
                  </span>
                </div>
                <a
                  [href]="tool.websiteLink"
                  target="_blank"
                  rel="noreferrer"
                  class="p-2 bg-slate-150 dark:bg-slate-800 hover:bg-neon-cyan hover:text-white rounded-lg transition-colors border border-borderBg-light dark:border-borderBg-dark shrink-0"
                >
                  <app-icon name="arrow-up-right" className="w-4 h-4"></app-icon>
                </a>
              </div>
            }
          </div>
        </app-glass-card>

        <!-- Key AI News Articles -->
        <app-glass-card customClass="space-y-4">
          <div class="flex flex-wrap items-center justify-between gap-2 border-b border-borderBg-light dark:border-borderBg-dark pb-3 mb-2">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="newspaper" className="text-neon-violet w-4 h-4"></app-icon> Recent AI Updates
            </h3>
            <button
              (click)="navigateTo('news')"
              class="text-xs text-neon-violet hover:underline flex items-center gap-1 font-semibold"
            >
              News feed <app-icon name="arrow-up-right" className="w-3.5 h-3.5"></app-icon>
            </button>
          </div>

          <div class="space-y-3">
            @for (article of keyNews; track article.id) {
              <div
                class="space-y-1 p-3 rounded-xl border border-transparent hover:border-neon-violet/20 cursor-pointer transition-all"
                (click)="navigateTo('news')"
              >
                <div class="flex items-center justify-between">
                  <span class="text-[9px] uppercase font-bold tracking-wider text-neon-violet bg-neon-violet/10 px-2 py-0.5 rounded">
                    {{ article.category }}
                  </span>
                  <span class="text-[10px] text-slate-400">{{ formatDate(article.publishedDate) }}</span>
                </div>
                <h4 class="font-bold text-sm leading-snug line-clamp-1">{{ article.title }}</h4>
              </div>
            }
          </div>
        </app-glass-card>
      </div>
    </div>
  `
})
export class DashboardComponent implements OnInit {
  @Output() setActivePage = new EventEmitter<string>();

  authService = inject(AuthService);
  learningService = inject(LearningService);
  interestService = inject(InterestService);

  activeHoverPoint: any = null;
  editingInterests: boolean = false;
  editableInterestIds: number[] = [];
  interestNotice: string = '';

  round = Math.round;

  async ngOnInit(): Promise<void> {
    await this.interestService.loadActiveInterests();
    const user = this.authService.user();
    if (user && user.id > 0) {
      await this.learningService.fetchCurriculumAndPlan(user.id);
    }
  }

  get displayFirstName(): string {
    const user = this.authService.user();
    return user?.firstName || user?.username || 'Learner';
  }

  get currentLevel(): string {
    return (
      this.authService.user()?.learningProfile?.currentLevel ||
      this.authService.user()?.skillLevel ||
      'Absolute Beginner'
    );
  }

  get dailyTargetLabel(): string {
    const prof = this.authService.user()?.learningProfile;
    if (prof?.dailyAvailability) {
      return `${prof.dailyAvailability} (${prof.preferredSchedule})`;
    }
    const hrs = this.authService.user()?.hoursPerDay;
    return hrs ? `${hrs} hrs/day` : '';
  }

  get userInterests() {
    return this.authService.user()?.interests || [];
  }

  get totalModulesCount(): number {
    return this.learningService.curriculumModules().length;
  }

  get completedModulesCount(): number {
    return this.learningService.moduleProgress().filter(p => p.status === 'COMPLETED').length;
  }

  get moduleProgressPercent(): number {
    if (this.totalModulesCount === 0) return 0;
    return Math.round((this.completedModulesCount / this.totalModulesCount) * 100);
  }

  get freeModulesCount(): number {
    return this.learningService.curriculumModules().filter(m => m.accessType === 'FREE').length;
  }

  get paidModulesCount(): number {
    return this.learningService.curriculumModules().filter(
      m => m.accessType === 'PAID' || m.accessType === 'PREMIUM'
    ).length;
  }

  get recommendedNextModule(): LearningModule | undefined {
    const completedIds = new Set(
      this.learningService.moduleProgress()
        .filter(p => p.status === 'COMPLETED')
        .map(p => p.module.id)
    );
    return this.learningService.curriculumModules().find(
      m => m.accessType !== 'COMING_SOON' && !completedIds.has(m.id)
    );
  }

  get recentlyAccessed(): LearningProgressItem[] {
    return this.learningService.moduleProgress().slice(0, 3);
  }

  get analytics() {
    return this.learningService.getAnalyticsSummary();
  }

  get nextNode(): LearningNode | undefined {
    return this.learningService.nodes().find(n => n.status !== 'COMPLETED');
  }

  get chartData() {
    return Object.entries(this.analytics.weeklyDistribution).map(([day, hours]) => ({
      name: day,
      hours: parseFloat(hours.toFixed(1))
    }));
  }

  get trendingTools(): Tool[] {
    return [...this.learningService.tools()]
      .sort((a, b) => b.popularityScore - a.popularityScore)
      .slice(0, 3);
  }

  get keyNews(): NewsArticle[] {
    return this.learningService.news().slice(0, 3);
  }

  get chartCoordinates() {
    const data = this.chartData;
    const maxVal = Math.max(...data.map(d => d.hours), 4);
    const width = 500;
    const height = 180;
    const step = width / (data.length - 1);

    return data.map((d, i) => {
      const x = i * step;
      const y = height - (d.hours / maxVal) * (height - 30) - 10;
      return {
        day: d.name,
        hours: d.hours,
        x,
        y,
        pctX: (x / width) * 100,
        pxY: (y / height) * 200
      };
    });
  }

  get svgLinePath(): string {
    const coords = this.chartCoordinates;
    if (coords.length === 0) return '';
    return coords.reduce((acc, curr, idx) => (idx === 0 ? `M ${curr.x} ${curr.y}` : `${acc} L ${curr.x} ${curr.y}`), '');
  }

  get svgAreaPath(): string {
    const coords = this.chartCoordinates;
    if (coords.length === 0) return '';
    const line = this.svgLinePath;
    const last = coords[coords.length - 1];
    const first = coords[0];
    return `${line} L ${last.x} 190 L ${first.x} 190 Z`;
  }

  toggleEditInterests(): void {
    this.editingInterests = !this.editingInterests;
    this.interestNotice = '';
    if (this.editingInterests) {
      this.editableInterestIds = this.userInterests.map(i => i.id);
    }
  }

  async saveDashboardInterests(): Promise<void> {
    const res = await this.interestService.updateUserInterests(this.editableInterestIds);
    this.interestNotice = res.message;
    if (res.success) {
      this.editingInterests = false;
      setTimeout(() => { this.interestNotice = ''; }, 3500);
    }
  }

  continueLearning(): void {
    if (this.authService.isGuest()) {
      this.authService.openLogin();
      return;
    }
    this.navigateTo('modules');
  }

  formatDate(dateStr: string): string {
    return new Date(dateStr).toLocaleDateString();
  }

  navigateTo(page: string): void {
    this.setActivePage.emit(page);
  }
}
