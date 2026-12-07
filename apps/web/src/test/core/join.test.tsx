import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import type { AccountStatus } from "../../api/account";
import type { Pairing } from "../../api/pairing";
import type { VaultStatus } from "../../api/vault";
import { JoinScreen } from "../../features/pairing/JoinScreen";
import { JoinRoute } from "../../routes/join";
import { FakeHttpError, fakeApi, qrMatrix, recoveryCode, sequence } from "./testkit";

const pairing = (overrides: Partial<Pairing> = {}): Pairing => ({
  code: null, error: null, expires_at: new Date(Date.now() + 600_000).toISOString(), id: "pair_1", link: null, peer: null, qr: null,
  role: "guest", sas: null, state: "waiting", telegram_qr: null, transport: "relay", vault: null, web_link: null, ...overrides,
});
const sas = ["🐙", "🌵", "🎈", "🚀"];
const authorized: AccountStatus = {
  account: { display_name: "Ana", phone_masked: null, premium: false, user_id: 7, username: "ana" },
  error: null, password_hint: null, qr: null, qr_expires_at: null, qr_url: null, step: "authorized",
};
const vault = (state: VaultStatus["state"]): VaultStatus => ({
  created_at: null, devices_count: 2, other_vaults: 0, reason: null, recovery_kit_saved: true, recovery_kit_stale: false, state, usage: { bytes: 0, files: 0 }, vault_id: "vlt_1",
});

afterEach(cleanup);

function renderJoin(routes: Record<string, unknown>, props: Partial<Parameters<typeof JoinScreen>[0]> = {}) {
  const api = fakeApi(routes);
  const onDone = vi.fn();
  render(<JoinScreen client={api.client} loginPollIntervalMs={10} onDone={onDone} pollIntervalMs={10} qrRefreshMs={60_000} {...props} />);
  return { api, onDone };
}

describe("joining from a new device", () => {
  it("joins with a code, shows the emojis while the host approves and downloads the library", async () => {
    const { api, onDone } = renderJoin({
      "GET /pairing/pair_1": sequence(pairing({ sas, state: "awaiting_approval" }), pairing({ sas, state: "awaiting_approval" }), pairing({ state: "completed" })),
      "GET /sync/status": sequence(
        { bootstrap: { done: 1240, total: 3000 }, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "bootstrapping", waiting_until: null },
        { bootstrap: { done: 1240, total: 3000 }, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "bootstrapping", waiting_until: null },
        { bootstrap: { done: 3000, total: 3000 }, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "idle", waiting_until: null },
      ),
      "POST /pairing/join": pairing(),
    });

    const field = screen.getByLabelText("Pairing code");
    const submit = screen.getByRole("button", { name: "Join" });
    fireEvent.change(field, { target: { value: "k7q2mxr9t4w" } });
    expect(field).toHaveValue("K7Q2-MXR9-T4W");
    expect(submit).toBeDisabled();
    fireEvent.change(field, { target: { value: "apex://join?v=1&c=K7Q2-MXR9-T4WA" } });
    expect(field).toHaveValue("K7Q2-MXR9-T4WA");
    fireEvent.click(submit);

    expect(await screen.findByRole("heading", { name: "Confirm on your other device" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Verification emojis: 🐙 🌵 🎈 🚀" })).toBeInTheDocument();
    expect(api.callsTo("POST /pairing/join")[0].body).toEqual({ code: "K7Q2-MXR9-T4WA" });

    expect(await screen.findByRole("heading", { name: "Downloading your library…" })).toBeInTheDocument();
    expect(await screen.findByText("1,240 of 3,000")).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Your library is ready" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Open my library" }));
    expect(onDone).toHaveBeenCalledOnce();
  });

  it("explains a wrong code right on the field", async () => {
    renderJoin({
      "POST /pairing/join": () => {
        throw new FakeHttpError(400, "pairing_code_invalid");
      },
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("The code doesn't match.");
    expect(screen.getByLabelText("Pairing code")).toHaveAttribute("aria-invalid", "true");
  });

  it("shows a failed key confirmation with a next step", async () => {
    renderJoin({
      "GET /pairing/pair_1": pairing({ error: { code: "pairing_confirm_failed", message: "" }, state: "failed" }),
      "POST /pairing/join": pairing(),
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    expect(await screen.findByRole("heading", { name: "Couldn't connect" })).toBeInTheDocument();
    expect(screen.getByText(/The code doesn't match/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByLabelText("Pairing code")).toBeInTheDocument();
  });

  it("shows its own Telegram QR when the host could not sign it in", async () => {
    renderJoin({
      "GET /pairing/pair_1": pairing({ sas, state: "needs_telegram_login", telegram_qr: qrMatrix }),
      "POST /pairing/join": pairing({ state: "connected" }),
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    expect(await screen.findByRole("heading", { name: "Sign in to Telegram" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "QR code to link your Telegram account" })).toBeInTheDocument();
  });

  it("offers the Telegram fallback when the relay is unavailable, then asks other devices for access", async () => {
    const { api } = renderJoin({
      "GET /account": authorized,
      "GET /pairing/pair_2": pairing({ id: "pair_2", transport: "telegram" }),
      "GET /vault": vault("locked"),
      "POST /pairing/join": () => {
        throw new FakeHttpError(503, "relay_unavailable");
      },
      "POST /pairing/request": pairing({ id: "pair_2", transport: "telegram" }),
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    expect(await screen.findByText(/We couldn't use the pairing service/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Sign in to Telegram" }));

    expect(await screen.findByRole("heading", { name: "Your cloud already exists in this account" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: /Ask my other devices for access/ }));
    expect(await screen.findByRole("heading", { name: "Waiting for your other devices" })).toBeInTheDocument();
    expect(api.callsTo("POST /pairing/request")).toHaveLength(1);
  });

  it("asks this device to confirm the emojis before it accepts access through Telegram", async () => {
    const vaultInfo = { created_at: "2025-03-12T09:30:00Z", devices_count: 3 };
    const fallback = (overrides: Partial<Pairing> = {}) => pairing({ id: "pair_3", transport: "telegram", vault: vaultInfo, ...overrides });
    const { api, onDone } = renderJoin(
      {
        "GET /account": authorized,
        "GET /pairing/pair_3": sequence(fallback({ sas, state: "awaiting_approval" })),
        "GET /sync/status": { bootstrap: null, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "idle", waiting_until: null },
        "GET /vault": vault("locked"),
        "POST /pairing/pair_3/confirm": fallback({ sas, state: "approving" }),
        "POST /pairing/request": fallback(),
      },
      { initialStep: "choose" },
    );
    fireEvent.click(await screen.findByRole("button", { name: /Ask my other devices for access/ }));

    expect(await screen.findByRole("heading", { name: "Do you see the same emojis on your other device?" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "Verification emojis: 🐙 🌵 🎈 🚀" })).toBeInTheDocument();
    const summary = screen.getByRole("group", { name: "Cloud this computer will join" });
    expect(summary).toHaveTextContent("Created on March 12, 2025");
    expect(summary).toHaveTextContent("3 devices");
    expect(api.callsTo("POST /pairing/pair_3/confirm")).toHaveLength(0);

    api.on("GET /pairing/pair_3", sequence(fallback({ sas, state: "approving" }), fallback({ sas, state: "approving" }), fallback({ state: "completed" })));
    fireEvent.click(screen.getByRole("button", { name: "They match" }));
    await waitFor(() => expect(api.callsTo("POST /pairing/pair_3/confirm")).toHaveLength(1));
    expect(await screen.findByText("Waiting for access…")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "They match" })).not.toBeInTheDocument();

    expect(await screen.findByRole("heading", { name: "Your library is ready" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Open my library" }));
    expect(onDone).toHaveBeenCalledOnce();
  });

  it("stops without accepting anything when the emojis do not match", async () => {
    const fallback = (overrides: Partial<Pairing> = {}) => pairing({ id: "pair_4", sas, state: "awaiting_approval", transport: "telegram", ...overrides });
    const { api } = renderJoin(
      {
        "DELETE /pairing/pair_4": fallback({ sas: null, state: "cancelled" }),
        "GET /account": authorized,
        "GET /pairing/pair_4": fallback(),
        "GET /vault": vault("locked"),
        "POST /pairing/request": fallback(),
      },
      { initialStep: "choose" },
    );
    fireEvent.click(await screen.findByRole("button", { name: /Ask my other devices for access/ }));
    expect(screen.queryByRole("group", { name: "Cloud this computer will join" })).not.toBeInTheDocument();
    fireEvent.click(await screen.findByRole("button", { name: "They don't match" }));

    expect(await screen.findByRole("heading", { name: "This computer wasn't added" })).toBeInTheDocument();
    await waitFor(() => expect(api.callsTo("DELETE /pairing/pair_4")).toHaveLength(1));
    expect(api.callsTo("POST /pairing/pair_4/confirm")).toHaveLength(0);
    fireEvent.click(screen.getByRole("button", { name: "Try again" }));
    expect(await screen.findByRole("heading", { name: "Your cloud already exists in this account" })).toBeInTheDocument();
  });

  it("explains why it cannot ask for access when the account has several clouds", async () => {
    renderJoin(
      {
        "POST /pairing/request": () => {
          throw new FakeHttpError(409, "pairing_vault_ambiguous");
        },
      },
      { initialStep: "choose" },
    );
    fireEvent.click(await screen.findByRole("button", { name: /Ask my other devices for access/ }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Your Telegram account has several Apex clouds");
  });

  it("does not ask relay guests to confirm: the code already authenticates the other device", async () => {
    renderJoin({
      "GET /pairing/pair_1": pairing({ sas, state: "awaiting_approval" }),
      "POST /pairing/join": pairing(),
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    expect(await screen.findByRole("heading", { name: "Confirm on your other device" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "They match" })).not.toBeInTheDocument();
  });

  it("unlocks with the recovery kit when there is no other device", async () => {
    const { api } = renderJoin({
      "GET /account": authorized,
      "GET /sync/status": { bootstrap: null, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "idle", waiting_until: null },
      "GET /vault": vault("locked"),
      "POST /vault/unlock": sequence(new FakeHttpError(400, "recovery_code_invalid"), vault("bootstrapping")),
    });
    fireEvent.click(screen.getByRole("button", { name: "I don't have the other device" }));
    fireEvent.click(await screen.findByRole("button", { name: /Use my recovery kit/ }));

    const field = screen.getByLabelText("Recovery code");
    fireEvent.change(field, { target: { value: recoveryCode.toLowerCase().replaceAll("-", "") } });
    expect(field).toHaveValue(recoveryCode);
    fireEvent.click(screen.getByRole("button", { name: "Unlock" }));
    expect(await screen.findByText("That code doesn't open this cloud. Check it and try again.")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Unlock" }));
    expect(await screen.findByRole("heading", { name: "Your library is ready" })).toBeInTheDocument();
    expect(api.callsTo("POST /vault/unlock")[1].body).toEqual({ recovery_code: recoveryCode });
  });

  it("offers to create a cloud when the account has none", async () => {
    const onCreateVault = vi.fn();
    renderJoin({ "GET /account": authorized, "GET /vault": vault("no_vault") }, { onCreateVault });
    fireEvent.click(screen.getByRole("button", { name: "I don't have the other device" }));
    fireEvent.click(await screen.findByRole("button", { name: "Create my cloud" }));
    expect(onCreateVault).toHaveBeenCalledOnce();
  });

  it("explains a removal and offers to join again or to use the recovery kit", () => {
    const onLocalOnly = vi.fn();
    renderJoin({}, { initialStep: "removed", onLocalOnly });
    expect(screen.getByRole("heading", { name: "This computer was removed from your cloud" })).toBeInTheDocument();
    expect(screen.getByText(/nothing was deleted/)).toBeInTheDocument();
    expect(screen.getByText(/Apex will add it as a new device/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Join this computer again" }));
    expect(screen.getByRole("heading", { name: "Connect this computer to your cloud" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByRole("heading", { name: "This computer was removed from your cloud" })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Use my recovery kit" }));
    expect(screen.getByRole("heading", { name: "Enter your recovery code" })).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Back" }));
    expect(screen.getByRole("heading", { name: "This computer was removed from your cloud" })).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Use only on this computer" }));
    expect(onLocalOnly).toHaveBeenCalledOnce();
  });

  it("unlocks a removed device with the recovery kit", async () => {
    const { api } = renderJoin(
      {
        "GET /sync/status": { bootstrap: null, error: null, last_pull_at: null, last_push_at: null, pending_ops: 0, state: "idle", waiting_until: null },
        "POST /vault/unlock": vault("bootstrapping"),
      },
      { initialStep: "removed" },
    );
    fireEvent.click(screen.getByRole("button", { name: "Use my recovery kit" }));
    fireEvent.change(screen.getByLabelText("Recovery code"), { target: { value: recoveryCode } });
    fireEvent.click(screen.getByRole("button", { name: "Unlock" }));
    expect(await screen.findByRole("heading", { name: "Your library is ready" })).toBeInTheDocument();
    expect(api.callsTo("POST /vault/unlock")[0].body).toEqual({ recovery_code: recoveryCode });
  });

  it("calmly explains when this device is already part of the cloud", () => {
    renderJoin({}, { alreadyMember: true });
    expect(screen.getByRole("heading", { name: "This computer is already in your cloud" })).toBeInTheDocument();
  });

  it("cancels an ongoing pairing when the person goes back", async () => {
    const { api } = renderJoin({
      "DELETE /pairing/pair_1": pairing({ state: "cancelled" }),
      "GET /pairing/pair_1": pairing(),
      "POST /pairing/join": pairing(),
    });
    fireEvent.change(screen.getByLabelText("Pairing code"), { target: { value: "K7Q2-MXR9-T4WA" } });
    fireEvent.click(screen.getByRole("button", { name: "Join" }));
    fireEvent.click(await screen.findByRole("button", { name: "Cancel" }));
    await waitFor(() => expect(api.callsTo("DELETE /pairing/pair_1")).toHaveLength(1));
    expect(await screen.findByLabelText("Pairing code")).toBeInTheDocument();
  });
});

describe("join route", () => {
  it("prefills the code from /join?c=… and #v=1&c=… links", () => {
    const onDone = vi.fn();
    const { unmount } = render(<JoinRoute hash="" onDone={onDone} search="?c=k7q2mxr9t4wa" />);
    expect(screen.getByLabelText("Pairing code")).toHaveValue("K7Q2-MXR9-T4WA");
    unmount();
    render(<JoinRoute hash="#v=1&c=AB12-CD34-EF56" onDone={onDone} search="" />);
    expect(screen.getByLabelText("Pairing code")).toHaveValue("AB12-CD34-EF56");
  });
});
