import { Component, OnInit, inject, Output, EventEmitter, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { CompanionService } from '../../services/companion.service';
import { MentorService } from '../../services/mentor.service';

@Component({
  selector: 'app-knowledge-map-panel',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="space-y-6">
      @if (companionService.knowledgeDashboard(); as km) {
        <!-- Summary Header -->
        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
          <div class="flex flex-col md:flex-row md:items-center md:justify-between gap-3">
            <div>
              <h2 class="text-lg font-bold">Learner Knowledge Map &amp; Confidence Model</h2>
              <p class="text-xs text-slate-500 mt-0.5">{{ km.disclaimer }}</p>
            </div>
            <div class="text-left md:text-right">
              <div class="text-3xl font-black text-neon-cyan">{{ km.overallCoveragePercentage }}%</div>
              <div class="text-[11px] text-slate-500">Overall Estimated Mastery ({{ km.totalTopics }} Concepts)</div>
            </div>
          </div>

          <div class="flex flex-wrap gap-2 text-[11px]">
            @for (entry of stateEntries(km.stateCounts); track entry.key) {
              <span [class]="'px-2.5 py-1 rounded-full font-semibold ' + stateBadgeClass(entry.key)">
                {{ entry.key.replace('_', ' ') }}: {{ entry.value }}
              </span>
            }
          </div>
        </div>

        <!-- Intelligent Recommendations -->
        @if (km.recommendedNextActivities?.length) {
          <div class="glass-panel p-5 rounded-2xl border border-neon-violet/30 bg-neon-violet/5 space-y-3">
            <h3 class="text-sm font-bold text-neon-violet">Knowledge-Driven Next Recommendations</h3>
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
              @for (rec of km.recommendedNextActivities; track rec.topicKey) {
                <div class="p-3.5 rounded-xl bg-white/80 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark space-y-1.5">
                  <div class="flex items-center justify-between">
                    <span class="font-bold">{{ rec.topicTitle }}</span>
                    <span class="px-2 py-0.5 rounded-full bg-neon-cyan/15 text-neon-cyan text-[10px] font-bold">{{ rec.priority }}</span>
                  </div>
                  <p class="text-slate-500">{{ rec.reason }}</p>
                  <ul class="list-disc pl-4 space-y-0.5 text-slate-600 dark:text-slate-300">
                    @for (act of rec.actions; track act) {
                      <li>{{ act }}</li>
                    }
                  </ul>
                </div>
              }
            </div>
          </div>
        }

        <!-- Domain Tree -->
        @for (domain of domainEntries(km.domains); track domain.name) {
          <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
            <h3 class="text-base font-bold text-neon-cyan">{{ domain.name }}</h3>
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
              @for (node of domain.topics; track node.topicKey) {
                <div class="p-4 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-2.5 text-xs">
                  <div class="flex items-start justify-between gap-2">
                    <div>
                      <div class="font-bold text-sm">{{ node.topicTitle }}</div>
                      <div class="text-[11px] text-slate-500">
                        Confidence: <strong>{{ node.confidenceScore }}%</strong>
                        @if (node.previousConfidenceScore > 0 && node.previousConfidenceScore !== node.confidenceScore) {
                          <span> (Prev: {{ node.previousConfidenceScore }}%)</span>
                        }
                      </div>
                    </div>
                    <span [class]="'px-2.5 py-0.5 rounded-full text-[10px] font-bold shrink-0 ' + stateBadgeClass(node.knowledgeState)">
                      {{ node.knowledgeState.replace('_', ' ') }}
                    </span>
                  </div>

                  <div class="h-2 w-full rounded-full bg-slate-200 dark:bg-slate-800 overflow-hidden">
                    <div
                      [class]="'h-full transition-all duration-500 ' + (node.confidenceScore >= 85 ? 'bg-neon-emerald' : (node.confidenceScore >= 70 ? 'bg-neon-cyan' : 'bg-amber-500'))"
                      [style.width.%]="node.confidenceScore"
                    ></div>
                  </div>

                  @if (node.unmetPrerequisites?.length) {
                    <div class="p-2 rounded-lg bg-amber-500/10 border border-amber-500/25 text-[11px] text-amber-500">
                      Complete prerequisites first: {{ node.unmetPrerequisites.join(', ') }}
                    </div>
                  }

                  <div class="flex flex-wrap items-center justify-between gap-2 pt-1">
                    <button type="button" (click)="askMentor(node)" class="text-neon-cyan hover:underline font-semibold">
                      Study with AI Mentor
                    </button>
                    <button type="button" (click)="toggleEvidence(node.topicKey)" class="text-slate-500 hover:text-slate-200">
                      Evidence ({{ node.evidenceHistory?.length || 0 }})
                    </button>
                  </div>

                  @if (expandedEvidenceKey() === node.topicKey && node.evidenceHistory?.length) {
                    <div class="p-2.5 rounded-lg bg-slate-100 dark:bg-slate-900/70 space-y-1 text-[11px]">
                      @for (ev of node.evidenceHistory; track $index) {
                        <div><strong>{{ ev.type }}</strong> ({{ ev.score }}%): {{ ev.detail }}</div>
                      }
                    </div>
                  }
                </div>
              }
            </div>
          </div>
        }
      } @else {
        <div class="glass-panel p-8 rounded-2xl text-center text-xs text-slate-500">
          Loading Knowledge Model...
        </div>
      }
    </div>
  `
})
export class KnowledgeMapPanelComponent implements OnInit {
  @Output() switchToChat = new EventEmitter<void>();

  companionService = inject(CompanionService);
  private mentorService = inject(MentorService);
  expandedEvidenceKey = signal<string | null>(null);

  ngOnInit(): void {
    this.companionService.loadKnowledgeDashboard();
  }

  stateEntries(counts: Record<string, number> | undefined): Array<{ key: string; value: number }> {
    if (!counts) return [];
    return Object.entries(counts).map(([key, value]) => ({ key, value }));
  }

  domainEntries(domains: Record<string, any[]> | undefined): Array<{ name: string; topics: any[] }> {
    if (!domains) return [];
    return Object.entries(domains).map(([name, topics]) => ({ name, topics }));
  }

  toggleEvidence(key: string): void {
    this.expandedEvidenceKey.set(this.expandedEvidenceKey() === key ? null : key);
  }

  askMentor(node: any): void {
    this.mentorService.pendingContext.set({
      lessonTopic: node.topicTitle,
      prefillPrompt: `My current estimated knowledge state for "${node.topicTitle}" is ${node.knowledgeState} (${node.confidenceScore}%). Check my prerequisites, explain it clearly, and ask me a Socratic question to verify understanding.`
    });
    this.switchToChat.emit();
  }

  stateBadgeClass(state: string): string {
    switch (state) {
      case 'MASTERED': return 'bg-neon-emerald/20 text-neon-emerald';
      case 'UNDERSTOOD': return 'bg-neon-cyan/20 text-neon-cyan';
      case 'PARTIALLY_UNDERSTOOD': return 'bg-amber-500/20 text-amber-400';
      case 'NEEDS_REVISION': return 'bg-rose-500/20 text-rose-400';
      case 'LEARNING': return 'bg-neon-violet/20 text-neon-violet';
      case 'INTRODUCED': return 'bg-sky-500/20 text-sky-400';
      default: return 'bg-slate-200 dark:bg-slate-800 text-slate-500';
    }
  }
}
