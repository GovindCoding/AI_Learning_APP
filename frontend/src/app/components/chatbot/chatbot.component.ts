import { Component, ElementRef, ViewChild, AfterViewChecked, OnInit, inject, PLATFORM_ID, Output, EventEmitter } from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
import { LearningService } from '../../services/learning.service';
import { MentorService } from '../../services/mentor.service';
import { IconComponent } from '../icon/icon.component';

interface Message {
  sender: 'user' | 'assistant';
  text: string;
  code?: string;
}

@Component({
  selector: 'app-chatbot',
  standalone: true,
  imports: [CommonModule, FormsModule, IconComponent],
  template: `
    <div class="fixed bottom-4 right-4 sm:bottom-6 sm:right-6 z-50 max-w-[calc(100vw-2rem)]">
      
      <!-- Collapsed Chat Bubble -->
      @if (!isOpen) {
        <button
          (click)="isOpen = true"
          class="w-14 h-14 sm:w-16 sm:h-16 rounded-full bg-gradient-to-br from-neon-cyan to-neon-violet flex items-center justify-center text-white shadow-neon-cyan hover:scale-110 active:scale-95 transition-all duration-300 relative group animate-bounce"
          aria-label="Open AI Mentor Chat"
        >
          <app-icon name="brain" className="w-7 h-7 sm:w-8 sm:h-8"></app-icon>
          <span class="absolute -top-1 -right-1 w-4 h-4 bg-rose-500 rounded-full text-[10px] flex items-center justify-center font-bold">1</span>
          
          <!-- Tooltip -->
          <span class="hidden sm:inline-block absolute right-20 bg-slate-900/90 text-xs px-3 py-1.5 rounded-lg opacity-0 group-hover:opacity-100 transition-opacity duration-300 border border-neon-cyan/20 pointer-events-none whitespace-nowrap">
            Ask AI Mentor
          </span>
        </button>
      }

      <!-- Expanded Chat Window -->
      @if (isOpen) {
        <div class="w-[calc(100vw-2rem)] sm:w-[400px] md:w-[420px] h-[min(78dvh,550px)] sm:h-[550px] max-h-[calc(100dvh-2rem)] glass-panel bg-white/95 dark:bg-slate-900/95 rounded-3xl border border-borderBg-light dark:border-borderBg-dark shadow-2xl flex flex-col overflow-hidden animate-in slide-in-from-bottom-5 duration-300">
          
          <!-- Header -->
          <div class="p-4 border-b border-borderBg-light dark:border-borderBg-dark bg-gradient-to-r from-neon-cyan/10 to-neon-violet/10 flex items-center justify-between">
            <div class="flex items-center space-x-2.5">
              <div class="w-9 h-9 rounded-xl bg-neon-cyan/20 border border-neon-cyan/30 flex items-center justify-center text-neon-cyan">
                <app-icon name="brain" className="w-5 h-5"></app-icon>
              </div>
              <div>
                <h3 class="font-semibold text-sm">AI Assistant</h3>
                <span class="text-[10px] text-neon-cyan flex items-center gap-1">
                  <app-icon name="sparkles" className="w-2.5 h-2.5"></app-icon> Online AI Mentor
                </span>
              </div>
            </div>
            <div class="flex items-center gap-1.5">
              <button
                (click)="openFullMentor()"
                class="px-2.5 py-1 rounded-lg bg-neon-cyan/15 text-neon-cyan text-[11px] font-semibold hover:bg-neon-cyan/25"
              >
                Full Mentor
              </button>
              <button
                (click)="isOpen = false"
                class="p-1.5 rounded-lg hover:bg-slate-200 dark:hover:bg-slate-800 transition-colors"
              >
                <app-icon name="x" className="w-5 h-5 text-slate-400 hover:text-slate-250"></app-icon>
              </button>
            </div>
          </div>

          <!-- Messages Body -->
          <div class="flex-1 overflow-y-auto p-4 space-y-4" #messagesContainer>
            @for (msg of messages; track $index) {
              <div [class]="'flex ' + (msg.sender === 'user' ? 'justify-end' : 'justify-start')">
                <div
                  [class]="'max-w-[85%] rounded-2xl p-3.5 text-sm ' + 
                    (msg.sender === 'user'
                      ? 'bg-gradient-to-br from-neon-cyan to-neon-violet text-white rounded-tr-none'
                      : 'bg-slate-100 dark:bg-slate-800/60 border border-borderBg-light dark:border-borderBg-dark rounded-tl-none text-slate-850 dark:text-slate-200')"
                >
                  <p class="whitespace-pre-line leading-relaxed">{{ msg.text }}</p>
                  
                  @if (msg.code) {
                    <div class="mt-3 rounded-lg overflow-hidden bg-slate-900 border border-slate-800 font-mono text-xs text-neon-cyan p-3">
                      <div class="flex items-center justify-between text-[10px] text-slate-500 pb-1.5 mb-1.5 border-b border-slate-800">
                        <span class="flex items-center gap-1">
                          <app-icon name="code" className="w-3 h-3"></app-icon> Python Snippet
                        </span>
                        <span>Copy</span>
                      </div>
                      <pre class="overflow-x-auto">{{ msg.code }}</pre>
                    </div>
                  }
                </div>
              </div>
            }
          </div>

          <!-- Quick Prompts Suggestions -->
          @if (messages.length === 1) {
            <div class="px-4 pb-2 flex flex-wrap gap-2">
              <button 
                (click)="triggerQuickPrompt('Explain RAG retrieval')"
                class="text-[11px] px-2.5 py-1.5 rounded-full border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/40 bg-slate-100/50 dark:bg-slate-800/30 text-slate-400 hover:text-neon-cyan transition-colors"
              >
                Explain RAG
              </button>
              <button 
                (click)="triggerQuickPrompt('Suggest a hands-on AI project')"
                class="text-[11px] px-2.5 py-1.5 rounded-full border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/40 bg-slate-100/50 dark:bg-slate-800/30 text-slate-400 hover:text-neon-cyan transition-colors"
              >
                Suggest a Project
              </button>
              <button 
                (click)="triggerQuickPrompt('Recommend a coding LLM')"
                class="text-[11px] px-2.5 py-1.5 rounded-full border border-borderBg-light dark:border-borderBg-dark hover:border-neon-cyan/40 bg-slate-100/50 dark:bg-slate-800/30 text-slate-400 hover:text-neon-cyan transition-colors"
              >
                Recommend LLM
              </button>
            </div>
          }

          <!-- Input Form -->
          <form (submit)="handleSendMessage($event)" class="p-3 border-t border-borderBg-light dark:border-borderBg-dark flex items-center space-x-2">
            <button
              type="button"
              (click)="toggleListening()"
              [class]="'p-2.5 rounded-xl border transition-all duration-300 ' + 
                (isListening 
                  ? 'bg-rose-500/20 border-rose-500 text-rose-500 animate-pulse' 
                  : 'border-borderBg-light dark:border-borderBg-dark hover:bg-slate-100 dark:hover:bg-slate-800 text-slate-500')"
            >
              @if (isListening) {
                <app-icon name="mic-off" className="w-5 h-5"></app-icon>
              } @else {
                <app-icon name="mic" className="w-5 h-5"></app-icon>
              }
            </button>
            <input
              type="text"
              [(ngModel)]="inputText"
              name="chatInput"
              [placeholder]="isListening ? 'Listening...' : 'Type a question...'"
              [disabled]="isListening"
              class="flex-1 min-w-0 bg-slate-100 dark:bg-slate-800/50 border border-borderBg-light dark:border-borderBg-dark rounded-xl px-3 sm:px-4 py-2.5 text-sm focus:outline-none focus:border-neon-cyan transition-all"
            />
            <button
              type="submit"
              class="p-2.5 rounded-xl bg-gradient-to-r from-neon-cyan to-neon-violet text-white shadow-neon-cyan hover:scale-105 active:scale-95 transition-all"
            >
              <app-icon name="send" className="w-5 h-5"></app-icon>
            </button>
          </form>

        </div>
      }

    </div>
  `
})
export class ChatbotComponent implements OnInit, AfterViewChecked {
  @ViewChild('messagesContainer') private messagesContainer?: ElementRef<HTMLDivElement>;
  @Output() openMentorPage = new EventEmitter<void>();

  authService = inject(AuthService);
  learningService = inject(LearningService);
  private mentorService = inject(MentorService);
  private platformId = inject(PLATFORM_ID);

  isOpen: boolean = false;
  inputText: string = '';
  isListening: boolean = false;
  private recognition: any = null;

  messages: Message[] = [];

  ngOnInit(): void {
    const username = this.authService.user()?.username || 'Learner';
    this.messages = [
      {
        sender: 'assistant',
        text: `Hello ${username}! I am your AI Mentor. How can I assist your AI learning journey today?`
      }
    ];

    if (isPlatformBrowser(this.platformId)) {
      const SpeechRecognition = (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;
      if (SpeechRecognition) {
        const rec = new SpeechRecognition();
        rec.continuous = false;
        rec.interimResults = false;
        rec.lang = 'en-US';

        rec.onstart = () => { this.isListening = true; };
        rec.onresult = (event: any) => {
          this.inputText = event.results[0][0].transcript;
          this.isListening = false;
        };
        rec.onerror = (e: any) => {
          console.error('Speech recognition error:', e);
          this.isListening = false;
        };
        rec.onend = () => { this.isListening = false; };

        this.recognition = rec;
      }
    }
  }

  ngAfterViewChecked(): void {
    this.scrollToBottom();
  }

  private scrollToBottom(): void {
    if (this.messagesContainer) {
      try {
        this.messagesContainer.nativeElement.scrollTop = this.messagesContainer.nativeElement.scrollHeight;
      } catch {}
    }
  }

  toggleListening(): void {
    if (!this.recognition) {
      alert('Speech Recognition is not supported in this browser. Please try Chrome or Edge.');
      return;
    }
    if (this.isListening) {
      this.recognition.stop();
    } else {
      this.recognition.start();
    }
  }

  generateAIResponse(input: string): { text: string; code?: string } {
    const normalized = input.toLowerCase();

    if (normalized.includes('project') || normalized.includes('exercise')) {
      return {
        text: "Here is a personalized Generative AI Mini-Project idea for your level:\n\n**AI PDF Summarizer & Q&A Assistant**\n- **Difficulty**: Intermediate\n- **Stack**: Python, LangChain, Pinecone Vector Database, OpenAI API.\n- **Task**: Load a PDF, segment text, write to Pinecone, retrieve matching chunks, and synthesize answers using GPT-4o.",
        code: `import os\nfrom langchain_community.document_loaders import PyPDFLoader\nfrom langchain_text_splitters import RecursiveCharacterTextSplitter\nfrom langchain_openai import OpenAIEmbeddings, ChatOpenAI\nfrom langchain_community.vectorstores import Pinecone\n\n# Load and Split Document\nloader = PyPDFLoader("paper.pdf")\npages = loader.load()\ntext_splitter = RecursiveCharacterTextSplitter(chunk_size=1000, chunk_overlap=100)\ndocs = text_splitter.split_documents(pages)\n\n# Embed and Store in Vector DB\nembeddings = OpenAIEmbeddings()\nvector_db = Pinecone.from_documents(docs, embeddings, index_name="ai-learning")`
      };
    }

    if (normalized.includes('rag') || normalized.includes('retrieval')) {
      return {
        text: "Retrieval-Augmented Generation (RAG) is a technique that extends LLM knowledge by pulling relevant facts from external data sources (like PDFs, DBs, or Webpages) and feeding them inside the prompt context. This drastically limits hallucinations.",
        code: `# High-level flow\nContext = retrieve_docs_from_vector_store(user_query)\nPrompt = f"Using this context: {Context}. Answer: {user_query}"\nResponse = llm.generate(Prompt)`
      };
    }

    if (normalized.includes('tool') || normalized.includes('model') || normalized.includes('recommend')) {
      const tools = this.learningService.tools();
      const topTool = tools[1] || { name: 'Claude 3.5 Sonnet', category: 'LLMs', popularityScore: 9.7, communityRating: 4.8 };
      return {
        text: `I recommend checking out **${topTool.name}** under the **${topTool.category}** category. It currently has a popularity score of ${topTool.popularityScore} and community rating of ${topTool.communityRating}. It performs extremely well for writing and explaining code!`
      };
    }

    if (normalized.includes('help') || normalized.includes('learn') || normalized.includes('roadmap')) {
      const nodes = this.learningService.nodes();
      const nextNode = nodes.find(n => n.status !== 'COMPLETED') || { title: 'AI Foundations' };
      return {
        text: `Based on your goal, you should focus on your next pending roadmap module: **${nextNode.title}**. Completing it will earn you 200 XP and bring you closer to leveling up! Let me know if you want me to explain any specific subtopic inside it.`
      };
    }

    return {
      text: "That is an interesting topic! I recommend studying the core concepts in the 'Learning Modules' section, taking the quizzes to validate your knowledge, and using libraries like PyTorch or LangChain to construct hands-on AI wrappers."
    };
  }

  openFullMentor(): void {
    this.isOpen = false;
    this.openMentorPage.emit();
  }

  async handleSendMessage(e?: Event): Promise<void> {
    if (e) e.preventDefault();
    const sentText = this.inputText.trim();
    if (!sentText) return;

    this.messages.push({ sender: 'user', text: sentText });
    this.inputText = '';

    const user = this.authService.user();
    if (!user || user.id <= 0) {
      this.messages.push({
        sender: 'assistant',
        text: 'Please sign in to chat with your personalized AI Mentor and save conversation history.'
      });
      return;
    }

    const res = await this.mentorService.sendMessage({ message: sentText });
    if (res?.latestMessage?.message) {
      this.messages.push({ sender: 'assistant', text: res.latestMessage.message });
    } else if (this.mentorService.errorMessage()) {
      this.messages.push({ sender: 'assistant', text: this.mentorService.errorMessage() });
    }
  }

  async triggerQuickPrompt(prompt: string): Promise<void> {
    this.inputText = prompt;
    await this.handleSendMessage();
  }
}
