import { Component, OnInit, inject, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { LearningService } from '../../services/learning.service';
import { DailyTaskService } from '../../services/daily-task.service';
import { AssessmentService } from '../../services/assessment.service';
import { CompanionService } from '../../services/companion.service';

@Component({
  selector: 'app-progress-page',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="space-y-6 animate-in fade-in duration-500">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <span class="text-xs font-semibold uppercase tracking-widest text-neon-emerald">Analytics &amp; Learning Insights</span>
          <h1 class="text-2xl sm:text-3xl font-display font-bold mt-1">My Progress &amp; Insights</h1>
          <p class="text-sm text-slate-600 dark:text-slate-400 mt-1">
            Track module mastery, assessment improvement delta, spaced-repetition retention, misconceptions, and interview readiness.
          </p>
        </div>
        <button
          (click)="navigate.emit('daily-learning')"
          class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold self-start"
        >
          Continue Daily Learning
        </button>
      </div>

      <!-- Companion Outcome Insights -->
      @if (companionService.insights(); as ins) {
        <div class="glass-panel p-5 rounded-2xl border border-neon-cyan/30 bg-neon-cyan/5 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h2 class="text-sm font-bold text-neon-cyan">AI Learning Companion Outcomes &amp; Knowledge Coverage</h2>
            <button type="button" (click)="navigate.emit('mentor')" class="text-xs text-neon-cyan hover:underline font-semibold">
              Open Interactive Knowledge Map &amp; Mentor ->
            </button>
          </div>
          <div class="grid grid-cols-2 md:grid-cols-5 gap-3 text-xs">
            <div class="p-3 rounded-xl bg-white/75 dark:bg-slate-900/75">
              <span class="text-slate-500 block">Knowledge Coverage</span>
              <strong class="text-lg text-neon-cyan">{{ companionService.knowledgeDashboard()?.overallCoveragePercentage ?? 0 }}%</strong>
            </div>
            <div class="p-3 rounded-xl bg-white/75 dark:bg-slate-900/75">
              <span class="text-slate-500 block">Improvement Delta</span>
              <strong class="text-lg text-neon-emerald">{{ ins.knowledgeImprovementDelta >= 0 ? '+' : '' }}{{ ins.knowledgeImprovementDelta }}%</strong>
            </div>
            <div class="p-3 rounded-xl bg-white/75 dark:bg-slate-900/75">
              <span class="text-slate-500 block">Misconceptions Resolved</span>
              <strong class="text-lg">{{ ins.resolvedMisconceptionsCount }} / {{ ins.resolvedMisconceptionsCount + ins.activeMisconceptionsCount }}</strong>
            </div>
            <div class="p-3 rounded-xl bg-white/75 dark:bg-slate-900/75">
              <span class="text-slate-500 block">Spaced Repetition Mastered</span>
              <strong class="text-lg text-neon-violet">{{ ins.revisionMasteredCards }} cards</strong>
            </div>
            <div class="p-3 rounded-xl bg-white/75 dark:bg-slate-900/75">
              <span class="text-slate-500 block">Interview Readiness Best</span>
              <strong class="text-lg text-neon-cyan">{{ ins.interviewReadinessBest }}%</strong>
            </div>
          </div>
        </div>
      }

      <!-- High-Level Metrics -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
          <div class="text-xs text-slate-500">Module Completion</div>
          <div class="text-3xl font-bold text-neon-cyan mt-1">{{ overallModulePct() }}%</div>
          <div class="text-xs text-slate-500 mt-1">
            {{ completedModuleCount() }}/{{ availableModuleCount() }} modules completed
          </div>
        </div>

        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
          <div class="text-xs text-slate-500">Daily Tasks Completed</div>
          <div class="text-3xl font-bold text-neon-emerald mt-1">
            {{ dailyTaskService.summary()?.totalCompletedTasks ?? 0 }}
          </div>
          <div class="text-xs text-slate-500 mt-1">
            Streak: {{ dailyTaskService.summary()?.currentStreak ?? 0 }} day(s)
          </div>
        </div>

        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
          <div class="text-xs text-slate-500">Assessments Taken</div>
          <div class="text-3xl font-bold text-neon-violet mt-1">
            {{ assessmentService.history().length }}
          </div>
          <div class="text-xs text-slate-500 mt-1">
            Avg Score: {{ averageAssessmentScore() }}%
          </div>
        </div>

        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
          <div class="text-xs text-slate-500">Weekly Study Time</div>
          <div class="text-3xl font-bold mt-1">
            {{ dailyTaskService.summary()?.weeklyMinutesStudied ?? 0 }}m
          </div>
          <div class="text-xs text-slate-500 mt-1">Past 7 days logged</div>
        </div>
      </div>

      <!-- Assessment Performance Chart -->
      <div class="glass-panel p-6 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <h2 class="text-base font-bold">Assessment Score Progression</h2>
        @if (assessmentService.history().length > 0) {
          <div class="space-y-3">
            @for (att of assessmentService.history().slice(0, 8); track att.id) {
              <div class="space-y-1">
                <div class="flex items-center justify-between text-xs">
                  <span class="font-medium">{{ att.assessment.title }}</span>
                  <span class="font-bold">{{ att.score }}% ({{ att.band }})</span>
                </div>
                <div class="h-2.5 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
                  <div
                    [class]="'h-full ' + (att.score >= 85 ? 'bg-neon-emerald' : (att.score >= 70 ? 'bg-neon-cyan' : 'bg-amber-500'))"
                    [style.width.%]="att.score"
                  ></div>
                </div>
              </div>
            }
          </div>
        } @else {
          <p class="text-xs text-slate-500">No assessments taken yet. Complete a module and test your understanding in Assessments.</p>
        }
      </div>

      <!-- Module Breakdown -->
      <div class="glass-panel p-6 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <h2 class="text-base font-bold">Curriculum Progress by Module</h2>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
          @for (mod of learningService.curriculumModules(); track mod.id) {
            <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-2 text-xs">
              <div class="flex items-center justify-between gap-2">
                <span class="font-bold">{{ mod.title }}</span>
                <span class="text-slate-500">{{ modulePct(mod.id) }}%</span>
              </div>
              <div class="h-1.5 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
                <div class="h-full bg-gradient-to-r from-neon-cyan to-neon-violet" [style.width.%]="modulePct(mod.id)"></div>
              </div>
            </div>
          }
        </div>
      </div>
    </div>
  `
})
export class ProgressPageComponent implements OnInit {
  @Output() navigate = new EventEmitter<string>();

  learningService = inject(LearningService);
  dailyTaskService = inject(DailyTaskService);
  assessmentService = inject(AssessmentService);
  companionService = inject(CompanionService);

  ngOnInit(): void {
    this.dailyTaskService.loadAll();
    this.assessmentService.loadCatalogAndHistory();
    this.companionService.loadInsights();
    this.companionService.loadKnowledgeDashboard();
  }

  availableModuleCount(): number {
    return this.learningService.curriculumModules().filter(m => m.accessType !== 'COMING_SOON').length;
  }

  completedModuleCount(): number {
    return this.learningService.moduleProgress().filter(p => p.status === 'COMPLETED').length;
  }

  overallModulePct(): number {
    const total = this.availableModuleCount();
    if (!total) return 0;
    const sum = this.learningService.moduleProgress().reduce((acc, p) => acc + p.progressPercentage, 0);
    return Math.min(100, Math.round(sum / total));
  }

  modulePct(moduleId: number): number {
    return this.learningService.moduleProgress().find(p => p.module?.id === moduleId)?.progressPercentage ?? 0;
  }

  averageAssessmentScore(): number {
    const h = this.assessmentService.history();
    if (!h.length) return 0;
    return Math.round(h.reduce((acc, item) => acc + item.score, 0) / h.length);
  }
}
