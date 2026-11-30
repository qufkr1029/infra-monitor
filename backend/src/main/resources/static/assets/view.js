import { state, currentSnapshot } from "./state.js";
import { percent, capacity, timeLabel } from "./format.js";

const STALE_AFTER = 30_000;
const $ = (id) => document.getElementById(id);

export function renderLoading() {
  $("refresh").disabled = state.loading;
  $("refresh").textContent = state.loading ? "조회 중" : "새로고침";
  $("metrics").setAttribute("aria-busy", String(state.loading));
}

export function renderServers() {
  const select = $("server");
  select.replaceChildren();
  for (const snapshot of state.snapshots) {
    const option = document.createElement("option");
    option.value = snapshot.metrics.host_id;
    option.textContent = snapshot.metrics.host_id;
    select.append(option);
  }
  if (!state.snapshots.length) {
    const option = document.createElement("option");
    option.value = "";
    option.textContent = "등록된 서버 없음";
    select.append(option);
  }
  select.disabled = state.snapshots.length === 0;
  select.value = state.selectedHost;
  $("server-count").textContent = `${state.snapshots.length}대`;
  $("checked-at").textContent = `마지막 조회 ${timeLabel(Date.now())}`;
}

export function renderHistoryStatus(message, emptyMessage) {
  if (message !== undefined) {
    $("history-state").textContent = message;
  }
  if (emptyMessage !== undefined) {
    $("chart-empty").textContent = emptyMessage;
  }
}

function setProgress(element, value) {
  const valid = typeof value === "number" && Number.isFinite(value);
  element.value = valid ? Math.max(0, Math.min(100, value)) : 0;
  element.setAttribute("aria-valuetext", valid ? `${percent(value)}%` : "데이터 없음");
}

function showNotice(message, kind = "") {
  if ($("notice").textContent !== message) {
    $("notice").textContent = message;
  }
  $("notice").dataset.kind = kind;
  $("notice").hidden = !message;
}

function setStatus(label, status = "") {
  if ($("connection").textContent !== label) {
    $("connection").textContent = label;
  }
  $("connection").dataset.state = status;
}

export function updateFreshness() {
  const snapshot = currentSnapshot();
  const collected = snapshot ? Date.parse(snapshot.metrics.collected_at) : NaN;
  const age = Number.isFinite(collected) ? Math.max(0, Date.now() - collected) : NaN;
  $("sample-age").textContent = Number.isFinite(age)
    ? `${Math.floor(age / 1000).toLocaleString("ko-KR")}초 전 수집` : "수집 대기";
  if (state.lastError) {
    setStatus("조회 실패", "error");
    showNotice(state.lastError + (snapshot ? " 마지막으로 조회한 값을 표시합니다." : ""), "error");
  } else if (!snapshot) {
    setStatus("수집 대기");
    showNotice("아직 수집된 데이터가 없습니다. 수집기가 데이터를 보내면 자동으로 표시됩니다.");
  } else if (!Number.isFinite(age) || age > STALE_AFTER) {
    setStatus("수집 지연", "stale");
    showNotice("30초 이상 새 지표가 수집되지 않았습니다. 마지막 수집값을 표시합니다.", "stale");
  } else {
    setStatus("정상 수집", "ok");
    showNotice("");
  }
}

function filesystemRow(filesystem) {
  const row = document.createElement("div");
  row.className = "filesystem-row";
  const path = document.createElement("span");
  path.className = "filesystem-path";
  path.textContent = filesystem.mountpoint;
  const detail = document.createElement("div");
  const space = document.createElement("div");
  space.className = "filesystem-space";
  space.textContent = `사용 ${capacity(filesystem.used_bytes)} / 전체 ${capacity(filesystem.total_bytes)} · 가용 ${capacity(filesystem.available_bytes)}`;
  const bar = document.createElement("progress");
  bar.max = 100;
  bar.setAttribute("aria-label", `${filesystem.mountpoint} 사용률`);
  setProgress(bar, filesystem.used_percent);
  detail.append(space, bar);
  const usage = document.createElement("span");
  usage.className = "filesystem-percent";
  usage.textContent = `${percent(filesystem.used_percent)}%`;
  row.append(path, detail, usage);
  return row;
}

export function render() {
  if (state.lastError && !state.snapshots.length && $("server").options.length) {
    $("server").options[0].textContent = "서버 조회 실패";
  }
  const snapshot = currentSnapshot();
  const metrics = snapshot?.metrics;
  const filesystem = metrics?.filesystems.find((item) => item.mountpoint === "/") || metrics?.filesystems[0];
  $("cpu-value").textContent = percent(metrics?.cpu.used_percent);
  $("memory-value").textContent = percent(metrics?.memory.used_percent);
  $("filesystem-value").textContent = percent(filesystem?.used_percent);
  setProgress($("cpu-bar"), metrics?.cpu.used_percent);
  setProgress($("memory-bar"), metrics?.memory.used_percent);
  setProgress($("filesystem-bar"), filesystem?.used_percent);
  $("memory-capacity").textContent = `사용 ${capacity(metrics?.memory.used_bytes)} / 전체 ${capacity(metrics?.memory.total_bytes)}`;
  $("filesystem-capacity").textContent = `사용 ${capacity(filesystem?.used_bytes)} / 전체 ${capacity(filesystem?.total_bytes)}`;
  $("filesystem-mount").textContent = filesystem?.mountpoint || "/";
  $("collected-at").textContent = snapshot ? timeLabel(metrics.collected_at) : "—";
  $("received-at").textContent = snapshot ? timeLabel(snapshot.received_at) : "—";
  const list = $("filesystem-list");
  list.replaceChildren();
  if (metrics?.filesystems.length) {
    metrics.filesystems.forEach((item) => list.append(filesystemRow(item)));
  } else {
    const empty = document.createElement("p");
    empty.className = "empty";
    empty.textContent = "수집된 파일시스템이 없습니다.";
    list.append(empty);
  }
  updateFreshness();
}
