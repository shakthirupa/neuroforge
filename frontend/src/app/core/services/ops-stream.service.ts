import { Injectable, NgZone } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from './auth.service';
import { EventRow } from './operations.service';
import { environment } from '../../../environments/environment';

export type StreamFrame = { type: 'connected'; mode: string; cursor: number } |
  { type: 'system-event'; event: EventRow };

@Injectable({ providedIn: 'root' })
export class OpsStreamService {
  constructor(private auth: AuthService, private zone: NgZone) {}

  connect(after: number): Observable<StreamFrame> {
    return new Observable(subscriber => {
      const abort = new AbortController();
      const run = async () => {
        const response = await fetch(environment.apiUrl + '/ops/stream?after=' + after, {
          headers: { Authorization: 'Bearer ' + this.auth.accessToken, Accept: 'text/event-stream' },
          signal: abort.signal
        });
        if (!response.ok || !response.body) throw new Error('Stream unavailable (' + response.status + ')');
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        try {
          while (!abort.signal.aborted) {
            const chunk = await reader.read();
            if (chunk.done) break;
            buffer += decoder.decode(chunk.value, { stream: true });
            buffer = buffer.replace(/\r\n/g, '\n');
            let boundary: number;
            while ((boundary = buffer.indexOf('\n\n')) >= 0) {
              const frame = buffer.slice(0, boundary);
              buffer = buffer.slice(boundary + 2);
              let event = '';
              const data: string[] = [];
              for (const line of frame.split('\n')) {
                if (line.startsWith('event:')) event = line.slice(6).trim();
                if (line.startsWith('data:')) data.push(line.slice(5).trimStart());
              }
              if (!data.length) continue;
              const value = JSON.parse(data.join('\n'));
              if (event === 'connected') this.zone.run(() => subscriber.next({
                type: 'connected', mode: value.mode, cursor: value.cursor
              }));
              if (event === 'system-event') this.zone.run(() => subscriber.next({
                type: 'system-event', event: value as EventRow
              }));
            }
          }
        } finally { reader.releaseLock(); }
        if (!abort.signal.aborted) throw new Error('Stream disconnected');
      };
      run().catch(error => {
        if (!abort.signal.aborted) this.zone.run(() => subscriber.error(error));
      });
      return () => abort.abort();
    });
  }
}
