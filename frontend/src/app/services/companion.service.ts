import { Injectable, signal, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import {
  CompanionPreference,
  GuidedProjectWithProgress,
  InterviewSessionItem,
  LearnerMemory,
  LearningInsights,
  MisconceptionRecord,
  PlaygroundExercise,
  RagCitation,
  RagDocument,
  RevisionItem
} from '../types';
import { environment } from '../../environments/environment';

const API_BASE_URL = environment.apiBaseUrl;

@Injectable({
  providedIn: 'root'
})
export class CompanionService {
  private platformId = inject(PLATFORM_ID);

  readonly preferences = signal<CompanionPreference>({
    interactionMode: 'DIRECT',
    teachingMode: 'BEGINNER',
    preferredLanguage: 'EN',
    defaultCodingLanguage: 'Python',
    revisionRemindersEnabled: true,
    voiceAutoSpeak: false,
    playbackSpeed: 1.0
  });
  readonly memories = signal<LearnerMemory[]>([]);
  readonly ragDocuments = signal<RagDocument[]>([]);
  readonly ragResults = signal<RagCitation[]>([]);
  readonly misconceptions = signal<MisconceptionRecord[]>([]);
  readonly dueRevisions = signal<RevisionItem[]>([]);
  readonly upcomingRevisions = signal<RevisionItem[]>([]);
  readonly exercises = signal<PlaygroundExercise[]>([]);
  readonly projects = signal<GuidedProjectWithProgress[]>([]);
  readonly interviews = signal<InterviewSessionItem[]>([]);
  readonly insights = signal<LearningInsights | null>(null);
  readonly knowledgeDashboard = signal<any>(null);
  readonly adminOverview = signal<any>(null);

  private authHeaders(isJson = true): Record<string, string> {
    const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
    const headers: Record<string, string> = {};
    if (isJson) headers['Content-Type'] = 'application/json';
    if (token) headers['Authorization'] = `Bearer ${token}`;
    return headers;
  }

  async loadPreferences(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/preferences`, { headers: this.authHeaders() });
      if (res.ok) this.preferences.set(await res.json());
    } catch {}
  }

  async savePreferences(patch: Partial<CompanionPreference>): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/preferences`, {
        method: 'PUT',
        headers: this.authHeaders(),
        body: JSON.stringify(patch)
      });
      if (res.ok) this.preferences.set(await res.json());
    } catch {}
  }

  async loadMemoriesAndMisconceptions(): Promise<void> {
    try {
      const headers = this.authHeaders();
      const [memRes, miscRes] = await Promise.all([
        fetch(`${API_BASE_URL}/companion/memories`, { headers }),
        fetch(`${API_BASE_URL}/companion/misconceptions`, { headers })
      ]);
      if (memRes.ok) this.memories.set(await memRes.json());
      if (miscRes.ok) this.misconceptions.set(await miscRes.json());
    } catch {}
  }

  async addMemory(payload: { memoryType: string; topic: string; content: string; confidenceLevel?: string }): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/memories`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify(payload)
    });
    if (res.ok) await this.loadMemoriesAndMisconceptions();
  }

  async updateMemory(id: number, payload: { topic?: string; content?: string; confidenceLevel?: string }): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/memories/${id}`, {
      method: 'PUT',
      headers: this.authHeaders(),
      body: JSON.stringify(payload)
    });
    if (res.ok) await this.loadMemoriesAndMisconceptions();
  }

  async deleteMemory(id: number): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/memories/${id}`, {
      method: 'DELETE',
      headers: this.authHeaders()
    });
    if (res.ok) await this.loadMemoriesAndMisconceptions();
  }

  async clearAllMemories(): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/memories`, {
      method: 'DELETE',
      headers: this.authHeaders()
    });
    if (res.ok) await this.loadMemoriesAndMisconceptions();
  }

  async loadKnowledgeDashboard(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/knowledge-model`, { headers: this.authHeaders() });
      if (res.ok) this.knowledgeDashboard.set(await res.json());
    } catch {}
  }

  async resolveMisconception(id: number): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/misconceptions/${id}/resolve`, {
      method: 'PUT',
      headers: this.authHeaders()
    });
    if (res.ok) await this.loadMemoriesAndMisconceptions();
  }

  async loadRagDocuments(includePending = false): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/rag/documents?includePending=${includePending}`, {
        headers: this.authHeaders()
      });
      if (res.ok) this.ragDocuments.set(await res.json());
    } catch {}
  }

  async searchRag(query: string, collectionName?: string, moduleId?: number | null): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/rag/search`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ query, collectionName, moduleId, topK: 5 })
    });
    if (res.ok) this.ragResults.set(await res.json());
  }

  async ingestRagNote(payload: { title: string; collectionName: string; tags: string; content: string }): Promise<boolean> {
    const res = await fetch(`${API_BASE_URL}/companion/rag/documents`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ ...payload, sourceType: 'MARKDOWN' })
    });
    if (res.ok) {
      await this.loadRagDocuments(true);
      return true;
    }
    return false;
  }

  async uploadRagFile(file: File, title: string, collectionName: string, tags: string): Promise<{ ok: boolean; message?: string }> {
    const form = new FormData();
    form.append('file', file);
    if (title) form.append('title', title);
    if (collectionName) form.append('collectionName', collectionName);
    if (tags) form.append('tags', tags);
    const res = await fetch(`${API_BASE_URL}/companion/rag/documents/upload`, {
      method: 'POST',
      headers: this.authHeaders(false),
      body: form
    });
    if (res.ok) {
      await this.loadRagDocuments(true);
      return { ok: true };
    }
    const err = await res.json().catch(() => ({ message: 'Upload failed' }));
    return { ok: false, message: err.message };
  }

  async loadPlaygroundExercises(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/playground/exercises`, { headers: this.authHeaders() });
      if (res.ok) this.exercises.set(await res.json());
    } catch {}
  }

  async runPlaygroundAction(payload: {
    language: string;
    code: string;
    mode: string;
    actualOutput?: string;
    expectedOutput?: string;
  }): Promise<any> {
    const res = await fetch(`${API_BASE_URL}/companion/playground/analyze`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify(payload)
    });
    return res.json();
  }

  async analyzeVisual(payload: { moduleId?: number | null; prompt: string; imageBase64: string; mimeType: string }): Promise<any> {
    const res = await fetch(`${API_BASE_URL}/companion/visual/analyze`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify(payload)
    });
    return res.json();
  }

  async loadRevisions(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/revisions/summary`, { headers: this.authHeaders() });
      if (res.ok) {
        const data = await res.json();
        this.dueRevisions.set(data.dueItems ?? []);
        this.upcomingRevisions.set(data.upcomingItems ?? []);
      }
    } catch {}
  }

  async submitRevisionQuality(itemId: number, quality: number): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/revisions/${itemId}/review`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ quality })
    });
    if (res.ok) await this.loadRevisions();
  }

  async loadProjects(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/projects`, { headers: this.authHeaders() });
      if (res.ok) this.projects.set(await res.json());
    } catch {}
  }

  async completeProjectMilestone(projectId: number, milestoneIndex: number, notes?: string): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/projects/${projectId}/milestone`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ milestoneIndex, notes })
    });
    if (res.ok) await this.loadProjects();
  }

  async loadInterviews(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/interviews`, { headers: this.authHeaders() });
      if (res.ok) this.interviews.set(await res.json());
    } catch {}
  }

  async startInterview(track: string, difficulty: string): Promise<InterviewSessionItem | null> {
    const res = await fetch(`${API_BASE_URL}/companion/interviews/start`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ track, difficulty })
    });
    if (res.ok) {
      const session = await res.json();
      await this.loadInterviews();
      return session;
    }
    return null;
  }

  async submitInterviewAnswer(sessionId: number, answer: string): Promise<InterviewSessionItem | null> {
    const res = await fetch(`${API_BASE_URL}/companion/interviews/${sessionId}/answer`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ answer })
    });
    if (res.ok) {
      const updated = await res.json();
      await this.loadInterviews();
      return updated;
    }
    return null;
  }

  async loadInsights(): Promise<void> {
    try {
      const res = await fetch(`${API_BASE_URL}/companion/insights`, { headers: this.authHeaders() });
      if (res.ok) this.insights.set(await res.json());
    } catch {}
  }

  async loadAdminOverview(): Promise<void> {
    const res = await fetch(`${API_BASE_URL}/companion/admin/overview`, { headers: this.authHeaders() });
    if (res.ok) this.adminOverview.set(await res.json());
  }

  async updateAdminToggle(key: string, enabled: boolean): Promise<void> {
    await fetch(`${API_BASE_URL}/companion/admin/toggles/${key}`, {
      method: 'PUT',
      headers: this.authHeaders(),
      body: JSON.stringify({ enabled })
    });
    await this.loadAdminOverview();
  }

  async savePromptTemplate(payload: { templateKey: string; title: string; systemPrompt: string; description: string }): Promise<void> {
    await fetch(`${API_BASE_URL}/companion/admin/prompt-templates`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ ...payload, approved: true, active: true })
    });
    await this.loadAdminOverview();
  }

  async updateRagApproval(docId: number, approved: boolean): Promise<void> {
    await fetch(`${API_BASE_URL}/companion/rag/documents/${docId}`, {
      method: 'PUT',
      headers: this.authHeaders(),
      body: JSON.stringify({ approved })
    });
    await this.loadAdminOverview();
  }

  async publishAiQuestion(questionId: number, approve: boolean): Promise<void> {
    await fetch(`${API_BASE_URL}/assessments/questions/${questionId}/publish`, {
      method: 'PUT',
      headers: this.authHeaders(),
      body: JSON.stringify({ approve })
    });
    await this.loadAdminOverview();
  }
}
