import { cleanup, render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { en, messageKeys } from "../../i18n/dictionary";

describe("English dictionary", () => {
  it("keeps every message key non-empty", () => {
    const missing = messageKeys().filter((key) => !en[key]?.trim());
    expect(missing).toEqual([]);
  });
});

describe("App in English", () => {
  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
    vi.resetModules();
    window.history.pushState({}, "", "/");
  });

  async function loadEnglish() {
    vi.resetModules();
    vi.stubGlobal("fetch", vi.fn(async (input: RequestInfo | URL) => jsonResponse(responseFor(String(input)))));
    return {
      App: (await import("../../app/App")).App,
      ActivityPage: (await import("../../features/activity/ActivityPage")).ActivityPage,
      createActivityStore: (await import("../../features/activity/activityStore")).createActivityStore,
      TrashPage: (await import("../../features/trash/TrashPage")).TrashPage,
    };
  }

  it("renders the shell, Drive and status in English", async () => {
    const { App } = await loadEnglish();
    window.history.pushState({}, "", "/drive");

    render(<App />);

    expect(await screen.findByRole("heading", { name: "Drive" })).toBeInTheDocument();
    const nav = screen.getByRole("navigation", { name: "Main navigation" });
    for (const label of ["Photos", "Albums", "Favorites", "Documents", "Jobs", "Trash", "Settings"]) {
      expect(within(nav).getByRole("link", { name: label })).toBeInTheDocument();
    }
    expect(screen.getByRole("searchbox", { name: "Global search" })).toHaveAttribute("placeholder", "Search photos, files and text…");
    expect(await screen.findAllByRole("button", { name: "Upload files" })).not.toHaveLength(0);
    expect(screen.getByRole("heading", { name: "Empty folder" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Import from Telegram…" })).toBeInTheDocument();
    // The same status shows in the top-bar pill and the sidebar footer.
    expect(await screen.findAllByText("All up to date")).not.toHaveLength(0);
  });

  it("renders Activity and Trash in English", async () => {
    const { ActivityPage, createActivityStore, TrashPage } = await loadEnglish();
    const store = createActivityStore(async () => ({
      attention: [{ action: "save_recovery_kit", id: "kit", kind: "recovery_kit", params: {}, title_key: "" }],
      downloads: { active: 0, bytes_done: 0, bytes_total: 0, eta_seconds: null, queued: 0 },
      summary: "uploading",
      uploads: { active: 1, bytes_done: 1024, bytes_total: 4096, eta_seconds: 180, queued: 11 },
    }));

    const activity = render(
      <ActivityPage
        api={{
          getBackupPolicy: async () => ({ bandwidth_limit_kbps: 0, effective_paused: false, on_battery: false, pause_on_battery: true, paused: false }),
          retryJob: vi.fn(),
          syncNow: vi.fn(),
          updateBackupPolicy: vi.fn(),
        }}
        store={store}
      />,
    );
    expect(await screen.findByRole("heading", { name: "Uploading 12 files · 3 min" })).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Pause backup" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save kit" })).toBeInTheDocument();
    activity.unmount();

    render(
      <TrashPage
        api={{
          empty: vi.fn(),
          list: async () => ({
            items: [
              {
                deleted_at: "2026-10-20T10:00:00Z",
                id: "a",
                name: "invoice.pdf",
                purge_at: "2026-11-19T10:00:00Z",
                size_bytes: 1536,
                thumbnail_url: null,
                type: "asset",
              },
            ],
            next_cursor: null,
          }),
          purge: vi.fn(),
          restore: vi.fn(),
        }}
        now={new Date("2026-10-31T12:00:00Z")}
      />,
    );
    expect(await screen.findByRole("button", { name: "Empty trash" })).toBeInTheDocument();
    expect(screen.getAllByText("Deletes on November 19")).not.toHaveLength(0);
    expect(screen.getByText(/Deleted on October 20/)).toBeInTheDocument();
  });
});

function jsonResponse(body: unknown) {
  return new Response(JSON.stringify(body), { headers: { "content-type": "application/json" }, status: 200 });
}

function responseFor(url: string): unknown {
  if (url.endsWith("/vault")) {
    return {
      created_at: null,
      devices_count: 1,
      other_vaults: 0,
      reason: null,
      recovery_kit_saved: true,
      recovery_kit_stale: false,
      state: "ready",
      usage: { bytes: 0, files: 0 },
      vault_id: "vlt_1",
    };
  }
  if (url.endsWith("/account")) {
    return {
      channels: { files_channel_id: 1, inbox_channel_id: 3, sync_channel_id: 2 },
      connected: true,
      storage_mode: "telegram",
      telegram: { display_name: "Ana", phone_masked: "+57 *** 0100", username: "ana" },
    };
  }
  if (url.endsWith("/activity")) {
    return {
      attention: [],
      downloads: { active: 0, bytes_done: 0, bytes_total: 0, eta_seconds: null, queued: 0 },
      summary: "up_to_date",
      uploads: { active: 0, bytes_done: 0, bytes_total: 0, eta_seconds: null, queued: 0 },
    };
  }
  if (url.includes("/drive/items")) {
    return {
      breadcrumbs: [],
      folder: { created_at: "2026-10-01T00:00:00Z", id: null, item_count: 0, name: "Root", parent_id: null },
      items: [],
      next_cursor: null,
      total: 0,
    };
  }
  if (url.includes("/trash")) return { items: [], next_cursor: null };
  return {};
}
