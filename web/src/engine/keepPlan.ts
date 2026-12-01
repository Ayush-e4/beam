/**
 * How much of what the phone sent is kept so it survives a reload. Received files always stay
 * here until saved; these limits only decide which of them also come back after a reload.
 */
export interface KeepLimits {
  /** A transfer with a file bigger than this isn't kept. */
  maxFileBytes: number;
  /** Everything kept together stays under this; the oldest transfers go first. */
  maxTotalBytes: number;
}

const MIB = 1024 * 1024;

/** The defaults: 512 MiB for one file, 2 GiB in all. */
export const DEFAULT_LIMITS: KeepLimits = { maxFileBytes: 512 * MIB, maxTotalBytes: 2048 * MIB };

/** A transfer already kept, as the plan sees it. */
export interface KeptSize {
  id: string;
  bytes: number;
  /** When it landed. */
  at: number;
}

/** Keep the new transfer after letting `evict` go, or don't keep it, for `reason`. */
export type KeepPlan = { keep: true; evict: string[] } | { keep: false; reason: string };

/**
 * Whether a transfer of files sized `sizes` can be kept beside `kept`, and which of those
 * (oldest first) must go to make room. Whole transfers only, so one never comes back short of
 * a file.
 */
export function planKeep(
  kept: readonly KeptSize[],
  sizes: readonly number[],
  limits: KeepLimits = DEFAULT_LIMITS,
): KeepPlan {
  if (sizes.some((size) => size > limits.maxFileBytes)) {
    return { keep: false, reason: `a file is over ${mebibytes(limits.maxFileBytes)}` };
  }
  const total = sizes.reduce((sum, size) => sum + size, 0);
  if (total > limits.maxTotalBytes) {
    return { keep: false, reason: `the files are over ${mebibytes(limits.maxTotalBytes)}` };
  }
  const room = limits.maxTotalBytes - total;
  let used = kept.reduce((sum, each) => sum + each.bytes, 0);
  const evict: string[] = [];
  for (const oldest of [...kept].sort((a, b) => a.at - b.at)) {
    if (used <= room) {
      break;
    }
    evict.push(oldest.id);
    used -= oldest.bytes;
  }
  return { keep: true, evict };
}

/** "512 MiB", for the console. */
function mebibytes(bytes: number): string {
  return `${String(Math.round(bytes / MIB))} MiB`;
}
