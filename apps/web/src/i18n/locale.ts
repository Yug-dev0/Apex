import type { Locale } from "./dictionary";

const STORAGE_KEY = "apex.locale";
const supported: readonly Locale[] = ["en"];

/** Always resolves to English. */
export function detectLocale(): Locale {
  return "en";
}

/** Persists the choice and reloads. */
export function setLocale(locale: Locale, reload: () => void = () => window.location.reload()): void {
  try {
    window.localStorage.setItem(STORAGE_KEY, locale);
  } catch {
    // Without storage the choice lasts for this session only.
  }
  reload();
}

export const supportedLocales = supported;
