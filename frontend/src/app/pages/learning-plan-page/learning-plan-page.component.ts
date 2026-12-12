import { Component, OnInit, inject, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { LearningService } from '../../services/learning.service';
import { AssessmentService } from '../../services/assessment.service';
import { DailyTaskService } from '../../services/daily-task.service';
import { RoadmapPageComponent } from '../roadmap/roadmap.component';

@Component({
  selector: 'app-learning-plan-page',
  standalone: true,
  imports: [CommonModule, RoadmapPageComponent],
  template: `
    <div class="space-y-6 animate-in fade-in duration-500">
      <div class="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
        <div>
          <span class="text-xs font-semibold uppercase tracking-widest text-neon-cyan">Adaptive Learning Path</span>
          <h1 class="text-2xl sm:text-3xl font-display font-bold mt-1">
            {{ learningService.learningPlan()?.title || 'My Personalized AI Learning Plan' }}
          </h1>
          <p class="text-sm text-slate-600 dark:text-slate-400 mt-1">
            {{ learningService.learningPlan()?.description || 'Structured 6-phase journey tailored from your current knowledge, interests, and daily time budget.' }}
          </p>
        </div>
        <div class="flex flex-wrap gap-2">
          <button
            (click)="navigate.emit('daily-learning')"
            class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold"
          >
            Open Daily Tasks
          </button>
          <button
            (click)="navigate.emit('assessments')"
            class="px-4 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            Assessments
          </button>
        </div>
      </div>

      @if (assessmentService.recommendations().length > 0) {
        <div class="glass-panel p-5 rounded-2xl border border-neon-violet/30 bg-neon-violet/5 space-y-2.5">
          <h2 class="text-sm font-bold text-neon-violet">Recent Adaptive Plan Adjustments</h2>
          @for (rec of assessmentService.recommendations().slice(0, 3); track rec.id) {
            <div class="p-3 rounded-xl bg-white/70 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark text-xs">
              <strong>{{ rec.topic }}</strong> — {{ rec.reason }}
              @if (rec.suggestedAction) {
                <span class="block text-neon-cyan mt-0.5">{{ rec.suggestedAction }}</span>
              }
            </div>
          }
        </div>
      }

      <app-roadmap (setActivePage)="navigate.emit($event)"></app-roadmap>
    </div>
  `
})
export class LearningPlanPageComponent implements OnInit {
  @Output() navigate = new EventEmitter<string>();

  learningService = inject(LearningService);
  assessmentService = inject(AssessmentService);
  dailyTaskService = inject(DailyTaskService);

  ngOnInit(): void {
    this.assessmentService.loadCatalogAndHistory();
  }
}
