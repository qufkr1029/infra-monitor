import { state, currentSnapshot } from "./state.js";
import { percent, timeLabel, axisTimeFormat } from "./format.js";

const CHART_WIDTH = 1000;
const CHART_HEIGHT = 260;
const AXIS_INTERVALS = 4;
const HISTORY_GAP_MS = 30_000;
const MINUTE_MS = 60_000;
const METRIC_NAMES = { cpu: "CPU", memory: "메모리", filesystem: "파일시스템" };
const $ = (id) => document.getElementById(id);

function historyValue(sample) {
  const metric = sample.metrics;
  if (state.activeMetric === "filesystem") {
    return (metric.filesystems.find(item => item.mountpoint === "/") || metric.filesystems[0])?.used_percent;
  }
  return metric[state.activeMetric]?.used_percent;
}

function historyPoints(start, end) {
  return state.history
    .map(sample => ({ time: Date.parse(sample.metrics.collected_at), value: historyValue(sample) }))
    .filter(point => point.time >= start && point.time <= end && Number.isFinite(point.value));
}

function splitAtGaps(points) {
  const groups = [];
  for (const point of points) {
    if (!groups.length || point.time - groups.at(-1).at(-1).time > HISTORY_GAP_MS) {
      groups.push([]);
    }
    groups.at(-1).push(point);
  }
  return groups;
}

function appendSvg(svg, tag, attributes) {
  const element = document.createElementNS("http://www.w3.org/2000/svg", tag);
  for (const [key, value] of Object.entries(attributes)) {
    element.setAttribute(key, value);
  }
  svg.append(element);
}

function renderMetricSelection(name) {
  $("trend-title").textContent = `${name} 사용률`;
  document.querySelectorAll("[data-metric]").forEach(card => {
    const selected = card.dataset.metric === state.activeMetric;
    card.classList.toggle("selected", selected);
    card.setAttribute("aria-pressed", String(selected));
  });
}

function renderGrid(svg) {
  for (let i = 0; i <= AXIS_INTERVALS; i++) {
    const x = i * CHART_WIDTH / AXIS_INTERVALS;
    appendSvg(svg, "line", { x1: x, x2: x, y1: 0, y2: CHART_HEIGHT, class: "chart-grid" });
  }
  for (let i = 0; i <= AXIS_INTERVALS; i++) {
    const y = i * CHART_HEIGHT / AXIS_INTERVALS;
    appendSvg(svg, "line", { x1: 0, x2: CHART_WIDTH, y1: y, y2: y, class: "chart-grid" });
  }
}

function renderSeries(svg, points, start, end) {
  // Missing collections remain gaps instead of suggesting continuous measurements.
  for (const group of splitAtGaps(points)) {
    const coordinates = group.map(point => [
      CHART_WIDTH * (point.time - start) / (end - start),
      CHART_HEIGHT * (1 - Math.max(0, Math.min(100, point.value)) / 100),
    ]);
    const line = coordinates.map(([x, y], index) => `${index ? "L" : "M"}${x},${y}`).join(" ");
    const area = `${line} L${coordinates.at(-1)[0]},${CHART_HEIGHT} L${coordinates[0][0]},${CHART_HEIGHT} Z`;
    appendSvg(svg, "path", { d: area, class: "chart-area" });
    appendSvg(svg, "path", { d: line, class: "chart-line" });
    if (coordinates.length === 1) {
      appendSvg(svg, "circle", { cx: coordinates[0][0], cy: coordinates[0][1], r: 3, class: "chart-point" });
    }
  }
}

function renderTimeAxis(start, end) {
  const axis = $("chart-x-axis");
  axis.replaceChildren();
  for (let i = 0; i <= AXIS_INTERVALS; i++) {
    const tick = document.createElement("span");
    const time = start + (end - start) * i / AXIS_INTERVALS;
    tick.textContent = axisTimeFormat.format(time);
    tick.title = timeLabel(time);
    axis.append(tick);
  }
}

function renderSummary(points) {
  const snapshot = currentSnapshot();
  const average = points.reduce((sum, point) => sum + point.value, 0) / points.length;
  const maximum = points.reduce((max, point) => Math.max(max, point.value), -Infinity);
  $("trend-current").textContent = `${percent(snapshot ? historyValue(snapshot) : undefined)}%`;
  $("trend-average").textContent = points.length ? `${percent(average)}%` : "—";
  $("trend-max").textContent = points.length ? `${percent(maximum)}%` : "—";
}

export function renderHistory() {
  const name = METRIC_NAMES[state.activeMetric];
  const end = Date.now();
  const start = end - Number($("history-range").value) * MINUTE_MS;
  const points = historyPoints(start, end);
  const svg = $("trend-chart");
  renderMetricSelection(name);
  svg.replaceChildren();
  svg.setAttribute("aria-label", `${name} 사용률 추이, ${points.length}개 측정값`);
  svg.dataset.metric = state.activeMetric;
  renderGrid(svg);
  renderSeries(svg, points, start, end);
  $("chart-empty").hidden = points.length > 0;
  renderTimeAxis(start, end);
  renderSummary(points);
}
