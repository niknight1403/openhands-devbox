import test from "node:test";
import assert from "node:assert/strict";
import { PACKS, evaluateAtlas, nextEnabled, summarizeRuns } from "./atlas-policy.mjs";

test("privileged or unknown packs fail closed, even with synthetic approval fields", () => {
  const proof = {canvasConfigured:true, runsLoaded:true, runCount:5, previewConfigured:true, approval:true};
  assert.deepEqual(nextEnabled(["external", "arbitrary-install", "lab", "lab"], proof), ["lab", "canvas", "run-insight", "preview"]);
  assert.equal(evaluateAtlas(proof).find(x => x.id === "external").status, "approval");
  assert.throws(() => PACKS.push({id:"external"}), TypeError);
});

test("permissions are not inferred from pending, stale or truthy string values", () => {
  assert.deepEqual(nextEnabled(["lab"], {runsLoaded:false, runCount:5, previewConfigured:"true"}), []);
  assert.deepEqual(nextEnabled([], {runsLoaded:true, runCount:1}), ["run-insight"]);
  assert.deepEqual(nextEnabled([], {runsLoaded:true, runCount:0}), []);
});

test("local comparison uses distinct runs and only valid completed timestamps", () => {
  const run = (id, conclusion, updated_at) => ({
    id, status:"completed", conclusion, run_started_at:"2026-01-01T10:00:00Z", updated_at
  });
  const result = summarizeRuns({workflow_runs: [
    run(1, "success", "2026-01-01T10:02:00Z"),
    run(2, "failure", "2026-01-01T10:04:00Z"),
    run(2, "success", "2026-01-01T10:06:00Z"),
    run(3, "cancelled", "2026-01-01T09:00:00Z"),
    {id: 4, status:"queued", conclusion:null}, {id:"5", status:"completed"}
  ]});
  assert.deepEqual(result, {count:4, completed:3, succeeded:1, failed:1, medianSeconds:180});
  assert.deepEqual(summarizeRuns({workflow_runs:[]}), {count:0, completed:0, succeeded:0, failed:0, medianSeconds:null});
  assert.throws(() => summarizeRuns({}), TypeError);
});
