"""HTTP delivery of a single metrics sample."""

from urllib.request import ProxyHandler, Request, build_opener


# Internal traffic must not use an inherited proxy.
HTTP = build_opener(ProxyHandler({}))


def send_metrics(api_url: str, line: str) -> None:
    request = Request(
        api_url,
        data=line.encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    with HTTP.open(request, timeout=3) as response:
        if not 200 <= response.status < 300:
            raise OSError(f"Metrics API returned HTTP {response.status}")
