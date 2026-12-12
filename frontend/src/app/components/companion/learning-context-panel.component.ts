import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';
import { AuthService } from '../../services/auth.service';
import { LearningService } from '../../services/learning.service';
import { LearnerMemory } from '../../types';

@Component({
  selector: 'app-learning-context-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-6">
      <!-- Active Profile Snapshot -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <h2 class="text-base font-bold">My Learning Context Snapshot</h2>
          <span class="text-xs px-2.5 py-1 rounded-full bg-neon-cyan/15 text-neon-cyan font-semibold">
            {{ authService.user()?.learningProfile?.currentLevel || authService.user()?.skillLevel || 'Absolute Beginner' }}
          </span>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-3 gap-3 text-xs">
          <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/60">
            <span class="text-slate-500 block">Selected Interests</span>
            <strong class="mt-0.5 block">{{ learningService.learningPlan()?.selectedInterests || 'AI Fundamentals' }}</strong>
          </div>
          <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/60">
            <span class="text-slate-500 block">Daily Availability</span>
            <strong class="mt-0.5 block">{{ authService.user()?.learningProfile?.dailyAvailability || '30 minutes' }}</strong>
          </div>
          <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/60">
            <span class="text-slate-500 block">Preferred Programming Languages</span>
            <strong class="mt-0.5 block">{{ authService.user()?.learningProfile?.programmingLanguages || companionService.preferences().defaultCodingLanguage }}</strong>
          </div>
        </div>
      </div>

      <!-- Misconception Tracker -->
      @if (companionService.misconceptions().length > 0) {
        <div class="glass-panel p-5 rounded-2xl border border-amber-500/30 bg-amber-500/5 space-y-3">
          <h3 class="text-sm font-bold text-amber-500">Detected Misconceptions & Clarifications</h3>
          <div class="space-y-2.5">
            @for (misc of companionService.misconceptions(); track misc.id) {
              <div class="p-3.5 rounded-xl bg-white/80 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark text-xs space-y-1.5">
                <div class="flex items-center justify-between gap-2">
                  <span class="font-bold">{{ misc.topic }} ({{ misc.occurrenceCount }}×)</span>
                  @if (!misc.resolved) {
                    <button
                      type="button"
                      (click)="companionService.resolveMisconception(misc.id)"
                      class="px-2.5 py-1 rounded-lg bg-neon-emerald/20 text-neon-emerald font-semibold hover:bg-neon-emerald/30"
                    >
                      Mark Understood
                    </button>
                  } @else {
                    <span class="text-neon-emerald font-semibold">Resolved</span>
                  }
                </div>
                <p>{{ misc.clarification }}</p>
                @if (misc.contrastingExample) {
                  <p class="text-slate-500"><strong>Example:</strong> {{ misc.contrastingExample }}</p>
                }
              </div>
            }
          </div>
        </div>
      }

      <!-- Persistent Learning Memory Manager -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
          <div>
            <h3 class="text-base font-bold">Persistent Learning Memory</h3>
            <p class="text-xs text-slate-500">View, add, edit, or delete what the AI Mentor remembers about your learning preferences, goals, and topics.</p>
          </div>
          @if (companionService.memories().length > 0) {
            <button type="button" (click)="companionService.clearAllMemories()" class="px-3 py-1.5 rounded-xl border border-rose-500/30 text-rose-400 text-xs font-semibold hover:bg-rose-500/10 self-start">
              Clear All Memory
            </button>
          }
        </div>

        <form (submit)="addMemory($event)" class="grid grid-cols-1 md:grid-cols-12 gap-2.5">
          <select [(ngModel)]="newType" name="memType" class="md:col-span-3 rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs">
            <option value="GOAL">Learning Goal</option>
            <option value="PREFERENCE">Preference</option>
            <option value="LEARNED_TOPIC">Topic Learned</option>
            <option value="STRUGGLE_TOPIC">Topic to Improve</option>
          </select>
          <input [(ngModel)]="newTopic" name="memTopic" required placeholder="Topic (e.g. Transformers)" class="md:col-span-3 rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs" />
          <input [(ngModel)]="newContent" name="memContent" required placeholder="Detail to remember..." class="md:col-span-4 rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs" />
          <button type="submit" class="md:col-span-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold py-2">
            Add Memory
          </button>
        </form>

        <div class="space-y-2.5">
          @for (mem of companionService.memories(); track mem.id) {
            <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
              @if (editingId() === mem.id) {
                <div class="flex-1 flex flex-col sm:flex-row gap-2">
                  <input [(ngModel)]="editTopic" class="rounded-lg bg-slate-100 dark:bg-slate-900 border px-2.5 py-1.5 text-xs" />
                  <input [(ngModel)]="editContent" class="flex-1 rounded-lg bg-slate-100 dark:bg-slate-900 border px-2.5 py-1.5 text-xs" />
                  <button type="button" (click)="saveEdit(mem.id)" class="px-3 py-1 rounded-lg bg-neon-emerald text-slate-950 font-semibold">Save</button>
                  <button type="button" (click)="editingId.set(null)" class="px-3 py-1 rounded-lg border text-xs">Cancel</button>
                </div>
              } @else {
                <div class="space-y-1">
                  <div class="flex items-center gap-2">
                    <span class="px-2 py-0.5 rounded-full bg-neon-violet/15 text-neon-violet text-[10px] font-bold">{{ mem.memoryType }}</span>
                    <span class="font-bold">{{ mem.topic }}</span>
                    <span class="text-[10px] text-slate-500">({{ mem.source }})</span>
                  </div>
                  <p class="text-slate-600 dark:text-slate-300">{{ mem.content }}</p>
                </div>
                <div class="flex items-center gap-2 shrink-0">
                  <button type="button" (click)="startEdit(mem)" class="text-neon-cyan hover:underline">Edit</button>
                  <button type="button" (click)="companionService.deleteMemory(mem.id)" class="text-rose-400 hover:underline">Delete</button>
                </div>
              }
            </div>
          } @empty {
            <p class="text-xs text-slate-500 text-center py-4">No memories saved yet. Ask the Mentor questions or add your preferences above.</p>
          }
        </div>
      </div>
    </div>
  `
})
export class LearningContextPanelComponent implements OnInit {
  companionService = inject(CompanionService);
  authService = inject(AuthService);
  learningService = inject(LearningService);

  newType = 'GOAL';
  newTopic = '';
  newContent = '';
  editingId = signal<number | null>(null);
  editTopic = '';
  editContent = '';

  ngOnInit(): void {
    this.companionService.loadMemoriesAndMisconceptions();
  }

  async addMemory(e: Event): Promise<void> {
    e.preventDefault();
    if (!this.newTopic.trim() || !this.newContent.trim()) return;
    await this.companionService.addMemory({
      memoryType: this.newType,
      topic: this.newTopic,
      content: this.newContent
    });
    this.newTopic = '';
    this.newContent = '';
  }

  startEdit(mem: LearnerMemory): void {
    this.editingId.set(mem.id);
    this.editTopic = mem.topic;
    this.editContent = mem.content;
  }

  async saveEdit(id: number): Promise<void> {
    await this.companionService.updateMemory(id, { topic: this.editTopic, content: this.editContent });
    this.editingId.set(null);
  }
}
