"""Read Linux host resource usage without delivery or logging."""

import os
from pathlib import Path


def read_cpu(proc_path: Path) -> tuple[int, int]:
    with (proc_path / "stat").open(encoding="utf-8") as stream:
        fields = stream.readline().split()
    if not fields or fields[0] != "cpu" or len(fields) < 9:
        raise ValueError("Missing aggregate CPU counters in host /proc/stat")
    # guest and guest_nice are already included in user and nice.
    counters = [int(value) for value in fields[1:9]]
    return sum(counters), counters[3] + counters[4]


def cpu_percent(previous: tuple[int, int], current: tuple[int, int]) -> float:
    total = current[0] - previous[0]
    idle = current[1] - previous[1]
    if total <= 0:
        raise ValueError("Host CPU counters did not advance")
    return round(max(0.0, min(100.0, (total - idle) / total * 100)), 2)


def read_memory(proc_path: Path) -> dict[str, int | float]:
    values = {}
    for line in (proc_path / "meminfo").read_text(encoding="utf-8").splitlines():
        key, value = line.split(":", 1)
        if key in ("MemTotal", "MemAvailable"):
            values[key] = int(value.split()[0]) * 1024
    total = values["MemTotal"]
    available = values["MemAvailable"]
    return {
        "total_bytes": total,
        "available_bytes": available,
        "used_bytes": total - available,
        "used_percent": round((total - available) / total * 100, 2),
    }


def read_filesystem(root_path: Path) -> dict[str, str | int | float]:
    stats = os.statvfs(root_path)
    total = stats.f_blocks * stats.f_frsize
    used = (stats.f_blocks - stats.f_bfree) * stats.f_frsize
    available = stats.f_bavail * stats.f_frsize
    return {
        "mountpoint": "/",
        "total_bytes": total,
        "used_bytes": used,
        "available_bytes": available,
        # Like df, exclude reserved blocks from the usable-capacity denominator.
        "used_percent": round(used / (used + available) * 100, 2)
        if used + available else 0.0,
    }
