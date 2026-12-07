import { cleanup, fireEvent, render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import { ApiError } from "../../api/client";
import type { JobRecord } from "../../api/jobs";
import type { SettingDefinition } from "../../api/settings";
import type { SmartSearchStatus } from "../../api/smartSearch";
import { JobsPage } from "../../features/jobs/JobsPage";
import { AdvancedSection } from "../../features/settings/AdvancedSection";
import { smartSearchUpdateProgress } from "../../api/smartSearch";
import { formatBytes } from "../../lib/format";
import {
  actionErrorMessage,
  describeSmartSearch,
  describeUpdate,
  nextAnnouncement,
  spaceMessage,
} from "../../features/settings/smart-search/model";
import type { SettingsController } from "../../features/settings/useSettingsController";

const field = (overrides: Partial<SettingDefinition> & Pick<SettingDefinition, "key" | "group" | "type">): SettingDefinition => ({
  apply_mode: "restart_worker", availability: "both", constraints: { choices: [], maximum: null, minimum: null }, default: null, editable: true,
  env_aliases: [overrides.key.toUpperCase()], help_key: `settings.${overrides.key}.help`, label_key: `settings.${overrides.key}.label`, locked: false, probe: null,
  secret: false, source: "saved", ...overrides,
});

const fields: SettingDefinition[] = [
  field({ constraints: { choices: ["disabled", "managed", "custom", "mock"], maximum: null, minimum: null }, group: "ai", key: "embeddings_provider", type: "choice" }),
  field({ group: "ai", key: "custom_model_path", probe: "model_file", type: "path" }),
  field({ group: "ai", key: "custom_mmproj_path", type: "path" }),
  field({ group: "ai", key: "custom_query_prefix", type: "string" }),
  field({ group: "ai", key: "custom_document_prefix", type: "string" }),
  field({ constraints: { choices: ["mean", "last", "cls"], maximum: null, minimum: null }, group: "ai", key: "custom_pooling", type: "choice" }),
  field({ group: "ai", key: "llama_server_path", type: "path" }),
  field({ group: "ai", key: "embedding_server_url", type: "string" }),
  field({ constraints: { choices: [], maximum: 16, minimum: 1 }, group: "ai", key: "embedding_threads", type: "integer" }),
];

function controller(provider: string, overrides: Partial<SettingsController> = {}): SettingsController {
  const values = {
    custom_document_prefix: "", custom_mmproj_path: "", custom_model_path: "", custom_pooling: "mean", custom_query_prefix: "",
    embedding_server_url: "", embedding_threads: 2, embeddings_provider: provider, llama_server_path: "",
  };
  return {
    applyOutcome: null, applyProgress: [], conflict: false, dataMigration: null,
    desktop: { arch: "x64", desktop: true, platform: "linux", recoveryMode: false, secureStorage: "os", version: "2.0.0" },
    dirty: false, discard: vi.fn(), dismissImport: vi.fn(), draft: { ...values }, error: null, exportSafe: vi.fn(), fieldErrors: {}, importPreview: null,
    importPreviewFromFile: vi.fn(), importValues: vi.fn(), isApplying: false, isLoading: false, isReclaiming: false, isValidating: false, pickPath: vi.fn(), probe: vi.fn(),
    publicSettings: { storage_backend: "local" }, reclaim: vi.fn(), reclaimError: null, reclaimResult: null, refresh: vi.fn(), resetGroup: vi.fn(), save: vi.fn(),
    schema: { fields, revision: 1 }, setDataMigration: vi.fn(), setValue: vi.fn(), validate: vi.fn(), validation: null,
    values: {
      revision: 1,
      values: Object.fromEntries(Object.entries(values).map(([key, value]) => [key, { apply_mode: "restart_worker" as const, locked: false, source: "saved" as const, value }])),
    },
    ...overrides,
  };
}

const status = (overrides: Partial<SmartSearchStatus> = {}): SmartSearchStatus => ({
  can_use_now: false, download: { bytes_done: 0, bytes_total: 2000 }, error_code: null, failed_step: null, free_bytes: null, indexing: { done: 0, total: 0 }, locked: false, model: null,
  search_available: false, space_id: null, state: "downloading", suggest_in_onboarding: false, update_available: null, waiting_network: false,
  ...overrides,
});

afterEach(() => {
  cleanup();
});

describe("Advanced › Your own model", () => {
  it("groups the custom model settings with their own copy and GGUF file pickers", () => {
    const state = controller("custom");
    render(<AdvancedSection controller={state} />);

    const group = screen.getByRole("group", { name: "Your own model" });
    expect(within(group).getByText(/To use a GGUF model of your own instead of the one Apex downloads/)).toBeInTheDocument();
    for (const label of ["Model file (GGUF)", "Image file (mmproj)", "Search prefix", "Document prefix"]) {
      expect(within(group).getByRole("textbox", { name: label })).toBeInTheDocument();
    }
    expect(within(group).getByRole("combobox", { name: "Pooling" })).toHaveValue("mean");
    expect(within(group).queryByRole("textbox", { name: "llama-server program" })).not.toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "llama-server program" })).toBeInTheDocument();
    expect(screen.getByRole("spinbutton", { name: "Cores for search by meaning" })).toBeInTheDocument();

    // Both model files open the GGUF file dialog; llama-server is typed, never picked as a folder.
    const pickers = within(group).getAllByRole("button", { name: "Choose path" });
    expect(pickers).toHaveLength(2);
    fireEvent.click(pickers[0]);
    expect(state.pickPath).toHaveBeenCalledWith("custom_model_path", true);
    expect(screen.getAllByRole("button", { name: "Choose path" })).toHaveLength(2);
  });

  it("never offers the managed provider in the form unless it is already on", () => {
    render(<AdvancedSection controller={controller("disabled")} />);
    let provider = screen.getByRole("combobox", { name: "Semantic search" });
    expect(within(provider).getAllByRole("option").map((option) => option.textContent)).toEqual(["Off", "Your own model", "Simulated"]);
    cleanup();

    render(<AdvancedSection controller={controller("managed")} />);
    provider = screen.getByRole("combobox", { name: "Semantic search" });
    expect(within(provider).getAllByRole("option").map((option) => option.textContent)).toEqual(["Off", "Managed by Apex", "Your own model", "Simulated"]);
    expect(provider).toHaveValue("managed");
  });

  it("finds the custom model settings by their own labels", () => {
    render(<AdvancedSection controller={controller("custom")} />);
    fireEvent.change(screen.getByRole("searchbox", { name: "Search settings" }), { target: { value: "pooling" } });
    expect(screen.getByRole("combobox", { name: "Pooling" })).toBeInTheDocument();
    expect(screen.queryByRole("textbox", { name: "llama-server program" })).not.toBeInTheDocument();
  });
});

describe("Jobs", () => {
  it("labels the model download and re-embedding jobs", () => {
    const job = (id: string, type: JobRecord["type"]): JobRecord => ({
      attempts: 0, created_at: "2026-11-26T10:00:00Z", id, max_attempts: 3, priority: 1, status: "running", type, updated_at: "2026-11-26T10:01:00Z",
    });
    render(<JobsPage jobs={[job("job-1", "model_download"), job("job-2", "reembed")]} onReindex={vi.fn()} onRetry={vi.fn()} />);
    expect(screen.getByText("Model download")).toBeInTheDocument();
    expect(screen.getByText("Search by meaning reindex")).toBeInTheDocument();
  });
});

describe("smart search model helpers", () => {
  it("states sizes in the same units as the rest of the app", () => {
    const model = { bytes_done: 104_857_600, bytes_total: 309_855_456 };
    expect(describeSmartSearch(status({ download: model })).text).toBe(`Downloading… ${formatBytes(model.bytes_done)} of ${formatBytes(model.bytes_total)}`);
    expect(describeSmartSearch(status({ download: model })).text).toBe("Downloading… 100 MB of 296 MB");
    expect(spaceMessage(340_841_002, 52_613_349_376)).toBe("You need 325 MB free. You have 49 GB now.");
  });

  it("describes a model update's download as a secondary line", () => {
    const offer = { revision: "abc123", size_bytes: 320_000_000 };
    expect(describeUpdate(status({ state: "ready", update_available: offer }))).toBeNull();
    const nested = status({ state: "ready", update_available: { ...offer, progress: { bytes_done: 80_000_000, bytes_total: 320_000_000, state: "downloading" } } });
    expect(describeUpdate(nested)).toEqual({ indeterminate: false, percent: 25, text: "Downloading the new version… 76.3 MB of 305 MB" });
    const topLevel = status({ state: "ready", update: { progress: { bytes_done: 320_000_000, bytes_total: 320_000_000, state: "downloading" } } });
    expect(smartSearchUpdateProgress(topLevel)).toEqual({ bytes_done: 320_000_000, bytes_total: 320_000_000, state: "downloading" });
    expect(describeUpdate(topLevel)).toMatchObject({ indeterminate: true, text: "Checking the new version…" });
    expect(describeUpdate(status({ state: "ready", update: { progress: null } }))).toBeNull();
  });

  it("announces the first change, each state change and each new tenth of progress", () => {
    const first = nextAnnouncement(null, status({ download: { bytes_done: 10, bytes_total: 2000 } }));
    expect(first).toMatchObject({ bucket: 0, message: "" });
    expect(nextAnnouncement(first, status({ download: { bytes_done: 190, bytes_total: 2000 } }))).toBeNull();
    const tenth = nextAnnouncement(first, status({ download: { bytes_done: 200, bytes_total: 2000 } }));
    expect(tenth?.message).toBe("Downloading… 200 B of 2 KB, 10%");
    expect(nextAnnouncement(tenth, status({ download: { bytes_done: 390, bytes_total: 2000 } }))).toBeNull();
    const offline = nextAnnouncement(tenth, status({ download: { bytes_done: 390, bytes_total: 2000 }, waiting_network: true }));
    expect(offline?.message).toBe("Waiting for a connection · it will resume by itself, 19%");
    const failed = nextAnnouncement(offline, status({ error_code: "checksum", failed_step: "downloading", state: "error" }));
    expect(failed?.message).toBe("The downloaded file wasn't right and was deleted.");
    expect(nextAnnouncement(failed, null)).toBeNull();
  });

  it("describes every state", () => {
    expect(describeSmartSearch(status({ state: "off" })).text).toBe("Off");
    expect(describeSmartSearch(status({ state: "ready" })).badge).toMatchObject({ label: "Ready", tone: "success" });
    expect(describeSmartSearch(status({ state: "verifying" }))).toMatchObject({ indeterminate: true, progress: null });
    expect(describeSmartSearch(status({ indexing: { done: 5, total: 20 }, state: "indexing" })).progress).toEqual({ kind: "indexing", percent: 25 });
    expect(describeSmartSearch(status({ error_code: "runtime", failed_step: "starting", state: "error" })).text).toBe("The search engine couldn't start on this computer.");
  });

  it("maps refusals to clear messages", () => {
    const refusal = (code: string, details: Record<string, unknown> = {}) => new ApiError("Conflict", 409, { error: { code, details, message: code } });
    expect(actionErrorMessage(refusal("smart_search_state_conflict", { event: "pause", state: "paused" }))).toBe("The state changed in the meantime. You're seeing the current one.");
    expect(actionErrorMessage(refusal("settings_source_locked"))).toBe("This option is controlled by this computer's configuration.");
    expect(actionErrorMessage(refusal("smart_search_no_space", { free_bytes: 100_000_000, required_bytes: 340_841_002 }))).toBe("You need 325 MB free. You have 95.4 MB now.");
    expect(actionErrorMessage(refusal("smart_search_no_space"))).toBe("There isn't enough space on this computer.");
    expect(actionErrorMessage(new ApiError("Bad Request", 400, { error: { code: "invalid_model_spec", message: "" } }))).toBe("The action couldn't be completed. Try again.");
  });
});
