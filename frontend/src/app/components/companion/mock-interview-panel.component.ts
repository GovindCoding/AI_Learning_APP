import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';
import { InterviewSessionItem } from '../../types';

@Component({
  selector: 'app-mock-interview-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-6">
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div class="flex flex-col md:flex-row md:items-center md:justify-between gap-3">
          <div>
            <h2 class="text-base font-bold">Mock Interview Preparation</h2>
            <p class="text-xs text-slate-500">Practice Java, Spring Boot, Microservices, AI/ML, Generative AI, LLM/RAG, and AI Agent interviews with evaluation and readiness scoring.</p>
          </div>
          <div class="flex flex-wrap gap-2">
            <select [(ngModel)]="selectedTrack" class="rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-1.5 text-xs font-semibold">
              <option value="JAVA">Java</option>
              <option value="SPRING_BOOT">Spring Boot</option>
              <option value="MICROSERVICES">Microservices</option>
              <option value="AI_ML">AI & Machine Learning</option>
              <option value="GEN_AI">Generative AI</option>
              <option value="LLM_RAG">LLM & RAG</option>
              <option value="AI_AGENTS">AI Agents</option>
            </select>
            <select [(ngModel)]="selectedDifficulty" class="rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-1.5 text-xs">
              <option value="BEGINNER">Beginner</option>
              <option value="INTERMEDIATE">Intermediate</option>
              <option value="EXPERT">Senior / Architect</option>
            </select>
            <button type="button" (click)="start()" class="px-4 py-1.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold">
              Start Mock Interview
            </button>
          </div>
        </div>

        @if (activeSession(); as session) {
          <div class="p-4 rounded-xl bg-slate-50 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark space-y-4 text-xs">
            <div class="flex items-center justify-between">
              <span class="font-bold text-neon-cyan">Track: {{ session.track }} · {{ session.status }}</span>
              <span class="px-2.5 py-0.5 rounded-full bg-neon-emerald/20 text-neon-emerald font-bold">
                Readiness Score: {{ session.readinessScore }}%
              </span>
            </div>

            @if (session.status !== 'COMPLETED' && session.questions[session.currentQuestionIndex]; as q) {
              <div class="space-y-3">
                <div class="text-sm font-semibold">
                  Question {{ session.currentQuestionIndex + 1 }} of {{ session.questions.length }}: {{ q.question }}
                </div>
                <textarea [(ngModel)]="answerDraft" rows="4" placeholder="Type your interview answer clearly..." class="w-full rounded-xl bg-white dark:bg-slate-950 border border-borderBg-light dark:border-borderBg-dark p-3 text-xs"></textarea>
                <button type="button" (click)="submitAnswer(session.id)" [disabled]="!answerDraft.trim()" class="px-4 py-2 rounded-xl bg-neon-cyan text-slate-950 font-semibold disabled:opacity-50">
                  Submit Answer & Evaluate
                </button>
              </div>
            }

            @if (session.answers.length > 0) {
              <div class="space-y-2.5 pt-2 border-t border-borderBg-light dark:border-borderBg-dark">
                <strong class="block">Evaluated Responses & Follow-Up Probes</strong>
                @for (ans of session.answers; track $index) {
                  <div class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-1">
                    <div class="flex justify-between font-bold">
                      <span>Q{{ $index + 1 }}: {{ ans.question }}</span>
                      <span class="text-neon-cyan">{{ ans.score }}%</span>
                    </div>
                    <p class="text-slate-500">Your Answer: {{ ans.answer }}</p>
                    <p class="text-neon-emerald">{{ ans.feedback }}</p>
                    <p class="text-neon-violet"><strong>Follow-up Probe:</strong> {{ ans.followUp }}</p>
                  </div>
                }
              </div>
            }
          </div>
        }
      </div>

      @if (companionService.interviews().length > 0) {
        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-2">
          <h3 class="text-sm font-bold">Past Mock Interview Sessions</h3>
          @for (s of companionService.interviews(); track s.id) {
            <div class="flex items-center justify-between text-xs p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
              <span><strong>{{ s.track }}</strong> ({{ s.difficulty }}) · {{ s.status }}</span>
              <div class="flex items-center gap-3">
                <span class="font-bold text-neon-cyan">{{ s.readinessScore }}%</span>
                <button type="button" (click)="activeSession.set(s)" class="text-neon-violet hover:underline">Resume / Review</button>
              </div>
            </div>
          }
        </div>
      }
    </div>
  `
})
export class MockInterviewPanelComponent implements OnInit {
  companionService = inject(CompanionService);

  selectedTrack = 'GEN_AI';
  selectedDifficulty = 'BEGINNER';
  answerDraft = '';
  activeSession = signal<InterviewSessionItem | null>(null);

  ngOnInit(): void {
    this.companionService.loadInterviews();
  }

  async start(): Promise<void> {
    const s = await this.companionService.startInterview(this.selectedTrack, this.selectedDifficulty);
    if (s) {
      this.activeSession.set(s);
      this.answerDraft = '';
    }
  }

  async submitAnswer(sessionId: number): Promise<void> {
    const updated = await this.companionService.submitInterviewAnswer(sessionId, this.answerDraft);
    if (updated) {
      this.activeSession.set(updated);
      this.answerDraft = '';
    }
  }
}
