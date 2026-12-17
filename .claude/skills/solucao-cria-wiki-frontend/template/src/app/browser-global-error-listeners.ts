import { DOCUMENT } from '@angular/common';
import { DestroyRef, ErrorHandler, Injectable, NgZone, inject } from '@angular/core';

/** Keeps browser errors connected to Angular's ErrorHandler on Angular 19. */
@Injectable({ providedIn: 'root' })
export class BrowserGlobalErrorListeners {
  private readonly window = inject(DOCUMENT).defaultView;
  private readonly errorHandler = inject(ErrorHandler);
  private readonly zone = inject(NgZone);
  private readonly destroyRef = inject(DestroyRef);
  private started = false;

  start(): void {
    const window = this.window;
    if (!window || this.started) return;
    this.started = true;

    const onError = (event: ErrorEvent) => this.errorHandler.handleError(event.error ?? event.message);
    const onRejection = (event: PromiseRejectionEvent) => this.errorHandler.handleError(event.reason);

    this.zone.runOutsideAngular(() => {
      window.addEventListener('error', onError);
      window.addEventListener('unhandledrejection', onRejection);
    });
    this.destroyRef.onDestroy(() => {
      window.removeEventListener('error', onError);
      window.removeEventListener('unhandledrejection', onRejection);
    });
  }
}