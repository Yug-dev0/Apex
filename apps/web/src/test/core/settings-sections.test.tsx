import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import type { SettingDefinition } from "../../api/settings";
import type { SmartSearchStatus } from "../../api/smartSearch";
import type { VaultStatus } from "../../api/vault";
import { SettingsPage } from "../../features/settings/SettingsPage";
import type { SettingsSection } from "../../features/settings/sections";
import { settingsLocation } from "../../features/settings/sections";
import type { SettingsController } from "../../features/settings/useSettingsController";
import { FakeHttpError, fakeApi, installBridge, installMemoryStorage, recoveryCode, removeBridge } from "./testkit";

const field = (overrides: Partial<SettingDefinition> & Pick<SettingDefinition, "key" | "group" | "type">): SettingDefinition => ({
  apply_mode: "restart_worker", availability: "both", constraints: { choices: [], maximum: null, minimum: null }, default: null, editable: true,
  env_aliases: [overrides.key.toUpperCase()], help_key: `settings.${overrides.key}.help`, label_key: `settings.${overrides.key}.label`, locked: false, probe: null,
  secret: false, source: "saved", ...overrides,
});

const fields: SettingDefinition[] = [
  field({ constraints: { choices: ["disabled", "mock", "rapidocr"], maximum: null, minimum: null }, group: "ai", key: "ocr_provider", type: "choice" }),
  field({ constraints: { choices: ["disabled", "mock", "jina"], maximum: null, minimum: null }, group: "ai", key: "embeddings_provider", type: "choice" }),
  field({ group: "performance", key: "worker_concurrency", type: "integer" }),
  field({ group: "storage", key: "data_dir", probe: "writable_directory", type: "path" }),
  field({ constraints: { choices: ["local", "telegram"], maximum: null, minimum: null }, env_aliases: ["STORAGE_BACKEND"], group: "storage", key: "storage_backend", locked: true, source: "environment", type: "choice" }),
  field({ group: "telegram", key: "telegram_bot_token", secret: true, type: "secret" }),
];

function controller(overrides: Partial<SettingsController> = {}): SettingsController {
  return {
    applyOutcome: null, applyProgress: [], conflict: false, dataMigration: null, desktop: null, dirty: false, discard: vi.fn(), dismissImport: vi.fn(),
    draft: { data_dir: "/data", embeddings_provider: "mock", ocr_provider: "disabled", storage_backend: "telegram", worker_concurrency: 1 },
    error: null, exportSafe: vi.fn(), fieldErrors: {}, importPreview: null, importPreviewFromFile: vi.fn(), importValues: vi.fn(), isApplying: false,
    isLoading: false, isReclaiming: false, isValidating: false, pickPath: vi.fn(), probe: vi.fn(),
    publicSettings: { embeddings_state: "ready", ocr_state: "disabled", storage_backend: "telegram" }, reclaim: vi.fn(), reclaimError: null,
    reclaimResult: null, refresh: vi.fn(), resetGroup: vi.fn(), save: vi.fn(), schema: { fields, revision: 3 }, setDataMigration: vi.fn(), setValue: vi.fn(),
    validate: vi.fn(), validation: null,
    values: {
      revision: 3,
      values: {
        app_version: { apply_mode: "live", locked: false, source: "default", value: "0.9.0" },
        data_dir: { apply_mode: "restart_app", locked: false, source: "saved", value: "/data" },
        embeddings_provider: { apply_mode: "restart_services", locked: false, source: "saved", value: "mock" },
        ocr_provider: { apply_mode: "restart_worker", locked: false, source: "saved", value: "disabled" },
        storage_backend: { apply_mode: "restart_services", locked: true, source: "environment", value: "telegram" },
        worker_concurrency: { apply_mode: "restart_worker", locked: false, source: "saved", value: 1 },
      },
    },
    ...overrides,
  };
}

const vault = (overrides: Partial<VaultStatus> = {}): VaultStatus => ({
  created_at: "2026-10-01T10:00:00Z", devices_count: 2, other_vaults: 0, reason: null, recovery_kit_saved: true, recovery_kit_stale: false, state: "ready",
  usage: { bytes: 52_428_800_000, files: 1200 }, vault_id: "vlt_1", ...overrides,
});
const signedIn = {
  account: { display_name: "Ana Pérez", phone_masked: "+57 ••• ••• 12", premium: true, user_id: 7, username: "ana" },
  error: null, password_hint: null, qr: null, qr_expires_at: null, qr_url: null, step: "authorized",
};

function renderSettings(section: SettingsSection, routes: Record<string, unknown> = {}, state: SettingsController = controller(), extra: Record<string, unknown> = {}) {
  const api = fakeApi({ "GET /account": signedIn, "GET /vault": vault(), ...routes });
  const onNavigate = vi.fn();
  const onStartSetup = vi.fn();
  render(<SettingsPage client={api.client} controller={state} onNavigate={onNavigate} onStartSetup={onStartSetup} pollIntervalMs={10} section={section} {...extra} />);
  return { api, onNavigate, onStartSetup };
}

beforeEach(() => {
  installMemoryStorage();
});

afterEach(() => {
  cleanup();
  removeBridge();
});

describe("settings information architecture", () => {
  it("lists the sections as links and navigates without reloading", () => {
    const { onNavigate } = renderSettings("general");
    const nav = screen.getByRole("navigation", { name: "Settings categories" });
    const labels = within(nav).getAllByRole("link").map((link) => link.textContent);
    expect(labels).toEqual(["General", "Account and cloud", "Devices", "Backup", "Smart search", "Advanced", "About"]);
    expect(within(nav).getByRole("link", { name: "General" })).toHaveAttribute("aria-current", "page");
    fireEvent.click(within(nav).getByRole("link", { name: "Devices" }));
    expect(onNavigate).toHaveBeenCalledWith("/settings/devices");
  });

  it("maps paths and ?section= links to sections", () => {
    expect(settingsLocation("/settings")).toEqual({ focus: null, section: "general" });
    expect(settingsLocation("/settings/backup")).toEqual({ focus: null, section: "backup" });
    expect(settingsLocation("/settings/recovery")).toEqual({ focus: "recovery", section: "account" });
    expect(settingsLocation("/settings", "?section=recovery")).toEqual({ focus: "recovery", section: "account" });
    expect(settingsLocation("/settings", "?section=devices")).toEqual({ focus: null, section: "devices" });
    expect(settingsLocation("/settings/unknown")).toEqual({ focus: null, section: "general" });
  });

  it("never shows environment variable names outside Advanced", () => {
    for (const section of ["general", "smart-search", "about"] as const) {
      renderSettings(section);
      expect(screen.queryByText(/STORAGE_BACKEND|OCR_PROVIDER|EMBEDDINGS_PROVIDER/)).not.toBeInTheDocument();
      cleanup();
    }
  });
});

describe("General", () => {
  it("changes the language and explains desktop-only options in the browser", () => {
    const onLocaleChange = vi.fn();
    renderSettings("general", {}, controller(), { onLocaleChange });
    fireEvent.change(screen.getByRole("combobox", { name: "Apex language" }), { target: { value: "en" } });
    expect(onLocaleChange).toHaveBeenCalledWith("en");
    expect(screen.getByRole("radiogroup", { name: "Theme" })).toBeInTheDocument();
    expect(screen.getByText(/available in Apex Desktop/)).toBeInTheDocument();
  });

  it("turns Memories off for this device", () => {
    window.localStorage.removeItem("apex.photos.memories.enabled");
    renderSettings("general");
    const toggle = screen.getByRole("checkbox", { name: "Show memories" });
    expect(toggle).toBeChecked();
    expect(screen.getByText("A quiet card with photos from this day in past years.")).toBeInTheDocument();
    fireEvent.click(toggle);
    expect(toggle).not.toBeChecked();
    expect(window.localStorage.getItem("apex.photos.memories.enabled")).toBe("false");
    window.localStorage.removeItem("apex.photos.memories.enabled");
  });

  it("saves desktop preferences immediately and explains a refused login item", async () => {
    const bridge = installBridge();
    renderSettings("general");
    const launch = await screen.findByRole("checkbox", { name: "Open Apex when you sign in" });
    await waitFor(() => expect(launch).toBeEnabled());
    expect(screen.getByRole("checkbox", { name: "Keep running in the background when the window closes" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "Download updates automatically" })).toBeChecked();

    fireEvent.click(launch);
    await waitFor(() => expect(bridge.preferences.set).toHaveBeenCalledWith({ launchAtLogin: true }));
    expect(await screen.findByText("Changes saved.")).toBeInTheDocument();

    bridge.preferences.set.mockRejectedValueOnce(new Error("Error invoking remote method 'apex:preferences-set': Error: preferences_launch_at_login_failed"));
    fireEvent.click(launch);
    expect(await screen.findByText(/Your system didn't allow Apex to open at sign-in/)).toBeInTheDocument();
  });
});

describe("Account and cloud", () => {
  it("shows the account, usage and signs out explaining the consequence", async () => {
    const { api } = renderSettings("account", { "POST /account/logout": { ...signedIn, account: null, step: "signed_out" } });
    expect(await screen.findByRole("heading", { name: "Ana Pérez" })).toBeInTheDocument();
    expect(screen.getByText("@ana · +57 ••• ••• 12")).toBeInTheDocument();
    expect(screen.getByText("Premium")).toBeInTheDocument();
    expect(screen.getByText("1,200")).toBeInTheDocument();
    expect(screen.getByText("48.8 GB")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Sign out" }));
    const dialog = screen.getByRole("dialog", { name: "Sign out of Telegram?" });
    expect(within(dialog).getByText(/Your library stays on this computer/)).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole("button", { name: "Sign out" }));
    await waitFor(() => expect(api.callsTo("POST /account/logout")).toHaveLength(1));
    expect(window.localStorage.getItem("apex:local-mode")).toBe("1");
  });

  it("offers to connect Telegram when signed out", async () => {
    const { onStartSetup } = renderSettings("account", { "GET /account": { ...signedIn, account: null, step: "signed_out" }, "GET /vault": vault({ state: "local_only" }) });
    fireEvent.click(await screen.findByRole("button", { name: "Connect my Telegram" }));
    expect(onStartSetup).toHaveBeenCalledOnce();
  });

  it("only shows a recovery code right after generating a new one, and verifies codes", async () => {
    const { api } = renderSettings("account", {
      "GET /vault": vault({ recovery_kit_saved: false }),
      "POST /vault/recovery-code": { recovery_code: recoveryCode },
      "POST /vault/recovery-code/verify": ({ body }: { body: { recovery_code: string } }) => {
        if (body.recovery_code.startsWith("AAAA")) throw new FakeHttpError(400, "recovery_code_checksum");
        return { valid: body.recovery_code === recoveryCode };
      },
    });
    const card = await screen.findByRole("region", { name: /Recovery kit/ });
    expect(within(card).getByText("Not saved")).toBeInTheDocument();
    expect(within(card).queryByRole("button", { name: /Save kit|Show code/ })).not.toBeInTheDocument();

    fireEvent.click(within(card).getByRole("button", { name: "Verify code" }));
    const verify = screen.getByRole("dialog", { name: "Verify code" });
    const input = within(verify).getByLabelText("Recovery code");
    fireEvent.change(input, { target: { value: recoveryCode } });
    fireEvent.click(within(verify).getByRole("button", { name: "Verify" }));
    expect(await within(verify).findByText("This code is valid for your cloud.")).toBeInTheDocument();
    fireEvent.change(input, { target: { value: recoveryCode.replace("R2KD", "R2KX") } });
    fireEvent.click(within(verify).getByRole("button", { name: "Verify" }));
    expect(await within(verify).findByText(/This code doesn't open your cloud/)).toBeInTheDocument();
    fireEvent.change(input, { target: { value: `AAAA${recoveryCode.slice(4)}` } });
    fireEvent.click(within(verify).getByRole("button", { name: "Verify" }));
    expect(await within(verify).findByText("Check the code: a character isn't right.")).toBeInTheDocument();
    fireEvent.keyDown(document, { key: "Escape" });

    fireEvent.click(within(card).getByRole("button", { name: "Generate new code" }));
    const rotate = screen.getByRole("dialog", { name: "Generate a new code?" });
    fireEvent.click(within(rotate).getByRole("button", { name: "Create code" }));
    const kit = await screen.findByRole("dialog", { name: "Save your recovery kit" });
    expect(within(kit).getByText("R2KD")).toBeInTheDocument();
    expect(within(kit).getByRole("button", { name: "Print" })).toBeInTheDocument();
    expect(api.callsTo("POST /vault/recovery-code")).toHaveLength(1);
  });

  it("asks for a new kit when the saved one no longer opens the cloud", async () => {
    const { api } = renderSettings("account", {
      "GET /vault": vault({ recovery_kit_saved: false, recovery_kit_stale: true }),
      "POST /vault/recovery-code": { recovery_code: recoveryCode },
    });
    const card = await screen.findByRole("region", { name: /Recovery kit/ });
    expect(within(card).getByText("No longer works")).toBeInTheDocument();
    const warning = within(card).getByRole("status");
    expect(warning).toHaveTextContent("Your recovery kit no longer works. Generate a new one.");
    // One way to act: the callout's button, not a second one in the footer.
    expect(within(card).getAllByRole("button", { name: "Generate new code" })).toHaveLength(1);

    fireEvent.click(within(warning).getByRole("button", { name: "Generate new code" }));
    fireEvent.click(within(screen.getByRole("dialog", { name: "Generate a new code?" })).getByRole("button", { name: "Create code" }));
    expect(await screen.findByRole("dialog", { name: "Save your recovery kit" })).toBeInTheDocument();
    expect(api.callsTo("POST /vault/recovery-code")).toHaveLength(1);
  });

  it("does not warn about a kit that is simply not saved yet", async () => {
    renderSettings("account", { "GET /vault": vault({ recovery_kit_saved: false }) });
    const card = await screen.findByRole("region", { name: /Recovery kit/ });
    expect(within(card).getByText("Not saved")).toBeInTheDocument();
    expect(within(card).queryByText(/no longer works/)).not.toBeInTheDocument();
  });

  it("offers to join again when another device removed this one", async () => {
    const { onStartSetup } = renderSettings("account", { "GET /vault": vault({ reason: "device_removed", state: "locked" }) });
    expect(await screen.findByText("This computer was removed from your cloud")).toBeInTheDocument();
    expect(screen.getByText(/Your local library is still here/)).toBeInTheDocument();
    expect(screen.queryByText("This computer doesn't have access to your cloud yet")).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Join this computer again" }));
    expect(onStartSetup).toHaveBeenCalledOnce();
  });

  it("saves the kit as PDF through the desktop bridge", async () => {
    const bridge = installBridge();
    renderSettings("account", { "POST /vault/recovery-code": { recovery_code: recoveryCode } });
    fireEvent.click(await screen.findByRole("button", { name: "Generate new code" }));
    fireEvent.click(screen.getByRole("button", { name: "Create code" }));
    const kit = await screen.findByRole("dialog", { name: "Save your recovery kit" });
    fireEvent.click(within(kit).getByRole("button", { name: "Save PDF" }));
    await waitFor(() => expect(bridge.savePageAsPdf).toHaveBeenCalledWith({ suggestedName: "Apex recovery kit" }));
    expect(await within(kit).findByText('Saved as "Apex recovery kit.pdf".')).toBeInTheDocument();
    expect(screen.getByTestId("recovery-kit-sheet")).toHaveTextContent("Apex recovery kit");
  });
});

describe("Backup", () => {
  const source = {
    bytes_pending: 1_610_612_736, enabled: true, error: null, files_done: 30, files_pending: 12, files_total: 42, id: "src_1", label: "Pictures",
    last_scan_at: null, path: "/home/user/Pictures", state: "uploading",
  };
  const policy = { bandwidth_limit_kbps: 0, effective_paused: false, on_battery: false, pause_on_battery: true, paused: false };

  it("lists folders with progress and changes the policy right away", async () => {
    const { api } = renderSettings("backup", {
      "GET /backup/policy": policy,
      "GET /backup/sources": { items: [source] },
      "GET /backup/suggestions": { items: [{ kind: "documents", label: "Documents", path: "/home/user/Documents" }] },
      "PATCH /backup/policy": ({ body }: { body: Record<string, unknown> }) => ({ ...policy, ...body }),
      "PATCH /backup/sources/src_1": { ...source, enabled: false },
      "POST /backup/sources": { ...source, id: "src_2", label: "Documents", path: "/home/user/Documents" },
    });

    expect(await screen.findByText("Uploading 12 files")).toBeInTheDocument();
    expect(screen.getByRole("progressbar", { name: 'Progress of "Pictures"' })).toHaveAttribute("aria-valuenow", "71");
    expect(screen.getByText("30 of 42 files · 1.5 GB left")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("checkbox", { name: 'Back up "Pictures"' }));
    await waitFor(() => expect(api.callsTo("PATCH /backup/sources/src_1")[0]?.body).toEqual({ enabled: false }));

    fireEvent.click(await screen.findByRole("checkbox", { name: "Pause backup" }));
    await waitFor(() => expect(api.callsTo("PATCH /backup/policy")[0]?.body).toEqual({ paused: true }));
    fireEvent.change(screen.getByRole("combobox", { name: "Upload speed" }), { target: { value: "5000" } });
    await waitFor(() => expect(api.callsTo("PATCH /backup/policy")[1]?.body).toEqual({ bandwidth_limit_kbps: 5000 }));

    fireEvent.click(screen.getByRole("button", { name: "Documents" }));
    await waitFor(() => expect(api.callsTo("POST /backup/sources")[0]?.body).toEqual({ label: "Documents", path: "/home/user/Documents" }));
  });

  it("adds a typed folder in the browser and explains refusals", async () => {
    const { api } = renderSettings("backup", {
      "GET /backup/policy": policy,
      "GET /backup/sources": { items: [] },
      "GET /backup/suggestions": { items: [] },
      "POST /backup/sources": () => {
        throw new FakeHttpError(400, "backup_source_invalid", { reason: "filesystem_root" });
      },
    });
    fireEvent.click(await screen.findByRole("button", { name: "Add folder…" }));
    fireEvent.change(screen.getByRole("textbox", { name: "Folder path" }), { target: { value: "/" } });
    fireEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("The root of the disk can't be backed up. Choose a specific folder.")).toBeInTheDocument();
    expect(api.callsTo("POST /backup/sources")[0].body).toEqual({ label: "/", path: "/" });
  });

  it("marks only recommended suggestions and adds nothing until chosen", async () => {
    const { api } = renderSettings("backup", {
      "GET /backup/policy": policy,
      "GET /backup/sources": { items: [] },
      "GET /backup/suggestions": {
        items: [
          { bucket_kind: "other", is_new: false, kind: "downloads", label: "Downloads", path: "/home/user/Downloads", recommended: false, size_bytes: 10 },
          { bucket_kind: "camera", is_new: false, kind: "pictures", label: "Pictures", path: "/home/user/Pictures", recommended: true, size_bytes: 10 },
        ],
      },
    });
    expect(await screen.findByRole("button", { name: "Pictures, Recommended" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Downloads" })).toBeInTheDocument();
    expect(screen.getAllByText("Recommended")).toHaveLength(1);
    expect(screen.getByText("If you delete something from your computer, your copy stays in Apex.")).toBeInTheDocument();
    expect(api.callsTo("POST /backup/sources")).toHaveLength(0);
  });

  it("imports a folder once with the desktop picker", async () => {
    const bridge = installBridge();
    bridge.pickDirectory.mockResolvedValue({ canceled: false, path: "/media/usb/Viaje" } as never);
    const { api } = renderSettings("backup", {
      "GET /backup/policy": policy,
      "GET /backup/sources": { items: [] },
      "GET /backup/suggestions": { items: [] },
      "POST /backup/import-once": { ...source, id: "src_9", label: "Viaje", one_shot: true, path: "/media/usb/Viaje", since_ms: null },
    });
    fireEvent.click(await screen.findByRole("button", { name: "Import a folder once" }));
    await waitFor(() => expect(api.callsTo("POST /backup/import-once")[0]?.body).toEqual({ path: "/media/usb/Viaje" }));
    expect(bridge.pickDirectory).toHaveBeenCalledWith({ title: "Choose a folder to import once" });
    expect(await screen.findByText("Importing “Viaje”. Apex won't keep watching this folder.")).toBeInTheDocument();
    expect(api.callsTo("POST /backup/sources")).toHaveLength(0);
  });

  it("says when backup is paused by the battery", async () => {
    renderSettings("backup", {
      "GET /backup/policy": { ...policy, effective_paused: true, on_battery: true },
      "GET /backup/sources": { items: [] },
      "GET /backup/suggestions": { items: [] },
    });
    expect(await screen.findByText("Backup is paused because the computer is on battery.")).toBeInTheDocument();
  });
});

describe("Smart search", () => {
  const smartSearchOff: SmartSearchStatus = {
    can_use_now: false, download: { bytes_done: 0, bytes_total: 0 }, error_code: null, failed_step: null, free_bytes: 52_613_349_376,
    indexing: { done: 0, total: 0 }, locked: false,
    model: {
      dims: 768, display_name: "EmbeddingGemma 2", download_host: "huggingface.co", license_spdx: "Apache-2.0", license_url: "/api/smart-search/license",
      model_id: "embeddinggemma-2-q8_0", size_bytes: 309_855_456,
    },
    search_available: false, space_id: null, state: "off", suggest_in_onboarding: false, update_available: null, waiting_network: false,
  };

  it("keeps OCR as a plain switch saved through the settings bar", () => {
    const state = controller({ dirty: true });
    renderSettings("smart-search", { "GET /smart-search": smartSearchOff }, state);
    const ocr = screen.getByRole("checkbox", { name: "Text in images (OCR)" });
    expect(ocr).not.toBeChecked();
    fireEvent.click(ocr);
    expect(state.setValue).toHaveBeenCalledWith("ocr_provider", "rapidocr");
    const bar = screen.getByRole("region", { name: "Actions for unsaved changes" });
    fireEvent.click(within(bar).getByRole("button", { name: /Save/ }));
    expect(state.save).toHaveBeenCalledOnce();
  });

  // The managed switch itself is covered in `test/settings/smart-search.test.tsx`.
  it("reads search by meaning through the page's API client, never the settings form", async () => {
    const state = controller();
    const { api } = renderSettings("smart-search", { "GET /smart-search": smartSearchOff }, state);
    const semantic = await screen.findByRole("checkbox", { name: "Search by meaning" });
    await waitFor(() => expect(semantic).toBeEnabled());
    expect(semantic).not.toBeChecked();
    expect(api.callsTo("GET /smart-search").length).toBeGreaterThan(0);

    fireEvent.click(semantic);
    expect(screen.getByRole("dialog", { name: "Turn on search by meaning" })).toBeInTheDocument();
    expect(state.setValue).not.toHaveBeenCalledWith("embeddings_provider", expect.anything());
  });
});

describe("Advanced", () => {
  it("groups registry settings, hides secrets and explains locked values", () => {
    renderSettings("advanced");
    expect(screen.getByRole("heading", { name: "Storage" })).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Performance" })).toBeInTheDocument();
    expect(screen.getByRole("spinbutton", { name: "Simultaneous tasks" })).toBeInTheDocument();
    expect(screen.queryByText("Bot token")).not.toBeInTheDocument();
    expect(screen.getByText("STORAGE_BACKEND")).toBeInTheDocument();
    expect(screen.getByText("Browser or server mode")).toBeInTheDocument();
  });

  it("asks to protect the data folder in file key mode and only offers supported probes", () => {
    const state = controller({ desktop: { arch: "x64", desktop: true, platform: "linux", recoveryMode: false, secureStorage: "file" as never, version: "2.0.0" } });
    renderSettings("advanced", {}, state);
    expect(screen.getByText("Protect this folder")).toBeInTheDocument();
    const probes = screen.getAllByRole("button", { name: "Check now" });
    expect(probes).toHaveLength(1);
    fireEvent.click(probes[0]);
    expect(state.probe).toHaveBeenCalledWith("data_dir", "writable_directory");
  });

  it("filters by search", () => {
    renderSettings("advanced");
    fireEvent.change(screen.getByRole("searchbox", { name: "Search settings" }), { target: { value: "tasks" } });
    expect(screen.getByRole("spinbutton", { name: "Simultaneous tasks" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Storage" })).not.toBeInTheDocument();
  });
});

describe("About", () => {
  it("states the Telegram API notice and the version", () => {
    renderSettings("about");
    expect(screen.getByText("Apex uses the Telegram API and is not affiliated with Telegram.")).toBeInTheDocument();
    expect(screen.getByText("Version 0.9.0")).toBeInTheDocument();
    expect(screen.getByText(/Telegram does not contractually guarantee/)).toBeInTheDocument();
  });
});
