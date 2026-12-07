import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import type { SettingDefinition } from "../../api/settings";
import type { SmartSearchErrorCode, SmartSearchState, SmartSearchStatus } from "../../api/smartSearch";
import { SmartSearchSection } from "../../features/settings/SmartSearchSection";
import type { SettingsController } from "../../features/settings/useSettingsController";
import { FakeHttpError, fakeApi } from "../core/testkit";
import type { Route } from "../core/testkit";

const model = {
  dims: 768,
  display_name: "EmbeddingGemma 2",
  download_host: "huggingface.co",
  license_spdx: "Apache-2.0",
  license_url: "/api/smart-search/license",
  model_id: "embeddinggemma-2-q8_0",
  size_bytes: 309_855_456,
};
const spaceId = "embeddinggemma-2-q8_0@6ea3e3a309d12a4779cfda98b8c19800d2d5da71/768";

const statusOf = (overrides: Partial<SmartSearchStatus> = {}): SmartSearchStatus => ({
  can_use_now: false,
  download: { bytes_done: 0, bytes_total: 0 },
  error_code: null,
  failed_step: null,
  free_bytes: 52_613_349_376,
  indexing: { done: 0, total: 0 },
  locked: false,
  model,
  search_available: false,
  space_id: null,
  state: "off",
  suggest_in_onboarding: false,
  update_available: null,
  waiting_network: false,
  ...overrides,
});
const downloading = (bytesDone = 0, overrides: Partial<SmartSearchStatus> = {}) =>
  statusOf({ download: { bytes_done: bytesDone, bytes_total: model.size_bytes }, space_id: spaceId, state: "downloading", ...overrides });
const ready = (overrides: Partial<SmartSearchStatus> = {}) =>
  statusOf({ download: { bytes_done: model.size_bytes, bytes_total: model.size_bytes }, search_available: true, space_id: spaceId, state: "ready", ...overrides });

const ocrField: SettingDefinition = {
  apply_mode: "restart_worker", availability: "both", constraints: { choices: ["disabled", "mock", "rapidocr"], maximum: null, minimum: null }, default: "disabled",
  editable: true, env_aliases: ["OCR_PROVIDER"], group: "ai", help_key: "settings.ocr_provider.help", key: "ocr_provider", label_key: "settings.ocr_provider.label",
  locked: false, probe: null, secret: false, source: "saved", type: "choice",
};

function controller(overrides: Partial<SettingsController> = {}): SettingsController {
  return {
    applyOutcome: null, applyProgress: [], conflict: false, dataMigration: null, desktop: null, dirty: false, discard: vi.fn(), dismissImport: vi.fn(),
    draft: { embeddings_provider: "disabled", ocr_provider: "disabled" }, error: null, exportSafe: vi.fn(), fieldErrors: {}, importPreview: null,
    importPreviewFromFile: vi.fn(), importValues: vi.fn(), isApplying: false, isLoading: false, isReclaiming: false, isValidating: false, pickPath: vi.fn(), probe: vi.fn(),
    publicSettings: { embeddings_state: "disabled", ocr_state: "disabled", storage_backend: "telegram" }, reclaim: vi.fn(), reclaimError: null, reclaimResult: null,
    refresh: vi.fn(), resetGroup: vi.fn(), save: vi.fn(), schema: { fields: [ocrField], revision: 3 }, setDataMigration: vi.fn(), setValue: vi.fn(), validate: vi.fn(),
    validation: null,
    values: {
      revision: 3,
      values: {
        embeddings_provider: { apply_mode: "restart_services", locked: false, source: "saved", value: "disabled" },
        ocr_provider: { apply_mode: "restart_worker", locked: false, source: "saved", value: "disabled" },
      },
    },
    ...overrides,
  };
}

/** A fake `/api/smart-search` that follows the contract's state machine for the happy paths. */
function smartSearchServer(initial: SmartSearchStatus, routes: Record<string, Route> = {}) {
  let current = initial;
  const set = (next: SmartSearchStatus) => {
    current = next;
    return current;
  };
  const api = fakeApi({
    "DELETE /smart-search/model": () => set(statusOf()),
    "GET /smart-search": () => current,
    "POST /smart-search/activate": () => set(downloading(0)),
    "POST /smart-search/cancel": () => set(statusOf()),
    "POST /smart-search/pause": () => set({ ...current, state: "paused", waiting_network: false }),
    "POST /smart-search/resume": () => set({ ...current, state: "downloading" }),
    "POST /smart-search/retry": () => {
      const step = current.failed_step ?? "downloading";
      const download = current.error_code === "checksum" ? { ...current.download, bytes_done: 0 } : current.download;
      // While waiting for the network, retry runs the waiting download now; the worker clears the flag.
      return set({ ...current, download, error_code: null, failed_step: null, state: step, waiting_network: false });
    },
    "POST /smart-search/update": () =>
      set({ ...current, update: { progress: { bytes_done: 0, bytes_total: current.update_available?.size_bytes ?? 0, state: "downloading" } } }),
    ...routes,
  });
  return { api, current: () => current, set };
}

type RenderOptions = { idlePollIntervalMs?: number | null; pollIntervalMs?: number; state?: SettingsController };

function renderSection(initial: SmartSearchStatus, routes: Record<string, Route> = {}, options: RenderOptions = {}) {
  const server = smartSearchServer(initial, routes);
  const state = options.state ?? controller();
  render(
    <SmartSearchSection
      client={server.api.client}
      controller={state}
      idlePollIntervalMs={options.idlePollIntervalMs ?? null}
      pollIntervalMs={options.pollIntervalMs ?? 60_000}
    />,
  );
  return { ...server, state };
}

async function semanticSwitch() {
  const control = await screen.findByRole("checkbox", { name: "Search by meaning" });
  await waitFor(() => expect(control).toBeEnabled());
  return control;
}

/** Keyboard activation of a focused native control: it must be reachable, then Space/Enter dispatches a click. */
function pressWithKeyboard(element: HTMLElement) {
  element.focus();
  expect(element).toHaveFocus();
  fireEvent.click(element);
}

afterEach(() => {
  cleanup();
});

describe("Smart search › Search by meaning", () => {
  it("shows the size, host, license and use policy before anything downloads", async () => {
    const { api, state } = renderSection(statusOf());
    const control = await semanticSwitch();
    expect(control).not.toBeChecked();
    expect(screen.getByText(/Find things even when you don't remember the exact words, like "birthday at the beach"/)).toBeInTheDocument();

    fireEvent.click(control);
    const sheet = screen.getByRole("dialog", { name: "Turn on search by meaning" });
    expect(within(sheet).getByText(/Apex will download a 296 MB model from huggingface\.co and keep it on this computer\./)).toBeInTheDocument();
    expect(within(sheet).getByText(/Your files never leave this computer\./)).toBeInTheDocument();
    expect(within(sheet).getByText("Model: EmbeddingGemma 2 · License Apache-2.0")).toBeInTheDocument();
    expect(within(sheet).getByRole("link", { name: "Read the license" })).toHaveAttribute("href", "/api/smart-search/license");
    expect(within(sheet).getByRole("link", { name: "Model use policy" })).toHaveAttribute("href", "https://ai.google.dev/gemma/prohibited_use_policy");
    expect(within(sheet).getByRole("button", { name: "Download and turn on" })).toBeEnabled();
    expect(control).not.toBeChecked();

    fireEvent.click(within(sheet).getByRole("button", { name: "Not now" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/activate")).toHaveLength(0);
    // The managed capability is never saved through the settings form.
    expect(state.setValue).not.toHaveBeenCalledWith("embeddings_provider", expect.anything());
  });

  it("turns on, pauses and resumes with the keyboard only", async () => {
    const { api } = renderSection(statusOf());
    const control = await semanticSwitch();

    pressWithKeyboard(control);
    const sheet = screen.getByRole("dialog", { name: "Turn on search by meaning" });
    expect(sheet).toContainElement(document.activeElement as HTMLElement);
    pressWithKeyboard(within(sheet).getByRole("button", { name: "Download and turn on" }));

    await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
    expect(control).toHaveFocus();
    expect(control).toBeChecked();
    expect(api.callsTo("POST /smart-search/activate")).toEqual([{ body: {}, method: "POST", path: "/smart-search/activate" }]);
    expect(screen.getByText("Downloading… 0 B of 296 MB")).toBeInTheDocument();

    pressWithKeyboard(screen.getByRole("button", { name: "Pause" }));
    const resume = await screen.findByRole("button", { name: "Resume" });
    expect(resume).toHaveFocus();
    expect(screen.getByText("Paused · 0 B of 296 MB")).toBeInTheDocument();

    pressWithKeyboard(resume);
    const pause = await screen.findByRole("button", { name: "Pause" });
    expect(pause).toHaveFocus();
    expect(api.callsTo("POST /smart-search/pause")).toHaveLength(1);
    expect(api.callsTo("POST /smart-search/resume")).toHaveLength(1);
  });

  it("exposes the download as a progressbar with a text equivalent", async () => {
    renderSection(downloading(104_857_600));
    const bar = await screen.findByRole("progressbar", { name: "Download progress" });
    expect(bar).toHaveAttribute("aria-valuenow", "33");
    expect(bar).toHaveAttribute("aria-valuemin", "0");
    expect(bar).toHaveAttribute("aria-valuemax", "100");
    expect(screen.getByText("Downloading… 100 MB of 296 MB")).toBeInTheDocument();
    expect(screen.getByText("33%")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Pause" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cancel" })).toBeInTheDocument();
  });

  it("exposes indexing progress with counts", async () => {
    renderSection(statusOf({ indexing: { done: 1240, total: 3000 }, search_available: true, space_id: spaceId, state: "indexing" }));
    const bar = await screen.findByRole("progressbar", { name: "Progress going through your files" });
    expect(bar).toHaveAttribute("aria-valuenow", "41");
    expect(bar).toHaveAttribute("aria-valuemax", "100");
    expect(screen.getByText("Going through your files · 1,240 of 3,000")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Remove the model and free 296 MB" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Cancel" })).not.toBeInTheDocument();
  });

  it.each<[string, SmartSearchStatus, string, string[]]>([
    ["waiting for the network", downloading(52_000_000, { waiting_network: true }), "Waiting for a connection · it will resume by itself", ["Pause", "Try now", "Cancel"]],
    ["paused", downloading(52_000_000, { state: "paused" }), "Paused · 49.6 MB of 296 MB", ["Resume", "Cancel"]],
    ["verifying", downloading(model.size_bytes, { state: "verifying" }), "Checking the file…", ["Cancel"]],
    ["starting", downloading(model.size_bytes, { state: "starting" }), "Getting ready…", ["Cancel"]],
    ["indexing before the backlog is counted", statusOf({ space_id: spaceId, state: "indexing" }), "Going through your files…", ["Remove the model and free 296 MB"]],
  ])("shows %s with its actions", async (_name, status, text, buttons) => {
    renderSection(status);
    expect(await screen.findByText(text)).toBeInTheDocument();
    expect(await semanticSwitch()).toBeChecked();
    for (const name of buttons) expect(screen.getByRole("button", { name })).toBeInTheDocument();
    expect(screen.getAllByRole("button").filter((button) => !button.closest("[role=dialog]"))).toHaveLength(buttons.length);
  });

  it("tries a download that waits for the network again at once, keeping its progress", async () => {
    const { api } = renderSection(downloading(52_000_000, { waiting_network: true }));
    expect(await screen.findByText("Waiting for a connection · it will resume by itself")).toBeInTheDocument();

    pressWithKeyboard(screen.getByRole("button", { name: "Try now" }));
    expect(await screen.findByText("Downloading… 49.6 MB of 296 MB")).toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/retry")).toHaveLength(1);
    expect(screen.queryByRole("button", { name: "Try now" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Pause" })).toHaveFocus();
  });

  it("shows the ready state with the installed model and an update when one exists", async () => {
    const { api } = renderSection(ready({ update_available: { revision: "abc123", size_bytes: 320_000_000 } }));
    expect(await screen.findByText("Ready")).toBeInTheDocument();
    expect(screen.getByText("EmbeddingGemma 2 · 296 MB on this computer")).toBeInTheDocument();
    expect(screen.queryByRole("progressbar")).not.toBeInTheDocument();
    expect(screen.getByText("There's a new version of the model (305 MB)")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Update" }));
    // The installed model keeps serving search: the status stays ready, with a secondary progress line.
    expect(await screen.findByText("Downloading the new version… 0 B of 305 MB")).toBeInTheDocument();
    expect(screen.getByText("Ready")).toBeInTheDocument();
    expect(screen.getByRole("progressbar", { name: "Update progress" })).toHaveAttribute("aria-valuenow", "0");
    expect(screen.queryByRole("button", { name: "Update" })).not.toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/update")).toHaveLength(1);
  });

  it("shows a running update under the ready state", async () => {
    renderSection(
      ready({ update_available: { progress: { bytes_done: 160_000_000, bytes_total: 320_000_000, state: "downloading" }, revision: "abc123", size_bytes: 320_000_000 } }),
    );
    expect(await screen.findByText("Downloading the new version… 153 MB of 305 MB")).toBeInTheDocument();
    expect(screen.getByText("Ready")).toBeInTheDocument();
    const line = screen.getByTestId("smart-search-update-progress");
    expect(within(line).getByText("50%")).toBeInTheDocument();
    expect(within(line).getByRole("progressbar", { name: "Update progress" })).toHaveAttribute("aria-valuenow", "50");
    expect(screen.queryByRole("button", { name: "Update" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Remove the model and free 296 MB" })).toBeInTheDocument();
    cleanup();

    renderSection(ready({ update: { progress: { bytes_done: 320_000_000, bytes_total: 320_000_000, state: "downloading" } } }));
    expect(await screen.findByText("Checking the new version…")).toBeInTheDocument();
    expect(screen.queryByRole("progressbar")).not.toBeInTheDocument();
  });

  it("offers «Use now» during a re-embed and asks before switching", async () => {
    const reembedding = statusOf({ can_use_now: true, indexing: { done: 400, total: 1000 }, search_available: true, space_id: spaceId, state: "indexing" });
    const { api, set } = renderSection(reembedding, { "POST /smart-search/use-now": () => set(ready()) });
    const control = await semanticSwitch();
    expect(screen.getByText("The new model is going through your files. Until it's done, search keeps using the previous one.")).toBeInTheDocument();
    const useNow = screen.getByRole("button", { name: "Use now" });

    pressWithKeyboard(useNow);
    let dialog = screen.getByRole("dialog", { name: "Use the new model now?" });
    expect(within(dialog).getByText(/You'll get the new model's results right away, but for a while it will find fewer files/)).toBeInTheDocument();
    const keep = within(dialog).getByRole("button", { name: "Wait until it's done" });
    expect(keep).toHaveFocus();
    fireEvent.click(keep);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(useNow).toHaveFocus();
    expect(api.callsTo("POST /smart-search/use-now")).toHaveLength(0);

    pressWithKeyboard(useNow);
    dialog = screen.getByRole("dialog", { name: "Use the new model now?" });
    fireEvent.click(within(dialog).getByRole("button", { name: "Use now" }));
    expect(await screen.findByText("Ready")).toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/use-now")).toEqual([{ body: undefined, method: "POST", path: "/smart-search/use-now" }]);
    expect(screen.queryByRole("button", { name: "Use now" })).not.toBeInTheDocument();
    await waitFor(() => expect(control).toHaveFocus());
  });

  it("re-reads the status when «Use now» is refused", async () => {
    const { api, set } = renderSection(statusOf({ can_use_now: true, search_available: true, space_id: spaceId, state: "indexing" }), {
      "POST /smart-search/use-now": () => {
        set(ready());
        throw new FakeHttpError(409, "smart_search_state_conflict", { event: "use_now", state: "ready" });
      },
    });
    await semanticSwitch();
    fireEvent.click(screen.getByRole("button", { name: "Use now" }));
    fireEvent.click(within(screen.getByRole("dialog", { name: "Use the new model now?" })).getByRole("button", { name: "Use now" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("The state changed in the meantime. You're seeing the current one.");
    expect(await screen.findByText("Ready")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Use now" })).not.toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/use-now")).toHaveLength(1);
  });

  it("announces state changes politely, and progress at most every 10 %", async () => {
    const total = 2000;
    const at = (done: number, state: SmartSearchState = "downloading") => statusOf({ download: { bytes_done: done, bytes_total: total }, space_id: spaceId, state });
    const { api, set } = renderSection(at(0), {}, { idlePollIntervalMs: 10, pollIntervalMs: 10 });
    const announcer = screen.getByTestId("smart-search-announcer");
    expect(announcer).toHaveAttribute("role", "status");
    expect(announcer).toHaveAttribute("aria-live", "polite");

    await screen.findByText("Downloading… 0 B of 2 KB");
    expect(announcer).toBeEmptyDOMElement();

    set(at(100));
    await screen.findByText("Downloading… 100 B of 2 KB");
    expect(announcer).toBeEmptyDOMElement();

    set(at(240));
    await waitFor(() => expect(announcer).toHaveTextContent("Downloading… 240 B of 2 KB, 12%"));

    set(at(300));
    await screen.findByText("Downloading… 300 B of 2 KB");
    const polls = api.callsTo("GET /smart-search").length;
    await waitFor(() => expect(api.callsTo("GET /smart-search").length).toBeGreaterThan(polls + 2));
    expect(announcer).toHaveTextContent("Downloading… 240 B of 2 KB, 12%");

    set(at(300, "paused"));
    await waitFor(() => expect(announcer).toHaveTextContent("Paused · 300 B of 2 KB, 15%"));

    set(at(total, "verifying"));
    await waitFor(() => expect(announcer).toHaveTextContent("Checking the file…"));
  });

  it("asks before removing the model and returns focus", async () => {
    const { api } = renderSection(ready());
    const control = await semanticSwitch();
    const remove = screen.getByRole("button", { name: "Remove the model and free 296 MB" });

    pressWithKeyboard(remove);
    let dialog = screen.getByRole("dialog", { name: "Remove the model and free 296 MB" });
    expect(within(dialog).getByText("Searching by name, date and text will keep working. You can turn it back on whenever you like.")).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Keep it" })).toHaveFocus();
    fireEvent.click(within(dialog).getByRole("button", { name: "Keep it" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(remove).toHaveFocus();
    expect(api.callsTo("DELETE /smart-search/model")).toHaveLength(0);

    pressWithKeyboard(remove);
    dialog = screen.getByRole("dialog", { name: "Remove the model and free 296 MB" });
    fireEvent.click(within(dialog).getByRole("button", { name: "Remove the model" }));

    await waitFor(() => expect(control).not.toBeChecked());
    await waitFor(() => expect(control).toHaveFocus());
    expect(api.callsTo("DELETE /smart-search/model")).toHaveLength(1);
    expect(screen.queryByRole("button", { name: /Remove the model/ })).not.toBeInTheDocument();
  });

  it("asks before removing when the switch is turned off on a ready model", async () => {
    const { api } = renderSection(ready());
    const control = await semanticSwitch();
    pressWithKeyboard(control);
    const dialog = screen.getByRole("dialog", { name: "Remove the model and free 296 MB" });
    fireEvent.click(within(dialog).getByRole("button", { name: "Keep it" }));
    expect(control).toHaveFocus();
    expect(control).toBeChecked();
    expect(api.callsTo("DELETE /smart-search/model")).toHaveLength(0);
  });

  it("cancels a download when the switch is turned off, keeping focus on it", async () => {
    const { api } = renderSection(downloading(52_000_000));
    const control = await semanticSwitch();
    pressWithKeyboard(control);
    await waitFor(() => expect(control).not.toBeChecked());
    expect(control).toHaveFocus();
    expect(api.callsTo("POST /smart-search/cancel")).toHaveLength(1);
    expect(screen.queryByRole("button", { name: "Pause" })).not.toBeInTheDocument();
  });

  it("moves focus to the switch when Cancel removes its own button", async () => {
    const { api } = renderSection(downloading(52_000_000, { state: "paused" }));
    const control = await semanticSwitch();
    pressWithKeyboard(screen.getByRole("button", { name: "Cancel" }));
    await waitFor(() => expect(control).not.toBeChecked());
    await waitFor(() => expect(control).toHaveFocus());
    expect(api.callsTo("POST /smart-search/cancel")).toHaveLength(1);
  });

  it.each<[SmartSearchErrorCode, SmartSearchState, string, string]>([
    ["download", "downloading", "The model couldn't be downloaded.", "Downloading… 49.6 MB of 296 MB"],
    ["checksum", "downloading", "The downloaded file wasn't right and was deleted.", "Downloading… 0 B of 296 MB"],
    ["space", "downloading", "There isn't enough space on this computer.", "Downloading… 49.6 MB of 296 MB"],
    ["runtime", "starting", "The search engine couldn't start on this computer.", "Getting ready…"],
  ])("explains a %s error and retries the step that failed", async (code, failedStep, message, after) => {
    const { api } = renderSection(downloading(52_000_000, { error_code: code, failed_step: failedStep, state: "error" }));
    const control = await semanticSwitch();
    expect(screen.getByText(message)).toBeInTheDocument();
    expect(screen.getByText("Needs attention")).toBeInTheDocument();
    expect(control).toBeChecked();
    expect(screen.getByRole("button", { name: "Cancel" })).toBeInTheDocument();

    pressWithKeyboard(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByText(after)).toBeInTheDocument();
    expect(screen.queryByText(message)).not.toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/retry")).toHaveLength(1);
    // The retry button turns into "Pause" in place; when no action is left, focus falls back to the switch.
    if (failedStep === "downloading") expect(screen.getByRole("button", { name: "Pause" })).toHaveFocus();
    else await waitFor(() => expect(control).toHaveFocus());
  });

  it("shows the space check in the sheet and keeps the download from starting", async () => {
    const { api } = renderSection(statusOf({ free_bytes: 200_000_000 }));
    fireEvent.click(await semanticSwitch());
    const sheet = screen.getByRole("dialog", { name: "Turn on search by meaning" });
    expect(within(sheet).getByRole("alert")).toHaveTextContent("You need 325 MB free. You have 191 MB now.");
    expect(within(sheet).getByRole("button", { name: "Download and turn on" })).toBeDisabled();
    expect(api.callsTo("POST /smart-search/activate")).toHaveLength(0);
  });

  it("explains a refused activation inside the sheet", async () => {
    const { api } = renderSection(statusOf({ free_bytes: null }), {
      "POST /smart-search/activate": () => {
        throw new FakeHttpError(409, "smart_search_no_space", { free_bytes: 300_000_000, required_bytes: 340_841_002 });
      },
    });
    fireEvent.click(await semanticSwitch());
    const sheet = screen.getByRole("dialog", { name: "Turn on search by meaning" });
    fireEvent.click(within(sheet).getByRole("button", { name: "Download and turn on" }));
    expect(await within(sheet).findByRole("alert")).toHaveTextContent("You need 325 MB free. You have 286 MB now.");
    expect(screen.getByRole("dialog", { name: "Turn on search by meaning" })).toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/activate")).toHaveLength(1);
  });

  it("re-reads the status after a state conflict", async () => {
    const { api, set } = renderSection(downloading(52_000_000), {
      "POST /smart-search/pause": () => {
        set(downloading(52_000_000, { state: "paused" }));
        throw new FakeHttpError(409, "smart_search_state_conflict", { event: "pause", state: "paused" });
      },
    });
    await semanticSwitch();
    fireEvent.click(screen.getByRole("button", { name: "Pause" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("The state changed in the meantime. You're seeing the current one.");
    expect(await screen.findByRole("button", { name: "Resume" })).toBeInTheDocument();
    expect(api.callsTo("POST /smart-search/pause")).toHaveLength(1);
  });

  it("shows a read-only switch without actions when an environment variable controls it", async () => {
    const { api } = renderSection(ready({ can_use_now: true, locked: true }));
    const control = await screen.findByRole("checkbox", { name: "Search by meaning" });
    await screen.findByText("Ready");
    expect(control).toBeDisabled();
    expect(control).toBeChecked();
    expect(screen.getByText("This option is controlled by this computer's configuration.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /Remove the model/ })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Use now" })).not.toBeInTheDocument();
    fireEvent.click(control);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(api.callsTo("DELETE /smart-search/model")).toHaveLength(0);
  });

  it("keeps a locked, off switch closed and explains an env lock refusal", async () => {
    renderSection(statusOf({ locked: true }));
    const control = await screen.findByRole("checkbox", { name: "Search by meaning" });
    await waitFor(() => expect(screen.getByText("This option is controlled by this computer's configuration.")).toBeInTheDocument());
    expect(control).toBeDisabled();
    fireEvent.click(control);
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    cleanup();

    renderSection(statusOf(), {
      "POST /smart-search/activate": () => {
        throw new FakeHttpError(409, "settings_source_locked");
      },
    });
    fireEvent.click(await semanticSwitch());
    const sheet = screen.getByRole("dialog", { name: "Turn on search by meaning" });
    fireEvent.click(within(sheet).getByRole("button", { name: "Download and turn on" }));
    expect(await within(sheet).findByRole("alert")).toHaveTextContent("This option is controlled by this computer's configuration.");
  });

  it("offers to try again when the status cannot be read", async () => {
    let fail = true;
    renderSection(statusOf(), {
      "GET /smart-search": () => {
        if (fail) throw new FakeHttpError(500, "server_error");
        return statusOf();
      },
    });
    expect(await screen.findByText("Search by meaning couldn't be checked.")).toBeInTheDocument();
    expect(screen.getByRole("checkbox", { name: "Search by meaning" })).toBeDisabled();
    fail = false;
    fireEvent.click(screen.getByRole("button", { name: "Retry" }));
    await semanticSwitch();
    expect(screen.queryByText("Search by meaning couldn't be checked.")).not.toBeInTheDocument();
  });

  it("keeps OCR as a plain switch saved with the settings bar", async () => {
    const { state } = renderSection(statusOf());
    await semanticSwitch();
    fireEvent.click(screen.getByRole("checkbox", { name: "Text in images (OCR)" }));
    expect(state.setValue).toHaveBeenCalledWith("ocr_provider", "rapidocr");
  });
});
