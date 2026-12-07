import { describe, expect, it } from "vitest";

import { en, hasMessage, t } from "./dictionary";
import { enPhotos } from "./en/photos";
import { navItems, routeDefinitions } from "../routes/routeConfig";

describe("i18n dictionary", () => {
  it("contains all route placeholder keys", () => {
    for (const route of routeDefinitions) {
      expect(hasMessage(route.titleKey)).toBe(true);
      expect(hasMessage(route.bodyKey)).toBe(true);
      expect(t(route.titleKey)).not.toHaveLength(0);
      expect(t(route.bodyKey)).not.toHaveLength(0);
    }
  });

  it("contains sidebar labels", () => {
    for (const item of navItems) {
      expect(item.label).not.toHaveLength(0);
    }
  });

  it("keeps the photo backup copy in English", () => {
    for (const key of Object.keys(enPhotos) as Array<keyof typeof enPhotos>) {
      expect(en[key], key).toBeTruthy();
    }
  });

  it("uses the program copy for the backup choice", () => {
    expect(t("backup.choose.title", "en")).toBe("Choose what to back up");
    expect(t("backup.choose.recommended", "en")).toBe("Recommended");
    expect(t("backup.importOnce", "en")).toBe("Import a folder once");
  });
});
