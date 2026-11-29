import type { LinkState } from './model';

/** The short status under the phone's name on the beamline, such as "Linked · same Wi-Fi". */
export function linkStatus(link: LinkState): string {
  switch (link.kind) {
    case 'off':
      return 'Not paired';
    case 'searching':
      return 'Searching';
    case 'linked':
      return 'Linked · same Wi-Fi';
    case 'inFlight':
      return 'Sending · same Wi-Fi';
    case 'held':
      return 'Waiting for you';
    case 'lost':
      return 'Reconnecting';
  }
}

/** One sentence for screen readers, announced whenever the link changes. */
export function linkAnnouncement(link: LinkState): string {
  switch (link.kind) {
    case 'off':
      return 'No phone is paired with this browser.';
    case 'searching':
      return `Looking for ${link.phone.name}.`;
    case 'linked':
      return `Linked to ${link.phone.name}.`;
    case 'inFlight':
      return `Sending with ${link.phone.name} at ${formatSpeed(link.bytesPerSecond)}.`;
    case 'held':
      return `${link.phone.name} wants to send you files.`;
    case 'lost':
      return `Lost the link to ${link.phone.name}. Trying again.`;
  }
}

/** A transfer speed split for the gauge: `{ value: '86', unit: 'MB/s' }`. */
export function speedParts(bytesPerSecond: number): { value: string; unit: string } {
  const megabytes = bytesPerSecond / 1_000_000;
  const value = megabytes >= 10 ? Math.round(megabytes).toString() : megabytes.toFixed(1);
  return { value, unit: 'MB/s' };
}

/** A transfer speed in megabytes per second: "86 MB/s". */
export function formatSpeed(bytesPerSecond: number): string {
  const { value, unit } = speedParts(bytesPerSecond);
  return `${value} ${unit}`;
}
