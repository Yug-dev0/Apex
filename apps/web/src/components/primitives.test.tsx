import { fireEvent, render, screen } from "@testing-library/react";
import { RefreshCw } from "lucide-react";
import { describe, expect, it, vi } from "vitest";

import { Button } from "./Button";
import { Checkbox } from "./Checkbox";
import { IconButton } from "./IconButton";
import { Input } from "./Input";
import { SegmentedControl } from "./SegmentedControl";
import { Select } from "./Select";
import { EmptyState, LoadingState } from "./States";
import { Thumbnail } from "./Thumbnail";
import { VirtualGrid } from "./VirtualGrid";
import { VirtualList } from "./VirtualList";

describe("UI primitives", () => {
  it("renders form and action primitives with accessible names", () => {
    render(
      <div>
        <Button>Save</Button>
        <IconButton icon={<RefreshCw />} label="Sync" />
        <Input label="Name" />
        <Select label="Type" options={[{ label: "Image", value: "image" }]} />
        <Checkbox label="Favorite" />
      </div>,
    );

    expect(screen.getByRole("button", { name: "Save" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Sync" })).toBeInTheDocument();
    expect(screen.getByLabelText("Name")).toBeInTheDocument();
    expect(screen.getByRole("combobox", { name: "Type" })).toBeInTheDocument();
    expect(screen.getByRole("checkbox", { name: "Favorite" })).toBeInTheDocument();
  });

  it("renders state and media primitives", () => {
    render(
      <div>
        <EmptyState body="No items" title="Empty" />
        <LoadingState />
        <Thumbnail alt="File" />
      </div>,
    );

    expect(screen.getByRole("heading", { name: "Empty" })).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Loading");
    expect(screen.getByText("File")).toBeInTheDocument();
  });

  it("changes segmented control selection through callbacks", () => {
    const onChange = vi.fn();

    render(
      <SegmentedControl
        ariaLabel="View"
        onChange={onChange}
        options={[
          { label: "List", value: "list" },
          { label: "Grid", value: "grid" },
        ]}
        value="list"
      />,
    );

    fireEvent.click(screen.getByRole("radio", { name: "Grid" }));

    expect(onChange).toHaveBeenCalledWith("grid");
  });

  it("renders windowed list and grid items", () => {
    const items = Array.from({ length: 20 }, (_, index) => `item-${index}`);

    render(
      <div>
        <VirtualList
          estimateSize={32}
          getKey={(item) => item}
          height={96}
          items={items}
          renderItem={(item) => <span>{item}</span>}
        />
        <VirtualGrid
          getKey={(item) => item}
          height={120}
          items={items}
          renderItem={(item) => <span>{item}</span>}
          rowHeight={64}
        />
      </div>,
    );

    expect(screen.getByRole("list")).toBeInTheDocument();
    expect(screen.getByRole("grid")).toBeInTheDocument();
    expect(screen.getAllByText("item-0")).toHaveLength(2);
  });
});
