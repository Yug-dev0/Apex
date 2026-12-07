from __future__ import annotations

from typing import Protocol

from apex.domain.assets import Asset
from apex.domain.indexing import EmbeddingRecord, OCRBlock
from apex.domain.search import SearchQuery, SearchResults


class SearchIndexPort(Protocol):
    async def index_asset(self, asset: Asset) -> None: ...

    async def index_ocr(self, block: OCRBlock) -> None: ...

    async def index_embedding(self, record: EmbeddingRecord) -> None: ...

    async def remove_asset(self, asset_id: str) -> None: ...

    async def search(self, query: SearchQuery) -> SearchResults: ...
