import { Component, OnInit, inject, signal, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';
import { MentorService } from '../../services/mentor.service';

@Component({
  selector: 'app-practice-projects-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-6">
      <!-- Spaced Repetition Revision -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
          <div>
            <h2 class="text-base font-bold">Smart Revision & Spaced Repetition</h2>
            <p class="text-xs text-slate-500">
              Due Today: <strong>{{ companionService.dueRevisions().length }}</strong> · Total Cards: <strong>{{ companionService.upcomingRevisions().length }}</strong>
            </p>
          </div>
          <label class="flex items-center gap-2 text-xs cursor-pointer">
            <input
              type="checkbox"
              [checked]="companionService.preferences().revisionRemindersEnabled"
              (change)="toggleReminders($event)"
            />
            <span>Revision Reminders Enabled</span>
          </label>
        </div>

        @if (companionService.dueRevisions().length > 0) {
          @for (card of companionService.dueRevisions(); track card.id) {
            <div class="p-4 rounded-xl bg-slate-50 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark space-y-2.5 text-xs">
              <div class="flex items-center justify-between">
                <span class="px-2 py-0.5 rounded-full bg-neon-cyan/15 text-neon-cyan font-semibold">{{ card.topic }}</span>
                <span class="text-slate-500">Interval: {{ card.intervalDays }}d · Next: {{ card.nextReviewDate }}</span>
              </div>
              <p class="text-sm font-semibold">{{ card.questionFront }}</p>
              @if (revealed()[card.id]) {
                <div class="p-3 rounded-lg bg-neon-emerald/10 border border-neon-emerald/30 text-slate-800 dark:text-slate-200">
                  {{ card.answerBack }}
                </div>
                <div class="flex flex-wrap items-center gap-1.5 pt-1">
                  <span class="text-slate-500 mr-1">Rate recall confidence:</span>
                  <button type="button" (click)="rateCard(card.id, 1)" class="px-2.5 py-1 rounded-lg bg-rose-500/20 text-rose-400 font-semibold">Again (1)</button>
                  <button type="button" (click)="rateCard(card.id, 3)" class="px-2.5 py-1 rounded-lg bg-amber-500/20 text-amber-400 font-semibold">Hard (3)</button>
                  <button type="button" (click)="rateCard(card.id, 4)" class="px-2.5 py-1 rounded-lg bg-neon-cyan/20 text-neon-cyan font-semibold">Good (4)</button>
                  <button type="button" (click)="rateCard(card.id, 5)" class="px-2.5 py-1 rounded-lg bg-neon-emerald/20 text-neon-emerald font-semibold">Easy (5)</button>
                </div>
              } @else {
                <button type="button" (click)="reveal(card.id)" class="px-3.5 py-1.5 rounded-lg bg-neon-violet text-white font-semibold">
                  Reveal Answer
                </button>
              }
            </div>
          }
        } @else {
          <p class="text-xs text-neon-emerald">All spaced repetition cards are caught up for today!</p>
        }
      </div>

      <!-- Step-by-Step Guided AI Projects -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div>
          <h2 class="text-base font-bold">Project-Based Learning (Step-by-Step Guided Builds)</h2>
          <p class="text-xs text-slate-500">Work through architectural milestones systematically with AI Mentor coaching.</p>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
          @for (item of companionService.projects(); track item.project.id) {
            <div class="p-4 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-3 text-xs">
              <div class="flex items-center justify-between gap-2">
                <span class="font-bold text-sm">{{ item.project.title }}</span>
                <span class="px-2 py-0.5 rounded-full bg-neon-violet/15 text-neon-violet font-semibold text-[10px]">
                  {{ item.project.difficulty }}
                </span>
              </div>
              <p class="text-slate-500">{{ item.project.techStack }}</p>
              <p>{{ item.project.objectives }}</p>
              <p class="text-[11px] text-slate-500"><strong>Architecture:</strong> {{ item.project.architectureSummary }}</p>

              <div class="space-y-1.5 pt-1">
                @for (ms of item.milestones; track $index) {
                  <div class="flex items-center justify-between gap-2 p-2 rounded-lg bg-slate-100/70 dark:bg-slate-900/60">
                    <span [class]="isMilestoneDone(item, $index) ? 'line-through text-slate-400' : ''">{{ ms }}</span>
                    @if (!isMilestoneDone(item, $index)) {
                      <button
                        type="button"
                        (click)="companionService.completeProjectMilestone(item.project.id, $index)"
                        class="px-2 py-0.5 rounded bg-neon-emerald/20 text-neon-emerald font-semibold shrink-0"
                      >
                        Complete
                      </button>
                    } @else {
                      <span class="text-neon-emerald font-semibold shrink-0">Done</span>
                    }
                  </div>
                }
              </div>

              <button
                type="button"
                (click)="askMentorAboutProject(item.project.title, item.milestones[item.progress?.currentMilestoneIndex || 0])"
                class="w-full py-2 rounded-xl border border-neon-cyan/40 text-neon-cyan font-semibold hover:bg-neon-cyan/10"
              >
                Ask AI Mentor for Step-by-Step Guidance
              </button>
            </div>
          }
        </div>
      </div>
    </div>
  `
})
export class PracticeProjectsPanelComponent implements OnInit {
  @Output() switchToChat = new EventEmitter<void>();

  companionService = inject(CompanionService);
  private mentorService = inject(MentorService);
  revealed = signal<Record<number, boolean>>({});

  ngOnInit(): void {
    this.companionService.loadRevisions();
    this.companionService.loadProjects();
  }

  reveal(id: number): void {
    this.revealed.update(r => ({ ...r, [id]: true }));
  }

  rateCard(id: number, quality: number): void {
    this.companionService.submitRevisionQuality(id, quality);
  }

  toggleReminders(event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.companionService.savePreferences({ revisionRemindersEnabled: checked });
  }

  isMilestoneDone(item: any, idx: number): boolean {
    if (!item.progress?.completedMilestonesJson) return false;
    try {
      const done: number[] = JSON.parse(item.progress.completedMilestonesJson);
      return done.includes(idx);
    } catch {
      return false;
    }
  }

  askMentorAboutProject(title: string, milestone: string): void {
    this.mentorService.pendingContext.set({
      lessonTopic: `${title} - ${milestone || 'Project Setup'}`,
      prefillPrompt: `Guide me step-by-step through "${milestone || title}" in the project "${title}". Explain architecture and show one focused starter code step without dumping the entire app.`
    });
    this.switchToChat.emit();
  }
}
