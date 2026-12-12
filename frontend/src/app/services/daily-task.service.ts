import { Injectable, signal, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { DailyLearningTask, DailyTaskSummary, LearningModule } from '../types';
import { AuthService } from './auth.service';
import { LearningService } from './learning.service';
import { environment } from '../../environments/environment';

const API_BASE_URL = environment.apiBaseUrl;

@Injectable({
  providedIn: 'root'
})
export class DailyTaskService {
  private platformId = inject(PLATFORM_ID);
  private authService = inject(AuthService);
  private learningService = inject(LearningService);

  readonly todayTasks = signal<DailyLearningTask[]>([]);
  readonly upcomingTasks = signal<DailyLearningTask[]>([]);
  readonly historyTasks = signal<DailyLearningTask[]>([]);
  readonly summary = signal<DailyTaskSummary | null>(null);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string>('');

  private authHeaders(): Record<string, string> {
    const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (token) headers['Authorization'] = `Bearer ${token}`;
    return headers;
  }

  private getStorageKey(userId: number): string {
    return `ai_daily_tasks_u_${userId}`;
  }

  async loadAll(): Promise<void> {
    const user = this.authService.user();
    if (!user || user.id <= 0) return;

    this.loading.set(true);
    this.errorMessage.set('');
    try {
      const headers = this.authHeaders();
      const [todayRes, upcomingRes, historyRes, summaryRes] = await Promise.all([
        fetch(`${API_BASE_URL}/daily-tasks/today?userId=${user.id}`, { headers }),
        fetch(`${API_BASE_URL}/daily-tasks/upcoming?userId=${user.id}`, { headers }),
        fetch(`${API_BASE_URL}/daily-tasks/history?userId=${user.id}`, { headers }),
        fetch(`${API_BASE_URL}/daily-tasks/summary?userId=${user.id}`, { headers })
      ]);

      if (todayRes.ok && upcomingRes.ok && historyRes.ok && summaryRes.ok) {
        const [today, upcoming, history, summary] = await Promise.all([
          todayRes.json(),
          upcomingRes.json(),
          historyRes.json(),
          summaryRes.json()
        ]);
        this.todayTasks.set(today);
        this.upcomingTasks.set(upcoming);
        this.historyTasks.set(history);
        this.summary.set(summary);
        this.saveLocalSnapshot(user.id, [...today, ...upcoming, ...history]);
        return;
      }
      this.loadLocalFallback(user.id);
    } catch {
      this.loadLocalFallback(user.id);
    } finally {
      this.loading.set(false);
    }
  }

  async generateTasks(params: {
    currentLevel?: string;
    dailyAvailability?: string;
    preferredSchedule?: string;
    replacePending?: boolean;
  } = {}): Promise<void> {
    const user = this.authService.user();
    if (!user || user.id <= 0) return;

    this.loading.set(true);
    this.errorMessage.set('');
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/generate`, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify({
          userId: user.id,
          currentLevel: params.currentLevel ?? user.learningProfile?.currentLevel ?? 'Absolute Beginner',
          dailyAvailability: params.dailyAvailability ?? user.learningProfile?.dailyAvailability ?? '30 minutes',
          preferredSchedule: params.preferredSchedule ?? user.learningProfile?.preferredSchedule ?? 'Daily',
          replacePending: params.replacePending ?? true
        })
      });
      if (res.ok) {
        const data = await res.json();
        this.todayTasks.set(data.today ?? []);
        this.upcomingTasks.set(data.upcoming ?? []);
        this.summary.set(data.summary ?? null);
        await this.loadAll();
        return;
      }
      this.generateLocalFallback(user.id, params.dailyAvailability ?? '30 minutes');
    } catch {
      this.generateLocalFallback(user.id, params.dailyAvailability ?? '30 minutes');
    } finally {
      this.loading.set(false);
    }
  }

  async startTask(taskId: number): Promise<void> {
    const user = this.authService.user();
    if (!user) return;
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/${taskId}/start`, {
        method: 'PUT',
        headers: this.authHeaders()
      });
      if (res.ok) {
        const updated: DailyLearningTask = await res.json();
        this.patchTaskInSignals(updated);
        return;
      }
    } catch {}
    this.updateLocalTaskStatus(user.id, taskId, 'IN_PROGRESS');
  }

  async pauseTask(taskId: number): Promise<void> {
    const user = this.authService.user();
    if (!user) return;
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/${taskId}/pause`, {
        method: 'PUT',
        headers: this.authHeaders()
      });
      if (res.ok) {
        const updated: DailyLearningTask = await res.json();
        this.patchTaskInSignals(updated);
        return;
      }
    } catch {}
    this.updateLocalTaskStatus(user.id, taskId, 'PAUSED');
  }

  async completeTask(taskId: number): Promise<void> {
    const user = this.authService.user();
    if (!user) return;
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/${taskId}/complete`, {
        method: 'PUT',
        headers: this.authHeaders()
      });
      if (res.ok) {
        await this.loadAll();
        return;
      }
    } catch {}
    this.updateLocalTaskStatus(user.id, taskId, 'COMPLETED');
  }

  async rescheduleTask(taskId: number, scheduledDate: string): Promise<void> {
    const user = this.authService.user();
    if (!user) return;
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/${taskId}/reschedule`, {
        method: 'PUT',
        headers: this.authHeaders(),
        body: JSON.stringify({ scheduledDate })
      });
      if (res.ok) {
        await this.loadAll();
        return;
      }
    } catch {}
    this.updateLocalTaskStatus(user.id, taskId, 'RESCHEDULED', scheduledDate);
  }

  async rescheduleOverdue(): Promise<void> {
    const user = this.authService.user();
    if (!user) return;
    try {
      const res = await fetch(`${API_BASE_URL}/daily-tasks/reschedule-overdue`, {
        method: 'POST',
        headers: this.authHeaders()
      });
      if (res.ok) {
        await this.loadAll();
        return;
      }
    } catch {}
    const today = new Date().toISOString().split('T')[0];
    const all = this.readLocalSnapshot(user.id).map(t =>
      t.scheduledDate < today && t.status !== 'COMPLETED'
        ? { ...t, scheduledDate: today, status: 'RESCHEDULED' as const }
        : t
    );
    this.saveLocalSnapshot(user.id, all);
    this.applyLocalPartition(user.id, all);
  }

  private patchTaskInSignals(updated: DailyLearningTask): void {
    this.todayTasks.set(this.todayTasks().map(t => (t.id === updated.id ? updated : t)));
    this.upcomingTasks.set(this.upcomingTasks().map(t => (t.id === updated.id ? updated : t)));
  }

  private loadLocalFallback(userId: number): void {
    const stored = this.readLocalSnapshot(userId);
    if (stored.length > 0) {
      this.applyLocalPartition(userId, stored);
    } else {
      this.generateLocalFallback(userId, this.authService.user()?.learningProfile?.dailyAvailability ?? '30 minutes');
    }
  }

  private generateLocalFallback(userId: number, availability: string): void {
    const budget = availability.includes('15') ? 15 : availability.includes('60') || availability.includes('1 hour') ? 60 : 30;
    const modules: LearningModule[] = this.learningService.curriculumModules().slice(0, 4);
    const baseDate = new Date();
    const tasks: DailyLearningTask[] = [];
    let seq = 1;
    let dayOffset = 0;
    let used = 0;

    for (const mod of modules) {
      const topics = (mod.subtopics || mod.title).split(',').map(s => s.trim()).filter(Boolean);
      for (const topic of topics) {
        const dur = Math.min(15, budget);
        if (used + dur > budget) {
          dayOffset++;
          used = 0;
        }
        const dt = new Date(baseDate);
        dt.setDate(dt.getDate() + dayOffset);
        tasks.push({
          id: seq,
          userId,
          module: mod,
          lessonId: `M${mod.id}-T${seq}`,
          title: `Understand: ${topic}`,
          description: `Study ${topic} in ${mod.title}.`,
          learningObjective: mod.learningObjectives,
          taskType: seq % 2 === 0 ? 'READ_DOCS' : 'CONCEPT_STUDY',
          difficultyLevel: mod.difficultyLevel,
          estimatedDurationMinutes: dur,
          prerequisites: mod.prerequisites,
          learningResources: mod.readingMaterial,
          completionCriteria: `Summarize ${topic} in your own words.`,
          scheduledDate: dt.toISOString().split('T')[0],
          status: 'PENDING',
          sequenceOrder: seq++
        });
        used += dur;
      }
    }
    this.saveLocalSnapshot(userId, tasks);
    this.applyLocalPartition(userId, tasks);
  }

  private updateLocalTaskStatus(userId: number, taskId: number, status: DailyLearningTask['status'], newDate?: string): void {
    const now = new Date().toISOString();
    const all = this.readLocalSnapshot(userId).map(t => {
      if (t.id !== taskId) return t;
      return {
        ...t,
        status,
        scheduledDate: newDate ?? t.scheduledDate,
        startedAt: t.startedAt ?? now,
        completedAt: status === 'COMPLETED' ? now : t.completedAt
      };
    });
    this.saveLocalSnapshot(userId, all);
    this.applyLocalPartition(userId, all);
  }

  private applyLocalPartition(userId: number, all: DailyLearningTask[]): void {
    const today = new Date().toISOString().split('T')[0];
    const todayList = all.filter(t => t.scheduledDate === today);
    const upcomingList = all.filter(t => t.scheduledDate > today && t.status !== 'COMPLETED');
    const historyList = all.filter(t => t.status === 'COMPLETED');
    const overdueCount = all.filter(t => t.scheduledDate < today && t.status !== 'COMPLETED').length;
    const completedToday = todayList.filter(t => t.status === 'COMPLETED').length;
    const remainingMin = todayList
      .filter(t => t.status !== 'COMPLETED')
      .reduce((acc, t) => acc + t.estimatedDurationMinutes, 0);

    this.todayTasks.set(todayList);
    this.upcomingTasks.set(upcomingList);
    this.historyTasks.set(historyList);
    this.summary.set({
      todayGoalLabel: this.authService.user()?.learningProfile?.dailyAvailability ?? '30 minutes',
      todayGoalMinutes: 30,
      totalTodayTasks: todayList.length,
      completedTodayTasks: completedToday,
      remainingTodayTasks: Math.max(0, todayList.length - completedToday),
      estimatedRemainingMinutesToday: remainingMin,
      dailyCompletionPercentage: todayList.length ? Math.round((completedToday * 100) / todayList.length) : 0,
      currentStreak: historyList.length > 0 ? 1 : 0,
      weeklyCompletedTasks: historyList.length,
      weeklyMinutesStudied: historyList.reduce((acc, t) => acc + t.estimatedDurationMinutes, 0),
      overdueTaskCount: overdueCount,
      totalCompletedTasks: historyList.length,
      totalPendingTasks: all.filter(t => t.status !== 'COMPLETED').length
    });
  }

  private readLocalSnapshot(userId: number): DailyLearningTask[] {
    if (!isPlatformBrowser(this.platformId)) return [];
    try {
      const raw = localStorage.getItem(this.getStorageKey(userId));
      return raw ? JSON.parse(raw) : [];
    } catch {
      return [];
    }
  }

  private saveLocalSnapshot(userId: number, tasks: DailyLearningTask[]): void {
    if (!isPlatformBrowser(this.platformId)) return;
    localStorage.setItem(this.getStorageKey(userId), JSON.stringify(tasks));
  }
}
