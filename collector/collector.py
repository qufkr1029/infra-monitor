"""Collector entry point and sampling lifecycle."""

import json
import os
import signal
import sys
import threading
import time
from datetime import datetime, timezone
from urllib.error import URLError

from measurements import cpu_percent, read_cpu, read_filesystem, read_memory
from metric_log import CollectorLog, report_error
from settings import CollectorSettings
from transport import send_metrics


def initialize_host(settings: CollectorSettings) -> tuple[str, tuple[int, int]]:
    host_id = (settings.root_path / "etc/hostname").read_text(encoding="utf-8").strip()
    previous = read_cpu(settings.proc_path)
    if not hasattr(os, "statvfs"):
        raise RuntimeError("Linux is required; run Docker Compose on the target Linux host")
    read_memory(settings.proc_path)
    read_filesystem(settings.root_path)
    return host_id, previous


def collect_sample(host_id: str, settings: CollectorSettings, usage: float) -> dict[str, object]:
    return {
        "host_id": host_id,
        "collected_at": datetime.now(timezone.utc).isoformat(),
        "cpu": {"used_percent": usage},
        "memory": read_memory(settings.proc_path),
        "filesystems": [read_filesystem(settings.root_path)],
    }


def publish_sample(sample: dict[str, object], log: CollectorLog, api_url: str) -> None:
    line = json.dumps(sample)
    print(line, flush=True)
    try:
        log.write(line)
    except OSError as error:
        report_error(log, f"Log write failed: {error}")
    if api_url:
        try:
            send_metrics(api_url, line)
        except (OSError, URLError) as error:
            report_error(log, f"Metrics delivery failed (next interval sends a new sample): {error}")


def main() -> int:
    log = None
    stop = threading.Event()
    for signum in (signal.SIGINT, signal.SIGTERM):
        signal.signal(signum, lambda *_: stop.set())

    try:
        settings = CollectorSettings.from_environment()
        log = CollectorLog(settings.log_directory, settings.max_bytes)
        host_id, previous = initialize_host(settings)
    except (OSError, ValueError, KeyError, RuntimeError) as error:
        report_error(log, f"Collector startup failed: {error}")
        return 1

    next_collection = time.monotonic() + settings.interval
    while not stop.wait(max(0, next_collection - time.monotonic())):
        next_collection = time.monotonic() + settings.interval
        try:
            current = read_cpu(settings.proc_path)
            usage = cpu_percent(previous, current)
            previous = current
            sample = collect_sample(host_id, settings, usage)
            publish_sample(sample, log, settings.api_url)
        except (OSError, ValueError, KeyError) as error:
            report_error(log, f"Collection failed: {error}")
            # Reset the baseline so the next success measures a fresh interval.
            try:
                previous = read_cpu(settings.proc_path)
            except (OSError, ValueError):
                pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
