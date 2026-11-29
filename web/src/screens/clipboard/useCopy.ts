import { useCallback, useEffect, useRef, useState } from 'react';

import type { ClipEntry } from '../../beam/model';
import { writeClip } from '../../beam/writeClip';

export type CopyResult = 'copied' | 'failed';

/** The last copy the user asked for, and how it went. */
export interface CopyStatus {
  id: string;
  result: CopyResult;
}

const SHOWN_FOR_MS = 2000;

/** Copies items on click and remembers the outcome for two seconds, for the button's label. */
export function useCopy(clipboard: Clipboard = navigator.clipboard) {
  const [status, setStatus] = useState<CopyStatus | null>(null);
  const timer = useRef<number | undefined>(undefined);

  useEffect(
    () => () => {
      window.clearTimeout(timer.current);
    },
    [],
  );

  const copy = useCallback(
    async (entry: ClipEntry) => {
      let result: CopyResult = 'copied';
      try {
        await writeClip(entry, clipboard);
      } catch (error) {
        console.warn('Copy failed', error);
        result = 'failed';
      }
      setStatus({ id: entry.id, result });
      window.clearTimeout(timer.current);
      timer.current = window.setTimeout(() => {
        setStatus(null);
      }, SHOWN_FOR_MS);
    },
    [clipboard],
  );

  return { status, copy };
}

/** The label of a Copy button, which says how the last click went. */
export function copyLabel(status: CopyStatus | null, id: string, idle = 'Copy'): string {
  if (status?.id !== id) {
    return idle;
  }
  return status.result === 'copied' ? 'Copied' : 'Couldn’t copy';
}
