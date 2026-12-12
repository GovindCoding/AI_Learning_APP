import { Injectable, signal, inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { InterestCategory } from '../types';
import { SEED_INTEREST_CATEGORIES } from '../utils/curriculum-data';
import { environment } from '../../environments/environment';
import { AuthService, MANAGED_USERS_STORAGE_KEY, loadManagedUsersFromStorage } from './auth.service';

const INTERESTS_URL = `${environment.apiBaseUrl}/interests`;
const USER_INTERESTS_URL = `${environment.apiBaseUrl}/users/interests`;
const LOCAL_INTERESTS_KEY = 'ai_interest_categories';

@Injectable({
  providedIn: 'root'
})
export class InterestService {
  private platformId = inject(PLATFORM_ID);
  private authService = inject(AuthService);

  readonly categories = signal<InterestCategory[]>(SEED_INTEREST_CATEGORIES);

  private authHeaders(): HeadersInit {
    const token = this.authService.token();
    return {
      'Content-Type': 'application/json',
      ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };
  }

  private loadLocalCategories(): InterestCategory[] {
    if (!isPlatformBrowser(this.platformId)) {
      return SEED_INTEREST_CATEGORIES;
    }
    try {
      const raw = localStorage.getItem(LOCAL_INTERESTS_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed) && parsed.length > 0) {
          return parsed;
        }
      }
    } catch {
      // Fallback to default seed list
    }
    localStorage.setItem(LOCAL_INTERESTS_KEY, JSON.stringify(SEED_INTEREST_CATEGORIES));
    return SEED_INTEREST_CATEGORIES;
  }

  async loadActiveInterests(): Promise<InterestCategory[]> {
    try {
      const res = await fetch(INTERESTS_URL);
      if (res.ok) {
        const list = (await res.json()) as InterestCategory[];
        if (Array.isArray(list) && list.length > 0) {
          this.categories.set(list);
          if (isPlatformBrowser(this.platformId)) {
            localStorage.setItem(LOCAL_INTERESTS_KEY, JSON.stringify(list));
          }
          return list;
        }
      }
    } catch {
      // Offline fallback
    }
    const local = this.loadLocalCategories().filter(c => c.active !== false);
    this.categories.set(local);
    return local;
  }

  async loadAllInterestsAdmin(): Promise<InterestCategory[]> {
    try {
      const res = await fetch(`${INTERESTS_URL}/all`, { headers: this.authHeaders() });
      if (res.ok) {
        const list = (await res.json()) as InterestCategory[];
        this.categories.set(list);
        return list;
      }
    } catch {
      // Offline fallback
    }
    const local = this.loadLocalCategories();
    this.categories.set(local);
    return local;
  }

  async createInterest(payload: {
    name: string;
    description?: string;
    categoryType: string;
    active?: boolean;
  }): Promise<{ success: boolean; message: string; category?: InterestCategory }> {
    try {
      const res = await fetch(INTERESTS_URL, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify(payload)
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        await this.loadAllInterestsAdmin();
        return { success: true, message: 'Interest category created.', category: data as InterestCategory };
      }
      if (res.status < 500 && res.status !== 404) {
        return { success: false, message: data.message || 'Failed to create interest category.' };
      }
    } catch {
      // Offline fallback
    }

    const list = this.loadLocalCategories();
    if (list.some(c => c.name.toLowerCase() === payload.name.trim().toLowerCase())) {
      return { success: false, message: 'Interest category already exists.' };
    }
    const nextId = list.reduce((max, c) => Math.max(max, c.id), 0) + 1;
    const created: InterestCategory = {
      id: nextId,
      name: payload.name.trim(),
      description: payload.description?.trim() || '',
      categoryType: payload.categoryType || 'AI_LEARNING_TOPICS',
      active: payload.active ?? true,
      createdAt: new Date().toISOString()
    };
    list.push(created);
    if (isPlatformBrowser(this.platformId)) {
      localStorage.setItem(LOCAL_INTERESTS_KEY, JSON.stringify(list));
    }
    this.categories.set(list);
    return { success: true, message: 'Interest category created (Simulation Mode).', category: created };
  }

  async updateInterest(
    id: number,
    payload: { name?: string; description?: string; categoryType?: string; active?: boolean }
  ): Promise<{ success: boolean; message: string }> {
    try {
      const res = await fetch(`${INTERESTS_URL}/${id}`, {
        method: 'PUT',
        headers: this.authHeaders(),
        body: JSON.stringify(payload)
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        await this.loadAllInterestsAdmin();
        return { success: true, message: 'Interest category updated.' };
      }
      if (res.status < 500 && res.status !== 404) {
        return { success: false, message: data.message || 'Failed to update interest category.' };
      }
    } catch {
      // Offline fallback
    }

    const list = this.loadLocalCategories();
    const idx = list.findIndex(c => c.id === id);
    if (idx === -1) return { success: false, message: 'Interest not found.' };
    list[idx] = { ...list[idx], ...payload };
    if (isPlatformBrowser(this.platformId)) {
      localStorage.setItem(LOCAL_INTERESTS_KEY, JSON.stringify(list));
    }
    this.categories.set(list);
    return { success: true, message: 'Interest category updated (Simulation Mode).' };
  }

  async updateUserInterests(interestIds: number[]): Promise<{ success: boolean; interests?: InterestCategory[]; message: string }> {
    if (!interestIds || interestIds.length === 0) {
      return { success: false, message: 'Please select at least one interest.' };
    }

    try {
      const res = await fetch(USER_INTERESTS_URL, {
        method: 'PUT',
        headers: this.authHeaders(),
        body: JSON.stringify({ interestIds })
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        const updatedInterests = data.interests as InterestCategory[];
        this.syncUserInterestsLocally(updatedInterests);
        return { success: true, interests: updatedInterests, message: data.message || 'Interests updated.' };
      }
      if (res.status < 500 && res.status !== 404) {
        return { success: false, message: data.message || 'Failed to update interests.' };
      }
    } catch {
      // Offline fallback
    }

    const uniqueIds = Array.from(new Set(interestIds));
    const available = this.loadLocalCategories().filter(c => c.active !== false);
    const chosen = available.filter(c => uniqueIds.includes(c.id));
    if (chosen.length === 0) {
      return { success: false, message: 'Selected interests are invalid.' };
    }
    this.syncUserInterestsLocally(chosen);
    return { success: true, interests: chosen, message: 'Learning interests updated successfully.' };
  }

  private syncUserInterestsLocally(interests: InterestCategory[]): void {
    const current = this.authService.user();
    if (!current || !isPlatformBrowser(this.platformId)) return;
    const updatedUser = { ...current, interests };
    this.authService.user.set(updatedUser);
    localStorage.setItem('ai_user', JSON.stringify(updatedUser));

    const managed = loadManagedUsersFromStorage();
    const idx = managed.findIndex(u => u.id === current.id);
    if (idx !== -1) {
      managed[idx] = { ...managed[idx], interests };
      localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(managed));
    }
  }
}
