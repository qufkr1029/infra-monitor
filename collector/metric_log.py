"""Daily rotating sample logs and error reporting."""

import json
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path


KST = timezone(timedelta(hours=9), "KST")


class CollectorLog:
    """Append daily, numbered files without deleting old logs."""

    def __init__(self, directory: str, max_bytes: int) -> None:
        self.directory = Path(directory)
        self.directory.mkdir(parents=True, exist_ok=True)
        self.max_bytes = max_bytes
        self.date = None
        self.index = 1

    def write(self, line: str) -> None:
        date = datetime.now(KST).date().isoformat()
        if date != self.date:
            indices = [
                int(path.stem.rsplit("-", 1)[1])
                for path in self.directory.glob(f"{date}-*.log")
                if path.stem.rsplit("-", 1)[1].isdigit()
            ]
            self.date = date
            self.index = max(indices, default=1)
        data = (line + "\n").encode("utf-8")
        while True:
            path = self.directory / f"{date}-{self.index}.log"
            size = path.stat().st_size if path.exists() else 0
            if size and size + len(data) > self.max_bytes:
                self.index += 1
                continue
            # Open per record so manually deleting a file does not leave an open inode.
            with path.open("ab") as stream:
                stream.write(data)
            break


def report_error(log: CollectorLog | None, message: str) -> None:
    print(message, file=sys.stderr, flush=True)
    if log is not None:
        try:
            log.write(json.dumps({
                "collected_at": datetime.now(timezone.utc).isoformat(),
                "level": "ERROR",
                "message": message,
            }))
        except OSError as error:
            print(f"Unable to write collector log: {error}", file=sys.stderr, flush=True)
