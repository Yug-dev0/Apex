"""SQLite adapters of the sync engine (change capture, outbox, apply, snapshots)."""

from __future__ import annotations

from dataclasses import dataclass

from sqlalchemy.orm import Session, sessionmaker

from apex.adapters.sync.apply import SQLiteSyncApplier
from apex.adapters.sync.capture import SYNC_APPLY, ChangeCapture, configure_change_capture, install_change_capture
from apex.adapters.sync.index_data import ActiveSpaceResolver, AssetIndexData
from apex.adapters.sync.records import Now, NowMs, system_now, system_now_ms
from apex.adapters.sync.snapshot_source import SQLiteFullStatePublisher, SQLiteSnapshotSource
from apex.adapters.sync.store import SQLiteHlcSource, SQLiteHoldState, SQLiteSyncOutbox, SQLiteSyncStateStore
from apex.ports.repositories import ClockPort


@dataclass(frozen=True, slots=True)
class SQLiteSyncAdapters:
    """Every SQLite-side sync adapter over one session factory."""

    state: SQLiteSyncStateStore
    outbox: SQLiteSyncOutbox
    hlc: SQLiteHlcSource
    holds: SQLiteHoldState
    applier: SQLiteSyncApplier
    snapshots: SQLiteSnapshotSource
    publisher: SQLiteFullStatePublisher
    index: AssetIndexData

    @classmethod
    def create(
        cls,
        session_factory: sessionmaker[Session],
        clock: ClockPort,
        *,
        vector_dimensions: int | None = None,
        legacy_provider: str | None = None,
        active_space: ActiveSpaceResolver | None = None,
        now_ms: NowMs = system_now_ms,
        now: Now = system_now,
    ) -> SQLiteSyncAdapters:
        """`legacy_provider`/`active_space` name this device's active embedding space when no managed space is
        active in `embedding_spaces` (see `AssetIndexData`): peer vectors in that space are indexed."""
        index = AssetIndexData(
            session_factory,
            clock,
            vector_dimensions=vector_dimensions,
            legacy_provider=legacy_provider,
            active_space=active_space,
        )
        return cls(
            state=SQLiteSyncStateStore(session_factory, now=now),
            outbox=SQLiteSyncOutbox(session_factory, now_ms=now_ms, now=now),
            hlc=SQLiteHlcSource(session_factory, now_ms=now_ms, now=now),
            holds=SQLiteHoldState(session_factory),
            applier=SQLiteSyncApplier(session_factory, index=index, now_ms=now_ms, now=now),
            snapshots=SQLiteSnapshotSource(session_factory, index=index),
            publisher=SQLiteFullStatePublisher(session_factory, index=index, now_ms=now_ms, now=now),
            index=index,
        )


__all__ = [
    "SYNC_APPLY",
    "ActiveSpaceResolver",
    "AssetIndexData",
    "ChangeCapture",
    "SQLiteFullStatePublisher",
    "SQLiteHlcSource",
    "SQLiteHoldState",
    "SQLiteSnapshotSource",
    "SQLiteSyncAdapters",
    "SQLiteSyncApplier",
    "SQLiteSyncOutbox",
    "SQLiteSyncStateStore",
    "configure_change_capture",
    "install_change_capture",
]
