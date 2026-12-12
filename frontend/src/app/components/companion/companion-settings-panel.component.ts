import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';

@Component({
  selector: 'app-companion-settings-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-5 max-w-3xl">
      <div>
        <h2 class="text-base font-bold">AI Mentor Settings & Preferences</h2>
        <p class="text-xs text-slate-500">Customize default pedagogical style, response language (keeping English technical terms), voice playback speed, and spaced-repetition reminders.</p>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
        <div>
          <label class="block text-slate-500 mb-1">Default Interaction Mode</label>
          <select [(ngModel)]="pref.interactionMode" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2">
            <option value="DIRECT">Direct Answer Mode</option>
            <option value="SOCRATIC">Socratic Learning Mode</option>
            <option value="GUIDED">Guided Learning Mode</option>
            <option value="PRACTICE">Practice Mode</option>
          </select>
        </div>
        <div>
          <label class="block text-slate-500 mb-1">Default Teaching Mode</label>
          <select [(ngModel)]="pref.teachingMode" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2">
            <option value="BEGINNER">Beginner Mode</option>
            <option value="DETAILED">Detailed Technical Mode</option>
            <option value="PRACTICAL">Practical Hands-On Mode</option>
            <option value="INTERVIEW">Interview Coaching Mode</option>
            <option value="EXPERT">Expert Production Mode</option>
          </select>
        </div>
        <div>
          <label class="block text-slate-500 mb-1">Explanation Language</label>
          <select [(ngModel)]="pref.preferredLanguage" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2">
            <option value="EN">English</option>
            <option value="HI">Hindi (with English tech terms)</option>
            <option value="MR">Marathi (with English tech terms)</option>
          </select>
        </div>
        <div>
          <label class="block text-slate-500 mb-1">Voice Playback Speed ({{ pref.playbackSpeed }}x)</label>
          <input type="range" min="0.75" max="1.75" step="0.25" [(ngModel)]="pref.playbackSpeed" class="w-full" />
        </div>
      </div>

      <div class="flex flex-wrap gap-6 text-xs">
        <label class="flex items-center gap-2 cursor-pointer">
          <input type="checkbox" [(ngModel)]="pref.revisionRemindersEnabled" />
          <span>Enable Spaced Repetition Revision Reminders</span>
        </label>
        <label class="flex items-center gap-2 cursor-pointer">
          <input type="checkbox" [(ngModel)]="pref.voiceAutoSpeak" />
          <span>Auto-speak Mentor Replies in Voice Mode</span>
        </label>
      </div>

      <button type="button" (click)="save()" class="px-5 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold">
        Save Companion Preferences
      </button>
    </div>
  `
})
export class CompanionSettingsPanelComponent implements OnInit {
  private companionService = inject(CompanionService);
  pref = { ...this.companionService.preferences() };

  async ngOnInit(): Promise<void> {
    await this.companionService.loadPreferences();
    this.pref = { ...this.companionService.preferences() };
  }

  save(): void {
    this.companionService.savePreferences(this.pref);
  }
}
