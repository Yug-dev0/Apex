import { act, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";

import type { TrashItem } from "../../api/trash";
import { clearToasts, ToastViewport } from "../../components/Toast";
import { TrashPage } from "../../features/trash/TrashPage";
import type { TrashApi } from "../../features/trash/useTrash";

const now = new Date("2026-10-31T12:00:00Z");

function item(overrides: Partial<TrashItem> = {}): TrashItem {
  return {
    deleted_at: "2026-10-20T10:00:00Z",
    id: "asset_1",
    name: "factura.pdf",
    purge_at: "2026-11-19T10:00:00Z",
    size_bytes: 2048,
    thumbnail_url: null,
    type: "asset",
    ...overrides,
  };
}

function createApi(items: TrashItem[], overrides: Partial<TrashApi> = {}): TrashApi {
  return {
    empty: vi.fn(async () => ({ purged: items.length })),
    list: vi.fn(async () => ({ items, next_cursor: null })),
    purge: vi.fn(async (ids: string[]) => ({ purged: ids.length })),
    restore: vi.fn(async (ids: string[]) => ({ restored: ids.length })),
    ...overrides,
  };
}

function renderTrash(api: TrashApi) {
  return render(
    <>
      <TrashPage api={api} now={now} />
      <ToastViewport />
    </>,
  );
}

describe("TrashPage", () => {
  afterEach(() => act(() => clearToasts()));

  it("lists deleted items with their deletion and purge dates", async () => {
    renderTrash(createApi([item(), item({ id: "folder_1", name: "Viajes", purge_at: "2026-11-01T10:00:00Z", type: "folder" })]));

    const list = await screen.findByRole("list", { name: "Items in the trash" });
    expect(within(list).getByText("factura.pdf")).toBeInTheDocument();
    expect(within(list).getAllByText(/Deleted on October 20/)).not.toHaveLength(0);
    expect(within(list).getAllByText("Deletes on November 19")).not.toHaveLength(0);
    expect(within(list).getAllByText("Deletes on November 1")[0]).toHaveClass("text-warning-ink");
    expect(screen.getByText("2 items · 4 KB")).toBeInTheDocument();
  });

  it("shows a calm empty state", async () => {
    renderTrash(createApi([]));

    expect(await screen.findByRole("heading", { name: "The trash is empty" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Empty trash" })).not.toBeInTheDocument();
  });

  it("restores one item from its row", async () => {
    const api = createApi([item(), item({ id: "asset_2", name: "playa.jpg" })]);
    renderTrash(api);

    fireEvent.click(await screen.findByRole("button", { name: "Restore factura.pdf" }));

    await waitFor(() => expect(api.restore).toHaveBeenCalledWith(["asset_1"]));
    expect(await screen.findByText("“factura.pdf” was restored")).toBeInTheDocument();
    expect(screen.queryByText("factura.pdf")).not.toBeInTheDocument();
  });

  it("restores several selected items at once", async () => {
    const api = createApi([item(), item({ id: "asset_2", name: "playa.jpg" }), item({ id: "asset_3", name: "nota.txt" })]);
    renderTrash(api);

    fireEvent.click(await screen.findByRole("checkbox", { name: "Select factura.pdf" }));
    fireEvent.click(screen.getByRole("checkbox", { name: "Select playa.jpg" }));
    const bar = screen.getByRole("region", { name: "Trash selection" });
    expect(bar).toHaveTextContent("2 selected");

    fireEvent.click(within(bar).getByRole("button", { name: "Restore" }));

    await waitFor(() => expect(api.restore).toHaveBeenCalledWith(["asset_1", "asset_2"]));
    expect(await screen.findByText("2 items were restored")).toBeInTheDocument();
    expect(screen.queryByRole("region", { name: "Trash selection" })).not.toBeInTheDocument();
  });

  it("explains the consequence before deleting forever", async () => {
    const api = createApi([item(), item({ id: "asset_2", name: "playa.jpg" })]);
    renderTrash(api);

    fireEvent.click(await screen.findByRole("checkbox", { name: "Select all" }));
    fireEvent.click(within(screen.getByRole("region", { name: "Trash selection" })).getByRole("button", { name: "Delete forever" }));

    const dialog = screen.getByRole("dialog", { name: "Delete forever" });
    expect(dialog).toHaveTextContent("2 items");
    expect(dialog).toHaveTextContent("from your Telegram and from all your devices. This can’t be undone.");

    fireEvent.click(within(dialog).getByRole("button", { name: "Delete forever" }));

    await waitFor(() => expect(api.purge).toHaveBeenCalledWith(["asset_1", "asset_2"]));
    expect(await screen.findByText("2 items were deleted forever")).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "The trash is empty" })).toBeInTheDocument();
  });

  it("deletes one item forever from its menu", async () => {
    const api = createApi([item()]);
    renderTrash(api);

    fireEvent.click(await screen.findByRole("button", { name: "Actions for factura.pdf" }));
    fireEvent.click(screen.getByRole("menuitem", { name: "Delete forever" }));
    fireEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Delete forever" }));

    await waitFor(() => expect(api.purge).toHaveBeenCalledWith(["asset_1"]));
    expect(await screen.findByText("“factura.pdf” was deleted forever")).toBeInTheDocument();
  });

  it("empties the trash after confirmation", async () => {
    const api = createApi([item(), item({ id: "asset_2", name: "playa.jpg" })]);
    renderTrash(api);

    fireEvent.click(await screen.findByRole("button", { name: "Empty trash" }));
    const dialog = screen.getByRole("dialog", { name: "Empty the trash" });
    expect(dialog).toHaveTextContent("This can’t be undone.");

    fireEvent.click(within(dialog).getByRole("button", { name: "Empty trash" }));

    await waitFor(() => expect(api.empty).toHaveBeenCalled());
    expect(await screen.findByText("The trash is now empty")).toBeInTheDocument();
  });

  it("loads more pages on demand", async () => {
    const list = vi
      .fn<TrashApi["list"]>()
      .mockResolvedValueOnce({ items: [item()], next_cursor: "page_2" })
      .mockResolvedValueOnce({ items: [item({ id: "asset_2", name: "playa.jpg" })], next_cursor: null });
    renderTrash(createApi([], { list }));

    fireEvent.click(await screen.findByRole("button", { name: "Show more" }));

    expect(await screen.findByText("playa.jpg")).toBeInTheDocument();
    expect(list).toHaveBeenLastCalledWith({ cursor: "page_2", limit: 100 });
    expect(screen.queryByRole("button", { name: "Show more" })).not.toBeInTheDocument();
  });

  it("offers a retry when the trash cannot load", async () => {
    const list = vi.fn<TrashApi["list"]>().mockRejectedValueOnce(new Error("down")).mockResolvedValue({ items: [], next_cursor: null });
    renderTrash(createApi([], { list }));

    fireEvent.click(await screen.findByRole("button", { name: "Retry" }));

    expect(await screen.findByRole("heading", { name: "The trash is empty" })).toBeInTheDocument();
  });
});
