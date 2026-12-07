import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import type { AccountStatus } from "../../api/account";
import type { VaultStatus } from "../../api/vault";
import { FirstRun } from "../../features/onboarding/FirstRun";
import { FakeHttpError, fakeApi, installBridge, installMemoryStorage, qrMatrix, recoveryCode, removeBridge, sequence } from "./testkit";

const account = { display_name: "Ana", phone_masked: "+57 ••• ••• 12", premium: false, user_id: 7, username: "ana" };
const status = (overrides: Partial<AccountStatus> = {}): AccountStatus => ({
  account: null, error: null, password_hint: null, qr: null, qr_expires_at: null, qr_url: null, step: "signed_out", ...overrides,
});
const authorized = status({ account, step: "authorized" });
const vault = (overrides: Partial<VaultStatus> = {}): VaultStatus => ({
  created_at: "2026-10-31T10:00:00Z", devices_count: 1, other_vaults: 0, reason: null, recovery_kit_saved: false, recovery_kit_stale: false, state: "ready", usage: { bytes: 0, files: 0 }, vault_id: "vlt_1", ...overrides,
});
const source = (path: string, label: string) => ({
  bytes_pending: 0, enabled: true, error: null, files_done: 0, files_pending: 0, files_total: 0, id: `src_${label}`, label, last_scan_at: null, path, state: "scanning",
});

function setup(routes: Record<string, unknown> = {}, reconnect?: "session_closed" | "device_removed") {
  const api = fakeApi({
    "GET /account": sequence(status(), status({ qr: qrMatrix, step: "qr_pending" }), authorized),
    "GET /backup/sources": { items: [] },
    "GET /backup/suggestions": {
      items: [
        { bucket_kind: "camera", is_new: false, kind: "pictures", label: "Pictures", path: "/home/user/Pictures", recommended: true, size_bytes: 0 },
        { bucket_kind: "other", is_new: false, kind: "documents", label: "Documents", path: "/home/user/Documents", recommended: false, size_bytes: 0 },
      ],
    },
    "GET /vault": vault({ state: "no_vault" }),
    "POST /account/login/qr": status({ qr: qrMatrix, qr_url: "tg://login?token=abc", step: "qr_pending" }),
    "POST /backup/sources": ({ body }: { body: { label: string; path: string } }) => source(body.path, body.label),
    "POST /vault": { recovery_code: recoveryCode, vault: vault() },
    "POST /vault/recovery-code/confirm": vault({ recovery_kit_saved: true }),
    ...routes,
  });
  const handlers = { onExistingVault: vi.fn(), onFinish: vi.fn(), onJoin: vi.fn(), onLocalOnly: vi.fn() };
  render(<FirstRun client={api.client} loginPollIntervalMs={10} qrRefreshMs={60_000} reconnect={reconnect} {...handlers} />);
  return { api, ...handlers };
}

beforeEach(() => {
  installMemoryStorage();
});

afterEach(() => {
  cleanup();
  removeBridge();
});

describe("first run", () => {
  it("signs in with the QR, creates the vault, picks folders, confirms the kit and finishes", async () => {
    const bridge = installBridge();
    let releaseVault: () => void = () => undefined;
    const { api, onFinish } = setup({
      "POST /vault": () => new Promise((resolve) => (releaseVault = () => resolve({ recovery_code: recoveryCode, vault: vault() }))),
    });

    expect(screen.getByRole("heading", { name: "Your private cloud, with no storage limit, kept in your Telegram." })).toBeInTheDocument();
    expect(screen.getByText(/not affiliated with Telegram/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Get started" }));

    expect(screen.getByRole("heading", { name: "Connect your Telegram" })).toHaveFocus();
    expect(await screen.findByRole("img", { name: "QR code to link your Telegram account" })).toBeInTheDocument();
    expect(screen.getByText("Go to Settings › Devices › Link Desktop Device.")).toBeInTheDocument();

    expect(await screen.findByRole("heading", { name: "Creating your cloud" })).toBeInTheDocument();
    expect(await screen.findByText("Connected as Ana")).toBeInTheDocument();
    releaseVault();

    expect(await screen.findByRole("heading", { name: "Choose what to back up" })).toBeInTheDocument();
    const pictures = await screen.findByRole("checkbox", { name: "Pictures" });
    const documents = screen.getByRole("checkbox", { name: "Documents" });
    expect(pictures).toBeChecked();
    expect(documents).not.toBeChecked();
    expect(screen.getAllByText("Recommended")).toHaveLength(1);
    fireEvent.click(screen.getByRole("button", { name: "Continue" }));

    expect(await screen.findByRole("heading", { name: "Save your recovery kit" })).toBeInTheDocument();
    expect(api.callsTo("POST /backup/sources").map((call) => call.body)).toEqual([{ label: "Pictures", path: "/home/user/Pictures" }]);
    const groups = within(screen.getByTestId("recovery-code"));
    expect(groups.getByText("K7QM")).toBeInTheDocument();
    expect(groups.getByText("R2KD")).toBeInTheDocument();

    const lastGroup = screen.getByLabelText("Last group of the code");
    fireEvent.change(lastGroup, { target: { value: "aaaa" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(await screen.findByText("That group doesn't match. Check the last group of the code.")).toBeInTheDocument();
    expect(api.callsTo("POST /vault/recovery-code/confirm")).toHaveLength(0);

    fireEvent.change(lastGroup, { target: { value: "r2kd" } });
    fireEvent.click(screen.getByRole("button", { name: "Confirm" }));
    expect(await screen.findByRole("heading", { name: "All set" })).toBeInTheDocument();
    expect(api.callsTo("POST /vault/recovery-code/confirm")[0].body).toEqual({ last_group: "R2KD" });
    await waitFor(() => expect(bridge.preferences.set).toHaveBeenCalledWith({ launchAtLogin: true }));

    fireEvent.click(screen.getByRole("button", { name: "Open my library" }));
    expect(onFinish).toHaveBeenCalledOnce();
  });

  it("refreshes the Telegram QR by itself while waiting", async () => {
    const api = fakeApi({
      "GET /account": status({ qr: qrMatrix, step: "qr_pending" }),
      "POST /account/login/qr": status({ qr: qrMatrix, step: "qr_pending" }),
    });
    render(
      <FirstRun client={api.client} initialStep="telegram" loginPollIntervalMs={1000} onExistingVault={vi.fn()} onFinish={vi.fn()} onJoin={vi.fn()} onLocalOnly={vi.fn()} qrRefreshMs={20} />,
    );
    await screen.findByRole("img", { name: "QR code to link your Telegram account" });
    await waitFor(() => expect(api.callsTo("POST /account/login/qr").length).toBeGreaterThanOrEqual(2));
    expect(screen.getByText("The code refreshes itself")).toBeInTheDocument();
  });

  it("signs in by phone with a code and the two-step password", async () => {
    const { api } = setup({
      "GET /account": status(),
      "POST /account/login/code": status({ password_hint: "cat", step: "password_required" }),
      "POST /account/login/password": authorized,
      "POST /account/login/phone": status({ step: "code_required" }),
    });

    fireEvent.click(screen.getByRole("button", { name: "Get started" }));
    await screen.findByRole("img", { name: "QR code to link your Telegram account" });
    fireEvent.click(screen.getByRole("button", { name: "Use my phone number" }));

    fireEvent.change(screen.getByLabelText("Phone number"), { target: { value: "+57 300 123 4567" } });
    fireEvent.click(screen.getByRole("button", { name: "Send code" }));
    const code = await screen.findByLabelText("Telegram code");
    fireEvent.change(code, { target: { value: "12345" } });
    fireEvent.click(screen.getByRole("button", { name: "Continue" }));

    expect(await screen.findByText("Hint: cat")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Two-step verification password"), { target: { value: "secreta" } });
    fireEvent.click(screen.getByRole("button", { name: "Sign in" }));

    expect(await screen.findByRole("heading", { name: "Choose what to back up" })).toBeInTheDocument();
    expect(api.callsTo("POST /account/login/phone")[0].body).toEqual({ phone: "+573001234567" });
    expect(api.callsTo("POST /account/login/code")[0].body).toEqual({ code: "12345" });
    expect(api.callsTo("POST /account/login/password")[0].body).toEqual({ password: "secreta" });
  });

  it("explains a Telegram flood wait with a countdown and blocks retries", async () => {
    setup({
      "GET /account": status(),
      "POST /account/login/phone": () => {
        throw new FakeHttpError(429, "telegram_flood_wait", { retry_after_seconds: 240 });
      },
    });
    fireEvent.click(screen.getByRole("button", { name: "Get started" }));
    await screen.findByRole("img", { name: "QR code to link your Telegram account" });
    fireEvent.click(screen.getByRole("button", { name: "Use my phone number" }));
    fireEvent.change(screen.getByLabelText("Phone number"), { target: { value: "+57 300 123 4567" } });
    fireEvent.click(screen.getByRole("button", { name: "Send code" }));

    expect(await screen.findByText("Telegram asked to wait")).toBeInTheDocument();
    expect(screen.getByText(/wait 4 min; you can try again in [34]:\d\d/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Send code" })).toBeDisabled();
  });

  it("shows human errors for a wrong code", async () => {
    setup({
      "GET /account": status({ step: "code_required" }),
      "POST /account/login/code": () => {
        throw new FakeHttpError(400, "telegram_code_invalid");
      },
    });
    fireEvent.click(screen.getByRole("button", { name: "Get started" }));
    fireEvent.change(await screen.findByLabelText("Telegram code"), { target: { value: "99999" } });
    fireEvent.click(screen.getByRole("button", { name: "Continue" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("That code isn't right. Check it and try again.");
  });

  it("keeps Apex on this device only through the settings API", async () => {
    const { api, onLocalOnly } = setup({
      "GET /settings/values": { revision: 4, values: { storage_backend: { apply_mode: "restart_services", locked: false, source: "saved", value: "telegram" } } },
      "PATCH /settings/values": { restart_plan: { affected_keys: [], mode: "live", services: [] }, revision: 5, values: {} },
    });
    fireEvent.click(screen.getByRole("button", { name: "Use only on this computer" }));
    await waitFor(() => expect(onLocalOnly).toHaveBeenCalledOnce());
    expect(api.callsTo("PATCH /settings/values")[0].body).toEqual({ revision: 4, values: { storage_backend: "local" } });
    expect(window.localStorage.getItem("apex:local-mode")).toBe("1");
  });

  it("hands over to the join flow when the account already has a vault", async () => {
    const { api, onExistingVault, onJoin } = setup({ "GET /account": authorized, "GET /vault": vault({ state: "locked" }) });
    fireEvent.click(screen.getByRole("button", { name: "I already use Apex on another device" }));
    expect(onJoin).toHaveBeenCalledOnce();
    fireEvent.click(screen.getByRole("button", { name: "Get started" }));
    await waitFor(() => expect(onExistingVault).toHaveBeenCalledOnce());
    expect(api.callsTo("POST /vault")).toHaveLength(0);
  });

  it("offers to reconnect instead of the welcome when this device lost its Telegram session", async () => {
    const { api, onExistingVault } = setup({ "GET /account": authorized, "GET /vault": vault({ state: "locked" }) }, "session_closed");
    expect(screen.getByRole("heading", { name: "Your Telegram session ended on this computer" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Get started" })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Connect Telegram" }));
    await waitFor(() => expect(onExistingVault).toHaveBeenCalledOnce());
    expect(api.callsTo("POST /vault")).toHaveLength(0);
  });

  it("explains a removal when the removed device is also signed out", () => {
    setup({}, "device_removed");
    expect(screen.getByRole("heading", { name: "This computer was removed from your cloud" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Use only on this computer" })).toBeInTheDocument();
  });

  it("lets the person save the kit later", async () => {
    setup({ "GET /account": authorized, "GET /backup/suggestions": { items: [] } });
    fireEvent.click(screen.getByRole("button", { name: "Get started" }));
    fireEvent.click(await screen.findByRole("button", { name: "Not now" }));
    fireEvent.click(await screen.findByRole("button", { name: "Later" }));
    expect(await screen.findByRole("heading", { name: "All set" })).toBeInTheDocument();
  });
});
