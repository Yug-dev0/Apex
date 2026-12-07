import { describe, expect, it } from "vitest";

import { en } from "../../i18n/dictionary";
import { enOnboarding } from "../../i18n/en/onboarding";

describe("core-flows strings", () => {
  it("keeps every onboarding key non-empty", () => {
    for (const [key, english] of Object.entries(enOnboarding)) {
      expect(english, key).toBeTruthy();
      expect(english.trim(), key).toBe(english);
      expect(english, key).not.toMatch(/\.\.\./);
    }
  });

  it("does not override or get overridden by other dictionary parts", () => {
    for (const [key, english] of Object.entries(enOnboarding)) {
      expect(en[key as keyof typeof en], key).toBe(english);
    }
  });
});
