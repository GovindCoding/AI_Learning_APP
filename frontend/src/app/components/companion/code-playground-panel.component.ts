import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';
import { PlaygroundExercise } from '../../types';

@Component({
  selector: 'app-code-playground-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-5">
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div class="flex flex-col md:flex-row md:items-center md:justify-between gap-3">
          <div>
            <h2 class="text-base font-bold">Interactive Code Playground</h2>
            <p class="text-xs text-slate-500">Practice Java, Python, JavaScript, TypeScript, and SQL with static security checks, formatting, downloadable templates, and isolated sandbox / AI review.</p>
          </div>
          <div class="flex flex-wrap gap-2">
            <select [(ngModel)]="language" class="rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-1.5 text-xs font-semibold">
              <option value="PYTHON">Python</option>
              <option value="JAVA">Java</option>
              <option value="JAVASCRIPT">JavaScript</option>
              <option value="TYPESCRIPT">TypeScript</option>
              <option value="SQL">SQL</option>
            </select>
            <select (change)="loadExercise($event)" class="rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-1.5 text-xs">
              <option value="">Load Starter Exercise...</option>
              @for (ex of companionService.exercises(); track ex.id) {
                <option [value]="ex.id">[{{ ex.language }}] {{ ex.title }}</option>
              }
            </select>
          </div>
        </div>

        <textarea
          [(ngModel)]="code"
          rows="12"
          spellcheck="false"
          class="w-full rounded-xl bg-slate-950 text-neon-cyan border border-slate-800 p-4 font-mono text-xs leading-relaxed focus:outline-none focus:border-neon-cyan"
        ></textarea>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
          <div>
            <label class="text-slate-500 block mb-1">Expected Output</label>
            <input [(ngModel)]="expectedOutput" placeholder="Expected output to compare..." class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs font-mono" />
          </div>
          <div>
            <label class="text-slate-500 block mb-1">Your Local Output (for comparison)</label>
            <input [(ngModel)]="actualOutput" placeholder="Paste your local run output..." class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs font-mono" />
          </div>
        </div>

        <div class="flex flex-wrap gap-2">
          <button type="button" (click)="runAction('EXECUTE')" class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold">
            Run in Sandbox / Check
          </button>
          <button type="button" (click)="runAction('EXPLAIN')" class="px-3.5 py-2 rounded-xl border border-neon-cyan/40 text-neon-cyan text-xs font-semibold">
            Explain Code
          </button>
          <button type="button" (click)="runAction('REVIEW')" class="px-3.5 py-2 rounded-xl border border-neon-violet/40 text-neon-violet text-xs font-semibold">
            Find Bugs & Suggest Improvements
          </button>
          <button type="button" (click)="runAction('COMPARE')" class="px-3.5 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold">
            Compare Output
          </button>
          <button type="button" (click)="downloadCode()" class="px-3.5 py-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold">
            Download File
          </button>
        </div>

        @if (analysisResult(); as res) {
          <div class="p-4 rounded-xl bg-slate-100 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark text-xs space-y-2">
            @if (res.output) {
              <div><strong>Execution / Sandbox Notice:</strong> <p class="mt-1 font-mono whitespace-pre-wrap">{{ res.output }}</p></div>
            }
            @if (res.comparisonMessage) {
              <div [class]="res.comparisonMatched ? 'text-neon-emerald font-bold' : 'text-amber-400 font-bold'">
                {{ res.comparisonMessage }}
              </div>
            }
            @if (res.staticFindings?.length) {
              <div>
                <strong>Static Checks:</strong>
                <ul class="list-disc pl-5 mt-1 space-y-0.5">
                  @for (note of res.staticFindings; track note) {
                    <li>{{ note }}</li>
                  }
                </ul>
              </div>
            }
            @if (res.aiAnalysis) {
              <div class="pt-2 border-t border-borderBg-light dark:border-borderBg-dark">
                <strong>AI Code Analysis:</strong>
                <p class="mt-1 whitespace-pre-line">{{ res.aiAnalysis.content || res.aiAnalysis.message }}</p>
              </div>
            }
          </div>
        }
      </div>
    </div>
  `
})
export class CodePlaygroundPanelComponent implements OnInit {
  companionService = inject(CompanionService);

  language: PlaygroundExercise['language'] = 'PYTHON';
  code = 'print("Hello from AI Learning Companion!")';
  expectedOutput = '';
  actualOutput = '';
  analysisResult = signal<any>(null);

  async ngOnInit(): Promise<void> {
    await this.companionService.loadPlaygroundExercises();
    const first = this.companionService.exercises()[0];
    if (first) {
      this.language = first.language;
      this.code = first.starterCode;
      this.expectedOutput = first.expectedOutput;
    }
  }

  loadExercise(event: Event): void {
    const id = (event.target as HTMLSelectElement).value;
    const match = this.companionService.exercises().find(e => e.id === id);
    if (match) {
      this.language = match.language;
      this.code = match.starterCode;
      this.expectedOutput = match.expectedOutput;
      this.analysisResult.set(null);
    }
  }

  async runAction(mode: string): Promise<void> {
    const res = await this.companionService.runPlaygroundAction({
      language: this.language,
      code: this.code,
      mode,
      actualOutput: this.actualOutput,
      expectedOutput: this.expectedOutput
    });
    if (res.formattedCode) {
      this.code = res.formattedCode;
    }
    this.analysisResult.set(res);
  }

  downloadCode(): void {
    const extMap: Record<string, string> = {
      JAVA: 'AiExercise.java',
      PYTHON: 'ai_exercise.py',
      JAVASCRIPT: 'ai_exercise.js',
      TYPESCRIPT: 'ai_exercise.ts',
      SQL: 'query.sql'
    };
    const blob = new Blob([this.code], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = extMap[this.language] || 'snippet.txt';
    a.click();
    URL.revokeObjectURL(url);
  }
}
