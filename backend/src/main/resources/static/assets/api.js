const REQUEST_TIMEOUT_MS = 5_000;

function isNonBlankString(value) {
  return typeof value === "string" && value.trim().length > 0;
}

function isTimestamp(value) {
  return typeof value === "string" && /(?:Z|[+-]\d{2}:\d{2})$/i.test(value)
    && Number.isFinite(Date.parse(value));
}

function isPercent(value) {
  return Number.isFinite(value) && value >= 0 && value <= 100;
}

function isCapacity(metric) {
  return metric != null && Number.isInteger(metric.total_bytes) && metric.total_bytes > 0
    && Number.isInteger(metric.used_bytes) && metric.used_bytes >= 0
    && Number.isInteger(metric.available_bytes) && metric.available_bytes >= 0
    && isPercent(metric.used_percent);
}

function isMetricsResponse(response) {
  const metrics = response?.metrics;
  return metrics != null && isNonBlankString(metrics.host_id)
    && isTimestamp(metrics.collected_at) && isTimestamp(response.received_at)
    && isPercent(metrics.cpu?.used_percent) && isCapacity(metrics.memory)
    && Array.isArray(metrics.filesystems) && metrics.filesystems.length > 0
    && metrics.filesystems.every(filesystem => isCapacity(filesystem)
      && isNonBlankString(filesystem.mountpoint));
}

async function fetchSnapshots(url, failureMessage) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    const response = await fetch(url, { cache: "no-store", signal: controller.signal });
    if (!response.ok) {
      throw new Error(`${failureMessage} (HTTP ${response.status})`);
    }
    const result = await response.json();
    if (!Array.isArray(result) || !result.every(isMetricsResponse)) {
      throw new Error("지표 응답 형식을 확인할 수 없습니다.");
    }
    return result;
  } finally {
    clearTimeout(timeout);
  }
}

export function fetchLatest() {
  return fetchSnapshots("/api/metrics/latest", "지표 조회에 실패했습니다.");
}

export function fetchHistory(host, minutes) {
  return fetchSnapshots(`/api/metrics/history/${encodeURIComponent(host)}?minutes=${minutes}`, "이력 조회 실패");
}
