const dateFormat = new Intl.DateTimeFormat("ko-KR", {
  timeZone: "Asia/Seoul", year: "numeric", month: "2-digit", day: "2-digit",
  hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23",
});
export const axisTimeFormat = new Intl.DateTimeFormat("ko-KR", {
  timeZone: "Asia/Seoul", hour: "2-digit", minute: "2-digit", second: "2-digit", hourCycle: "h23",
});

export function timeLabel(value) {
  const date = new Date(value);
  return Number.isFinite(date.getTime()) ? dateFormat.format(date) : "—";
}

export function percent(value) {
  return typeof value === "number" && Number.isFinite(value) ? value.toFixed(1) : "—";
}

export function capacity(value) {
  return typeof value === "number" && Number.isFinite(value)
    ? `${(value / 1024 ** 3).toLocaleString("ko-KR", { maximumFractionDigits: 2 })} GiB` : "—";
}
