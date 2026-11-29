import { useEffect, useState } from 'react';

/** Minutes and seconds left, such as "9:41"; never below "0:00". */
export function formatCountdown(milliseconds: number): string {
  const seconds = Math.max(0, Math.ceil(milliseconds / 1000));
  const minutes = Math.floor(seconds / 60);
  return `${String(minutes)}:${String(seconds % 60).padStart(2, '0')}`;
}

/** The current time, refreshed every second while `running`. */
export function useNow(running: boolean, clock: () => number = Date.now): number {
  const [now, setNow] = useState(clock);

  useEffect(() => {
    if (!running) {
      return undefined;
    }
    const tick = () => {
      setNow(clock());
    };
    // Catch up at once (the state may be from long before `running` turned on), then tick.
    const first = window.setTimeout(tick, 0);
    const timer = window.setInterval(tick, 1000);
    return () => {
      window.clearTimeout(first);
      window.clearInterval(timer);
    };
  }, [running, clock]);

  return now;
}
