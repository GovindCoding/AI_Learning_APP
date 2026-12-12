import { Component, OnInit, inject, signal, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DailyTaskService } from '../../services/daily-task.service';
import { MentorService } from '../../services/mentor.service';
import { AssessmentService } from '../../services/assessment.service';
import { AuthService } from '../../services/auth.service';
import { DailyLearningTask } from '../../types';
import { IconComponent } from '../../components/icon/icon.component';

@Component({
  selector: 'app-daily-learning',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent],
  template: `
    <div class="space-y-6 animate-in fade-in duration-500">
      <!-- Header & Availability Control -->
      <div class="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
        <div>
          <span class="text-xs font-semibold uppercase tracking-widest text-neon-cyan">Smart Daily Scheduler</span>
          <h1 class="text-2xl sm:text-3xl font-display font-bold mt-1">Daily Learning Tasks</h1>
          <p class="text-sm text-slate-600 dark:text-slate-400 mt-1">
            Structured bite-sized lessons paced to your daily time budget and prerequisites.
          </p>
        </div>

        <div class="flex flex-wrap items-center gap-2.5">
          <select
            [(ngModel)]="selectedAvailability"
            class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs font-medium"
            aria-label="Daily learning availability"
          >
            <option value="15 minutes">15 minutes / day</option>
            <option value="30 minutes">30 minutes / day</option>
            <option value="1 hour">1 hour / day</option>
            <option value="2 hours">2 hours / day</option>
            <option value="More than 2 hours">More than 2 hours / day</option>
          </select>

          <select
            [(ngModel)]="selectedSchedule"
            class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs font-medium"
            aria-label="Preferred learning schedule"
          >
            <option value="Daily">Daily</option>
            <option value="Weekdays">Weekdays</option>
            <option value="Weekends">Weekends</option>
            <option value="Flexible">Flexible</option>
          </select>

          <button
            (click)="regenerateSchedule()"
            [disabled]="dailyTaskService.loading()"
            class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold shadow-neon-cyan hover:opacity-90 disabled:opacity-50"
          >
            {{ dailyTaskService.loading() ? 'Updating...' : 'Update Schedule' }}
          </button>
        </div>
      </div>

      <!-- Summary Cards -->
      @if (dailyTaskService.summary(); as sum) {
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between text-xs text-slate-500">
              <span>Today's Goal</span>
              <app-icon name="target" className="w-4 h-4 text-neon-cyan"></app-icon>
            </div>
            <div class="text-2xl font-bold mt-2">{{ sum.todayGoalLabel }}</div>
            <div class="text-xs text-slate-500 mt-1">
              {{ sum.completedTodayTasks }}/{{ sum.totalTodayTasks }} tasks completed
            </div>
            <div class="mt-3 h-2 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
              <div
                class="h-full bg-gradient-to-r from-neon-cyan to-neon-violet transition-all duration-500"
                [style.width.%]="sum.dailyCompletionPercentage"
              ></div>
            </div>
          </div>

          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between text-xs text-slate-500">
              <span>Remaining Today</span>
              <app-icon name="clock" className="w-4 h-4 text-amber-400"></app-icon>
            </div>
            <div class="text-2xl font-bold mt-2">{{ sum.estimatedRemainingMinutesToday }} min</div>
            <div class="text-xs text-slate-500 mt-1">{{ sum.remainingTodayTasks }} task(s) left</div>
          </div>

          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between text-xs text-slate-500">
              <span>Learning Streak</span>
              <app-icon name="zap" className="w-4 h-4 text-neon-emerald"></app-icon>
            </div>
            <div class="text-2xl font-bold mt-2">{{ sum.currentStreak }} day{{ sum.currentStreak === 1 ? '' : 's' }}</div>
            <div class="text-xs text-slate-500 mt-1">
              Weekly: {{ sum.weeklyCompletedTasks }} tasks ({{ sum.weeklyMinutesStudied }}m)
            </div>
          </div>

          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark">
            <div class="flex items-center justify-between text-xs text-slate-500">
              <span>Overall Tasks</span>
              <app-icon name="check-circle" className="w-4 h-4 text-neon-violet"></app-icon>
            </div>
            <div class="text-2xl font-bold mt-2">{{ sum.totalCompletedTasks }} Done</div>
            <div class="text-xs text-slate-500 mt-1">{{ sum.totalPendingTasks }} upcoming/active</div>
          </div>
        </div>

        @if (sum.overdueTaskCount > 0) {
          <div class="p-4 rounded-2xl border border-amber-500/30 bg-amber-500/10 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
            <div class="text-sm text-amber-800 dark:text-amber-200">
              You have <strong>{{ sum.overdueTaskCount }}</strong> unfinished task(s) from earlier dates. Reschedule them cleanly into your upcoming days.
            </div>
            <button
              (click)="dailyTaskService.rescheduleOverdue()"
              class="px-3.5 py-2 rounded-xl bg-amber-500 text-slate-950 text-xs font-semibold hover:bg-amber-400 self-start"
            >
              Reschedule Unfinished
            </button>
          </div>
        }
      }

      <!-- Tabs -->
      <div class="flex items-center gap-2 border-b border-borderBg-light dark:border-borderBg-dark pb-2">
        <button
          (click)="activeTab.set('today')"
          [class]="'px-4 py-2 rounded-xl text-xs font-semibold transition-all ' + (activeTab() === 'today' ? 'bg-neon-cyan/15 text-neon-cyan border border-neon-cyan/30' : 'text-slate-500 hover:text-slate-900 dark:hover:text-white')"
        >
          Today ({{ dailyTaskService.todayTasks().length }})
        </button>
        <button
          (click)="activeTab.set('upcoming')"
          [class]="'px-4 py-2 rounded-xl text-xs font-semibold transition-all ' + (activeTab() === 'upcoming' ? 'bg-neon-cyan/15 text-neon-cyan border border-neon-cyan/30' : 'text-slate-500 hover:text-slate-900 dark:hover:text-white')"
        >
          Upcoming ({{ dailyTaskService.upcomingTasks().length }})
        </button>
        <button
          (click)="activeTab.set('history')"
          [class]="'px-4 py-2 rounded-xl text-xs font-semibold transition-all ' + (activeTab() === 'history' ? 'bg-neon-cyan/15 text-neon-cyan border border-neon-cyan/30' : 'text-slate-500 hover:text-slate-900 dark:hover:text-white')"
        >
          Completed ({{ dailyTaskService.historyTasks().length }})
        </button>
      </div>

      <!-- Task List -->
      <div class="space-y-4">
        @for (task of displayedTasks(); track task.id) {
          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
            <div class="flex flex-col md:flex-row md:items-start md:justify-between gap-3">
              <div class="space-y-1.5">
                <div class="flex flex-wrap items-center gap-2 text-[11px]">
                  <span class="px-2.5 py-0.5 rounded-full bg-neon-cyan/15 text-neon-cyan font-semibold">
                    {{ formatTaskType(task.taskType) }}
                  </span>
                  <span class="px-2.5 py-0.5 rounded-full bg-slate-200 dark:bg-slate-800 text-slate-700 dark:text-slate-300">
                    {{ task.estimatedDurationMinutes }} min
                  </span>
                  <span class="px-2.5 py-0.5 rounded-full bg-slate-200 dark:bg-slate-800 text-slate-600 dark:text-slate-400">
                    Scheduled: {{ task.scheduledDate }}
                  </span>
                  <span [class]="'px-2.5 py-0.5 rounded-full font-semibold ' + statusBadgeClass(task.status)">
                    {{ task.status }}
                  </span>
                </div>
                <h3 class="text-base sm:text-lg font-bold">{{ task.title }}</h3>
                <p class="text-xs text-slate-500">
                  Module: <span class="font-medium text-slate-700 dark:text-slate-300">{{ task.module.title }}</span>
                  @if (task.prerequisites) {
                    · Prereq: {{ task.prerequisites }}
                  }
                </p>
              </div>

              <div class="flex flex-wrap items-center gap-2">
                @if (task.status !== 'COMPLETED') {
                  @if (task.status !== 'IN_PROGRESS') {
                    <button
                      (click)="openAndStartTask(task)"
                      class="px-3 py-1.5 rounded-xl bg-neon-cyan/15 border border-neon-cyan/40 text-neon-cyan text-xs font-semibold hover:bg-neon-cyan/25"
                    >
                      {{ task.status === 'PAUSED' ? 'Resume' : 'Start Task' }}
                    </button>
                  } @else {
                    <button
                      (click)="dailyTaskService.pauseTask(task.id)"
                      class="px-3 py-1.5 rounded-xl border border-amber-500/40 text-amber-400 text-xs font-semibold hover:bg-amber-500/10"
                    >
                      Pause
                    </button>
                  }
                  <button
                    (click)="dailyTaskService.completeTask(task.id)"
                    class="px-3 py-1.5 rounded-xl bg-neon-emerald text-slate-950 text-xs font-semibold hover:opacity-90"
                  >
                    Mark Complete
                  </button>
                  <button
                    (click)="rescheduleToTomorrow(task)"
                    class="px-3 py-1.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs hover:bg-slate-100 dark:hover:bg-slate-800"
                  >
                    Move +1 Day
                  </button>
                }
                <button
                  (click)="askMentorAboutTask(task)"
                  class="px-3 py-1.5 rounded-xl border border-neon-violet/40 text-neon-violet text-xs font-semibold hover:bg-neon-violet/10"
                >
                  Ask AI Mentor
                </button>
                @if (task.taskType === 'QUIZ') {
                  <button
                    (click)="openModuleAssessment(task)"
                    class="px-3 py-1.5 rounded-xl bg-neon-violet text-white text-xs font-semibold hover:opacity-90"
                  >
                    Open Assessment
                  </button>
                }
              </div>
            </div>

            <p class="text-sm text-slate-700 dark:text-slate-300 leading-relaxed">{{ task.description }}</p>

            <div class="flex flex-wrap items-center gap-4 text-xs text-slate-500 pt-1">
              <button
                (click)="toggleDetails(task.id)"
                class="text-neon-cyan hover:underline font-medium"
              >
                {{ expandedTaskId() === task.id ? 'Hide Study Resources & Criteria' : 'View Study Resources & Criteria' }}
              </button>
            </div>

            @if (expandedTaskId() === task.id) {
              <div class="mt-2 p-4 rounded-xl bg-slate-100 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark space-y-2 text-xs">
                @if (task.learningObjective) {
                  <div><strong>Learning Objective:</strong> {{ task.learningObjective }}</div>
                }
                @if (task.completionCriteria) {
                  <div><strong>Completion Criteria:</strong> {{ task.completionCriteria }}</div>
                }
                @if (task.learningResources) {
                  <div>
                    <strong>Study Resources:</strong>
                    <p class="mt-1 whitespace-pre-line text-slate-600 dark:text-slate-300">{{ task.learningResources }}</p>
                  </div>
                }
              </div>
            }
          </div>
        } @empty {
          <div class="glass-panel p-8 rounded-2xl text-center border border-borderBg-light dark:border-borderBg-dark space-y-3">
            <p class="text-sm text-slate-500">No tasks in this view yet.</p>
            <button
              (click)="regenerateSchedule()"
              class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold"
            >
              Generate Daily Tasks
            </button>
          </div>
        }
      </div>
    </div>
  `
})
export class DailyLearningComponent implements OnInit {
  @Output() navigate = new EventEmitter<string>();

  dailyTaskService = inject(DailyTaskService);
  private mentorService = inject(MentorService);
  private assessmentService = inject(AssessmentService);
  private authService = inject(AuthService);

  activeTab = signal<'today' | 'upcoming' | 'history'>('today');
  expandedTaskId = signal<number | null>(null);
  selectedAvailability = '30 minutes';
  selectedSchedule = 'Daily';

  ngOnInit(): void {
    const profile = this.authService.user()?.learningProfile;
    if (profile?.dailyAvailability) this.selectedAvailability = profile.dailyAvailability;
    if (profile?.preferredSchedule) this.selectedSchedule = profile.preferredSchedule;
    this.dailyTaskService.loadAll();
  }

  displayedTasks(): DailyLearningTask[] {
    return switchTab(this.activeTab(), {
      today: this.dailyTaskService.todayTasks(),
      upcoming: this.dailyTaskService.upcomingTasks(),
      history: this.dailyTaskService.historyTasks()
    });
  }

  regenerateSchedule(): void {
    this.dailyTaskService.generateTasks({
      dailyAvailability: this.selectedAvailability,
      preferredSchedule: this.selectedSchedule,
      replacePending: true
    });
  }

  openAndStartTask(task: DailyLearningTask): void {
    this.expandedTaskId.set(task.id);
    this.dailyTaskService.startTask(task.id);
  }

  toggleDetails(taskId: number): void {
    this.expandedTaskId.set(this.expandedTaskId() === taskId ? null : taskId);
  }

  rescheduleToTomorrow(task: DailyLearningTask): void {
    const base = new Date(task.scheduledDate || new Date().toISOString().split('T')[0]);
    base.setDate(base.getDate() + 1);
    this.dailyTaskService.rescheduleTask(task.id, base.toISOString().split('T')[0]);
  }

  askMentorAboutTask(task: DailyLearningTask): void {
    this.mentorService.pendingContext.set({
      moduleId: task.module?.id ?? null,
      lessonTopic: task.title,
      prefillPrompt: `Help me understand "${task.title}" in ${task.module?.title ?? 'AI Fundamentals'}. Explain simply and give an example.`
    });
    this.navigate.emit('mentor');
  }

  openModuleAssessment(task: DailyLearningTask): void {
    if (task.module?.id) {
      this.assessmentService.pendingAssessmentModuleId.set(task.module.id);
    }
    this.navigate.emit('assessments');
  }

  formatTaskType(type: string): string {
    return type.replace(/_/g, ' ');
  }

  statusBadgeClass(status: string): string {
    switch (status) {
      case 'COMPLETED':
        return 'bg-neon-emerald/20 text-neon-emerald';
      case 'IN_PROGRESS':
        return 'bg-neon-cyan/20 text-neon-cyan';
      case 'PAUSED':
        return 'bg-amber-500/20 text-amber-400';
      case 'RESCHEDULED':
        return 'bg-neon-violet/20 text-neon-violet';
      default:
        return 'bg-slate-200 dark:bg-slate-800 text-slate-600 dark:text-slate-300';
    }
  }
}

function switchTab<T>(tab: 'today' | 'upcoming' | 'history', map: Record<'today' | 'upcoming' | 'history', T>): T {
  return map[tab];
}
