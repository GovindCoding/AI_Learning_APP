import { Component, OnInit, inject, signal, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AssessmentService } from '../../services/assessment.service';
import { MentorService } from '../../services/mentor.service';
import { AuthService } from '../../services/auth.service';
import { Assessment, AssessmentQuestionItem } from '../../types';
import { IconComponent } from '../../components/icon/icon.component';

@Component({
  selector: 'app-assessments',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent],
  template: `
    <div class="space-y-6 animate-in fade-in duration-500">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <span class="text-xs font-semibold uppercase tracking-widest text-neon-violet">Adaptive Evaluation</span>
          <h1 class="text-2xl sm:text-3xl font-display font-bold mt-1">Knowledge Assessments</h1>
          <p class="text-sm text-slate-600 dark:text-slate-400 mt-1">
            Validate real comprehension across concepts, practical exercises, and scenarios to adapt your roadmap.
          </p>
        </div>

        @if (viewMode() !== 'catalog') {
          <button
            (click)="returnToCatalog()"
            class="px-4 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold hover:bg-slate-100 dark:hover:bg-slate-800 self-start"
          >
            Back to All Assessments
          </button>
        }
      </div>

      <!-- CATALOG VIEW -->
      @if (viewMode() === 'catalog') {
        <!-- Active Adaptive Recommendations -->
        @if (activeRecommendations().length > 0) {
          <div class="glass-panel p-5 rounded-2xl border border-amber-500/30 bg-amber-500/5 space-y-3">
            <div class="flex items-center gap-2 text-sm font-bold text-amber-500">
              <app-icon name="sparkles" className="w-4 h-4"></app-icon>
              <span>Adaptive Roadmap Recommendations</span>
            </div>
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
              @for (rec of activeRecommendations(); track rec.id) {
                <div class="p-3.5 rounded-xl bg-white/80 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark space-y-1.5">
                  <div class="flex items-center justify-between text-xs">
                    <span class="font-bold">{{ rec.topic }}</span>
                    <span class="px-2 py-0.5 rounded-full bg-neon-cyan/15 text-neon-cyan text-[10px] font-semibold">
                      {{ rec.recommendationType.replace('_', ' ') }}
                    </span>
                  </div>
                  <p class="text-xs text-slate-600 dark:text-slate-400">{{ rec.reason }}</p>
                  @if (rec.suggestedAction) {
                    <p class="text-xs text-neon-cyan font-medium">{{ rec.suggestedAction }}</p>
                  }
                </div>
              }
            </div>
          </div>
        }

        <!-- Available Assessments -->
        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          @for (item of assessmentService.assessments(); track item.id) {
            <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark flex flex-col justify-between gap-4">
              <div class="space-y-2">
                <div class="flex items-center justify-between text-[11px]">
                  <span class="px-2.5 py-0.5 rounded-full bg-neon-violet/15 text-neon-violet font-semibold">
                    Phase {{ item.module.phaseNumber }}
                  </span>
                  <span class="text-slate-500">Pass: {{ item.passingPercentage }}% · {{ item.timeLimitMinutes }}m</span>
                </div>
                <h3 class="text-base font-bold">{{ item.title }}</h3>
                <p class="text-xs text-slate-600 dark:text-slate-400">{{ item.description }}</p>
              </div>

              <div class="space-y-2">
                <button
                  (click)="beginAssessment(item)"
                  class="w-full py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold hover:opacity-90"
                >
                  Start Assessment
                </button>

                @if (authService.isAdmin()) {
                  <button
                    (click)="generateAdminQuestions(item)"
                    class="w-full py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-[11px] font-medium hover:bg-slate-100 dark:hover:bg-slate-800"
                  >
                    Admin: Generate AI Draft Questions
                  </button>
                }
              </div>
            </div>
          }
        </div>

        @if (adminGenMessage()) {
          <div class="p-3.5 rounded-xl border border-neon-cyan/30 bg-neon-cyan/10 text-xs">
            {{ adminGenMessage() }}
          </div>
        }

        <!-- Attempt History -->
        @if (assessmentService.history().length > 0) {
          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
            <h2 class="text-base font-bold">Previous Assessment Attempts</h2>
            <div class="overflow-x-auto">
              <table class="w-full text-left text-xs">
                <thead>
                  <tr class="border-b border-borderBg-light dark:border-borderBg-dark text-slate-500">
                    <th class="py-2 pr-4">Assessment</th>
                    <th class="py-2 pr-4">Score</th>
                    <th class="py-2 pr-4">Band</th>
                    <th class="py-2 pr-4">Status</th>
                    <th class="py-2">Action</th>
                  </tr>
                </thead>
                <tbody>
                  @for (attempt of assessmentService.history(); track attempt.id) {
                    <tr class="border-b border-borderBg-light/50 dark:border-borderBg-dark/50">
                      <td class="py-2.5 pr-4 font-medium">{{ attempt.assessment.title }}</td>
                      <td class="py-2.5 pr-4 font-bold">{{ attempt.score }}%</td>
                      <td class="py-2.5 pr-4">{{ attempt.band }}</td>
                      <td class="py-2.5 pr-4">
                        <span [class]="'px-2 py-0.5 rounded-full text-[10px] font-semibold ' + (attempt.status === 'PASSED' ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-amber-500/20 text-amber-400')">
                          {{ attempt.status }}
                        </span>
                      </td>
                      <td class="py-2.5">
                        <button
                          (click)="viewPastAttempt(attempt.id)"
                          class="text-neon-cyan hover:underline font-medium"
                        >
                          View Breakdown
                        </button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        }
      }

      <!-- QUIZ RUNNER VIEW -->
      @if (viewMode() === 'taking' && assessmentService.activeAssessment(); as active) {
        <div class="glass-panel p-6 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-6">
          <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 border-b border-borderBg-light dark:border-borderBg-dark pb-4">
            <div>
              <h2 class="text-xl font-bold">{{ active.title }}</h2>
              <p class="text-xs text-slate-500">
                {{ assessmentService.activeQuestions().length }} Questions · Pass Mark {{ active.passingPercentage }}%
              </p>
            </div>
            <div class="px-3 py-1.5 rounded-xl bg-slate-100 dark:bg-slate-800 text-xs font-mono">
              Elapsed: {{ elapsedSeconds() }}s
            </div>
          </div>

          <div class="space-y-6">
            @for (q of assessmentService.activeQuestions(); track q.id; let idx = $index) {
              <div class="p-4 rounded-2xl bg-slate-50 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark space-y-3">
                <div class="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                  <span class="font-semibold text-neon-cyan">Question {{ idx + 1 }} · {{ q.topic }}</span>
                  <span class="px-2 py-0.5 rounded-full bg-slate-200 dark:bg-slate-800 text-slate-600 dark:text-slate-300">
                    {{ q.questionType.replace('_', ' ') }}
                  </span>
                </div>
                <p class="text-sm font-medium leading-relaxed">{{ q.question }}</p>

                @if (q.questionType === 'MCQ_SINGLE' || q.questionType === 'SCENARIO' || q.questionType === 'TRUE_FALSE') {
                  <div class="space-y-2">
                    @for (opt of q.options; track opt) {
                      <label class="flex items-center gap-2.5 p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark cursor-pointer hover:border-neon-cyan/40 text-xs">
                        <input
                          type="radio"
                          [name]="'q_' + q.id"
                          [value]="opt"
                          [checked]="answers()[q.id] === opt"
                          (change)="setSingleAnswer(q.id, opt)"
                        />
                        <span>{{ opt }}</span>
                      </label>
                    }
                  </div>
                }

                @if (q.questionType === 'MCQ_MULTI') {
                  <div class="space-y-2">
                    @for (opt of q.options; track opt) {
                      <label class="flex items-center gap-2.5 p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark cursor-pointer hover:border-neon-cyan/40 text-xs">
                        <input
                          type="checkbox"
                          [checked]="isMultiSelected(q.id, opt)"
                          (change)="toggleMultiAnswer(q.id, opt)"
                        />
                        <span>{{ opt }}</span>
                      </label>
                    }
                  </div>
                }

                @if (q.questionType === 'FILL_BLANK') {
                  <input
                    type="text"
                    [ngModel]="answers()[q.id] || ''"
                    (ngModelChange)="setSingleAnswer(q.id, $event)"
                    placeholder="Type the exact terminology..."
                    class="w-full rounded-xl bg-white dark:bg-slate-800 border border-borderBg-light dark:border-borderBg-dark px-3.5 py-2 text-xs"
                  />
                }

                @if (q.questionType === 'SHORT_ANSWER' || q.questionType === 'PRACTICAL') {
                  <textarea
                    rows="3"
                    [ngModel]="answers()[q.id] || ''"
                    (ngModelChange)="setSingleAnswer(q.id, $event)"
                    placeholder="Write your explanation or practical snippet..."
                    class="w-full rounded-xl bg-white dark:bg-slate-800 border border-borderBg-light dark:border-borderBg-dark px-3.5 py-2 text-xs font-sans"
                  ></textarea>
                }
              </div>
            }
          </div>

          <div class="flex justify-end gap-3">
            <button
              (click)="submitCurrentAssessment()"
              [disabled]="assessmentService.loading()"
              class="px-6 py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-sm font-semibold shadow-neon-cyan disabled:opacity-50"
            >
              {{ assessmentService.loading() ? 'Grading...' : 'Submit Assessment' }}
            </button>
          </div>
        </div>
      }

      <!-- RESULT VIEW -->
      @if (viewMode() === 'result' && assessmentService.latestResult(); as res) {
        <div class="space-y-6">
          <div class="glass-panel p-6 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
            <div class="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
              <div>
                <span [class]="'px-3 py-1 rounded-full text-xs font-bold ' + (res.status === 'PASSED' ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-amber-500/20 text-amber-400')">
                  {{ res.status }} · Band: {{ res.band }}
                </span>
                <h2 class="text-2xl font-bold mt-2">{{ res.assessmentTitle }}</h2>
                <p class="text-sm text-slate-600 dark:text-slate-300 mt-1">{{ res.recommendationSummary }}</p>
              </div>
              <div class="text-left md:text-right">
                <div class="text-4xl font-display font-bold text-neon-cyan">{{ res.score }}%</div>
                <div class="text-xs text-slate-500">
                  {{ res.correctAnswers }}/{{ res.totalQuestions }} correct · {{ res.timeTakenSeconds }}s
                </div>
              </div>
            </div>

            <!-- Topic-Wise Performance Breakdown Chart -->
            <div class="pt-4 border-t border-borderBg-light dark:border-borderBg-dark space-y-3">
              <h3 class="text-sm font-bold">Topic-Wise Performance</h3>
              <div class="space-y-2.5">
                @for (topic of res.topicBreakdown; track topic.topic) {
                  <div class="space-y-1">
                    <div class="flex items-center justify-between text-xs">
                      <span class="font-medium">{{ topic.topic }}</span>
                      <span>{{ topic.score }}% · <strong>{{ topic.status }}</strong></span>
                    </div>
                    <div class="h-2.5 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
                      <div
                        [class]="'h-full transition-all duration-500 ' + (topic.status === 'Strong' ? 'bg-neon-emerald' : (topic.status === 'Good' ? 'bg-neon-cyan' : 'bg-amber-500'))"
                        [style.width.%]="topic.score"
                      ></div>
                    </div>
                  </div>
                }
              </div>
            </div>

            <div class="flex flex-wrap gap-3 pt-2">
              <button
                (click)="retryFromResult(res.assessmentId)"
                class="px-4 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                Retry Assessment
              </button>
              <button
                (click)="askMentorAboutWeakTopics(res.moduleId, res.weakTopics)"
                class="px-4 py-2 rounded-xl bg-neon-violet text-white text-xs font-semibold hover:opacity-90"
              >
                Ask AI Mentor to Explain Weak Topics
              </button>
              <button
                (click)="navigate.emit('daily-learning')"
                class="px-4 py-2 rounded-xl bg-neon-cyan/15 border border-neon-cyan/40 text-neon-cyan text-xs font-semibold"
              >
                View Adapted Daily Revision Tasks
              </button>
            </div>
          </div>

          <!-- Explanations -->
          <div class="glass-panel p-6 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
            <h3 class="text-base font-bold">Question Review & Explanations</h3>
            @for (rev of res.questionReviews; track rev.questionId; let idx = $index) {
              <div class="p-4 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-1.5 text-xs">
                <div class="flex items-center justify-between">
                  <span class="font-bold">Q{{ idx + 1 }} ({{ rev.topic }})</span>
                  <span [class]="rev.isCorrect ? 'text-neon-emerald font-bold' : 'text-rose-400 font-bold'">
                    {{ rev.isCorrect ? 'Correct' : 'Needs Review' }} ({{ rev.obtainedMarks }}/{{ rev.maxMarks }})
                  </span>
                </div>
                <p class="text-sm font-medium">{{ rev.question }}</p>
                <p class="text-slate-500">Your Answer: <span class="text-slate-800 dark:text-slate-200">{{ rev.submittedAnswer || '(Blank)' }}</span></p>
                <p class="text-slate-500">Reference Answer: <span class="text-neon-emerald">{{ rev.correctAnswer }}</span></p>
                @if (rev.feedback) {
                  <p class="text-slate-600 dark:text-slate-300 pt-1">{{ rev.feedback }}</p>
                }
              </div>
            }
          </div>
        </div>
      }
    </div>
  `
})
export class AssessmentsComponent implements OnInit {
  @Output() navigate = new EventEmitter<string>();

  assessmentService = inject(AssessmentService);
  authService = inject(AuthService);
  private mentorService = inject(MentorService);

  viewMode = signal<'catalog' | 'taking' | 'result'>('catalog');
  answers = signal<Record<number, string>>({});
  elapsedSeconds = signal<number>(0);
  adminGenMessage = signal<string>('');
  private timerHandle: any = null;

  async ngOnInit(): Promise<void> {
    await this.assessmentService.loadCatalogAndHistory();
    const targetModId = this.assessmentService.pendingAssessmentModuleId();
    if (targetModId) {
      this.assessmentService.pendingAssessmentModuleId.set(null);
      const match = this.assessmentService.assessments().find(a => a.module?.id === targetModId);
      if (match) {
        await this.beginAssessment(match);
      }
    }
  }

  activeRecommendations() {
    return this.assessmentService.recommendations().filter(r => r.status === 'ACTIVE');
  }

  async beginAssessment(item: Assessment): Promise<void> {
    this.answers.set({});
    this.elapsedSeconds.set(0);
    await this.assessmentService.startAssessment(item.id);
    this.viewMode.set('taking');
    this.stopTimer();
    this.timerHandle = setInterval(() => this.elapsedSeconds.update(v => v + 1), 1000);
  }

  setSingleAnswer(questionId: number, value: string): void {
    this.answers.update(curr => ({ ...curr, [questionId]: value }));
  }

  isMultiSelected(questionId: number, opt: string): boolean {
    const raw = this.answers()[questionId] || '';
    return raw.split('|').map(s => s.trim()).includes(opt);
  }

  toggleMultiAnswer(questionId: number, opt: string): void {
    const raw = this.answers()[questionId] || '';
    const items = raw ? raw.split('|').map(s => s.trim()).filter(Boolean) : [];
    const next = items.includes(opt) ? items.filter(i => i !== opt) : [...items, opt];
    this.answers.update(curr => ({ ...curr, [questionId]: next.join('|') }));
  }

  async submitCurrentAssessment(): Promise<void> {
    const active = this.assessmentService.activeAssessment();
    if (!active) return;
    this.stopTimer();
    const res = await this.assessmentService.submitAssessment(active.id, this.answers(), this.elapsedSeconds());
    if (res) {
      this.viewMode.set('result');
    }
  }

  async viewPastAttempt(attemptId: number): Promise<void> {
    await this.assessmentService.loadAttemptResult(attemptId);
    if (this.assessmentService.latestResult()) {
      this.viewMode.set('result');
    }
  }

  async retryFromResult(assessmentId: number): Promise<void> {
    const item = this.assessmentService.assessments().find(a => a.id === assessmentId);
    if (item) {
      await this.beginAssessment(item);
    }
  }

  async generateAdminQuestions(item: Assessment): Promise<void> {
    const res = await this.assessmentService.generateAiQuestions(item.id, item.module.title, 3);
    this.adminGenMessage.set(res.message);
  }

  askMentorAboutWeakTopics(moduleId: number, weakTopics: string[]): void {
    const focus = weakTopics.length > 0 ? weakTopics.join(', ') : 'this module assessment';
    this.mentorService.pendingContext.set({
      moduleId,
      lessonTopic: focus,
      prefillPrompt: `I need help strengthening these weak assessment topics: ${focus}. Please explain my likely mistakes simply and give practical examples.`
    });
    this.navigate.emit('mentor');
  }

  returnToCatalog(): void {
    this.stopTimer();
    this.viewMode.set('catalog');
  }

  private stopTimer(): void {
    if (this.timerHandle) {
      clearInterval(this.timerHandle);
      this.timerHandle = null;
    }
  }
}
