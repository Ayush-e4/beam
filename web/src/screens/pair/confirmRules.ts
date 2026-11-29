const MAX_NAME = 40;

/** Groups a verification code in threes for reading: "042917" → "042 917". */
export function groupCode(code: string): string {
  return code.replace(/(\d{3})(?=\d)/g, '$1 ');
}

/** The problem with a phone name, or null when it is fine. */
export function nameProblem(name: string): string | null {
  const trimmed = name.trim();
  if (trimmed === '') {
    return 'Give the phone a name.';
  }
  if (trimmed.length > MAX_NAME) {
    return `Keep it under ${String(MAX_NAME)} characters.`;
  }
  return null;
}
