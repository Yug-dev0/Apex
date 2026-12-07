import { enBase } from "./en/base";
import { enEveryday } from "./en/everyday";
import { enOnboarding } from "./en/onboarding";
import { enPhotos } from "./en/photos";
import { detectLocale } from "./locale";

export const en = { ...enBase, ...enOnboarding, ...enEveryday, ...enPhotos } as const;

export type MessageKey = keyof typeof en;
export type Locale = "en";

export const dictionaries: Record<Locale, Record<MessageKey, string>> = {
  en,
};

export const defaultLocale: Locale = detectLocale();

export function t(key: MessageKey, _locale: Locale = defaultLocale): string {
  return en[key];
}

export function hasMessage(key: string): key is MessageKey {
  return Object.prototype.hasOwnProperty.call(en, key);
}

export function messageKeys(): MessageKey[] {
  return Object.keys(en) as MessageKey[];
}
