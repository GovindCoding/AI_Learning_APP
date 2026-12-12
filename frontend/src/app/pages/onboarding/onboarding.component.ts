import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { LearningService } from '../../services/learning.service';
import { InterestService } from '../../services/interest.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { SearchableMultiSelectComponent } from '../../components/searchable-multi-select/searchable-multi-select.component';
import { LearningProfile } from '../../types';

@Component({
  selector: 'app-onboarding',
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
      <div class="absolute top-1/4 left-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-cyan/10 rounded-full blur-[120px] animate-pulse-glow"></div>
      <div class="absolute bottom-1/4 right-1/4 w-64 h-64 sm:w-96 sm:h-96 bg-neon-violet/10 rounded-full blur-[120px] animate-pulse-glow" style="animation-delay: 2s;"></div>

      <app-glass-card customClass="w-full max-w-3xl border border-borderBg-light dark:border-borderBg-dark p-6 sm:p-8 md:p-10 relative z-10">
        <!-- Logo/Branding -->
        <div class="flex flex-col items-center justify-center mb-6">
          <div class="flex items-center space-x-3">
            <div class="p-2 bg-gradient-to-br from-neon-cyan to-neon-violet rounded-xl shadow-neon-cyan">
              <app-icon name="brain" className="w-7 h-7 text-white"></app-icon>
            </div>
            <span class="text-2xl font-bold bg-gradient-to-r from-neon-cyan to-neon-violet bg-clip-text text-transparent tracking-wider">
              AI TRACKER ONBOARDING
            </span>
          </div>
          <p class="text-xs text-slate-400 mt-2">
            Step {{ step }} of 5: {{ stepTitles[step - 1] }}
          </p>
        </div>

        <!-- Step Progress Indicator -->
        <div class="flex items-center justify-between max-w-lg mx-auto mb-8">
          @for (i of [1, 2, 3, 4, 5]; track i) {
            <div class="flex items-center" [class.flex-1]="i < 5">
              <div
                [class]="'w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold border transition-all ' +
                  (i === step
                    ? 'bg-gradient-to-r from-neon-cyan to-neon-violet border-neon-cyan text-white shadow-neon-cyan'
                    : i < step
                      ? 'bg-neon-emerald/20 border-neon-emerald text-neon-emerald'
                      : 'border-borderBg-light dark:border-borderBg-dark text-slate-400')"
              >
                {{ i }}
              </div>
              @if (i < 5) {
                <div [class]="'flex-1 h-0.5 mx-2 ' + (i < step ? 'bg-neon-emerald/60' : 'bg-slate-200 dark:bg-slate-800')"></div>
              }
            </div>
          }
        </div>

        @if (errorMsg) {
          <div class="p-3 mb-4 rounded-xl bg-rose-500/10 border border-rose-500/20 text-xs text-rose-400 font-semibold text-center">
            {{ errorMsg }}
          </div>
        }

        <!-- Step Content -->
        <div class="min-h-[280px]">
          <!-- STEP 1: LEARNING EXPERIENCE -->
          @if (step === 1) {
            <div class="space-y-4">
              <h2 class="text-xl font-bold flex items-center gap-2">
                <app-icon name="star" className="text-neon-cyan w-5 h-5"></app-icon>
                What is your current AI knowledge level?
              </h2>
              <p class="text-xs text-slate-400">
                Absolute beginners receive a gentle, zero-to-one 6-phase roadmap without overwhelming advanced concepts.
              </p>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                @for (lvl of experienceLevels; track lvl.value) {
                  <button
                    type="button"
                    (click)="profile.currentLevel = lvl.value"
                    [class]="'p-4 rounded-2xl border text-left transition-all ' +
                      (profile.currentLevel === lvl.value
                        ? 'border-neon-cyan bg-neon-cyan/10 text-neon-cyan shadow-[0_0_15px_rgba(6,182,212,0.15)]'
                        : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-400')"
                  >
                    <div class="font-bold text-sm">{{ lvl.value }}</div>
                    <div class="text-xs text-slate-400 mt-1">{{ lvl.desc }}</div>
                  </button>
                }
              </div>
            </div>
          }

          <!-- STEP 2: LEARNING OBJECTIVES (MULTI-SELECT) -->
          @if (step === 2) {
            <div class="space-y-4">
              <h2 class="text-xl font-bold flex items-center gap-2">
                <app-icon name="target" className="text-neon-emerald w-5 h-5"></app-icon>
                What are your learning objectives?
              </h2>
              <p class="text-xs text-slate-400">Select one or more goals for your personalized roadmap.</p>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                @for (obj of learningObjectiveOptions; track obj) {
                  <button
                    type="button"
                    (click)="toggleObjective(obj)"
                    [class]="'p-3 rounded-xl border text-xs font-semibold text-left flex items-center justify-between gap-2 transition-all ' +
                      (profile.learningObjectives.includes(obj)
                        ? 'border-neon-emerald bg-neon-emerald/10 text-neon-emerald'
                        : 'border-borderBg-light dark:border-borderBg-dark text-slate-500 dark:text-slate-300 hover:border-slate-400')"
                  >
                    <span>{{ obj }}</span>
                    @if (profile.learningObjectives.includes(obj)) {
                      <app-icon name="check-circle-2" className="w-4 h-4 shrink-0"></app-icon>
                    }
                  </button>
                }
              </div>
            </div>
          }

          <!-- STEP 3: TECHNICAL BACKGROUND (OPTIONAL) -->
          @if (step === 3) {
            <div class="space-y-5">
              <div>
                <h2 class="text-xl font-bold flex items-center gap-2">
                  <app-icon name="code" className="text-neon-violet w-5 h-5"></app-icon>
                  Technical Background (Optional)
                </h2>
                <p class="text-xs text-slate-400 mt-1">Helps tailor coding exercises and practical analogies.</p>
              </div>

              <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div class="space-y-1.5">
                  <label class="text-xs font-semibold text-slate-400 block">Programming Experience</label>
                  <select
                    [(ngModel)]="profile.programmingExperience"
                    name="programmingExperience"
                    class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3.5 py-2.5 text-xs focus:outline-none focus:border-neon-cyan"
                  >
                    @for (opt of programmingExpOptions; track opt) {
                      <option [value]="opt">{{ opt }}</option>
                    }
                  </select>
                </div>

                <div class="space-y-1.5">
                  <label class="text-xs font-semibold text-slate-400 block">Development Experience</label>
                  <select
                    [(ngModel)]="profile.developmentExperience"
                    name="developmentExperience"
                    class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3.5 py-2.5 text-xs focus:outline-none focus:border-neon-cyan"
                  >
                    @for (opt of devExpOptions; track opt) {
                      <option [value]="opt">{{ opt }}</option>
                    }
                  </select>
                </div>
              </div>

              <div class="space-y-1.5">
                <label class="text-xs font-semibold text-slate-400 block">Programming Languages</label>
                <div class="flex flex-wrap gap-2">
                  @for (lang of languageOptions; track lang) {
                    <button
                      type="button"
                      (click)="toggleLanguage(lang)"
                      [class]="'px-3.5 py-1.5 rounded-xl border text-xs font-semibold transition-all ' +
                        ((profile.programmingLanguages || []).includes(lang)
                          ? 'border-neon-violet bg-neon-violet/15 text-neon-violet'
                          : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-slate-400')"
                    >
                      {{ lang }}
                    </button>
                  }
                </div>
              </div>

              <div class="space-y-1.5">
                <label class="text-xs font-semibold text-slate-400 block">Preferred Learning Style</label>
                <div class="grid grid-cols-2 sm:grid-cols-5 gap-2">
                  @for (style of learningStyleOptions; track style) {
                    <button
                      type="button"
                      (click)="profile.preferredLearningStyle = style"
                      [class]="'py-2 px-3 rounded-xl border text-xs font-semibold transition-all ' +
                        (profile.preferredLearningStyle === style
                          ? 'border-neon-cyan bg-neon-cyan/15 text-neon-cyan'
                          : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-slate-400')"
                    >
                      {{ style }}
                    </button>
                  }
                </div>
              </div>
            </div>
          }

          <!-- STEP 4: LEARNING AVAILABILITY -->
          @if (step === 4) {
            <div class="space-y-5">
              <h2 class="text-xl font-bold flex items-center gap-2">
                <app-icon name="clock" className="text-orange-400 w-5 h-5"></app-icon>
                Learning Availability &amp; Schedule
              </h2>

              <div class="space-y-2">
                <label class="text-xs font-semibold text-slate-400 block">How much time can you dedicate daily?</label>
                <div class="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
                  @for (time of dailyAvailabilityOptions; track time) {
                    <button
                      type="button"
                      (click)="profile.dailyAvailability = time"
                      [class]="'p-3 rounded-xl border text-xs font-semibold transition-all ' +
                        (profile.dailyAvailability === time
                          ? 'border-neon-cyan bg-neon-cyan/15 text-neon-cyan'
                          : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-slate-400')"
                    >
                      {{ time }}
                    </button>
                  }
                </div>
              </div>

              <div class="space-y-2">
                <label class="text-xs font-semibold text-slate-400 block">Preferred Learning Schedule</label>
                <div class="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
                  @for (sched of scheduleOptions; track sched) {
                    <button
                      type="button"
                      (click)="profile.preferredSchedule = sched"
                      [class]="'p-3 rounded-xl border text-xs font-semibold transition-all ' +
                        (profile.preferredSchedule === sched
                          ? 'border-neon-violet bg-neon-violet/15 text-neon-violet'
                          : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-slate-400')"
                    >
                      {{ sched }}
                    </button>
                  }
                </div>
              </div>
            </div>
          }

          <!-- STEP 5: CONFIRM INTERESTS & GENERATE PLAN -->
          @if (step === 5) {
            <div class="space-y-4">
              <h2 class="text-xl font-bold flex items-center gap-2">
                <app-icon name="sparkles" className="text-neon-cyan w-5 h-5"></app-icon>
                Confirm Interests &amp; Launch Your Plan
              </h2>
              <p class="text-xs text-slate-400">
                Review or update your AI interests before generating your personalized 6-phase learning roadmap.
              </p>

              <app-searchable-multi-select
                label="Your Selected AI Learning Interests"
                [required]="true"
                [options]="interestService.categories()"
                [(selectedIds)]="selectedInterestIds"
              ></app-searchable-multi-select>

              <div class="p-4 rounded-2xl bg-slate-100/70 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark grid grid-cols-2 gap-3 text-xs">
                <div>
                  <span class="text-slate-400 block">Level</span>
                  <span class="font-bold text-neon-cyan">{{ profile.currentLevel }}</span>
                </div>
                <div>
                  <span class="text-slate-400 block">Daily Commitment</span>
                  <span class="font-bold text-neon-violet">{{ profile.dailyAvailability }} ({{ profile.preferredSchedule }})</span>
                </div>
                <div class="col-span-2">
                  <span class="text-slate-400 block">Objectives</span>
                  <span class="font-semibold">{{ profile.learningObjectives.join(', ') }}</span>
                </div>
              </div>
            </div>
          }
        </div>

        <!-- Action Buttons -->
        <div class="flex items-center justify-between mt-8 border-t border-borderBg-light dark:border-borderBg-dark pt-5">
          <button
            type="button"
            (click)="step = step > 1 ? step - 1 : 1; errorMsg = ''"
            [disabled]="step === 1 || loading"
            class="px-5 py-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-30 disabled:pointer-events-none transition-colors"
          >
            Back
          </button>

          <button
            type="button"
            (click)="handleNext()"
            [disabled]="loading"
            class="flex items-center space-x-2 px-6 py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white shadow-neon-cyan hover:opacity-95 disabled:opacity-50 transition-all text-xs font-semibold"
          >
            <span>{{ loading ? 'Generating Learning Plan...' : step === 5 ? 'Generate Personalized Plan' : 'Continue' }}</span>
            @if (!loading) {
              <app-icon name="chevron-right" className="w-4 h-4"></app-icon>
            }
          </button>
        </div>
      </app-glass-card>
    </div>
  `
})
export class OnboardingComponent implements OnInit {
  authService = inject(AuthService);
  learningService = inject(LearningService);
  interestService = inject(InterestService);

  step: number = 1;
  loading: boolean = false;
  errorMsg: string = '';

  readonly stepTitles = [
    'Learning Experience',
    'Learning Objectives',
    'Technical Background',
    'Learning Availability',
    'Interests & Plan Generation'
  ];

  readonly experienceLevels = [
    { value: 'Absolute Beginner', desc: 'I have no AI knowledge.' },
    { value: 'Beginner', desc: 'I understand basic AI concepts.' },
    { value: 'Intermediate', desc: 'I have worked with AI tools or APIs.' },
    { value: 'Advanced', desc: 'I have practical AI development experience.' }
  ];

  readonly learningObjectiveOptions = [
    'Understand AI from scratch',
    'Learn Generative AI',
    'Become an AI Engineer',
    'Build AI-powered applications',
    'Learn LLM development',
    'Build AI agents',
    'Learn RAG and knowledge-based AI systems',
    'Use AI in existing software development',
    'Prepare for AI-related interviews',
    'Explore AI tools and automation'
  ];

  readonly programmingExpOptions = ['None', 'Basic', 'Intermediate', 'Advanced'];
  readonly languageOptions = ['Java', 'Python', 'JavaScript', 'TypeScript', 'Other'];
  readonly devExpOptions = ['None', 'Less than 1 year', '1–3 years', '3+ years'];
  readonly learningStyleOptions = ['Theory', 'Hands-on', 'Video', 'Documentation', 'Mixed'];
  readonly dailyAvailabilityOptions = ['15 minutes', '30 minutes', '1 hour', '2 hours', 'More than 2 hours'];
  readonly scheduleOptions = ['Daily', 'Weekdays', 'Weekends', 'Flexible'];

  profile: LearningProfile = {
    currentLevel: 'Absolute Beginner',
    learningObjectives: ['Understand AI from scratch'],
    programmingExperience: 'None',
    programmingLanguages: [],
    developmentExperience: 'None',
    preferredLearningStyle: 'Mixed',
    dailyAvailability: '30 minutes',
    preferredSchedule: 'Daily'
  };

  selectedInterestIds: number[] = [];

  async ngOnInit(): Promise<void> {
    await this.interestService.loadActiveInterests();
    const userInterests = this.authService.user()?.interests || [];
    if (userInterests.length > 0) {
      this.selectedInterestIds = userInterests.map(i => i.id);
    } else {
      const defaults = this.interestService.categories().slice(0, 2).map(i => i.id);
      this.selectedInterestIds = defaults;
    }
  }

  toggleObjective(obj: string): void {
    const exists = this.profile.learningObjectives.includes(obj);
    if (exists) {
      if (this.profile.learningObjectives.length > 1) {
        this.profile.learningObjectives = this.profile.learningObjectives.filter(o => o !== obj);
      }
    } else {
      this.profile.learningObjectives = [...this.profile.learningObjectives, obj];
    }
  }

  toggleLanguage(lang: string): void {
    const current = this.profile.programmingLanguages || [];
    this.profile.programmingLanguages = current.includes(lang)
      ? current.filter(l => l !== lang)
      : [...current, lang];
  }

  handleNext(): void {
    this.errorMsg = '';
    if (this.step === 2 && this.profile.learningObjectives.length === 0) {
      this.errorMsg = 'Please select at least one learning objective.';
      return;
    }
    if (this.step < 5) {
      this.step++;
      return;
    }
    if (this.selectedInterestIds.length === 0) {
      this.errorMsg = 'Please select at least one AI learning interest.';
      return;
    }
    void this.handleSubmit();
  }

  async handleSubmit(): Promise<void> {
    this.loading = true;
    this.errorMsg = '';
    try {
      await this.authService.saveLearningProfile({
        ...this.profile,
        interestIds: this.selectedInterestIds
      });

      const selectedInterestNames = this.interestService.categories()
        .filter(c => this.selectedInterestIds.includes(c.id))
        .map(c => c.name);

      await Promise.all([
        this.learningService.generatePersonalizedPlan(this.profile, selectedInterestNames),
        this.learningService.generateRoadmap({
          skillLevel: this.profile.currentLevel,
          background: this.profile.programmingExperience || 'None',
          goal: this.profile.learningObjectives[0] || 'Understand AI from scratch',
          hoursPerDay: this.authService.user()?.hoursPerDay || 1,
          learningStyle: this.profile.preferredLearningStyle || 'Mixed'
        })
      ]);
    } catch (e) {
      console.error(e);
      this.errorMsg = 'Failed to generate learning plan. Please try again.';
    } finally {
      this.loading = false;
    }
  }
}
