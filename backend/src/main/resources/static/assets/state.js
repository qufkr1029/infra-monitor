export const state = {
  snapshots: [],
  selectedHost: "",
  lastError: "",
  loading: false,
  activeMetric: "cpu",
  history: [],
  historyKey: "",
  historyRequest: 0,
};

export function currentSnapshot() {
  return state.snapshots.find(snapshot => snapshot.metrics.host_id === state.selectedHost);
}
