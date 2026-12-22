import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';

export interface AppVersionInfo {
  version: string;
  commit: string;
}

@Injectable({
  providedIn: 'root',
})
export class AppVersionService {
  private readonly http = inject(HttpClient, { optional: true });
  private loaded = false;

  readonly versionInfo = signal<AppVersionInfo | null>(null);
  readonly label = computed(() => {
    const info = this.versionInfo();
    if (!info || !info.version) {
      return '';
    }
    const shortCommit = info.commit && info.commit !== 'local' ? ` · ${info.commit}` : '';
    return `${info.version}${shortCommit}`;
  });

  ensureLoaded(): void {
    if (this.loaded || !this.http) {
      return;
    }
    this.loaded = true;
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });
    this.http.get<AppVersionInfo>('/api/v1/public/version', { headers }).subscribe({
      next: (res) => {
        if (res && typeof res.version === 'string' && res.version.trim().length > 0) {
          this.versionInfo.set({
            version: res.version.trim(),
            commit: typeof res.commit === 'string' ? res.commit.trim() : '',
          });
        }
      },
      error: () => {
        // Silencioso en modo offline o si el endpoint no está disponible
      },
    });
  }
}
