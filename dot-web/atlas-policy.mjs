// Reviewed, immutable built-ins. An API payload cannot create a new pack.
const requirement = (id, label) => Object.freeze({id, label});
const canvas = requirement("canvas", "Gültige Canvas-Portadresse");
const runs = requirement("runs", "GitHub-Läufe geladen");
const preview = requirement("preview", "Gültige HTTPS-Vorschau");
const comparison = requirement("comparison", "Mindestens zwei GitHub-Läufe");
const approval = requirement("approval", "Freigabe für den konkreten Anbieter und seine Rechte");
const pack = (id, title, description, needs, external = false) => Object.freeze({
  id, title, description, requirements: Object.freeze(needs.map(x => x.label)),
  needs: Object.freeze(needs), external,
});

export const PACKS = Object.freeze([
  pack("canvas", "Computer-Pack", "Öffnet den konfigurierten Agent Canvas im eigenen Codespace.", [canvas]),
  pack("run-insight", "Laufanalyse-Pack", "Zeigt echte GitHub-Statusmeldungen und Links zum Lauf.", [runs]),
  pack("preview", "Live-Ansicht-Pack", "Öffnet die geprüfte Adresse der Projektvorschau.", [preview]),
  pack("lab", "Variantenlabor (klassisch)", "Vergleicht Status und Laufzeiten vorhandener GitHub-Läufe. Keine Quantenhardware.", [runs, comparison]),
  pack("external", "Externe Werkzeuge und Plugins", "Externen Code, Zugänge oder neue Rechte niemals automatisch aktivieren.", [approval], true),
]);

export function evaluateAtlas(evidence = {}) {
  const count = Number.isSafeInteger(evidence?.runCount) && evidence.runCount > 0 ? evidence.runCount : 0;
  const known = {
    canvas: evidence?.canvasConfigured === true,
    runs: evidence?.runsLoaded === true && count > 0,
    preview: evidence?.previewConfigured === true,
    comparison: evidence?.runsLoaded === true && count >= 2,
    approval: false,
  };
  return PACKS.map(p => {
    const missing = p.needs.filter(r => !known[r.id]).map(r => r.label);
    return {
      id: p.id, title: p.title, description: p.description, requirements: [...p.requirements], missing,
      status: p.external ? "approval" : (missing.length ? "missing" : "ready"),
    };
  });
}

// Preserve usable selections in display order, add safe newly-ready packs, drop
// those whose evidence disappeared. Persist the opt-in separately from evidence.
export function nextEnabled(currentIds, evidence) {
  const ready = evaluateAtlas(evidence).filter(p => p.status === "ready").map(p => p.id);
  const allow = new Set(ready);
  const prior = Array.isArray(currentIds) ? currentIds.filter(id => allow.has(id)) : [];
  return [...new Set([...prior, ...ready])];
}

const timePattern = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,3})?Z$/;
function timestamp(value) {
  return typeof value === "string" && timePattern.test(value) ? Date.parse(value) : NaN;
}

export function summarizeRuns(data) {
  if (!Array.isArray(data?.workflow_runs)) throw new TypeError("GitHub-Läufe fehlen");
  const rows = new Map();
  for (const r of data.workflow_runs.slice(0, 8)) {
    if (Number.isSafeInteger(r?.id) && r.id > 0 && !rows.has(r.id)) rows.set(r.id, r);
  }
  let completed = 0, succeeded = 0, failed = 0;
  const elapsed = [];
  for (const r of rows.values()) {
    if (r.status !== "completed") continue;
    completed++;
    if (r.conclusion === "success") succeeded++;
    if (["failure", "timed_out", "startup_failure"].includes(r.conclusion)) failed++;
    // updated_at is not always synchronized with job end, so return age from
    // run_started_at to last update; caller labels it as an approximate duration.
    const start = timestamp(r.run_started_at);
    const end = timestamp(r.updated_at);
    const seconds = (end - start) / 1000;
    if (Number.isFinite(seconds) && seconds >= 0) elapsed.push(seconds);
  }
  elapsed.sort((a, b) => a - b);
  const i = Math.floor(elapsed.length / 2);
  const medianSeconds = elapsed.length ? (elapsed[i] + elapsed[Math.floor((elapsed.length - 1) / 2)]) / 2 : null;
  return {count: rows.size, completed, succeeded, failed, medianSeconds};
}
