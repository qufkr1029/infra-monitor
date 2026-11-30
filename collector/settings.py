"""Validated collector configuration."""

import math
import os
from dataclasses import dataclass
from pathlib import Path
from urllib.parse import urlsplit


@dataclass(frozen=True)
class CollectorSettings:
    interval: float
    proc_path: Path
    root_path: Path
    api_url: str

    @classmethod
    def from_environment(cls) -> "CollectorSettings":
        interval = float(os.environ.get("COLLECTION_INTERVAL_SECONDS", "10"))
        if not math.isfinite(interval) or interval <= 0:
            raise ValueError("COLLECTION_INTERVAL_SECONDS must be finite and positive")
        api_url = os.environ.get("METRICS_API_URL", "").strip()
        if api_url:
            parsed_url = urlsplit(api_url)
            if parsed_url.scheme not in ("http", "https") or not parsed_url.hostname:
                raise ValueError("METRICS_API_URL must be an absolute HTTP(S) URL")
        return cls(
            interval=interval,
            proc_path=Path(os.environ.get("HOST_PROC_PATH", "/host/proc")),
            root_path=Path(os.environ.get("HOST_ROOT_PATH", "/host/root")),
            api_url=api_url,
        )
