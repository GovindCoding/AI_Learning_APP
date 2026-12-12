import { Injectable, signal, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import {
  Assessment,
  AssessmentAttemptSummary,
  AssessmentQuestionItem,
  AssessmentResult,
  LearningRecommendation
} from '../types';
import { AuthService } from './auth.service';
import { LearningService } from './learning.service';
import { environment } from '../../environments/environment';

const API_BASE_URL = environment.apiBaseUrl;

@Injectable({
  providedIn: 'root'
})
export class AssessmentService {
  private platformId = inject(PLATFORM_ID);
  private authService = inject(AuthService);
  private learningService = inject(LearningService);

  readonly assessments = signal<Assessment[]>([]);
  readonly activeQuestions = signal<AssessmentQuestionItem[]>([]);
  readonly activeAssessment = signal<Assessment | null>(null);
  readonly latestResult = signal<AssessmentResult | null>(null);
  readonly history = signal<AssessmentAttemptSummary[]>([]);
  readonly recommendations = signal<LearningRecommendation[]>([]);
  readonly pendingAssessmentModuleId = signal<number | null>(null);
  readonly loading = signal<boolean>(false);

  private authHeaders(): Record<string, string> {
    const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    return headers;
  }

  async loadCatalogAndHistory(): Promise<void> {
    const user = this.authService.user();
    if (!user || user.id <= 0) return;

    this.loading.set(true);
    try {
      const headers = this.authHeaders();
      const [listRes, histRes, recRes] = await Promise.all([
        fetch(`${API_BASE_URL}/assessments`, { headers }),
        fetch(`${API_BASE_URL}/assessments/history?userId=${user.id}`, { headers }),
        fetch(`${API_BASE_URL}/assessments/recommendations?userId=${user.id}`, { headers })
      ]);
      if (listRes.ok) {
        this.assessments.set(await listRes.json());
      } else {
        this.loadOfflineAssessments();
      }
      if (histRes.ok) this.history.set(await histRes.json());
      if (recRes.ok) this.recommendations.set(await recRes.json());
    } catch {
      this.loadOfflineAssessments();
    } finally {
      this.loading.set(false);
    }
  }

  async startAssessment(assessmentId: number): Promise<void> {
    this.loading.set(true);
    this.latestResult.set(null);
    try {
      const res = await fetch(`${API_BASE_URL}/assessments/${assessmentId}/questions`, {
        headers: this.authHeaders()
      });
      if (res.ok) {
        const data = await res.json();
        this.activeAssessment.set(data.assessment);
        this.activeQuestions.set(data.questions ?? []);
        return;
      }
    } catch {}
    finally {
      this.loading.set(false);
    }
    // Offline fallback sample questions without exposing answer keys
    const match = this.assessments().find(a => a.id === assessmentId) ?? this.assessments()[0] ?? null;
    this.activeAssessment.set(match);
    this.activeQuestions.set([
      {
        id: 1,
        question: 'Which best describes Machine Learning within Artificial Intelligence?',
        questionType: 'MCQ_SINGLE',
        options: [
          'Systems that learn patterns from data without explicit step-by-step rules',
          'Static HTML pages rendered in a browser',
          'Hardware cooling fans on GPU racks',
          'Manual SQL backups'
        ],
        difficultyLevel: 'ABSOLUTE_BEGINNER',
        topic: 'AI Basics',
        marks: 1
      },
      {
        id: 2,
        question: 'True or False: Inference refers to running a trained model on new input to produce outputs.',
        questionType: 'TRUE_FALSE',
        options: ['True', 'False'],
        difficultyLevel: 'ABSOLUTE_BEGINNER',
        topic: 'AI Terminology',
        marks: 1
      }
    ]);
  }

  async submitAssessment(assessmentId: number, answers: Record<number, string>, timeTakenSeconds: number): Promise<AssessmentResult | null> {
    const user = this.authService.user();
    if (!user) return null;

    this.loading.set(true);
    try {
      const res = await fetch(`${API_BASE_URL}/assessments/${assessmentId}/submit`, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify({
          userId: user.id,
          answers,
          timeTakenSeconds
        })
      });
      if (res.ok) {
        const result: AssessmentResult = await res.json();
        this.latestResult.set(result);
        await this.loadCatalogAndHistory();
        return result;
      }
    } catch {}
    finally {
      this.loading.set(false);
    }
    return null;
  }

  async loadAttemptResult(attemptId: number): Promise<void> {
    this.loading.set(true);
    try {
      const res = await fetch(`${API_BASE_URL}/assessments/attempts/${attemptId}/result`, {
        headers: this.authHeaders()
      });
      if (res.ok) {
        this.latestResult.set(await res.json());
      }
    } finally {
      this.loading.set(false);
    }
  }

  async generateAiQuestions(assessmentId: number, topic: string, count = 3): Promise<{ providerConfigured: boolean; message: string; createdCount: number }> {
    const res = await fetch(`${API_BASE_URL}/assessments/${assessmentId}/generate-questions`, {
      method: 'POST',
      headers: this.authHeaders(),
      body: JSON.stringify({ topic, count })
    });
    return res.json();
  }

  private loadOfflineAssessments(): void {
    const modules = this.learningService.curriculumModules().slice(0, 6);
    this.assessments.set(modules.map((m, idx) => ({
      id: idx + 1,
      module: m,
      title: `${m.title} Knowledge Assessment`,
      description: `Evaluates conceptual clarity and practical application for ${m.title}.`,
      assessmentType: 'ADAPTIVE_MODULE_QUIZ',
      passingPercentage: 70,
      timeLimitMinutes: 15,
      active: true
    })));
  }
}
