import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

export type UserRole = 'USER' | 'ADMIN';

@Injectable({
  providedIn: 'root'
})
export class RoleService {
  private readonly STORAGE_KEY = 'app-current-role';

  private roleSubject = new BehaviorSubject<UserRole | null>(this.loadInitialRole());
  readonly role$ = this.roleSubject.asObservable();

  constructor() {}

  private loadInitialRole(): UserRole | null {
    const stored = sessionStorage.getItem(this.STORAGE_KEY);
    if (stored === 'USER' || stored === 'ADMIN') {
      return stored;
    }
    return null;
  }

  setRole(role: UserRole): void {
    this.roleSubject.next(role);
    sessionStorage.setItem(this.STORAGE_KEY, role);
  }

  clearRole(): void {
    this.roleSubject.next(null);
    sessionStorage.removeItem(this.STORAGE_KEY);
  }

  getCurrentRole(): UserRole | null {
    return this.roleSubject.value;
  }
}
