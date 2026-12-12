import { Component, OnInit, Output, EventEmitter, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { LearningService } from '../../services/learning.service';
import { AuthService } from '../../services/auth.service';
import { InterestService } from '../../services/interest.service';
import { CompanionService } from '../../services/companion.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { InterestCategory, Tool, NewsArticle } from '../../types';
import { environment } from '../../../environments/environment';

@Component({
  selector: 'app-admin-panel',
  standalone: true,
  imports: [CommonModule, FormsModule, GlassCardComponent, IconComponent],
  template: `
    <div class="space-y-8 animate-in fade-in duration-300">
      
      <!-- Page Header -->
      <div class="flex flex-col md:flex-row md:items-center justify-between pb-4 border-b border-borderBg-light dark:border-borderBg-dark gap-4">
        <div>
          <h2 class="text-xl font-bold flex items-center gap-2">
            <app-icon name="shield-alert" className="text-neon-cyan w-6 h-6"></app-icon> Administration Control Panel
          </h2>
          <p class="text-xs text-slate-400">Manage curated AI tool directories, broadcast news updates, and monitor microservices health.</p>
        </div>

        <div class="flex flex-wrap items-center gap-2">
          <button
            (click)="activeSubTab = 'tools'"
            [class]="'text-xs font-semibold px-4 py-2 rounded-xl border transition-all duration-300 ' + 
              (activeSubTab === 'tools' 
                ? 'bg-neon-cyan border-neon-cyan text-white shadow-neon-cyan' 
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-500 text-slate-400')"
          >
            Manage Tools
          </button>
          <button
            (click)="activeSubTab = 'news'"
            [class]="'text-xs font-semibold px-4 py-2 rounded-xl border transition-all duration-300 ' + 
              (activeSubTab === 'news' 
                ? 'bg-neon-violet border-neon-violet text-white shadow-neon-violet' 
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-500 text-slate-400')"
          >
            Manage Articles
          </button>
          <button
            (click)="activeSubTab = 'interests'; loadAdminInterests()"
            [class]="'text-xs font-semibold px-4 py-2 rounded-xl border transition-all duration-300 ' + 
              (activeSubTab === 'interests' 
                ? 'bg-amber-500 border-amber-500 text-white shadow-neon-cyan' 
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-500 text-slate-400')"
          >
            Manage Interests
          </button>
          <button
            (click)="activeSubTab = 'system'"
            [class]="'text-xs font-semibold px-4 py-2 rounded-xl border transition-all duration-300 ' + 
              (activeSubTab === 'system' 
                ? 'bg-neon-emerald border-neon-emerald text-white shadow-neon-emerald' 
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-500 text-slate-400')"
          >
            System Status
          </button>
          <button
            (click)="activeSubTab = 'companion'; loadCompanionAdmin()"
            [class]="'text-xs font-semibold px-4 py-2 rounded-xl border transition-all duration-300 ' + 
              (activeSubTab === 'companion' 
                ? 'bg-neon-cyan border-neon-cyan text-white shadow-neon-cyan' 
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-slate-500 text-slate-400')"
          >
            AI Companion Governance
          </button>
          <button
            type="button"
            (click)="setActivePage.emit('user-management')"
            class="text-xs font-semibold px-4 py-2 rounded-xl border border-neon-cyan/40 text-neon-cyan hover:bg-neon-cyan/10 transition-all duration-300"
          >
            User Management
          </button>
        </div>
      </div>

      <!-- Save Status Toast -->
      @if (saveStatus) {
        <div class="p-3 rounded-xl bg-neon-cyan/10 border border-neon-cyan/30 text-neon-cyan text-xs font-bold text-center">
          {{ saveStatus }}
        </div>
      }

      <!-- 1. MANAGE TOOLS SUBTAB -->
      @if (activeSubTab === 'tools') {
        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
          
          <!-- Add Tool Form -->
          <app-glass-card customClass="lg:col-span-1 space-y-4">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="plus" className="w-4 h-4 text-neon-cyan"></app-icon> Add New AI Tool
            </h3>
            
            <form (submit)="handleSubmitTool($event)" class="space-y-3">
              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Tool Name</label>
                <input
                  type="text"
                  [(ngModel)]="newTool.name"
                  name="toolName"
                  required
                  placeholder="e.g. Cursor IDE"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Category</label>
                <select
                  [(ngModel)]="newTool.category"
                  name="toolCategory"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                >
                  <option value="LLMs">LLMs</option>
                  <option value="AI Image Generation">AI Image Generation</option>
                  <option value="AI Video Generation">AI Video Generation</option>
                  <option value="AI Audio Generation">AI Audio Generation</option>
                  <option value="Vector Databases">Vector Databases</option>
                  <option value="RAG Frameworks">RAG Frameworks</option>
                  <option value="AI Agents">AI Agents</option>
                  <option value="AI Deployment">AI Deployment</option>
                  <option value="AI Productivity">AI Productivity</option>
                </select>
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Pricing Tier</label>
                <select
                  [(ngModel)]="newTool.pricing"
                  name="toolPricing"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                >
                  <option value="FREE">FREE</option>
                  <option value="FREEMIUM">FREEMIUM</option>
                  <option value="PAID">PAID</option>
                  <option value="OPEN_SOURCE">OPEN_SOURCE</option>
                </select>
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Description</label>
                <textarea
                  [(ngModel)]="newTool.description"
                  name="toolDescription"
                  rows="3"
                  required
                  placeholder="Explain capabilities and key strengths..."
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                ></textarea>
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Website URL</label>
                <input
                  type="url"
                  [(ngModel)]="newTool.websiteLink"
                  name="toolWebsite"
                  required
                  placeholder="https://..."
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Key Features (comma separated)</label>
                <input
                  type="text"
                  [(ngModel)]="newTool.features"
                  name="toolFeatures"
                  placeholder="Code edits, Agent mode, Chat"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>

              <button
                type="submit"
                class="w-full py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white font-semibold text-xs shadow-neon-cyan hover:scale-102 active:scale-98 transition-all mt-2"
              >
                Create Catalog Entry
              </button>
            </form>
          </app-glass-card>

          <!-- Current Tools List -->
          <div class="lg:col-span-2 space-y-3">
            <h3 class="font-bold text-base flex items-center justify-between">
              <span>Catalog Catalog Entries ({{ learningService.tools().length }})</span>
            </h3>
            
            <div class="space-y-2 max-h-[600px] overflow-y-auto pr-1">
              @for (tool of learningService.tools(); track tool.id) {
                <div class="flex items-center justify-between gap-3 p-3.5 glass-panel rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                  <div class="min-w-0">
                    <div class="flex flex-wrap items-center gap-2">
                      <h4 class="font-bold text-sm">{{ tool.name }}</h4>
                      <span class="text-[9px] uppercase font-bold text-neon-cyan bg-neon-cyan/10 px-2 py-0.5 rounded border border-neon-cyan/20">
                        {{ tool.category }}
                      </span>
                      <span class="text-[9px] text-slate-400 border border-borderBg-light dark:border-borderBg-dark px-1.5 py-0.5 rounded">
                        {{ tool.pricing }}
                      </span>
                    </div>
                    <p class="text-xs text-slate-500 dark:text-slate-400 line-clamp-1 mt-1">{{ tool.description }}</p>
                  </div>
                  <div class="flex items-center space-x-2 text-xs font-bold text-slate-400">
                    <span>★ {{ tool.communityRating.toFixed(1) }}</span>
                  </div>
                </div>
              }
            </div>
          </div>

        </div>
      }

      <!-- 2. MANAGE NEWS SUBTAB -->
      @if (activeSubTab === 'news') {
        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
          
          <!-- Add News Form -->
          <app-glass-card customClass="lg:col-span-1 space-y-4">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="plus" className="w-4 h-4 text-neon-violet"></app-icon> Publish AI News Update
            </h3>
            
            <form (submit)="handleSubmitArticle($event)" class="space-y-3">
              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Article Headline</label>
                <input
                  type="text"
                  [(ngModel)]="newArticle.title"
                  name="artTitle"
                  required
                  placeholder="e.g. OpenAI Releases GPT-5 Preliminary Technical Report"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-violet"
                />
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Category</label>
                <select
                  [(ngModel)]="newArticle.category"
                  name="artCategory"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-violet"
                >
                  <option value="Research">Research</option>
                  <option value="Products">Products</option>
                  <option value="Open Source">Open Source</option>
                  <option value="Regulations">Regulations</option>
                  <option value="General AI Updates">General AI Updates</option>
                </select>
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Source Name</label>
                <input
                  type="text"
                  [(ngModel)]="newArticle.source"
                  name="artSource"
                  required
                  placeholder="e.g. TechCrunch, VentureBeat, arXiv"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-violet"
                />
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Article URL</label>
                <input
                  type="url"
                  [(ngModel)]="newArticle.articleLink"
                  name="artLink"
                  required
                  placeholder="https://..."
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-violet"
                />
              </div>

              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Summary</label>
                <textarea
                  [(ngModel)]="newArticle.summary"
                  name="artSummary"
                  rows="3"
                  required
                  placeholder="Brief synopsis of the update..."
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-1.5 text-xs focus:outline-none focus:border-neon-violet"
                ></textarea>
              </div>

              <button
                type="submit"
                class="w-full py-2.5 rounded-xl bg-gradient-to-r from-neon-violet to-neon-rose text-white font-semibold text-xs shadow-neon-violet hover:scale-102 active:scale-98 transition-all mt-2"
              >
                Broadcast Update
              </button>
            </form>
          </app-glass-card>

          <!-- Current News Feed List -->
          <div class="lg:col-span-2 space-y-3">
            <h3 class="font-bold text-base">Published News Items ({{ learningService.news().length }})</h3>
            
            <div class="space-y-2 max-h-[600px] overflow-y-auto pr-1">
              @for (art of learningService.news(); track art.id) {
                <div class="p-3.5 glass-panel rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-1">
                  <div class="flex items-center justify-between">
                    <span class="text-[9px] uppercase font-bold text-neon-violet bg-neon-violet/10 px-2 py-0.5 rounded border border-neon-violet/20">
                      {{ art.category }}
                    </span>
                    <span class="text-[10px] text-slate-400">{{ formatDate(art.publishedDate) }}</span>
                  </div>
                  <h4 class="font-bold text-sm leading-snug">{{ art.title }}</h4>
                  <p class="text-xs text-slate-500 dark:text-slate-400 line-clamp-1">{{ art.summary }}</p>
                </div>
              }
            </div>
          </div>

        </div>
      }

      <!-- 4. MANAGE INTEREST CATEGORIES SUBTAB -->
      @if (activeSubTab === 'interests') {
        <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <app-glass-card customClass="lg:col-span-1 space-y-4">
            <h3 class="font-bold text-base flex items-center gap-2">
              <app-icon name="plus" className="w-4 h-4 text-neon-cyan"></app-icon>
              {{ editingInterestId ? 'Edit Interest Category' : 'Add Interest Category' }}
            </h3>
            <form (submit)="handleSaveInterest($event)" class="space-y-3">
              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Interest Name</label>
                <input
                  type="text"
                  required
                  [(ngModel)]="interestForm.name"
                  name="interestName"
                  placeholder="e.g. Multimodal AI"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                />
              </div>
              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Category Group</label>
                <select
                  [(ngModel)]="interestForm.categoryType"
                  name="interestGroup"
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                >
                  <option value="AI_LEARNING_TOPICS">AI Learning Topics</option>
                  <option value="TECHNICAL_LEARNING_RESOURCES">Technical Learning Resources</option>
                  <option value="LEARNING_MODULES">Learning Modules</option>
                </select>
              </div>
              <div>
                <label class="text-[11px] font-semibold text-slate-400 block">Description</label>
                <textarea
                  rows="3"
                  [(ngModel)]="interestForm.description"
                  name="interestDesc"
                  placeholder="Short description..."
                  class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs focus:outline-none focus:border-neon-cyan"
                ></textarea>
              </div>
              <div class="flex items-center gap-2">
                <button
                  type="submit"
                  class="flex-1 py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-semibold shadow-neon-cyan"
                >
                  {{ editingInterestId ? 'Update Interest' : 'Add Interest' }}
                </button>
                @if (editingInterestId) {
                  <button
                    type="button"
                    (click)="resetInterestForm()"
                    class="px-3 py-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-semibold text-slate-400"
                  >
                    Cancel
                  </button>
                }
              </div>
            </form>
          </app-glass-card>

          <app-glass-card customClass="lg:col-span-2 space-y-3">
            <h3 class="font-bold text-base">Interest Categories ({{ interestService.categories().length }})</h3>
            <div class="space-y-2 max-h-[480px] overflow-y-auto pr-1">
              @for (item of interestService.categories(); track item.id) {
                <div class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark flex items-center justify-between gap-3">
                  <div class="min-w-0">
                    <div class="flex items-center gap-2">
                      <span class="font-bold text-xs">{{ item.name }}</span>
                      <span
                        [class]="'text-[10px] font-bold px-2 py-0.5 rounded ' +
                          (item.active !== false ? 'bg-neon-emerald/15 text-neon-emerald' : 'bg-rose-500/15 text-rose-400')"
                      >
                        {{ item.active !== false ? 'Active' : 'Inactive' }}
                      </span>
                    </div>
                    <div class="text-[10px] text-neon-violet font-semibold mt-0.5">{{ item.categoryType }}</div>
                    @if (item.description) {
                      <p class="text-[11px] text-slate-400 truncate mt-0.5">{{ item.description }}</p>
                    }
                  </div>
                  <div class="flex items-center gap-1.5 shrink-0">
                    <button
                      type="button"
                      (click)="startEditInterest(item)"
                      class="px-2.5 py-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-[11px] font-semibold hover:border-neon-cyan text-slate-400 hover:text-neon-cyan"
                    >
                      Edit
                    </button>
                    <button
                      type="button"
                      (click)="toggleInterestActive(item)"
                      class="px-2.5 py-1.5 rounded-lg border border-borderBg-light dark:border-borderBg-dark text-[11px] font-semibold hover:border-amber-400 text-slate-400 hover:text-amber-400"
                    >
                      {{ item.active !== false ? 'Deactivate' : 'Activate' }}
                    </button>
                  </div>
                </div>
              }
            </div>
          </app-glass-card>
        </div>
      }

      <!-- 3. SYSTEM STATUS SUBTAB -->
      @if (activeSubTab === 'system') {
        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          @for (svc of microservices; track svc.name) {
            <app-glass-card customClass="space-y-3 border-l-4 border-neon-emerald">
              <div class="flex items-center justify-between">
                <span class="font-bold text-sm">{{ svc.name }}</span>
                <span class="text-[10px] text-neon-emerald bg-neon-emerald/10 border border-neon-emerald/20 px-2 py-0.5 rounded-full font-bold flex items-center gap-1">
                  <span class="w-1.5 h-1.5 rounded-full bg-neon-emerald animate-pulse"></span> {{ svc.status }}
                </span>
              </div>
              <div class="space-y-1 text-xs text-slate-400">
                <div class="flex justify-between">
                  <span>Port:</span>
                  <span class="font-mono text-neon-cyan font-semibold">{{ svc.port }}</span>
                </div>
                <div class="flex justify-between">
                  <span>Protocol:</span>
                  <span>{{ svc.protocol }}</span>
                </div>
                <div class="flex justify-between">
                  <span>Role:</span>
                  <span>{{ svc.role }}</span>
                </div>
              </div>
            </app-glass-card>
          }
        </div>
      }

      <!-- 4. AI COMPANION GOVERNANCE SUBTAB -->
      @if (activeSubTab === 'companion' && companionService.adminOverview(); as gov) {
        <div class="space-y-6">
          <!-- Usage & Cost Summary -->
          <div class="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <app-glass-card customClass="space-y-1">
              <span class="text-xs text-slate-400">Active LLM Provider</span>
              <div class="text-lg font-bold text-neon-cyan">{{ gov.providerStatus?.activeProvider?.toUpperCase() || 'NONE' }}</div>
              <div class="text-[11px] text-slate-500">{{ gov.providerStatus?.activeModel }}</div>
            </app-glass-card>
            <app-glass-card customClass="space-y-1">
              <span class="text-xs text-slate-400">Total Mentor Messages &amp; Tokens</span>
              <div class="text-lg font-bold">{{ gov.usage?.totalMessages }} msgs</div>
              <div class="text-[11px] text-slate-500">{{ gov.usage?.totalTokens }} tokens · \${{ gov.usage?.estimatedCostUsd }}</div>
            </app-glass-card>
            <app-glass-card customClass="space-y-1">
              <span class="text-xs text-slate-400">Pending AI Draft Questions</span>
              <div class="text-lg font-bold text-amber-400">{{ gov.draftAiQuestions?.length || 0 }}</div>
              <div class="text-[11px] text-slate-500">Require review before publication</div>
            </app-glass-card>
          </div>

          <!-- Feature Toggles -->
          <app-glass-card customClass="space-y-3">
            <h3 class="text-sm font-bold">Feature Toggles</h3>
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
              @for (t of gov.featureToggles; track t.featureKey) {
                <div class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark flex items-center justify-between gap-2">
                  <div>
                    <div class="font-bold">{{ t.featureKey }}</div>
                    <div class="text-[11px] text-slate-500">{{ t.description }}</div>
                  </div>
                  <button type="button" (click)="companionService.updateAdminToggle(t.featureKey, !t.enabled)" [class]="'px-3 py-1 rounded-lg font-semibold ' + (t.enabled ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-rose-500/20 text-rose-400')">
                    {{ t.enabled ? 'Enabled' : 'Disabled' }}
                  </button>
                </div>
              }
            </div>
          </app-glass-card>

          <!-- Prompt Templates -->
          <app-glass-card customClass="space-y-3">
            <h3 class="text-sm font-bold">Prompt Templates &amp; System Instructions</h3>
            <div class="space-y-2 text-xs">
              @for (tpl of gov.promptTemplates; track tpl.id) {
                <div class="p-3 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-1">
                  <div class="font-bold text-neon-cyan">{{ tpl.templateKey }} — {{ tpl.title }}</div>
                  <p class="text-slate-500">{{ tpl.systemPrompt }}</p>
                </div>
              }
            </div>
          </app-glass-card>

          <!-- RAG Document Approval & AI Draft Queue -->
          <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <app-glass-card customClass="space-y-3">
              <h3 class="text-sm font-bold">RAG Document Approvals ({{ gov.ragDocuments?.length || 0 }})</h3>
              <div class="space-y-2 max-h-72 overflow-y-auto text-xs">
                @for (doc of gov.ragDocuments; track doc.id) {
                  <div class="p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark flex items-center justify-between gap-2">
                    <span class="truncate font-medium">{{ doc.title }} ({{ doc.sourceType }})</span>
                    <button type="button" (click)="companionService.updateRagApproval(doc.id, !doc.approved)" [class]="'px-2.5 py-1 rounded-lg shrink-0 font-semibold ' + (doc.approved ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-amber-500/20 text-amber-400')">
                      {{ doc.approved ? 'Approved' : 'Approve' }}
                    </button>
                  </div>
                }
              </div>
            </app-glass-card>

            <app-glass-card customClass="space-y-3">
              <h3 class="text-sm font-bold">AI Draft Assessment Questions</h3>
              <div class="space-y-2 max-h-72 overflow-y-auto text-xs">
                @for (dq of gov.draftAiQuestions; track dq.id) {
                  <div class="p-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark space-y-1.5">
                    <div class="font-semibold">{{ dq.question }}</div>
                    <div class="flex gap-2">
                      <button type="button" (click)="companionService.publishAiQuestion(dq.id, true)" class="px-2.5 py-1 rounded bg-neon-emerald/20 text-neon-emerald font-semibold">Approve &amp; Publish</button>
                      <button type="button" (click)="companionService.publishAiQuestion(dq.id, false)" class="px-2.5 py-1 rounded bg-rose-500/20 text-rose-400 font-semibold">Reject</button>
                    </div>
                  </div>
                } @empty {
                  <p class="text-slate-500">No pending AI draft questions.</p>
                }
              </div>
            </app-glass-card>
          </div>
        </div>
      }

    </div>
  `
})
export class AdminPanelComponent implements OnInit {
  @Output() setActivePage = new EventEmitter<string>();

  learningService = inject(LearningService);
  authService = inject(AuthService);
  interestService = inject(InterestService);
  companionService = inject(CompanionService);

  activeSubTab: 'tools' | 'news' | 'interests' | 'system' | 'companion' = 'tools';
  saveStatus: string | null = null;
  editingInterestId: number | null = null;

  interestForm = {
    name: '',
    description: '',
    categoryType: 'AI_LEARNING_TOPICS'
  };

  async ngOnInit(): Promise<void> {
    await this.loadAdminInterests();
  }

  async loadAdminInterests(): Promise<void> {
    await this.interestService.loadAllInterestsAdmin();
  }

  async loadCompanionAdmin(): Promise<void> {
    await this.companionService.loadAdminOverview();
  }

  startEditInterest(item: InterestCategory): void {
    this.editingInterestId = item.id;
    this.interestForm = {
      name: item.name,
      description: item.description || '',
      categoryType: item.categoryType
    };
  }

  resetInterestForm(): void {
    this.editingInterestId = null;
    this.interestForm = { name: '', description: '', categoryType: 'AI_LEARNING_TOPICS' };
  }

  async handleSaveInterest(e: Event): Promise<void> {
    e.preventDefault();
    const res = this.editingInterestId
      ? await this.interestService.updateInterest(this.editingInterestId, this.interestForm)
      : await this.interestService.createInterest({ ...this.interestForm, active: true });
    this.saveStatus = res.message;
    if (res.success) {
      this.resetInterestForm();
    }
    setTimeout(() => { this.saveStatus = null; }, 4000);
  }

  async toggleInterestActive(item: InterestCategory): Promise<void> {
    const res = await this.interestService.updateInterest(item.id, { active: item.active === false });
    this.saveStatus = res.message;
    setTimeout(() => { this.saveStatus = null; }, 3500);
  }

  newTool = {
    name: '',
    category: 'LLMs',
    description: '',
    websiteLink: '',
    playgroundLink: '',
    apiDocsLink: '',
    pricing: 'FREE' as Tool['pricing'],
    features: '',
    tags: '',
    popularityScore: 8.5,
    communityRating: 4.5
  };

  newArticle = {
    title: '',
    summary: '',
    aiSummary: '',
    source: '',
    category: 'General AI Updates',
    articleLink: '',
    tags: ''
  };

  readonly microservices = [
    { name: 'Eureka Discovery Server', port: '8761', protocol: 'HTTP', role: 'Service Registry', status: 'Online' },
    { name: 'API Gateway Service', port: '8080', protocol: 'HTTP / Spring Cloud Gateway', role: 'Reverse Proxy & Routing', status: 'Online' },
    { name: 'Auth Service', port: '8081', protocol: 'HTTP / JWT / Spring Security', role: 'Authentication & Users', status: 'Online' },
    { name: 'Learning Service', port: '8082', protocol: 'HTTP / JPA / Spring Data', role: 'Roadmaps & Quizzes', status: 'Online' },
    { name: 'Tools & News Service', port: '8083', protocol: 'HTTP / JPA / SSE Stream', role: 'Catalog & News Feed', status: 'Online' },
    { name: 'Social Image Service', port: '8084', protocol: 'HTTP / Express / Canvas', role: 'Social Banner Generator', status: 'Online' },
    { name: 'MySQL Database', port: '3306', protocol: 'MySQL Protocol / TCP', role: 'Persistent Storage', status: 'Active' },
    { name: 'Angular Frontend UI', port: '5173 / 4200', protocol: 'HTTP / Modern Angular', role: 'Single Page Application', status: 'Active' }
  ];

  formatDate(dateStr: string): string {
    return new Date(dateStr).toLocaleDateString();
  }

  async handleSubmitTool(e: Event): Promise<void> {
    e.preventDefault();
    this.saveStatus = 'Saving Tool...';

    try {
      const token = localStorage.getItem('ai_token');
      const response = await fetch(`${environment.apiBaseUrl}/tools`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(this.newTool)
      });
      if (response.ok) {
        this.saveStatus = 'Tool saved to Backend database successfully!';
      } else {
        throw new Error('Backend failed');
      }
    } catch {
      const simulatedTool: Tool = {
        id: this.learningService.tools().length + 1,
        ...this.newTool,
        createdAt: new Date().toISOString()
      };
      this.learningService.tools.update(prev => [simulatedTool, ...prev]);
      this.saveStatus = 'Tool added to client catalog (Simulation Mode).';
    }

    this.newTool = {
      name: '',
      category: 'LLMs',
      description: '',
      websiteLink: '',
      playgroundLink: '',
      apiDocsLink: '',
      pricing: 'FREE',
      features: '',
      tags: '',
      popularityScore: 8.5,
      communityRating: 4.5
    };
    setTimeout(() => { this.saveStatus = null; }, 4000);
  }

  async handleSubmitArticle(e: Event): Promise<void> {
    e.preventDefault();
    this.saveStatus = 'Publishing Update...';

    try {
      const token = localStorage.getItem('ai_token');
      const response = await fetch(`${environment.apiBaseUrl}/news`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify(this.newArticle)
      });
      if (response.ok) {
        this.saveStatus = 'Article published to backend databases successfully!';
      } else {
        throw new Error('Backend failed');
      }
    } catch {
      const simulatedArticle: NewsArticle = {
        id: this.learningService.news().length + 1,
        ...this.newArticle,
        publishedDate: new Date().toISOString(),
        createdAt: new Date().toISOString()
      };
      this.learningService.news.update(prev => [simulatedArticle, ...prev]);
      this.saveStatus = 'Update published successfully (Simulation Mode).';
    }

    this.newArticle = {
      title: '',
      summary: '',
      aiSummary: '',
      source: '',
      category: 'General AI Updates',
      articleLink: '',
      tags: ''
    };
    setTimeout(() => { this.saveStatus = null; }, 4000);
  }
}
