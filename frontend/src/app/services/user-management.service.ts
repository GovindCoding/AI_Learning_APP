import { Injectable, inject } from '@angular/core';
import { User, Role } from '../types';
import { environment } from '../../environments/environment';
import {
  AuthService,
  MANAGED_USERS_STORAGE_KEY,
  ManagedLocalUser,
  loadManagedUsersFromStorage
} from './auth.service';
import { evaluatePasswordPolicy } from '../utils/password-policy';

const ADMIN_USERS_URL = `${environment.apiBaseUrl}/admin/users`;

export interface AdminUserPayload {
  username?: string;
  email?: string;
  password?: string;
  roles?: string[];
  enabled?: boolean;
  onboardingDone?: boolean;
}

@Injectable({
  providedIn: 'root'
})
export class UserManagementService {
  private authService = inject(AuthService);

  private authHeaders(): HeadersInit {
    const token = this.authService.token();
    return {
      'Content-Type': 'application/json',
      ...(token ? { 'Authorization': `Bearer ${token}` } : {})
    };
  }

  async listUsers(): Promise<{ users: User[]; offlineMode: boolean }> {
    try {
      const res = await fetch(ADMIN_USERS_URL, { headers: this.authHeaders() });
      if (res.ok) {
        const users = (await res.json()) as User[];
        return { users, offlineMode: false };
      }
    } catch {
      // Fallback to local managed store
    }
    const users = loadManagedUsersFromStorage().map(({ password: _pw, ...u }) => u);
    return { users, offlineMode: true };
  }

  async createUser(payload: AdminUserPayload): Promise<{ success: boolean; user?: User; message: string }> {
    const policy = evaluatePasswordPolicy(payload.password || '');
    if (!policy.valid) {
      return { success: false, message: policy.error || 'Password policy failed.' };
    }

    try {
      const res = await fetch(ADMIN_USERS_URL, {
        method: 'POST',
        headers: this.authHeaders(),
        body: JSON.stringify(payload)
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        return { success: true, user: data as User, message: 'User created successfully.' };
      }
      if (res.status !== 404 && res.status !== 502 && res.status !== 503) {
        return { success: false, message: data.message || 'Failed to create user.' };
      }
    } catch {
      // Fallback to local managed store
    }

    const users = loadManagedUsersFromStorage();
    const username = (payload.username || '').trim();
    const email = (payload.email || '').trim();
    if (!username || !email) {
      return { success: false, message: 'Username and email are required.' };
    }
    if (users.some(u => u.username.toLowerCase() === username.toLowerCase())) {
      return { success: false, message: 'Username is already taken.' };
    }
    if (users.some(u => u.email.toLowerCase() === email.toLowerCase())) {
      return { success: false, message: 'Email is already in use.' };
    }

    const nextId = users.reduce((max, u) => Math.max(max, u.id), 0) + 1;
    const roles = this.mapRoles(payload.roles);
    const created: ManagedLocalUser = {
      id: nextId,
      username,
      email,
      password: payload.password,
      level: 1,
      xp: 0,
      streak: 0,
      currentStreak: 0,
      maxStreak: 0,
      onboardingDone: payload.onboardingDone ?? true,
      enabled: payload.enabled ?? true,
      createdAt: new Date().toISOString(),
      hoursPerDay: 1.0,
      roles,
      badges: []
    };
    users.push(created);
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(users));
    const { password: _pw, ...safeUser } = created;
    return { success: true, user: safeUser, message: 'User created (Simulation Mode).' };
  }

  async updateUser(id: number, payload: AdminUserPayload): Promise<{ success: boolean; user?: User; message: string }> {
    if (payload.password) {
      const policy = evaluatePasswordPolicy(payload.password);
      if (!policy.valid) {
        return { success: false, message: policy.error || 'Password policy failed.' };
      }
    }

    try {
      const res = await fetch(`${ADMIN_USERS_URL}/${id}`, {
        method: 'PUT',
        headers: this.authHeaders(),
        body: JSON.stringify(payload)
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        return { success: true, user: data as User, message: 'User updated successfully.' };
      }
      if (res.status !== 404 && res.status !== 502 && res.status !== 503) {
        return { success: false, message: data.message || 'Failed to update user.' };
      }
    } catch {
      // Fallback
    }

    const users = loadManagedUsersFromStorage();
    const idx = users.findIndex(u => u.id === id);
    if (idx === -1) return { success: false, message: 'User not found.' };

    const target = users[idx];
    const current = this.authService.user();
    const isSelf = current && target.id === current.id;

    if (payload.roles && isSelf && !payload.roles.some(r => r.toUpperCase().includes('ADMIN'))) {
      return { success: false, message: 'You cannot remove your own Admin role.' };
    }
    if (payload.enabled === false && isSelf) {
      return { success: false, message: 'You cannot disable your own account.' };
    }

    const updated: ManagedLocalUser = {
      ...target,
      ...(payload.username ? { username: payload.username.trim() } : {}),
      ...(payload.email ? { email: payload.email.trim() } : {}),
      ...(payload.roles ? { roles: this.mapRoles(payload.roles) } : {}),
      ...(payload.enabled !== undefined ? { enabled: payload.enabled } : {}),
      ...(payload.password ? { password: payload.password } : {})
    };
    users[idx] = updated;
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(users));
    const { password: _pw, ...safeUser } = updated;
    return { success: true, user: safeUser, message: 'User updated (Simulation Mode).' };
  }

  async resetPassword(id: number, password: string): Promise<{ success: boolean; message: string }> {
    const policy = evaluatePasswordPolicy(password);
    if (!policy.valid) {
      return { success: false, message: policy.error || 'Password policy failed.' };
    }

    try {
      const res = await fetch(`${ADMIN_USERS_URL}/${id}/password`, {
        method: 'PATCH',
        headers: this.authHeaders(),
        body: JSON.stringify({ password })
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        return { success: true, message: data.message || 'Password updated successfully.' };
      }
      if (res.status !== 404 && res.status !== 502 && res.status !== 503) {
        return { success: false, message: data.message || 'Failed to update password.' };
      }
    } catch {
      // Fallback
    }

    const users = loadManagedUsersFromStorage();
    const idx = users.findIndex(u => u.id === id);
    if (idx === -1) return { success: false, message: 'User not found.' };
    users[idx] = { ...users[idx], password };
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(users));
    return { success: true, message: 'Password updated (Simulation Mode).' };
  }

  async deleteUser(id: number): Promise<{ success: boolean; message: string }> {
    try {
      const res = await fetch(`${ADMIN_USERS_URL}/${id}`, {
        method: 'DELETE',
        headers: this.authHeaders()
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok) {
        return { success: true, message: data.message || 'User deleted successfully.' };
      }
      if (res.status !== 404 && res.status !== 502 && res.status !== 503) {
        return { success: false, message: data.message || 'Failed to delete user.' };
      }
    } catch {
      // Fallback
    }

    const users = loadManagedUsersFromStorage();
    const current = this.authService.user();
    if (current && current.id === id) {
      return { success: false, message: 'You cannot delete your own account.' };
    }
    const filtered = users.filter(u => u.id !== id);
    localStorage.setItem(MANAGED_USERS_STORAGE_KEY, JSON.stringify(filtered));
    return { success: true, message: 'User deleted (Simulation Mode).' };
  }

  private mapRoles(rawRoles?: string[]): Role[] {
    const userRole: Role = { id: 1, name: 'ROLE_USER' };
    const adminRole: Role = { id: 2, name: 'ROLE_ADMIN' };
    if (rawRoles?.some(r => r.toUpperCase().includes('ADMIN'))) {
      return [adminRole, userRole];
    }
    return [userRole];
  }
}
