export function deviceTimezone(): string {
  return Intl.DateTimeFormat().resolvedOptions().timeZone;
}

/** Keeps the saved timezone selectable even if this browser does not list it. */
export function timezones(saved: string): string[] {
  return [...new Set(["UTC", saved, deviceTimezone(), ...Intl.supportedValuesOf("timeZone")])].sort();
}
