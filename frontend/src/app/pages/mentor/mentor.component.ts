import { Component, OnInit, inject, signal, PLATFORM_ID } from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MentorService } from '../../services/mentor.service';
import { LearningService } from '../../services/learning.service';
import { AuthService } from '../../services/auth.service';
import { CompanionService } from '../../services/companion.service';
import { IconComponent } from '../../components/icon/icon.component';
import { LearningContextPanelComponent } from '../../components/companion/learning-context-panel.component';
import { KnowledgeLibraryPanelComponent } from '../../components/companion/knowledge-library-panel.component';
import { CodePlaygroundPanelComponent } from '../../components/companion/code-playground-panel.component';
import { VisualLearningPanelComponent } from '../../components/companion/visual-learning-panel.component';
import { PracticeProjectsPanelComponent } from '../../components/companion/practice-projects-panel.component';
import { MockInterviewPanelComponent } from '../../components/companion/mock-interview-panel.component';
import { CompanionSettingsPanelComponent } from '../../components/companion/companion-settings-panel.component';
import { KnowledgeMapPanelComponent } from '../../components/companion/knowledge-map-panel.component';

interface ParsedSegment {
  type: 'text' | 'code';
  lang?: string;
  content: string;
}

type MentorTab =
  | 'chat'
  | 'knowledge-map'
  | 'context'
  | 'library'
  | 'playground'
  | 'visual'
  | 'practice'
  | 'interviews'
  | 'settings';

@Component({
  selector: 'app-mentor',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    IconComponent,
    LearningContextPanelComponent,
    KnowledgeLibraryPanelComponent,
    CodePlaygroundPanelComponent,
    VisualLearningPanelComponent,
    PracticeProjectsPanelComponent,
    MockInterviewPanelComponent,
    CompanionSettingsPanelComponent,
    KnowledgeMapPanelComponent
  ],
  template: `
    <div class="space-y-4 animate-in fade-in duration-500">
      <!-- Companion Sub-Navigation Tabs -->
      <div class="flex flex-wrap items-center gap-1.5 pb-2 border-b border-borderBg-light dark:border-borderBg-dark">
        @for (t of tabs; track t.id) {
          <button
            type="button"
            (click)="activeTab.set(t.id)"
            [class]="'px-3 py-2 rounded-xl text-xs font-semibold transition-all ' +
              (activeTab() === t.id
                ? 'bg-gradient-to-r from-neon-cyan/20 to-neon-violet/20 border border-neon-cyan/40 text-neon-cyan'
                : 'text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100/60 dark:hover:bg-slate-800/40')"
          >
            {{ t.label }}
          </button>
        }
      </div>

      <!-- TAB 1: AI MENTOR CHAT (with Teaching Modes, Socratic Mode, RAG Citations, Voice Controls & Multi-Agent Trace) -->
      @if (activeTab() === 'chat') {
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-5">
          <!-- Conversations Sidebar -->
          <aside class="lg:col-span-4 xl:col-span-3 glass-panel p-4 rounded-2xl border border-borderBg-light dark:border-borderBg-dark flex flex-col gap-3 h-[720px]">
            <div class="flex items-center justify-between">
              <h2 class="text-sm font-bold flex items-center gap-2">
                <app-icon name="brain" className="w-4 h-4 text-neon-cyan"></app-icon>
                <span>Conversations</span>
              </h2>
              <button
                (click)="newChat()"
                class="px-2.5 py-1.5 rounded-xl bg-neon-cyan/15 text-neon-cyan text-xs font-semibold hover:bg-neon-cyan/25"
              >
                + New Chat
              </button>
            </div>

            <input
              type="text"
              [(ngModel)]="searchQuery"
              (ngModelChange)="refreshList()"
              placeholder="Search conversations..."
              class="w-full rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-3 py-2 text-xs"
            />

            <div class="flex-1 overflow-y-auto space-y-2 pr-1">
              @for (conv of mentorService.conversations(); track conv.id) {
                <div
                  [class]="'p-3 rounded-xl border transition-all flex items-start justify-between gap-2 cursor-pointer ' +
                    (mentorService.activeConversation()?.id === conv.id
                      ? 'border-neon-cyan/50 bg-neon-cyan/10'
                      : 'border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100/60 dark:hover:bg-slate-800/40')"
                  (click)="openConv(conv.id)"
                >
                  <div class="min-w-0">
                    <div class="text-xs font-semibold truncate">{{ conv.title }}</div>
                    <div class="text-[10px] text-slate-500 truncate mt-0.5">
                      {{ conv.module ? conv.module.title : 'General AI Learning' }}
                    </div>
                  </div>
                  <button
                    type="button"
                    (click)="$event.stopPropagation(); deleteConv(conv.id)"
                    class="text-slate-400 hover:text-rose-400 text-xs px-1"
                    title="Delete conversation"
                  >
                    ×
                  </button>
                </div>
              } @empty {
                <div class="text-xs text-slate-500 text-center py-8">
                  No saved mentor conversations yet. Start a new question!
                </div>
              }
            </div>
          </aside>

          <!-- Main Chat Area -->
          <section class="lg:col-span-8 xl:col-span-9 glass-panel rounded-2xl border border-borderBg-light dark:border-borderBg-dark flex flex-col h-[720px] overflow-hidden">
            <!-- Context + Modes Header -->
            <div class="p-4 border-b border-borderBg-light dark:border-borderBg-dark space-y-3 bg-gradient-to-r from-neon-cyan/5 to-neon-violet/5">
              <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
                <div>
                  <h1 class="text-lg font-display font-bold flex flex-wrap items-center gap-2">
                    <span>Intelligent AI Mentor</span>
                    @if (mentorService.status(); as st) {
                      <span [class]="'text-[10px] px-2.5 py-0.5 rounded-full font-semibold ' + (st.configured ? 'bg-neon-emerald/20 text-neon-emerald' : 'bg-amber-500/20 text-amber-400')">
                        {{ st.configured ? (st.activeProvider.toUpperCase() + ' · ' + st.activeModel) : 'Provider Setup Required' }}
                      </span>
                    }
                    @if (mentorService.lastOrchestration(); as orch) {
                      <span class="text-[10px] px-2.5 py-0.5 rounded-full bg-neon-violet/15 text-neon-violet font-semibold" [title]="orch.routingRationale">
                        {{ orch.workflowMode }} · {{ orch.primaryAgent }}
                      </span>
                    }
                  </h1>
                  <p class="text-xs text-slate-500">
                    Tailored for {{ authService.user()?.learningProfile?.currentLevel || 'Absolute Beginner' }} · RAG &amp; Memory Active
                  </p>
                </div>

                <div class="flex flex-wrap items-center gap-2 text-xs">
                  <select [(ngModel)]="interactionMode" aria-label="Interaction mode" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-1.5">
                    <option value="DIRECT">Direct Answer</option>
                    <option value="SOCRATIC">Socratic Mode</option>
                    <option value="GUIDED">Guided Mode</option>
                    <option value="PRACTICE">Practice Mode</option>
                  </select>

                  <select [(ngModel)]="teachingMode" aria-label="Teaching style" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-1.5">
                    <option value="BEGINNER">Beginner Style</option>
                    <option value="DETAILED">Detailed Technical</option>
                    <option value="PRACTICAL">Practical Hands-On</option>
                    <option value="INTERVIEW">Interview Prep</option>
                    <option value="EXPERT">Expert Architecture</option>
                  </select>

                  <select [(ngModel)]="preferredLanguage" aria-label="Explanation language" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-1.5">
                    <option value="EN">English</option>
                    <option value="HI">Hindi</option>
                    <option value="MR">Marathi</option>
                  </select>
                </div>
              </div>

              <div class="flex flex-wrap items-center justify-between gap-2 text-xs">
                <div class="flex flex-wrap items-center gap-2">
                  <select [(ngModel)]="selectedModuleId" (ngModelChange)="refreshList()" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-1.5 max-w-[220px]">
                    <option [ngValue]="null">All / General AI Context</option>
                    @for (m of learningService.curriculumModules(); track m.id) {
                      <option [ngValue]="m.id">Phase {{ m.phaseNumber }}: {{ m.title }}</option>
                    }
                  </select>

                  <select [(ngModel)]="preferredCodeLang" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-2.5 py-1.5">
                    <option value="Python">Python</option>
                    <option value="Java">Java</option>
                    <option value="TypeScript">TypeScript</option>
                    <option value="SQL">SQL</option>
                  </select>
                </div>

                <!-- Voice Controls (STT / TTS Playback + Speed) -->
                <div class="flex flex-wrap items-center gap-1.5">
                  <button type="button" (click)="toggleVoiceMode()" [class]="'px-2.5 py-1.5 rounded-lg border text-[11px] font-semibold ' + (voiceModeEnabled ? 'border-neon-cyan bg-neon-cyan/15 text-neon-cyan' : 'border-borderBg-light dark:border-borderBg-dark')">
                    {{ voiceModeEnabled ? 'Voice On' : 'Voice Off' }}
                  </button>
                  <button type="button" (click)="toggleSpeechInput()" [class]="'px-2.5 py-1.5 rounded-lg border text-[11px] ' + (isListening() ? 'border-rose-500 text-rose-400 animate-pulse' : 'border-borderBg-light dark:border-borderBg-dark')">
                    {{ isListening() ? 'Stop Mic' : 'Mic Ask' }}
                  </button>
                  @if (isSpeaking()) {
                    <button type="button" (click)="pauseOrResumeSpeech()" class="px-2 py-1 rounded-lg border border-amber-400/40 text-amber-400 text-[11px]">
                      {{ speechPaused() ? 'Resume Audio' : 'Pause Audio' }}
                    </button>
                    <button type="button" (click)="stopSpeech()" class="px-2 py-1 rounded-lg border border-rose-400/40 text-rose-400 text-[11px]">
                      Stop
                    </button>
                  }
                  <select [(ngModel)]="playbackSpeed" class="bg-white dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark rounded-lg px-2 py-1 text-[11px]">
                    <option [ngValue]="0.75">0.75x</option>
                    <option [ngValue]="1">1.0x</option>
                    <option [ngValue]="1.25">1.25x</option>
                    <option [ngValue]="1.5">1.5x</option>
                  </select>
                </div>
              </div>

              @if (mentorService.status() && !mentorService.status()!.configured) {
                <div class="p-2.5 rounded-xl border border-amber-500/30 bg-amber-500/10 text-[11px] text-amber-800 dark:text-amber-200">
                  {{ mentorService.status()!.setupMessage }}
                </div>
              }

              <!-- Quick Action Buttons -->
              <div class="flex flex-wrap gap-1.5">
                @for (qa of quickActions; track qa.action) {
                  <button
                    type="button"
                    (click)="triggerQuickAction(qa.action)"
                    [disabled]="mentorService.sending()"
                    class="px-2.5 py-1 rounded-lg border border-borderBg-light dark:border-borderBg-dark bg-white/70 dark:bg-slate-900/70 hover:border-neon-cyan/40 text-[11px] font-medium disabled:opacity-50"
                  >
                    {{ qa.label }}
                  </button>
                }
              </div>
            </div>

            <!-- Messages Feed -->
            <div class="flex-1 overflow-y-auto p-4 space-y-4">
              @if (mentorService.lastMisconception(); as misc) {
                <div class="p-3 rounded-xl bg-amber-500/10 border border-amber-500/30 text-xs space-y-1">
                  <strong class="text-amber-500">Misconception Flagged ({{ misc.topic }}):</strong>
                  <p>{{ misc.clarification }}</p>
                </div>
              }
              @if (mentorService.lastUnmetPrerequisites().length > 0) {
                <div class="p-3 rounded-xl bg-sky-500/10 border border-sky-500/30 text-xs">
                  <strong class="text-sky-400">Prerequisite Notice:</strong>
                  Before advancing further, consider reviewing:
                  @for (p of mentorService.lastUnmetPrerequisites(); track p.topicKey; let last = $last) {
                    <strong>{{ p.topicTitle }} ({{ p.knowledgeState }})</strong>{{ last ? '' : ', ' }}
                  }
                </div>
              }

              @if (mentorService.messages().length === 0) {
                <div class="py-8 text-center space-y-4">
                  <p class="text-sm text-slate-600 dark:text-slate-300">
                    Ask any AI question in {{ interactionMode }} mode ({{ teachingMode }} style) or try a starter prompt:
                  </p>
                  <div class="flex flex-wrap justify-center gap-2 max-w-2xl mx-auto">
                    @for (s of suggestedQuestions; track s) {
                      <button
                        type="button"
                        (click)="sendPromptText(s)"
                        class="px-3 py-1.5 rounded-full border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/50 text-xs text-slate-600 dark:text-slate-300"
                      >
                        {{ s }}
                      </button>
                    }
                  </div>
                </div>
              }

              @for (msg of mentorService.messages(); track msg.id; let isLast = $last) {
                <div [class]="'flex ' + (msg.role === 'user' ? 'justify-end' : 'justify-start')">
                  <div
                    [class]="'max-w-[88%] rounded-2xl p-4 text-sm space-y-2 ' +
                      (msg.role === 'user'
                        ? 'bg-gradient-to-br from-neon-cyan to-neon-violet text-white rounded-tr-none'
                        : 'bg-slate-100 dark:bg-slate-900/80 border border-borderBg-light dark:border-borderBg-dark rounded-tl-none')"
                  >
                    @for (seg of parseSegments(msg.message); track $index) {
                      @if (seg.type === 'text') {
                        <div class="whitespace-pre-line leading-relaxed">{{ seg.content }}</div>
                      } @else {
                        <div class="rounded-xl overflow-hidden bg-slate-950 border border-slate-800 text-xs font-mono text-neon-cyan my-2">
                          <div class="flex items-center justify-between px-3 py-1.5 bg-slate-900 border-b border-slate-800 text-[10px] text-slate-400">
                            <span>{{ seg.lang || 'code' }}</span>
                            <button type="button" (click)="copyText(seg.content)" class="hover:text-white">Copy Code</button>
                          </div>
                          <pre class="p-3 overflow-x-auto">{{ seg.content }}</pre>
                        </div>
                      }
                    }

                    @if (msg.role === 'assistant' && isLast && mentorService.lastCitations().length > 0) {
                      <div class="pt-2 border-t border-borderBg-light/60 dark:border-borderBg-dark/60 space-y-1">
                        <span class="text-[10px] uppercase tracking-wider font-bold text-neon-emerald">Approved Course Sources Cited:</span>
                        <div class="flex flex-wrap gap-1.5">
                          @for (cit of mentorService.lastCitations(); track $index) {
                            <span class="text-[10px] px-2 py-0.5 rounded-full bg-neon-emerald/15 text-neon-emerald border border-neon-emerald/30" [title]="cit.snippet">
                              {{ cit.documentTitle }} § {{ cit.sectionTitle }} ({{ (cit.relevanceScore * 100).toFixed(0) }}%)
                            </span>
                          }
                        </div>
                      </div>
                    } @else if (msg.role === 'assistant' && isLast && mentorService.lastAttributionTier() === 'GENERAL_LLM_KNOWLEDGE') {
                      <div class="pt-1 text-[10px] text-slate-400 italic">
                        Source Note: General LLM Knowledge (no matching course chunk retrieved for this query).
                      </div>
                    }

                    @if (msg.role === 'assistant') {
                      <div class="pt-2 border-t border-borderBg-light/60 dark:border-borderBg-dark/60 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
                        <div class="flex flex-wrap items-center gap-2">
                          <button type="button" (click)="speakText(msg.message)" class="hover:text-neon-cyan">Listen</button>
                          <button type="button" (click)="copyText(msg.message)" class="hover:text-neon-cyan">Copy</button>
                          <button type="button" (click)="regenerateLast()" class="hover:text-neon-cyan">Regenerate</button>
                          <button type="button" (click)="rateMessage(msg.id, true, 'HELPFUL')" class="hover:text-neon-emerald">Helpful</button>
                          <button type="button" (click)="rateMessage(msg.id, false, 'TOO_TECHNICAL')" class="hover:text-amber-400">Too Technical</button>
                          <button type="button" (click)="rateMessage(msg.id, false, 'TOO_BASIC')" class="hover:text-amber-400">Too Basic</button>
                          <button type="button" (click)="rateMessage(msg.id, false, 'NEEDS_EXAMPLES')" class="hover:text-neon-violet">More Examples</button>
                          <button type="button" (click)="rateMessage(msg.id, false, 'INCORRECT_INFO')" class="hover:text-rose-400">Inaccurate</button>
                          @if (ratedIds()[msg.id]) {
                            <span class="text-neon-emerald font-medium">{{ ratedIds()[msg.id] }} saved</span>
                          }
                        </div>
                        @if (msg.totalTokens && msg.totalTokens > 0) {
                          <span>{{ msg.totalTokens }} tokens · \${{ msg.estimatedCostUsd?.toFixed(5) }}</span>
                        }
                      </div>
                    }
                  </div>
                </div>
              }

              @if (mentorService.sending()) {
                <div class="text-xs text-neon-cyan animate-pulse">AI Mentor Orchestrator is reasoning...</div>
              }
              @if (mentorService.errorMessage()) {
                <div class="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-xs text-rose-400">
                  {{ mentorService.errorMessage() }}
                </div>
              }
            </div>

            <!-- Input Bar -->
            <form (submit)="submitInput($event)" class="p-3 border-t border-borderBg-light dark:border-borderBg-dark flex items-center gap-2">
              <input
                type="text"
                [(ngModel)]="draftMessage"
                name="mentorPrompt"
                placeholder="Ask a question, paste your reasoning, or click 'Give Direct Explanation'..."
                class="flex-1 rounded-xl bg-slate-100 dark:bg-slate-900 border border-borderBg-light dark:border-borderBg-dark px-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan"
              />
              <button
                type="submit"
                [disabled]="mentorService.sending() || !draftMessage.trim()"
                class="px-5 py-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white text-sm font-semibold disabled:opacity-50"
              >
                Send
              </button>
            </form>
          </section>
        </div>
      }

      @if (activeTab() === 'knowledge-map') {
        <app-knowledge-map-panel (switchToChat)="activeTab.set('chat')"></app-knowledge-map-panel>
      }
      @if (activeTab() === 'context') {
        <app-learning-context-panel></app-learning-context-panel>
      }
      @if (activeTab() === 'library') {
        <app-knowledge-library-panel></app-knowledge-library-panel>
      }
      @if (activeTab() === 'playground') {
        <app-code-playground-panel></app-code-playground-panel>
      }
      @if (activeTab() === 'visual') {
        <app-visual-learning-panel></app-visual-learning-panel>
      }
      @if (activeTab() === 'practice') {
        <app-practice-projects-panel (switchToChat)="activeTab.set('chat')"></app-practice-projects-panel>
      }
      @if (activeTab() === 'interviews') {
        <app-mock-interview-panel></app-mock-interview-panel>
      }
      @if (activeTab() === 'settings') {
        <app-companion-settings-panel></app-companion-settings-panel>
      }
    </div>
  `
})
export class MentorComponent implements OnInit {
  mentorService = inject(MentorService);
  learningService = inject(LearningService);
  authService = inject(AuthService);
  companionService = inject(CompanionService);
  private platformId = inject(PLATFORM_ID);

  activeTab = signal<MentorTab>('chat');

  readonly tabs: Array<{ id: MentorTab; label: string }> = [
    { id: 'chat', label: 'AI Mentor Chat' },
    { id: 'knowledge-map', label: 'Knowledge Map' },
    { id: 'context', label: 'My Learning Context & Memory' },
    { id: 'library', label: 'Knowledge Library (RAG)' },
    { id: 'playground', label: 'Code Playground' },
    { id: 'visual', label: 'Visual Learning' },
    { id: 'practice', label: 'Practice, Revision & Projects' },
    { id: 'interviews', label: 'Mock Interviews' },
    { id: 'settings', label: 'Mentor Settings' }
  ];

  selectedModuleId: number | null = null;
  lessonTopic = '';
  preferredCodeLang = 'Python';
  interactionMode = 'DIRECT';
  teachingMode = 'BEGINNER';
  preferredLanguage = 'EN';
  playbackSpeed = 1.0;
  voiceModeEnabled = false;
  searchQuery = '';
  draftMessage = '';
  ratedIds = signal<Record<number, string>>({});

  isListening = signal<boolean>(false);
  isSpeaking = signal<boolean>(false);
  speechPaused = signal<boolean>(false);
  private recognition: any = null;

  readonly quickActions = [
    { action: 'EXPLAIN_SIMPLY', label: 'Explain Simply' },
    { action: 'EXPLAIN_DIRECTLY', label: 'Give Direct Explanation' },
    { action: 'GIVE_EXAMPLE', label: 'Give Example' },
    { action: 'PRACTICAL_IMPLEMENTATION', label: 'Show Code Implementation' },
    { action: 'SUMMARIZE_TOPIC', label: 'Summarize Topic' },
    { action: 'TEST_KNOWLEDGE', label: 'Test My Knowledge' }
  ];

  readonly suggestedQuestions = [
    'What is Artificial Intelligence?',
    'Explain RAG with a real-world example and Java snippet',
    'Explain LLMs in simple language',
    'What is the difference between AI and Machine Learning?',
    'How do AI agents work?'
  ];

  async ngOnInit(): Promise<void> {
    await this.companionService.loadPreferences();
    const pref = this.companionService.preferences();
    this.interactionMode = pref.interactionMode;
    this.teachingMode = pref.teachingMode;
    this.preferredLanguage = pref.preferredLanguage;
    this.preferredCodeLang = pref.defaultCodingLanguage;
    this.playbackSpeed = pref.playbackSpeed;
    this.voiceModeEnabled = pref.voiceAutoSpeak;

    const pending = this.mentorService.pendingContext();
    if (pending) {
      this.mentorService.pendingContext.set(null);
      this.selectedModuleId = pending.moduleId ?? null;
      this.lessonTopic = pending.lessonTopic ?? '';
      if (pending.prefillPrompt) {
        this.draftMessage = pending.prefillPrompt;
      }
      this.mentorService.startNewConversation();
    }
    this.initSpeechRecognition();
    await this.mentorService.loadStatusAndConversations(this.selectedModuleId, this.searchQuery);
  }

  private initSpeechRecognition(): void {
    if (!isPlatformBrowser(this.platformId)) return;
    const SpeechRec = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
    if (!SpeechRec) return;
    const rec = new SpeechRec();
    rec.continuous = false;
    rec.interimResults = false;
    rec.lang = this.preferredLanguage === 'HI' ? 'hi-IN' : (this.preferredLanguage === 'MR' ? 'mr-IN' : 'en-US');
    rec.onstart = () => this.isListening.set(true);
    rec.onresult = (event: any) => {
      this.draftMessage = event.results[0][0].transcript;
      this.isListening.set(false);
    };
    rec.onerror = () => this.isListening.set(false);
    rec.onend = () => this.isListening.set(false);
    this.recognition = rec;
  }

  toggleVoiceMode(): void {
    this.voiceModeEnabled = !this.voiceModeEnabled;
    if (!this.voiceModeEnabled) this.stopSpeech();
  }

  toggleSpeechInput(): void {
    if (!this.recognition) {
      this.mentorService.errorMessage.set('Browser Speech-to-Text is unavailable here; please type your question.');
      return;
    }
    if (this.isListening()) this.recognition.stop();
    else this.recognition.start();
  }

  speakText(text: string): void {
    if (!isPlatformBrowser(this.platformId) || !('speechSynthesis' in window)) return;
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text.replace(/```[\s\S]*?```/g, 'Code example shown on screen.'));
    utter.rate = this.playbackSpeed;
    utter.lang = this.preferredLanguage === 'HI' ? 'hi-IN' : (this.preferredLanguage === 'MR' ? 'mr-IN' : 'en-US');
    utter.onstart = () => { this.isSpeaking.set(true); this.speechPaused.set(false); };
    utter.onend = () => { this.isSpeaking.set(false); this.speechPaused.set(false); };
    window.speechSynthesis.speak(utter);
  }

  pauseOrResumeSpeech(): void {
    if (!isPlatformBrowser(this.platformId) || !('speechSynthesis' in window)) return;
    if (this.speechPaused()) {
      window.speechSynthesis.resume();
      this.speechPaused.set(false);
    } else {
      window.speechSynthesis.pause();
      this.speechPaused.set(true);
    }
  }

  stopSpeech(): void {
    if (!isPlatformBrowser(this.platformId) || !('speechSynthesis' in window)) return;
    window.speechSynthesis.cancel();
    this.isSpeaking.set(false);
    this.speechPaused.set(false);
  }

  refreshList(): void {
    this.mentorService.loadStatusAndConversations(this.selectedModuleId, this.searchQuery);
  }

  newChat(): void {
    this.mentorService.startNewConversation();
  }

  openConv(id: number): void {
    this.mentorService.openConversation(id);
  }

  deleteConv(id: number): void {
    this.mentorService.deleteConversation(id);
  }

  async submitInput(e: Event): Promise<void> {
    e.preventDefault();
    const text = this.draftMessage.trim();
    if (!text) return;
    this.draftMessage = '';
    const res = await this.mentorService.sendMessage({
      message: text,
      moduleId: this.selectedModuleId,
      lessonTopic: this.lessonTopic,
      programmingLanguage: this.preferredCodeLang,
      interactionMode: this.interactionMode,
      teachingMode: this.teachingMode,
      preferredLanguage: this.preferredLanguage
    });
    if (res?.latestMessage?.message && this.voiceModeEnabled) {
      this.speakText(res.latestMessage.message);
    }
  }

  async sendPromptText(text: string): Promise<void> {
    await this.mentorService.sendMessage({
      message: text,
      moduleId: this.selectedModuleId,
      lessonTopic: this.lessonTopic,
      programmingLanguage: this.preferredCodeLang,
      interactionMode: this.interactionMode,
      teachingMode: this.teachingMode,
      preferredLanguage: this.preferredLanguage
    });
  }

  async triggerQuickAction(actionType: string): Promise<void> {
    const res = await this.mentorService.sendMessage({
      actionType,
      moduleId: this.selectedModuleId,
      lessonTopic: this.lessonTopic,
      programmingLanguage: this.preferredCodeLang,
      interactionMode: actionType === 'EXPLAIN_DIRECTLY' ? 'DIRECT' : this.interactionMode,
      teachingMode: this.teachingMode,
      preferredLanguage: this.preferredLanguage
    });
    if (res?.latestMessage?.message && this.voiceModeEnabled) {
      this.speakText(res.latestMessage.message);
    }
  }

  async regenerateLast(): Promise<void> {
    await this.mentorService.sendMessage({
      moduleId: this.selectedModuleId,
      lessonTopic: this.lessonTopic,
      programmingLanguage: this.preferredCodeLang,
      interactionMode: this.interactionMode,
      teachingMode: this.teachingMode,
      preferredLanguage: this.preferredLanguage,
      regenerate: true
    });
  }

  async rateMessage(messageId: number, helpful: boolean, category: string): Promise<void> {
    const ok = await this.mentorService.sendFeedback(messageId, helpful, category);
    if (ok) {
      this.ratedIds.update(prev => ({ ...prev, [messageId]: category.replace('_', ' ') }));
    }
  }

  copyText(text: string): void {
    if (typeof navigator !== 'undefined' && navigator.clipboard) {
      navigator.clipboard.writeText(text).catch(() => {});
    }
  }

  parseSegments(raw: string): ParsedSegment[] {
    if (!raw) return [];
    const segments: ParsedSegment[] = [];
    const regex = /```([a-zA-Z0-9_-]*)\n([\s\S]*?)```/g;
    let lastIdx = 0;
    let match: RegExpExecArray | null;
    while ((match = regex.exec(raw)) !== null) {
      if (match.index > lastIdx) {
        segments.push({ type: 'text', content: raw.slice(lastIdx, match.index).trim() });
      }
      segments.push({ type: 'code', lang: match[1] || 'code', content: match[2].trim() });
      lastIdx = regex.lastIndex;
    }
    if (lastIdx < raw.length) {
      segments.push({ type: 'text', content: raw.slice(lastIdx).trim() });
    }
    return segments.length ? segments : [{ type: 'text', content: raw }];
  }
}
