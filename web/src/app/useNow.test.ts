import { act, renderHook } from '@testing-library/react';

import { useNow } from './useNow';

describe('useNow', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('ticks every second while running', () => {
    let time = 1_000;
    const clock = () => time;
    const { result } = renderHook(() => useNow(true, clock));

    time = 2_000;
    act(() => {
      vi.advanceTimersByTime(1_000);
    });

    expect(result.current).toBe(2_000);
  });

  it('stays still when not running', () => {
    let time = 1_000;
    const clock = () => time;
    const { result } = renderHook(() => useNow(false, clock));

    time = 5_000;
    act(() => {
      vi.advanceTimersByTime(3_000);
    });

    expect(result.current).toBe(1_000);
  });
});
