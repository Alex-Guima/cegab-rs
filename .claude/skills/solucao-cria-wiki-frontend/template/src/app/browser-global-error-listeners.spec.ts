import { ErrorHandler } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { BrowserGlobalErrorListeners } from './browser-global-error-listeners';

describe('BrowserGlobalErrorListeners', () => {
  const handleError = vi.fn();
  const listeners = new Map<string, EventListener>();
  let removeListener: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    handleError.mockReset();
    listeners.clear();
    vi.spyOn(window, 'addEventListener').mockImplementation((type, listener) => {
      if ((type === 'error' || type === 'unhandledrejection') && typeof listener === 'function') {
        listeners.set(type, listener);
      }
    });
    removeListener = vi.spyOn(window, 'removeEventListener');
    TestBed.configureTestingModule({ providers: [{ provide: ErrorHandler, useValue: { handleError } }] });
    TestBed.inject(BrowserGlobalErrorListeners).start();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.restoreAllMocks();
  });

  it('forwards browser errors only once when initialized twice', () => {
    TestBed.inject(BrowserGlobalErrorListeners).start();
    const error = new Error('browser error');
    listeners.get('error')!(new ErrorEvent('error', { error }));
    expect(handleError).toHaveBeenCalledExactlyOnceWith(error);
    expect(window.addEventListener).toHaveBeenCalledTimes(2);
  });

  it('forwards unhandled rejection reasons', () => {
    const reason = new Error('unhandled rejection');
    const event = new Event('unhandledrejection');
    Object.defineProperty(event, 'reason', { value: reason });
    listeners.get('unhandledrejection')!(event);
    expect(handleError).toHaveBeenCalledExactlyOnceWith(reason);
  });

  it('forwards the message when the browser does not provide an error object', () => {
    listeners.get('error')!(new ErrorEvent('error', { message: 'Falha de script externo' }));
    expect(handleError).toHaveBeenCalledExactlyOnceWith('Falha de script externo');
  });

  it('removes both listeners when the injector is destroyed', () => {
    TestBed.resetTestingModule();
    expect(removeListener).toHaveBeenCalledWith('error', listeners.get('error'));
    expect(removeListener).toHaveBeenCalledWith('unhandledrejection', listeners.get('unhandledrejection'));
    expect(handleError).not.toHaveBeenCalled();
  });
});