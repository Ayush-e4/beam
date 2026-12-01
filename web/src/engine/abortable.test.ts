import { afterEach, describe, expect, it, vi } from 'vitest';

import { afterGrace } from './abortable';

describe('afterGrace', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('aborts two seconds after the cancel, leaving the transfer time to tell the phone', () => {
    vi.useFakeTimers();
    const cancel = new AbortController();
    const cut = afterGrace(cancel.signal);
    cancel.abort();
    vi.advanceTimersByTime(1_999);
    expect(cut.aborted).toBe(false);
    vi.advanceTimersByTime(1);
    expect(cut.aborted).toBe(true);
  });

  it('also follows a signal that was already aborted', () => {
    vi.useFakeTimers();
    const cut = afterGrace(AbortSignal.abort());
    vi.advanceTimersByTime(2_000);
    expect(cut.aborted).toBe(true);
  });

  it('never aborts while nobody cancels', () => {
    vi.useFakeTimers();
    const cut = afterGrace(new AbortController().signal);
    vi.advanceTimersByTime(60_000);
    expect(cut.aborted).toBe(false);
  });
});
