import { Injectable, PLATFORM_ID, effect, inject, signal, untracked } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { AiThreatLandscapeItem, CyberIncident } from '../types';
import { mockAiThreatLandscape, mockCyberIncidents } from '../utils/cyber-mock-data';
import { AuthService } from './auth.service';
import { environment } from '../../environments/environment';

const API_BASE_URL = `${environment.apiBaseUrl}/cyber`;

@Injectable({
  providedIn: 'root'
})
export class CyberIntelligenceService {
  private platformId = inject(PLATFORM_ID);
  private authService = inject(AuthService);

  readonly incidents = signal<CyberIncident[]>(mockCyberIncidents);
  readonly aiThreatLandscape = signal<AiThreatLandscapeItem[]>(mockAiThreatLandscape);
  readonly bookmarkedIds = signal<number[]>([]);
  readonly loading = signal<boolean>(false);
  readonly syncing = signal<boolean>(false);
  readonly backendConnected = signal<boolean>(false);
  readonly lastSyncedAt = signal<string>(new Date().toISOString());

  constructor() {
    if (isPlatformBrowser(this.platformId)) {
      const savedBookmarks = localStorage.getItem('cyber_bookmarks');
      if (savedBookmarks) {
        try {
          this.bookmarkedIds.set(JSON.parse(savedBookmarks));
        } catch {}
      }
    }

    let lastUserId: number | null = null;
    effect(() => {
      const user = this.authService.user();
      if (isPlatformBrowser(this.platformId) && user && lastUserId !== user.id) {
        lastUserId = user.id;
        untracked(() => {
          this.fetchIntelligence(user.id);
        });
      }
    });
  }

  async fetchIntelligence(userId?: number): Promise<void> {
    this.loading.set(true);
    try {
      const [incRes, aiRes] = await Promise.all([
        fetch(`${API_BASE_URL}/incidents?size=100`),
        fetch(`${API_BASE_URL}/ai-threats`)
      ]);

      if (incRes.ok) {
        const data = await incRes.json();
        const items: CyberIncident[] = Array.isArray(data) ? data : (data.content || []);
        if (items.length > 0) {
          this.incidents.set(items);
          this.backendConnected.set(true);
          this.lastSyncedAt.set(new Date().toISOString());
        }
      }

      if (aiRes.ok) {
        const aiData = await aiRes.json();
        if (Array.isArray(aiData) && aiData.length > 0) {
          this.aiThreatLandscape.set(aiData);
        }
      }

      if (userId) {
        const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
        const bRes = await fetch(`${API_BASE_URL}/bookmarks?userId=${userId}`, {
          headers: token ? { Authorization: `Bearer ${token}` } : {}
        });
        if (bRes.ok) {
          const bData: CyberIncident[] = await bRes.json();
          const ids = bData.map(item => item.id);
          this.bookmarkedIds.set(ids);
          if (isPlatformBrowser(this.platformId)) {
            localStorage.setItem('cyber_bookmarks', JSON.stringify(ids));
          }
        }
      }
    } catch {
      this.backendConnected.set(false);
    } finally {
      this.loading.set(false);
    }
  }

  async syncTrustedFeeds(): Promise<{ success: boolean; newlyIngestedCount: number }> {
    this.syncing.set(true);
    try {
      const res = await fetch(`${API_BASE_URL}/sync`, { method: 'POST' });
      if (res.ok) {
        const body = await res.json();
        await this.fetchIntelligence(this.authService.user()?.id);
        this.lastSyncedAt.set(new Date().toISOString());
        return {
          success: true,
          newlyIngestedCount: body.newlyIngestedCount || 0
        };
      }
    } catch {
      // Offline graceful mode
    } finally {
      this.syncing.set(false);
    }

    this.lastSyncedAt.set(new Date().toISOString());
    return { success: false, newlyIngestedCount: 0 };
  }

  async toggleBookmark(incidentId: number): Promise<void> {
    const user = this.authService.user();
    if (user && this.backendConnected()) {
      try {
        const token = isPlatformBrowser(this.platformId) ? localStorage.getItem('ai_token') : null;
        const res = await fetch(`${API_BASE_URL}/incidents/${incidentId}/bookmark?userId=${user.id}`, {
          method: 'POST',
          headers: token ? { Authorization: `Bearer ${token}` } : {}
        });
        if (res.ok) {
          const data = await res.json();
          this.updateLocalBookmark(incidentId, !!data.bookmarked);
          return;
        }
      } catch {}
    }

    const exists = this.bookmarkedIds().includes(incidentId);
    this.updateLocalBookmark(incidentId, !exists);
  }

  private updateLocalBookmark(incidentId: number, bookmarked: boolean): void {
    this.bookmarkedIds.update(prev => {
      const next = bookmarked
        ? Array.from(new Set([...prev, incidentId]))
        : prev.filter(id => id !== incidentId);
      if (isPlatformBrowser(this.platformId)) {
        localStorage.setItem('cyber_bookmarks', JSON.stringify(next));
      }
      return next;
    });
  }
}
