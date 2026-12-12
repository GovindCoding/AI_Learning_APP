import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CompanionService } from '../../services/companion.service';

@Component({
  selector: 'app-knowledge-library-panel',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="space-y-6">
      <!-- Semantic Search Bar -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-4">
        <div>
          <h2 class="text-base font-bold">RAG Knowledge Library & Semantic Retrieval</h2>
          <p class="text-xs text-slate-500">Search approved learning modules, Markdown notes, PDFs, DOCX, PPTX, and code references with section-level attribution.</p>
        </div>

        <form (submit)="search($event)" class="flex flex-col sm:flex-row gap-2">
          <input
            [(ngModel)]="query"
            name="ragQuery"
            placeholder="Search knowledge base (e.g. How does cosine similarity help RAG?)"
            class="flex-1 rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3.5 py-2 text-xs"
          />
          <select [(ngModel)]="collectionFilter" name="colFilter" class="rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs">
            <option value="ALL">All Collections</option>
            <option value="CORE_CURRICULUM">Core Curriculum</option>
            <option value="REFERENCE_GUIDES">Reference Guides</option>
            <option value="UPLOADED_MATERIALS">Uploaded Materials</option>
          </select>
          <button type="submit" class="px-4 py-2 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold">
            Semantic Search
          </button>
        </form>

        @if (companionService.ragResults().length > 0) {
          <div class="space-y-2.5 pt-2">
            <h3 class="text-xs font-bold uppercase tracking-wider text-neon-cyan">Top Retrieved Chunks</h3>
            @for (chunk of companionService.ragResults(); track $index) {
              <div class="p-3.5 rounded-xl bg-slate-50 dark:bg-slate-900/70 border border-borderBg-light dark:border-borderBg-dark text-xs space-y-1">
                <div class="flex flex-wrap items-center justify-between gap-2">
                  <span class="font-bold text-neon-cyan">{{ chunk.documentTitle }} · § {{ chunk.sectionTitle }}</span>
                  <span class="px-2 py-0.5 rounded-full bg-neon-emerald/15 text-neon-emerald font-semibold text-[10px]">
                    Relevance {{ (chunk.relevanceScore * 100).toFixed(0) }}%
                  </span>
                </div>
                <p class="text-slate-600 dark:text-slate-300 leading-relaxed">{{ chunk.snippet }}</p>
              </div>
            }
          </div>
        }
      </div>

      <!-- Upload Document / Add Note -->
      <div class="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
          <h3 class="text-sm font-bold">Upload Document (.md, .txt, .pdf, .docx, .pptx, Code)</h3>
          <input [(ngModel)]="uploadTitle" placeholder="Optional Document Title" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs" />
          <input [(ngModel)]="uploadTags" placeholder="Tags (e.g. rag, java, notes)" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs" />
          <input type="file" (change)="onFileSelected($event)" accept=".md,.txt,.pdf,.docx,.pptx,.java,.py,.ts,.js,.sql" class="text-xs block w-full" />
          <button type="button" (click)="uploadFile()" [disabled]="!selectedFile" class="px-4 py-2 rounded-xl bg-neon-cyan text-slate-950 text-xs font-semibold disabled:opacity-50">
            Ingest & Chunk File
          </button>
          @if (uploadStatus()) {
            <p class="text-xs text-neon-cyan">{{ uploadStatus() }}</p>
          }
        </div>

        <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
          <h3 class="text-sm font-bold">Add Markdown / Study Note</h3>
          <input [(ngModel)]="noteTitle" placeholder="Note Title" class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs" />
          <textarea [(ngModel)]="noteContent" rows="4" placeholder="## Section\nPaste Markdown study notes or documentation..." class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs"></textarea>
          <button type="button" (click)="saveNote()" class="px-4 py-2 rounded-xl bg-neon-violet text-white text-xs font-semibold">
            Index Note into Knowledge Base
          </button>
        </div>
      </div>

      <!-- Document Catalog -->
      <div class="glass-panel p-5 rounded-2xl border border-borderBg-light dark:border-borderBg-dark space-y-3">
        <h3 class="text-sm font-bold">Indexed Knowledge Sources ({{ companionService.ragDocuments().length }})</h3>
        <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
          @for (doc of companionService.ragDocuments(); track doc.id) {
            <div class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs flex items-center justify-between gap-2">
              <div class="min-w-0">
                <div class="font-bold truncate">{{ doc.title }}</div>
                <div class="text-[10px] text-slate-500">{{ doc.sourceType }} · {{ doc.collectionName }}</div>
              </div>
              <span [class]="'px-2 py-0.5 rounded-full text-[10px] font-semibold ' + (doc.approved ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-amber-500/20 text-amber-400')">
                {{ doc.approved ? 'Approved' : 'Pending Review' }}
              </span>
            </div>
          }
        </div>
      </div>
    </div>
  `
})
export class KnowledgeLibraryPanelComponent implements OnInit {
  companionService = inject(CompanionService);

  query = '';
  collectionFilter = 'ALL';
  uploadTitle = '';
  uploadTags = '';
  selectedFile: File | null = null;
  uploadStatus = signal<string>('');
  noteTitle = '';
  noteContent = '';

  ngOnInit(): void {
    this.companionService.loadRagDocuments(false);
  }

  search(e: Event): void {
    e.preventDefault();
    if (!this.query.trim()) return;
    this.companionService.searchRag(this.query, this.collectionFilter);
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile = input.files && input.files.length > 0 ? input.files[0] : null;
  }

  async uploadFile(): Promise<void> {
    if (!this.selectedFile) return;
    const res = await this.companionService.uploadRagFile(this.selectedFile, this.uploadTitle, 'UPLOADED_MATERIALS', this.uploadTags);
    this.uploadStatus.set(res.ok ? 'Document ingested & indexed cleanly! (Non-admin uploads await admin approval before public retrieval.)' : (res.message || 'Upload failed'));
    this.selectedFile = null;
  }

  async saveNote(): Promise<void> {
    if (!this.noteTitle.trim() || !this.noteContent.trim()) return;
    const ok = await this.companionService.ingestRagNote({
      title: this.noteTitle,
      collectionName: 'UPLOADED_MATERIALS',
      tags: 'user-note',
      content: this.noteContent
    });
    if (ok) {
      this.noteTitle = '';
      this.noteContent = '';
      this.uploadStatus.set('Markdown note indexed!');
    }
  }
}
