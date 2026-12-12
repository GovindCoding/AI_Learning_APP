import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';

@Component({
  selector: 'app-visual-learning-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-5">
      <div>
        <h2 class="text-base font-bold">Visual Learning Assistant</h2>
        <p class="text-xs text-slate-500">Upload screenshots, architecture diagrams, flowcharts, error traces, or handwritten notes for multimodal explanation.</p>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <div class="space-y-3">
          <input type="file" accept="image/png,image/jpeg,image/webp" (change)="onImagePicked($event)" class="block w-full text-xs" />
          @if (previewUrl()) {
            <img [src]="previewUrl()" alt="Uploaded diagram preview" class="max-h-64 rounded-xl border border-borderBg-light dark:border-borderBg-dark object-contain bg-slate-950/30 p-2" />
          }
          <textarea [(ngModel)]="prompt" rows="3" placeholder="What would you like explained? (e.g. Explain this RAG architecture diagram and list failure points)" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs"></textarea>
          <button type="button" (click)="analyze()" [disabled]="loading() || !imageBase64()" class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold disabled:opacity-50">
            {{ loading() ? 'Analyzing...' : 'Analyze Diagram / Image' }}
          </button>
        </div>

        <div class="p-4 rounded-xl bg-slate-100 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark text-xs space-y-2 min-h-[220px]">
          <strong class="block">Visual Analysis Output</strong>
          @if (analysisText()) {
            <p class="whitespace-pre-line leading-relaxed">{{ analysisText() }}</p>
          } @else {
            <p class="text-slate-500">Upload a PNG, JPEG, or WEBP image and ask a question. Uses your configured multimodal LLM provider cleanly on the backend.</p>
          }
        </div>
      </div>
    </div>
  `
})
export class VisualLearningPanelComponent {
  private companionService = inject(CompanionService);

  prompt = 'Explain all components in this diagram step-by-step and convert it into clear study notes.';
  previewUrl = signal<string>('');
  imageBase64 = signal<string>('');
  mimeType = signal<string>('image/png');
  analysisText = signal<string>('');
  loading = signal<boolean>(false);

  onImagePicked(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    if (file.size > 4 * 1024 * 1024) {
      this.analysisText.set('Image exceeds 4 MB safe upload limit.');
      return;
    }
    this.mimeType.set(file.type || 'image/png');
    const reader = new FileReader();
    reader.onload = () => {
      const dataUrl = String(reader.result || '');
      this.previewUrl.set(dataUrl);
      this.imageBase64.set(dataUrl);
    };
    reader.readAsDataURL(file);
  }

  async analyze(): Promise<void> {
    if (!this.imageBase64()) return;
    this.loading.set(true);
    try {
      const res = await this.companionService.analyzeVisual({
        prompt: this.prompt,
        imageBase64: this.imageBase64(),
        mimeType: this.mimeType()
      });
      this.analysisText.set(res.analysis || res.message || 'Analysis complete.');
    } finally {
      this.loading.set(false);
    }
  }
}
