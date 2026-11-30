import { fetchHistory, fetchLatest } from "./api.js";
import { state, currentSnapshot } from "./state.js";
import { renderHistory } from "./chart.js";
import { render, renderHistoryStatus, renderLoading, renderServers, updateFreshness } from "./view.js";

const POLL_INTERVAL = 10_000;
const $ = (id) => document.getElementById(id);

async function refreshHistory() {
  const request = ++state.historyRequest;
  const host = state.selectedHost;
  const minutes = $("history-range").value;
  const key = `${host}:${minutes}`;
  if (key !== state.historyKey) {
    state.history = [];
    state.historyKey = key;
  }
  renderHistory();
  if (!host) {
    renderHistoryStatus(undefined, "서버의 첫 수집을 기다리고 있습니다.");
    return;
  }
  renderHistoryStatus("이력 조회 중…");
  try {
    const result = await fetchHistory(host, minutes);
    if (request !== state.historyRequest) {
      return;
    }
    state.history = result;
    renderHistoryStatus(
      `수집 이력 ${result.length}개 · 10초마다 갱신 · 30초 초과 공백은 선을 연결하지 않음`,
      "선택한 구간에 수집 이력이 없습니다.",
    );
    renderHistory();
  } catch (error) {
    if (request !== state.historyRequest) {
      return;
    }
    renderHistoryStatus(
      "이력을 불러오지 못했습니다. 다음 갱신에서 다시 시도합니다.",
      "이력을 불러올 수 없습니다.",
    );
    renderHistory();
  }
}

async function refresh() {
  if (state.loading) {
    return;
  }
  state.loading = true;
  renderLoading();
  try {
    const result = await fetchLatest();
    state.snapshots = result;
    if (!currentSnapshot()) {
      state.selectedHost = state.snapshots[0]?.metrics.host_id || "";
    }
    renderServers();
    state.lastError = "";
    render();
    refreshHistory();
  } catch (error) {
    state.lastError = error.name === "AbortError" ? "백엔드 응답이 지연되고 있습니다."
      : error instanceof TypeError ? "백엔드에 연결할 수 없습니다." : error.message;
    render();
  } finally {
    state.loading = false;
    renderLoading();
  }
}

$("server").addEventListener("change", () => {
  state.selectedHost = $("server").value;
  render();
  refreshHistory();
});
document.querySelectorAll("[data-metric]").forEach(card => {
  card.tabIndex = 0;
  card.setAttribute("role", "button");
  card.setAttribute("aria-controls", "trend-chart");
  const select = () => {
    state.activeMetric = card.dataset.metric;
    renderHistory();
  };
  card.addEventListener("click", select);
  card.addEventListener("keydown", event => {
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      select();
    }
  });
});
$("history-range").addEventListener("change", refreshHistory);
renderHistory();
$("refresh").addEventListener("click", refresh);
setInterval(refresh, POLL_INTERVAL);
setInterval(() => {
  if (!state.loading) {
    updateFreshness();
  }
}, 1_000);
refresh();
