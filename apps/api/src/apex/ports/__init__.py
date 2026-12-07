"""Outbound port contracts."""

from apex.ports.blob_store import BlobStorePort
from apex.ports.jobs import JobQueuePort
from apex.ports.manifest import ManifestJournalPort
from apex.ports.media import ThumbnailPort
from apex.ports.providers import EmbeddingProviderPort, OCRProviderPort
from apex.ports.repositories import AlbumRepositoryPort, AssetRepositoryPort, ClockPort, FolderRepositoryPort
from apex.ports.search import SearchIndexPort
from apex.ports.security import EncryptionPort
from apex.ports.settings import SettingsRepositoryPort

__all__ = [
    "AlbumRepositoryPort",
    "AssetRepositoryPort",
    "BlobStorePort",
    "ClockPort",
    "EmbeddingProviderPort",
    "EncryptionPort",
    "FolderRepositoryPort",
    "JobQueuePort",
    "ManifestJournalPort",
    "OCRProviderPort",
    "SearchIndexPort",
    "SettingsRepositoryPort",
    "ThumbnailPort",
]
