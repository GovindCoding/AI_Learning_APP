import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CyberIntelligenceService } from '../../services/cyber-intelligence.service';
import { GlassCardComponent } from '../../components/glass-card/glass-card.component';
import { IconComponent } from '../../components/icon/icon.component';
import { AiThreatLandscapeItem, CyberIncident, CyberSeverity } from '../../types';
import { CYBER_SECTIONS, TRUSTED_CYBER_SOURCES } from '../../utils/cyber-mock-data';

@Component({
  selector: 'app-cyber-attack-intelligence',
  standalone: true,
  imports: [CommonModule, FormsModule, GlassCardComponent, IconComponent],
  template: `
    <div class="space-y-6 animate-in fade-in duration-300">

      <!-- Top Threat Intelligence Banner -->
      <app-glass-card customClass="p-6 bg-gradient-to-r from-rose-500/10 via-neon-violet/10 to-neon-cyan/5 border border-rose-500/20">
        <div class="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
          <div class="space-y-2 max-w-3xl">
            <div class="flex flex-wrap items-center gap-2.5">
              <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-rose-500/15 border border-rose-500/30 text-[10px] font-bold text-rose-500 uppercase tracking-wider">
                <app-icon name="shield-alert" className="w-3.5 h-3.5"></app-icon>
                Cyber Attack Intelligence
              </span>
              <span
                [class]="'inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border text-[10px] font-bold tracking-wide ' +
                  (cyberService.backendConnected()
                    ? 'bg-emerald-500/10 border-emerald-500/25 text-neon-emerald'
                    : 'bg-neon-cyan/10 border-neon-cyan/25 text-neon-cyan')"
              >
                <span [class]="'w-1.5 h-1.5 rounded-full ' + (cyberService.backendConnected() ? 'bg-neon-emerald animate-pulse' : 'bg-neon-cyan')"></span>
                {{ cyberService.backendConnected() ? 'LIVE BACKEND FEEDS ACTIVE' : 'VERIFIED BASELINE INTELLIGENCE' }}
              </span>
              <span class="text-[11px] text-slate-400">
                Sources: CISA · NIST · CERT-In · MIT
              </span>
            </div>

            <h2 class="text-2xl md:text-3xl font-extrabold tracking-tight bg-gradient-to-r from-slate-900 to-slate-700 dark:from-white dark:to-slate-300 bg-clip-text text-transparent">
              Global Cyber Threat &amp; AI Attack Intelligence
            </h2>
            <p class="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
              Monitor verified cyberattack incidents, actively exploited zero-days, ransomware campaigns, supply chain compromises, and emerging AI-driven threats—classified with CVSS, MITRE ATT&amp;CK / ATLAS references, and defensive actions.
            </p>
          </div>

          <div class="flex flex-wrap items-center gap-3 shrink-0">
            <button
              (click)="showAiLandscapePanel = !showAiLandscapePanel"
              [class]="'flex items-center gap-2 px-4 py-2.5 rounded-xl border text-xs font-bold transition-all duration-300 ' +
                (showAiLandscapePanel
                  ? 'bg-neon-violet text-white border-neon-violet shadow-neon-violet'
                  : 'bg-neon-violet/10 border-neon-violet/30 text-neon-violet hover:bg-neon-violet/20')"
            >
              <app-icon name="cpu" className="w-4 h-4"></app-icon>
              <span>AI Threat Landscape (11)</span>
            </button>

            <button
              (click)="showOnlyBookmarks = !showOnlyBookmarks"
              [class]="'flex items-center gap-2 px-4 py-2.5 rounded-xl border text-xs font-bold transition-all duration-300 ' +
                (showOnlyBookmarks
                  ? 'bg-neon-cyan/15 border-neon-cyan text-neon-cyan shadow-neon-cyan'
                  : 'bg-white/70 dark:bg-slate-900 border-borderBg-light dark:border-borderBg-dark text-slate-500 hover:text-neon-cyan hover:border-neon-cyan/30')"
            >
              <app-icon name="bookmark" [className]="'w-4 h-4 ' + (showOnlyBookmarks ? 'fill-current' : '')"></app-icon>
              <span>Watchlist ({{ cyberService.bookmarkedIds().length }})</span>
            </button>

            <button
              (click)="handleSyncFeeds()"
              [disabled]="cyberService.syncing()"
              class="flex items-center gap-2 px-4 py-2.5 rounded-xl bg-gradient-to-r from-rose-500 to-neon-violet text-white font-bold text-xs shadow-lg hover:scale-105 active:scale-95 transition-all disabled:opacity-50"
            >
              <app-icon name="refresh-cw" [className]="'w-4 h-4 ' + (cyberService.syncing() ? 'animate-spin' : '')"></app-icon>
              <span>{{ cyberService.syncing() ? 'Syncing...' : 'Sync Feeds' }}</span>
            </button>
          </div>
        </div>
      </app-glass-card>

      <!-- Toast Feedback -->
      @if (toast) {
        <div
          [class]="'p-3 rounded-xl border text-xs font-bold text-center transition-all ' +
            (toast.type === 'success'
              ? 'bg-emerald-500/10 border-emerald-500/30 text-neon-emerald'
              : 'bg-neon-cyan/10 border-neon-cyan/30 text-neon-cyan')"
        >
          {{ toast.message }}
        </div>
      }

      <!-- Executive Metrics & Severity Strip -->
      <div class="grid grid-cols-2 md:grid-cols-5 gap-4">
        <app-glass-card customClass="p-4 flex items-center space-x-3">
          <div class="p-2.5 bg-neon-cyan/10 border border-neon-cyan/20 rounded-xl text-neon-cyan">
            <app-icon name="shield" className="w-5 h-5"></app-icon>
          </div>
          <div>
            <span class="text-[10px] font-bold text-slate-400 block uppercase tracking-wider">Tracked Advisories</span>
            <span class="text-xl font-extrabold">{{ cyberService.incidents().length }}</span>
          </div>
        </app-glass-card>

        <app-glass-card customClass="p-4 flex items-center space-x-3 cursor-pointer" (click)="toggleSeverityQuick('Critical')">
          <div class="p-2.5 bg-rose-500/10 border border-rose-500/20 rounded-xl text-rose-500">
            <app-icon name="alert-circle" className="w-5 h-5"></app-icon>
          </div>
          <div>
            <span class="text-[10px] font-bold text-slate-400 block uppercase tracking-wider">Critical</span>
            <span class="text-xl font-extrabold text-rose-500">{{ countBySeverity('Critical') }}</span>
          </div>
        </app-glass-card>

        <app-glass-card customClass="p-4 flex items-center space-x-3 cursor-pointer" (click)="toggleSeverityQuick('High')">
          <div class="p-2.5 bg-orange-500/10 border border-orange-500/20 rounded-xl text-orange-500">
            <app-icon name="flame" className="w-5 h-5"></app-icon>
          </div>
          <div>
            <span class="text-[10px] font-bold text-slate-400 block uppercase tracking-wider">High Severity</span>
            <span class="text-xl font-extrabold text-orange-500">{{ countBySeverity('High') }}</span>
          </div>
        </app-glass-card>

        <app-glass-card customClass="p-4 flex items-center space-x-3 cursor-pointer" (click)="toggleAiQuick()">
          <div class="p-2.5 bg-neon-violet/10 border border-neon-violet/20 rounded-xl text-neon-violet">
            <app-icon name="cpu" className="w-5 h-5"></app-icon>
          </div>
          <div>
            <span class="text-[10px] font-bold text-slate-400 block uppercase tracking-wider">AI-Related</span>
            <span class="text-xl font-extrabold text-neon-violet">{{ aiRelatedCount }}</span>
          </div>
        </app-glass-card>

        <app-glass-card customClass="p-4 flex items-center space-x-3">
          <div class="p-2.5 bg-emerald-500/10 border border-emerald-500/20 rounded-xl text-neon-emerald">
            <app-icon name="shield-check" className="w-5 h-5"></app-icon>
          </div>
          <div>
            <span class="text-[10px] font-bold text-slate-400 block uppercase tracking-wider">Trusted Feeds</span>
            <span class="text-xl font-extrabold">{{ trustedSources.length }} Active</span>
          </div>
        </app-glass-card>
      </div>

      <!-- Trusted News & Intelligence Sources Strip -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
        @for (src of trustedSources; track src.id) {
          <div
            (click)="toggleSourceQuick(src.id)"
            [class]="'glass-panel rounded-2xl p-3.5 cursor-pointer transition-all duration-300 border ' +
              (selectedSource === src.id
                ? 'border-neon-cyan bg-neon-cyan/5 shadow-neon-cyan'
                : 'border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/30')"
          >
            <div class="flex items-center justify-between mb-1">
              <div class="flex items-center gap-2">
                <span class="px-2 py-0.5 rounded-md text-[10px] font-extrabold bg-neon-cyan/10 text-neon-cyan border border-neon-cyan/20">
                  {{ src.name }}
                </span>
                <span class="text-[11px] font-bold text-slate-500 dark:text-slate-400">{{ countBySource(src.id) }} items</span>
              </div>
              <a
                [href]="src.url"
                target="_blank"
                rel="noopener noreferrer"
                (click)="$event.stopPropagation()"
                class="text-slate-400 hover:text-neon-cyan transition-colors"
                [title]="'Open official ' + src.name + ' portal'"
              >
                <app-icon name="external-link" className="w-3.5 h-3.5"></app-icon>
              </a>
            </div>
            <p class="text-[11px] font-semibold truncate">{{ src.fullName }}</p>
            <p class="text-[10px] text-slate-400 line-clamp-1 mt-0.5">{{ src.description }}</p>
          </div>
        }
      </div>

      <!-- 10 Required Threat Intelligence Sections Navigation -->
      <div class="space-y-2">
        <div class="flex items-center justify-between">
          <span class="text-[11px] font-bold uppercase tracking-wider text-slate-400">Intelligence Sections (10 Categories)</span>
          @if (hasActiveFilters) {
            <button
              (click)="resetFilters()"
              class="text-xs font-bold text-rose-500 hover:underline flex items-center gap-1"
            >
              <app-icon name="x" className="w-3.5 h-3.5"></app-icon>
              <span>Reset All Filters</span>
            </button>
          }
        </div>
        <div class="flex items-center gap-2 overflow-x-auto pb-2">
          @for (sec of sections; track sec) {
            <button
              (click)="selectSection(sec)"
              [class]="'text-xs font-semibold px-3.5 py-2 rounded-xl border whitespace-nowrap transition-all duration-200 flex items-center gap-1.5 ' +
                (selectedSection === sec
                  ? 'bg-gradient-to-r from-neon-cyan to-neon-violet text-white border-transparent shadow-neon-cyan'
                  : 'border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/40 text-slate-500 dark:text-slate-400 bg-white/40 dark:bg-slate-900/30')"
            >
              <span>{{ sec }}</span>
              <span
                [class]="'text-[10px] px-1.5 py-0.2 rounded-full ' +
                  (selectedSection === sec ? 'bg-white/20 text-white' : 'bg-slate-200/70 dark:bg-slate-800 text-slate-500')"
              >
                {{ countBySection(sec) }}
              </span>
            </button>
          }
        </div>
      </div>

      <!-- Dedicated AI-Powered Cyberattack Intelligence Panel -->
      @if (showAiLandscapePanel || selectedSection === 'AI-Powered Cyberattacks') {
        <app-glass-card customClass="p-6 border border-neon-violet/30 bg-gradient-to-br from-neon-violet/10 via-transparent to-neon-cyan/5 space-y-5">
          <div class="flex flex-col md:flex-row md:items-center justify-between gap-4 border-b border-borderBg-light dark:border-borderBg-dark pb-4">
            <div>
              <div class="flex items-center gap-2">
                <app-icon name="cpu" className="w-5 h-5 text-neon-violet"></app-icon>
                <h3 class="text-lg font-extrabold">AI-Powered Cyberattack Intelligence &amp; Threat Landscape</h3>
              </div>
              <p class="text-xs text-slate-500 dark:text-slate-400 mt-1">
                Tracking how generative AI and autonomous agents transform cyber operations—clearly distinguishing <span class="font-bold text-rose-500">Confirmed Incidents</span> from <span class="font-bold text-amber-500">Emerging Threats</span> and <span class="font-bold text-neon-violet">Theoretical Risks</span>.
              </p>
            </div>

            <div class="flex flex-wrap items-center gap-2">
              @for (statusOpt of aiStatusFilters; track statusOpt.id) {
                <button
                  (click)="selectedAiLandscapeStatus = statusOpt.id"
                  [class]="'text-[11px] font-bold px-3 py-1.5 rounded-lg border transition-all ' +
                    (selectedAiLandscapeStatus === statusOpt.id
                      ? 'bg-neon-violet text-white border-neon-violet'
                      : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:border-neon-violet/40')"
                >
                  {{ statusOpt.label }}
                </button>
              }
            </div>
          </div>

          <!-- How AI is Changing the Threat Landscape Summary Strip -->
          <div class="grid grid-cols-1 md:grid-cols-3 gap-3">
            <div class="p-3.5 rounded-xl bg-white/60 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark">
              <span class="text-[10px] font-extrabold uppercase tracking-wider text-rose-500">1. Velocity &amp; Scale</span>
              <p class="text-xs text-slate-600 dark:text-slate-300 mt-1">
                LLMs automate spearphishing localization, OSINT profiling, and vulnerability patch-diffing, shrinking time-to-exploit.
              </p>
            </div>
            <div class="p-3.5 rounded-xl bg-white/60 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark">
              <span class="text-[10px] font-extrabold uppercase tracking-wider text-amber-500">2. Synthetic Deception</span>
              <p class="text-xs text-slate-600 dark:text-slate-300 mt-1">
                Real-time voice cloning and deepfake video compromise executive approvals and helpdesk identity checks.
              </p>
            </div>
            <div class="p-3.5 rounded-xl bg-white/60 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark">
              <span class="text-[10px] font-extrabold uppercase tracking-wider text-neon-violet">3. New AI Attack Surface</span>
              <p class="text-xs text-slate-600 dark:text-slate-300 mt-1">
                Prompt injection, RAG data exfiltration, tool-calling agent hijacking, model poisoning, and exposed ML clusters.
              </p>
            </div>
          </div>

          <!-- 11 AI Threat Vector Cards -->
          <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
            @for (item of filteredAiLandscape; track item.id) {
              <div class="p-4 rounded-2xl bg-white/75 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark hover:border-neon-violet/40 transition-all flex flex-col justify-between gap-3">
                <div class="space-y-2">
                  <div class="flex items-center justify-between gap-2">
                    <span [class]="getThreatStatusClass(item.status)">
                      {{ formatThreatStatus(item.status) }}
                    </span>
                    <span [class]="getSeverityBadgeClass(item.severity)">
                      {{ item.severity }}
                    </span>
                  </div>

                  <h4 class="font-bold text-sm leading-snug">{{ item.topic }}</h4>
                  <p class="text-xs text-slate-500 dark:text-slate-400 leading-relaxed">
                    {{ item.howAiChanges }}
                  </p>

                  <div class="space-y-1 pt-1 text-[11px]">
                    <div><span class="font-semibold text-slate-400">Targets:</span> {{ item.targetSystems }}</div>
                    <div><span class="font-semibold text-slate-400">Ref:</span> <span class="text-neon-cyan font-mono text-[10px]">{{ item.mitreRef }}</span></div>
                    <div><span class="font-semibold text-slate-400">Grounded In:</span> {{ item.evidenceSource }}</div>
                  </div>
                </div>

                <div class="pt-2 border-t border-borderBg-light dark:border-borderBg-dark">
                  <span class="text-[10px] font-bold uppercase tracking-wider text-neon-emerald block mb-1">Key Defenses</span>
                  <ul class="space-y-1">
                    @for (def of item.defensiveActions; track def) {
                      <li class="text-[11px] text-slate-500 dark:text-slate-400 flex items-start gap-1.5">
                        <app-icon name="check" className="w-3 h-3 text-neon-emerald shrink-0 mt-0.5"></app-icon>
                        <span>{{ def }}</span>
                      </li>
                    }
                  </ul>
                </div>
              </div>
            }
          </div>
        </app-glass-card>
      }

      <!-- Comprehensive Search & Multi-Dimensional Filter Controls -->
      <app-glass-card customClass="p-4 space-y-4">
        <div class="flex flex-col lg:flex-row lg:items-center gap-3">
          <!-- Search Bar -->
          <div class="relative flex-1">
            <app-icon name="search" className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-400"></app-icon>
            <input
              type="text"
              [(ngModel)]="searchQuery"
              placeholder="Search cyberattacks, CVE-IDs, organizations, technologies, MITRE techniques, or tags..."
              class="w-full bg-slate-100 dark:bg-slate-900/60 border border-borderBg-light dark:border-borderBg-dark rounded-xl pl-10 pr-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan transition-colors"
            />
          </div>

          <!-- Sort -->
          <div class="flex items-center gap-2 shrink-0">
            <span class="text-xs font-semibold text-slate-400">Sort:</span>
            <select
              [(ngModel)]="sortBy"
              class="bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="publishedAt">Latest Published</option>
              <option value="severity">Highest Severity</option>
              <option value="cvssScore">Highest CVSS Score</option>
            </select>
          </div>
        </div>

        <!-- 6 Filter Dropdowns (plus Category strip above = all 7 required filters) -->
        <div class="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-3">
          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">Severity</label>
            <select
              [(ngModel)]="selectedSeverity"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Severities</option>
              @for (sev of severities; track sev) {
                <option [value]="sev">{{ sev }}</option>
              }
            </select>
          </div>

          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">Publication Date</label>
            <select
              [(ngModel)]="selectedDateRange"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Time</option>
              <option value="24H">Last 24 Hours</option>
              <option value="7D">Last 7 Days</option>
              <option value="30D">Last 30 Days</option>
              <option value="90D">Last 90 Days</option>
              <option value="2024_PLUS">2024 – Present</option>
            </select>
          </div>

          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">Technology</label>
            <select
              [(ngModel)]="selectedTechnology"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Technologies</option>
              @for (tech of availableTechnologies; track tech) {
                <option [value]="tech">{{ tech }}</option>
              }
            </select>
          </div>

          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">Industry</label>
            <select
              [(ngModel)]="selectedIndustry"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Industries</option>
              @for (ind of availableIndustries; track ind) {
                <option [value]="ind">{{ ind }}</option>
              }
            </select>
          </div>

          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">AI-Related Attacks</label>
            <select
              [(ngModel)]="selectedAiFilter"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Threats</option>
              <option value="AI_ONLY">AI-Related Only</option>
              <option value="NON_AI">Non-AI Only</option>
            </select>
          </div>

          <div>
            <label class="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-1">News Source</label>
            <select
              [(ngModel)]="selectedSource"
              class="w-full bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-2 text-xs font-semibold focus:outline-none focus:border-neon-cyan"
            >
              <option value="All">All Trusted Sources</option>
              @for (src of availableSources; track src) {
                <option [value]="src">{{ src }}</option>
              }
            </select>
          </div>
        </div>
      </app-glass-card>

      <!-- Results Header -->
      <div class="flex items-center justify-between text-xs text-slate-400">
        <span>
          Showing <strong class="text-slate-800 dark:text-slate-200">{{ filteredIncidents.length }}</strong> intelligence {{ filteredIncidents.length === 1 ? 'item' : 'items' }}
          @if (selectedSection !== 'Latest Cyber Attack News') {
            in <strong class="text-neon-cyan">{{ selectedSection }}</strong>
          }
        </span>
        <span>Last checked: {{ formatDateTime(cyberService.lastSyncedAt()) }}</span>
      </div>

      <!-- Cybersecurity News & Incidents Grid -->
      @if (filteredIncidents.length > 0) {
        <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-6">
          @for (item of filteredIncidents; track item.id) {
            <app-glass-card customClass="flex flex-col justify-between border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/40 group h-full">
              <div class="space-y-3">
                <!-- Card Top Badges -->
                <div class="flex items-start justify-between gap-2">
                  <div class="flex flex-wrap items-center gap-1.5">
                    <span [class]="getSeverityBadgeClass(item.severity)">
                      {{ item.severity }}
                    </span>
                    <span class="text-[10px] font-bold px-2 py-0.5 rounded bg-neon-cyan/10 border border-neon-cyan/20 text-neon-cyan uppercase tracking-wider">
                      {{ item.source }}
                    </span>
                    @if (item.aiRelated) {
                      <span class="inline-flex items-center gap-1 text-[10px] font-bold px-2 py-0.5 rounded bg-neon-violet/15 border border-neon-violet/30 text-neon-violet uppercase tracking-wider">
                        <app-icon name="cpu" className="w-3 h-3"></app-icon>
                        AI-Related
                      </span>
                    }
                  </div>

                  <button
                    (click)="cyberService.toggleBookmark(item.id)"
                    [class]="'p-1.5 rounded-lg border transition-colors shrink-0 ' +
                      (isBookmarked(item.id)
                        ? 'text-neon-cyan border-neon-cyan/40 bg-neon-cyan/10'
                        : 'border-borderBg-light dark:border-borderBg-dark text-slate-400 hover:text-neon-cyan')"
                    title="Save to Watchlist"
                  >
                    <app-icon name="bookmark" [className]="'w-3.5 h-3.5 ' + (isBookmarked(item.id) ? 'fill-current' : '')"></app-icon>
                  </button>
                </div>

                <!-- Category & Threat Status & Timestamp -->
                <div class="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                  <span class="font-semibold text-slate-500 dark:text-slate-400">
                    {{ item.threatCategory }}
                  </span>
                  <span [class]="getThreatStatusClass(item.threatStatus)">
                    {{ formatThreatStatus(item.threatStatus) }}
                  </span>
                </div>

                <!-- Headline -->
                <h3
                  (click)="openIncidentDrawer(item)"
                  class="font-bold text-base leading-snug group-hover:text-neon-cyan transition-colors cursor-pointer"
                >
                  {{ item.headline }}
                </h3>

                <!-- Short Description -->
                <p class="text-xs text-slate-500 dark:text-slate-400 leading-relaxed line-clamp-3">
                  {{ item.summary }}
                </p>

                <!-- Technical & Impact Metadata -->
                <div class="p-3 rounded-xl bg-slate-100/70 dark:bg-slate-900/50 border border-borderBg-light dark:border-borderBg-dark space-y-1.5 text-[11px]">
                  <div class="flex items-center gap-1.5 text-slate-400">
                    <app-icon [name]="hasClockTime(item.publishedAt) ? 'clock' : 'calendar'" className="w-3.5 h-3.5 shrink-0"></app-icon>
                    <span>{{ formatDateTime(item.publishedAt) }}</span>
                  </div>

                  @if (item.affectedOrganization || item.affectedIndustry) {
                    <div class="flex items-start gap-1.5">
                      <span class="font-semibold text-slate-400 shrink-0">Target / Sector:</span>
                      <span class="text-slate-700 dark:text-slate-200 line-clamp-1">
                        {{ item.affectedOrganization || item.affectedIndustry }}
                        @if (item.affectedOrganization && item.affectedIndustry) {
                          · {{ item.affectedIndustry }}
                        }
                      </span>
                    </div>
                  }

                  @if (item.affectedTechnology) {
                    <div class="flex items-start gap-1.5">
                      <span class="font-semibold text-slate-400 shrink-0">Platform:</span>
                      <span class="text-slate-700 dark:text-slate-200 line-clamp-1">{{ item.affectedTechnology }}</span>
                    </div>
                  }

                  @if (item.cveIds || item.cvssScore !== undefined) {
                    <div class="flex flex-wrap items-center gap-2 pt-0.5">
                      @if (item.cveIds) {
                        <span class="font-mono text-[10px] font-bold px-2 py-0.5 rounded bg-rose-500/10 border border-rose-500/20 text-rose-500">
                          {{ item.cveIds }}
                        </span>
                      }
                      @if (item.cvssScore !== undefined && item.cvssScore !== null) {
                        <span class="font-mono text-[10px] font-bold px-2 py-0.5 rounded bg-amber-500/10 border border-amber-500/20 text-amber-500">
                          CVSS {{ item.cvssScore.toFixed(1) }}
                        </span>
                      }
                    </div>
                  }
                </div>

                <!-- Tags -->
                @if (getTags(item).length > 0) {
                  <div class="flex flex-wrap gap-1.5">
                    @for (tag of getTags(item).slice(0, 4); track tag) {
                      <span class="text-[10px] px-2 py-0.5 rounded-md bg-slate-100 dark:bg-slate-800/80 text-slate-500 dark:text-slate-400 border border-borderBg-light dark:border-borderBg-dark">
                        #{{ tag }}
                      </span>
                    }
                  </div>
                }
              </div>

              <!-- Card Footer -->
              <div class="border-t border-borderBg-light dark:border-borderBg-dark pt-3 mt-4 flex items-center justify-between gap-2">
                <button
                  (click)="openIncidentDrawer(item)"
                  class="flex items-center gap-1.5 text-xs font-bold text-neon-cyan hover:underline"
                >
                  <app-icon name="shield-check" className="w-3.5 h-3.5"></app-icon>
                  <span>Threat Intel &amp; Defense</span>
                </button>

                <a
                  [href]="item.sourceUrl"
                  target="_blank"
                  rel="noopener noreferrer"
                  class="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-slate-100 dark:bg-slate-800 hover:bg-neon-cyan/15 hover:text-neon-cyan text-xs font-semibold transition-colors"
                >
                  <span>Read More</span>
                  <app-icon name="external-link" className="w-3 h-3"></app-icon>
                </a>
              </div>
            </app-glass-card>
          }
        </div>
      } @else {
        <app-glass-card customClass="p-12 text-center space-y-3">
          <app-icon name="shield-alert" className="w-10 h-10 text-slate-400 mx-auto"></app-icon>
          <h3 class="font-bold text-lg">No Matching Cyber Intelligence Found</h3>
          <p class="text-xs text-slate-400 max-w-md mx-auto">
            Try clearing one or more filters (severity, source, technology, industry, or AI-related filter) to broaden the threat intelligence view.
          </p>
          <button
            (click)="resetFilters()"
            class="px-4 py-2 rounded-xl bg-neon-cyan text-white text-xs font-bold shadow-neon-cyan"
          >
            Reset Filters
          </button>
        </app-glass-card>
      }

      <!-- Threat Intelligence Detail Drawer -->
      @if (selectedIncident) {
        <div
          (click)="selectedIncident = null"
          class="fixed inset-0 bg-slate-950/60 backdrop-blur-sm z-50 flex justify-end"
        >
          <div
            (click)="$event.stopPropagation()"
            class="w-full max-w-2xl h-full bg-white dark:bg-slate-900 border-l border-borderBg-light dark:border-borderBg-dark p-6 md:p-8 overflow-y-auto space-y-6 shadow-2xl"
          >
            <!-- Drawer Header -->
            <div class="flex items-start justify-between gap-4 border-b border-borderBg-light dark:border-borderBg-dark pb-4">
              <div class="space-y-2">
                <div class="flex flex-wrap items-center gap-2">
                  <span [class]="getSeverityBadgeClass(selectedIncident.severity)">
                    {{ selectedIncident.severity }}
                  </span>
                  <span [class]="getThreatStatusClass(selectedIncident.threatStatus)">
                    {{ formatThreatStatus(selectedIncident.threatStatus) }}
                  </span>
                  <span class="text-[10px] font-bold px-2 py-0.5 rounded bg-neon-cyan/10 text-neon-cyan border border-neon-cyan/20">
                    {{ selectedIncident.source }}
                  </span>
                  @if (selectedIncident.aiRelated) {
                    <span class="text-[10px] font-bold px-2 py-0.5 rounded bg-neon-violet/15 text-neon-violet border border-neon-violet/30">
                      AI-Related Attack
                    </span>
                  }
                </div>
                <h2 class="text-xl font-extrabold leading-snug">{{ selectedIncident.headline }}</h2>
                <div class="text-xs text-slate-400 flex flex-wrap items-center gap-3">
                  <span>Published: {{ formatDateTime(selectedIncident.publishedAt) }}</span>
                  <span>·</span>
                  <span>Category: {{ selectedIncident.threatCategory }}</span>
                </div>
              </div>

              <button
                (click)="selectedIncident = null"
                class="p-2 rounded-xl border border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <app-icon name="x" className="w-5 h-5"></app-icon>
              </button>
            </div>

            <!-- Summary -->
            <div class="space-y-2">
              <h4 class="text-xs font-extrabold uppercase tracking-wider text-slate-400">Executive Summary</h4>
              <p class="text-sm text-slate-600 dark:text-slate-300 leading-relaxed">
                {{ selectedIncident.summary }}
              </p>
            </div>

            <!-- Attribution & Verification Notice -->
            <div class="p-3.5 rounded-xl bg-slate-100 dark:bg-slate-800/60 border border-borderBg-light dark:border-borderBg-dark text-xs space-y-1">
              <span class="text-[10px] font-extrabold uppercase tracking-wider text-neon-cyan block">Evidence &amp; Attribution Status</span>
              <p class="font-medium">{{ selectedIncident.attributionStatus || 'Verified public advisory; threat actor attribution unconfirmed.' }}</p>
            </div>

            <!-- Technical Threat Intelligence Grid -->
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">Attack Type</span>
                <span class="font-semibold">{{ selectedIncident.attackType || selectedIncident.threatCategory }}</span>
              </div>
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">Attack Vector</span>
                <span class="font-semibold">{{ selectedIncident.attackVector || 'Not publicly specified in advisory' }}</span>
              </div>
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">Affected Organization / Sector</span>
                <span class="font-semibold">{{ selectedIncident.affectedOrganization || 'Cross-Sector' }} ({{ selectedIncident.affectedIndustry || 'General' }})</span>
              </div>
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">Affected Systems &amp; Platform</span>
                <span class="font-semibold">{{ selectedIncident.affectedSystems || selectedIncident.affectedTechnology || 'See official advisory' }}</span>
              </div>
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">CVE &amp; CVSS</span>
                <span class="font-mono font-bold text-rose-500">
                  {{ selectedIncident.cveIds || 'N/A (Non-CVE Threat)' }}
                  @if (selectedIncident.cvssScore !== undefined && selectedIncident.cvssScore !== null) {
                    · CVSS {{ selectedIncident.cvssScore.toFixed(1) }}
                  }
                </span>
              </div>
              <div class="p-3.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark">
                <span class="text-[10px] font-bold uppercase text-slate-400 block mb-1">MITRE ATT&amp;CK / ATLAS</span>
                <span class="font-mono text-neon-cyan font-semibold">{{ selectedIncident.mitreTechniques || 'Refer to source advisory' }}</span>
              </div>
            </div>

            <!-- Indicators of Compromise -->
            <div class="space-y-2">
              <h4 class="text-xs font-extrabold uppercase tracking-wider text-slate-400">Known Indicators of Compromise (IOCs)</h4>
              <div class="p-3.5 rounded-xl bg-slate-100/70 dark:bg-slate-800/40 border border-borderBg-light dark:border-borderBg-dark text-xs font-mono">
                {{ selectedIncident.iocs || 'No specific IOCs publicly disclosed in this advisory; consult official source guidance.' }}
              </div>
            </div>

            <!-- Recommended Defensive Actions -->
            <div class="space-y-2">
              <h4 class="text-xs font-extrabold uppercase tracking-wider text-neon-emerald">Recommended Defensive Actions</h4>
              <div class="space-y-2">
                @for (action of getDefensiveActions(selectedIncident); track action) {
                  <div class="p-3 rounded-xl bg-emerald-500/5 border border-emerald-500/20 flex items-start gap-2.5 text-xs">
                    <app-icon name="shield-check" className="w-4 h-4 text-neon-emerald shrink-0 mt-0.5"></app-icon>
                    <span>{{ action }}</span>
                  </div>
                }
              </div>
            </div>

            <!-- Footer CTA -->
            <div class="pt-4 border-t border-borderBg-light dark:border-borderBg-dark flex flex-wrap items-center justify-between gap-3">
              <button
                (click)="cyberService.toggleBookmark(selectedIncident.id)"
                class="flex items-center gap-2 px-4 py-2.5 rounded-xl border border-borderBg-light dark:border-borderBg-dark text-xs font-bold hover:border-neon-cyan"
              >
                <app-icon name="bookmark" [className]="'w-4 h-4 ' + (isBookmarked(selectedIncident.id) ? 'fill-current text-neon-cyan' : '')"></app-icon>
                <span>{{ isBookmarked(selectedIncident.id) ? 'Saved in Watchlist' : 'Save to Watchlist' }}</span>
              </button>

              <a
                [href]="selectedIncident.sourceUrl"
                target="_blank"
                rel="noopener noreferrer"
                class="flex items-center gap-2 px-5 py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-xs font-bold shadow-neon-cyan"
              >
                <span>Open Official {{ selectedIncident.source }} Advisory</span>
                <app-icon name="external-link" className="w-4 h-4"></app-icon>
              </a>
            </div>
          </div>
        </div>
      }
    </div>
  `
})
export class CyberAttackIntelligenceComponent implements OnInit {
  cyberService = inject(CyberIntelligenceService);

  readonly sections = CYBER_SECTIONS;
  readonly trustedSources = TRUSTED_CYBER_SOURCES;
  readonly severities: CyberSeverity[] = ['Critical', 'High', 'Medium', 'Low', 'Informational'];
  readonly aiStatusFilters = [
    { id: 'ALL', label: 'All AI Threats (11)' },
    { id: 'CONFIRMED_INCIDENT', label: 'Confirmed Incidents' },
    { id: 'EMERGING_THREAT', label: 'Emerging Threats' },
    { id: 'THEORETICAL_RISK', label: 'Theoretical Risks' }
  ] as const;

  selectedSection: string = 'Latest Cyber Attack News';
  selectedSeverity: string = 'All';
  selectedDateRange: string = 'All';
  selectedTechnology: string = 'All';
  selectedIndustry: string = 'All';
  selectedAiFilter: string = 'All';
  selectedSource: string = 'All';
  sortBy: string = 'publishedAt';
  searchQuery: string = '';
  showOnlyBookmarks: boolean = false;
  showAiLandscapePanel: boolean = false;
  selectedAiLandscapeStatus: string = 'ALL';

  selectedIncident: CyberIncident | null = null;
  toast: { type: 'success' | 'info'; message: string } | null = null;

  ngOnInit(): void {
    this.cyberService.fetchIntelligence();
  }

  get aiRelatedCount(): number {
    return this.cyberService.incidents().filter(i => i.aiRelated).length;
  }

  get availableTechnologies(): string[] {
    const set = new Set<string>();
    this.cyberService.incidents().forEach(item => {
      if (item.affectedTechnology) {
        set.add(item.affectedTechnology);
      }
    });
    return Array.from(set).sort();
  }

  get availableIndustries(): string[] {
    const set = new Set<string>();
    this.cyberService.incidents().forEach(item => {
      if (item.affectedIndustry) {
        set.add(item.affectedIndustry);
      }
    });
    return Array.from(set).sort();
  }

  get availableSources(): string[] {
    const base = new Set<string>(['CISA', 'NIST', 'CERT-In', 'MIT']);
    this.cyberService.incidents().forEach(item => {
      if (item.source) base.add(item.source);
    });
    return Array.from(base);
  }

  get hasActiveFilters(): boolean {
    return (
      this.selectedSection !== 'Latest Cyber Attack News' ||
      this.selectedSeverity !== 'All' ||
      this.selectedDateRange !== 'All' ||
      this.selectedTechnology !== 'All' ||
      this.selectedIndustry !== 'All' ||
      this.selectedAiFilter !== 'All' ||
      this.selectedSource !== 'All' ||
      this.searchQuery.trim().length > 0 ||
      this.showOnlyBookmarks
    );
  }

  get filteredAiLandscape(): AiThreatLandscapeItem[] {
    const items = this.cyberService.aiThreatLandscape();
    if (this.selectedAiLandscapeStatus === 'ALL') {
      return items;
    }
    return items.filter(i => i.status === this.selectedAiLandscapeStatus);
  }

  get filteredIncidents(): CyberIncident[] {
    const all = this.cyberService.incidents();
    const bookmarks = this.cyberService.bookmarkedIds();
    const q = this.searchQuery.trim().toLowerCase();
    const now = Date.now();

    const filtered = all.filter(item => {
      if (this.selectedSection !== 'Latest Cyber Attack News' && item.threatCategory !== this.selectedSection) {
        return false;
      }
      if (this.selectedSeverity !== 'All' && item.severity !== this.selectedSeverity) {
        return false;
      }
      if (this.selectedTechnology !== 'All' && item.affectedTechnology !== this.selectedTechnology) {
        return false;
      }
      if (this.selectedIndustry !== 'All' && item.affectedIndustry !== this.selectedIndustry) {
        return false;
      }
      if (this.selectedAiFilter === 'AI_ONLY' && !item.aiRelated) {
        return false;
      }
      if (this.selectedAiFilter === 'NON_AI' && item.aiRelated) {
        return false;
      }
      if (this.selectedSource !== 'All' && item.source !== this.selectedSource) {
        return false;
      }
      if (this.showOnlyBookmarks && !bookmarks.includes(item.id)) {
        return false;
      }

      if (this.selectedDateRange !== 'All') {
        const ts = new Date(item.publishedAt).getTime();
        if (this.selectedDateRange === '24H' && now - ts > 86400000) return false;
        if (this.selectedDateRange === '7D' && now - ts > 7 * 86400000) return false;
        if (this.selectedDateRange === '30D' && now - ts > 30 * 86400000) return false;
        if (this.selectedDateRange === '90D' && now - ts > 90 * 86400000) return false;
        if (this.selectedDateRange === '2024_PLUS' && new Date(item.publishedAt).getFullYear() < 2024) return false;
      }

      if (q) {
        const haystack = [
          item.headline,
          item.summary,
          item.source,
          item.threatCategory,
          item.affectedOrganization || '',
          item.affectedIndustry || '',
          item.affectedTechnology || '',
          item.cveIds || '',
          item.mitreTechniques || '',
          item.tags || ''
        ]
          .join(' ')
          .toLowerCase();
        if (!haystack.includes(q)) return false;
      }

      return true;
    });

    const severityRank: Record<string, number> = {
      Critical: 5,
      High: 4,
      Medium: 3,
      Low: 2,
      Informational: 1
    };

    return [...filtered].sort((a, b) => {
      if (this.sortBy === 'severity') {
        return (severityRank[b.severity] || 0) - (severityRank[a.severity] || 0);
      }
      if (this.sortBy === 'cvssScore') {
        return (b.cvssScore || 0) - (a.cvssScore || 0);
      }
      return new Date(b.publishedAt).getTime() - new Date(a.publishedAt).getTime();
    });
  }

  countBySeverity(sev: CyberSeverity): number {
    return this.cyberService.incidents().filter(i => i.severity === sev).length;
  }

  countBySource(srcId: string): number {
    return this.cyberService.incidents().filter(i => i.source === srcId).length;
  }

  countBySection(sec: string): number {
    if (sec === 'Latest Cyber Attack News') {
      return this.cyberService.incidents().length;
    }
    return this.cyberService.incidents().filter(i => i.threatCategory === sec).length;
  }

  selectSection(sec: string): void {
    this.selectedSection = sec;
    if (sec === 'AI-Powered Cyberattacks') {
      this.showAiLandscapePanel = true;
    }
  }

  toggleSeverityQuick(sev: CyberSeverity): void {
    this.selectedSeverity = this.selectedSeverity === sev ? 'All' : sev;
  }

  toggleAiQuick(): void {
    this.selectedAiFilter = this.selectedAiFilter === 'AI_ONLY' ? 'All' : 'AI_ONLY';
  }

  toggleSourceQuick(src: string): void {
    this.selectedSource = this.selectedSource === src ? 'All' : src;
  }

  resetFilters(): void {
    this.selectedSection = 'Latest Cyber Attack News';
    this.selectedSeverity = 'All';
    this.selectedDateRange = 'All';
    this.selectedTechnology = 'All';
    this.selectedIndustry = 'All';
    this.selectedAiFilter = 'All';
    this.selectedSource = 'All';
    this.searchQuery = '';
    this.showOnlyBookmarks = false;
  }

  isBookmarked(id: number): boolean {
    return this.cyberService.bookmarkedIds().includes(id);
  }

  openIncidentDrawer(item: CyberIncident): void {
    this.selectedIncident = item;
  }

  async handleSyncFeeds(): Promise<void> {
    const res = await this.cyberService.syncTrustedFeeds();
    if (res.success) {
      this.showToast(
        'success',
        `Synchronized CISA KEV & trusted feeds (${res.newlyIngestedCount} new advisories ingested).`
      );
    } else {
      this.showToast(
        'info',
        'Backend feed server is offline; displaying verified baseline CISA, NIST, CERT-In & MIT intelligence.'
      );
    }
  }

  showToast(type: 'success' | 'info', message: string): void {
    this.toast = { type, message };
    setTimeout(() => {
      this.toast = null;
    }, 5000);
  }

  getTags(item: CyberIncident): string[] {
    if (!item.tags) return [];
    return item.tags
      .split(',')
      .map(t => t.trim())
      .filter(Boolean);
  }

  getDefensiveActions(item: CyberIncident): string[] {
    if (!item.defensiveActions) {
      return ['Review official vendor and CISA/NIST/CERT-In advisories for remediation patches.'];
    }
    return item.defensiveActions
      .split('|')
      .map(s => s.trim())
      .filter(Boolean);
  }

  getSeverityBadgeClass(severity: string): string {
    switch (severity) {
      case 'Critical':
        return 'text-[10px] font-extrabold px-2 py-0.5 rounded bg-rose-500/15 border border-rose-500/30 text-rose-500 uppercase tracking-wider';
      case 'High':
        return 'text-[10px] font-extrabold px-2 py-0.5 rounded bg-orange-500/15 border border-orange-500/30 text-orange-500 uppercase tracking-wider';
      case 'Medium':
        return 'text-[10px] font-extrabold px-2 py-0.5 rounded bg-amber-500/15 border border-amber-500/30 text-amber-500 uppercase tracking-wider';
      case 'Low':
        return 'text-[10px] font-extrabold px-2 py-0.5 rounded bg-neon-cyan/15 border border-neon-cyan/30 text-neon-cyan uppercase tracking-wider';
      default:
        return 'text-[10px] font-extrabold px-2 py-0.5 rounded bg-slate-500/15 border border-slate-500/30 text-slate-400 uppercase tracking-wider';
    }
  }

  getThreatStatusClass(status: string): string {
    switch (status) {
      case 'CONFIRMED_INCIDENT':
        return 'text-[9px] font-extrabold px-2 py-0.5 rounded-full bg-rose-500/10 border border-rose-500/25 text-rose-500 uppercase tracking-wider';
      case 'CONFIRMED_ADVISORY':
        return 'text-[9px] font-extrabold px-2 py-0.5 rounded-full bg-emerald-500/10 border border-emerald-500/25 text-neon-emerald uppercase tracking-wider';
      case 'EMERGING_THREAT':
        return 'text-[9px] font-extrabold px-2 py-0.5 rounded-full bg-amber-500/10 border border-amber-500/25 text-amber-500 uppercase tracking-wider';
      default:
        return 'text-[9px] font-extrabold px-2 py-0.5 rounded-full bg-neon-violet/10 border border-neon-violet/25 text-neon-violet uppercase tracking-wider';
    }
  }

  formatThreatStatus(status: string): string {
    switch (status) {
      case 'CONFIRMED_INCIDENT':
        return 'Confirmed Incident';
      case 'CONFIRMED_ADVISORY':
        return 'Confirmed Advisory';
      case 'EMERGING_THREAT':
        return 'Emerging Threat';
      case 'THEORETICAL_RISK':
        return 'Theoretical Risk';
      default:
        return status;
    }
  }

  hasClockTime(dateStr: string): boolean {
    if (!dateStr) return false;
    if (/^\d{4}-\d{2}-\d{2}$/.test(dateStr.trim())) return false;
    if (/T00:00:00(\.\d+)?(Z)?$/i.test(dateStr.trim())) return false;
    const d = new Date(dateStr);
    if (isNaN(d.getTime())) return false;
    return !(d.getHours() === 0 && d.getMinutes() === 0 && d.getSeconds() === 0);
  }

  formatDateTime(dateStr: string): string {
    if (!dateStr) return '';
    const trimmed = dateStr.trim();

    // Handle date-only strings (YYYY-MM-DD) safely in local calendar without timezone day-shift
    const dateOnlyMatch = /^(\d{4})-(\d{2})-(\d{2})$/.exec(trimmed);
    if (dateOnlyMatch) {
      const localDate = new Date(
        Number(dateOnlyMatch[1]),
        Number(dateOnlyMatch[2]) - 1,
        Number(dateOnlyMatch[3])
      );
      return localDate.toLocaleDateString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric'
      });
    }

    const d = new Date(trimmed);
    if (isNaN(d.getTime())) return dateStr;

    if (!this.hasClockTime(trimmed)) {
      return d.toLocaleDateString(undefined, {
        month: 'short',
        day: 'numeric',
        year: 'numeric'
      });
    }

    return d.toLocaleString(undefined, {
      month: 'short',
      day: 'numeric',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit'
    });
  }
}
