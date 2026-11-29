import { useEffect, useState } from 'react';

/** The current time, refreshed every `everyMs` while `running`. */
export function useNow(running: boolean, clock: () => number = Date.now, everyMs = 1000): number {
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
    const timer = window.setInterval(tick, everyMs);
    return () => {
      window.clearTimeout(first);
      window.clearInterval(timer);
    };
  }, [running, clock, everyMs]);

  return now;
}
