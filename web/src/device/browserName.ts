/** The parts of `navigator` that name this browser and its system. */
export interface BrowserIdentity {
  userAgent: string;
  /** `navigator.userAgentData.platform`, where the browser has it (Chromium). */
  platform?: string;
}

const BROWSERS: [RegExp, string][] = [
  [/\bEdg\//, 'Edge'],
  [/\bOPR\//, 'Opera'],
  [/\bSamsungBrowser\//, 'Samsung Internet'],
  [/\bFirefox\//, 'Firefox'],
  [/\bChrome\//, 'Chrome'],
  [/\bVersion\/[\d.]+.*\bSafari\//, 'Safari'],
];

const SYSTEMS: [RegExp, string][] = [
  [/\b(iPhone|iPad)\b/, 'iOS'],
  [/\bAndroid\b/, 'Android'],
  [/\bCrOS\b|^Chrome OS$/, 'ChromeOS'],
  [/\bMac\b|^macOS$/, 'Mac'],
  [/\bWindows\b/, 'Windows'],
  [/\bLinux\b/, 'Linux'],
];

function firstMatch(table: [RegExp, string][], text: string): string | undefined {
  return table.find(([pattern]) => pattern.test(text))?.[1];
}

/** A short, human name for this browser, such as "Chrome on Mac". */
export function browserName({ userAgent, platform = '' }: BrowserIdentity): string {
  const browser = firstMatch(BROWSERS, userAgent) ?? 'This browser';
  const system = firstMatch(SYSTEMS, platform) ?? firstMatch(SYSTEMS, userAgent);
  return system ? `${browser} on ${system}` : browser;
}

/** Reads the browser's identity from `navigator`. */
export function currentBrowser(): BrowserIdentity {
  const data = (navigator as Navigator & { userAgentData?: { platform?: string } }).userAgentData;
  return data?.platform
    ? { userAgent: navigator.userAgent, platform: data.platform }
    : { userAgent: navigator.userAgent };
}
