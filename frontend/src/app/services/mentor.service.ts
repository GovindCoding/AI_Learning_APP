import { Injectable, signal, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import {
  MentorChatResponse,
  MentorConversation,
  MentorMessage,
  MentorStatus,
  MisconceptionRecord,
  RagCitation
} from '../types';
import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

const API_BASE_URL = environment.apiBaseUrl;

export interface PendingMentorContext {
  moduleId?: number | null;
  lessonTopic?: string;
  prefillPrompt?: string;
  actionType?: string;
}

@Injectable({
  providedIn: 'root'
})
export class MentorService {
  private platformId = inject(PLATFORM_ID);
  private authService = inject(AuthService);

  readonly status = signal<MentorStatus | null>(null);
  readonly conversations = signal<MentorConversation[]>([]);
  readonly activeConversation = signal<MentorConversation | null>(null);
  readonly messages = signal<MentorMessage[]>([]);
  readonly sending = signal<boolean>(false);
  readonly errorMessage = signal<string>('');
  readonly pendingContext = signal<PendingMentorContext | null>(null);
  readonly lastCitations = signal<RagCitation[]>([]);
  readonly lastOrchestration = signal<MentorChatResponse['orchestration'] | null>(null);
  readonly lastMisconception = signal<MisconceptionRecord | null>(null);
  readonly lastKnowledgeGrounded = signal<boolean>(false);
  readonly lastAttributionTier = signal<string>('');
  readonly lastUnmetPrerequisites = signal<any[]>([]);

  private authHeaders(): Record<string, string> {
    const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    return headers;
  }

  async loadStatusAndConversations(moduleId?: number | null, query?: string): Promise<void> {
    const user = this.authService.user();
    if (!user || user.id <= 0) return;

    try {
      const headers = this.authHeaders();
      const params = new URLSearchParams({ userId: String(user.id) });
      if (moduleId) params.set('moduleId', String(moduleId));
      if (query && query.trim()) params.set('q', query.trim());

      const [statusRes, convRes] = await Promise.all([
        fetch(`${API_BASE_URL}/mentor/status`, { headers }),
        fetch(`${API_BASE_URL}/mentor/conversations?${params.toString()}`, { headers })
      ]);
      if (statusRes.ok) this.status.set(await statusRes.json());
      if (convRes.ok) this.conversations.set(await convRes.json());
    } catch {
      this.status.set({
        configured: false,
        activeProvider: 'none',
        activeModel: 'none',
        maxContextMessages: 12,
        maxOutputTokens: 900,
        rateLimitPerMinute: 20,
        setupMessage: 'Backend mentor service unreachable. Ensure learning-service is running and an AI provider key is configured on the server.'
      });
    }
  }

  async openConversation(conversationId: number): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/mentor/conversations/${conversationId}`, {
        headers: this.authHeaders()
      });
      if (res.ok) {
        const data = await res.json();
        this.activeConversation.set(data.conversation);
        this.messages.set(data.messages ?? []);
      }
    } catch {}
  }

  startNewConversation(): void {
    this.activeConversation.set(null);
    this.messages.set([]);
    this.errorMessage.set('');
  }

  async sendMessage(params: {
    message?: string;
    moduleId?: number | null;
    lessonTopic?: string;
    actionType?: string;
    programmingLanguage?: string;
    regenerate?: boolean;
    interactionMode?: string;
    teachingMode?: string;
    preferredLanguage?: string;
    ragCollection?: string | null;
  }): Promise<MentorChatResponse | null> {
    const user = this.authService.user();
    if (!user || user.id <= 0) return null;

    this.sending.set(true);
    this.errorMessage.set('');
    try {
      const res = await fetch(`${API_BASE_URL}/mentor/chat`, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify({
          userId: user.id,
          conversationId: this.activeConversation()?.id ?? null,
          moduleId: params.moduleId ?? this.activeConversation()?.module?.id ?? null,
          lessonTopic: params.lessonTopic ?? null,
          actionType: params.actionType ?? null,
          programmingLanguage: params.programmingLanguage ?? null,
          message: params.message ?? '',
          regenerate: params.regenerate ?? false,
          interactionMode: params.interactionMode ?? null,
          teachingMode: params.teachingMode ?? null,
          preferredLanguage: params.preferredLanguage ?? null,
          ragCollection: params.ragCollection ?? null
        })
      });

      const data = await res.json();
      if (!res.ok) {
        this.errorMessage.set(data?.message || 'Unable to contact AI Mentor right now.');
        return null;
      }

      this.activeConversation.set(data.conversation);
      this.messages.set(data.messages ?? []);
      this.status.set(data.providerStatus ?? this.status());
      this.lastCitations.set(data.citations ?? []);
      this.lastOrchestration.set(data.orchestration ?? null);
      this.lastMisconception.set(data.detectedMisconception ?? null);
      this.lastKnowledgeGrounded.set(Boolean(data.knowledgeGrounded));
      this.lastAttributionTier.set(data.attributionTier ?? '');
      this.lastUnmetPrerequisites.set(data.unmetPrerequisites ?? []);
      await this.loadStatusAndConversations();
      return data as MentorChatResponse;
    } catch {
      this.errorMessage.set('Network error reaching AI Mentor endpoint. Start backend services and configure an LLM provider.');
      return null;
    } finally {
      this.sending.set(false);
    }
  }

  async deleteConversation(conversationId: number): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/mentor/conversations/${conversationId}`, {
        method: 'DELETE',
        headers: this.authHeaders()
      });
      if (res.ok) {
        if (this.activeConversation()?.id === conversationId) {
          this.startNewConversation();
        }
        await this.loadStatusAndConversations();
      }
    } catch {}
  }

  async sendFeedback(messageId: number, helpful: boolean, feedbackCategory?: string, comment?: string): Promise<boolean> {
    try {
      const res = await fetch(`${API_BASE_URL}/mentor/feedback`, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify({
          messageId,
          helpful,
          feedbackCategory: feedbackCategory ?? (helpful ? 'HELPFUL' : 'NOT_HELPFUL'),
          comment: comment ?? null
        })
      });
      return res.ok;
    } catch {
      return false;
    }
  }
}
