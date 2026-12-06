import test from "node:test";
import assert from "node:assert/strict";
import { canvasLink, previewLink, repository, runItems } from "./workspace.mjs";

test("Canvas only permits a canonical HTTPS Codespaces port origin", () => {
  assert.equal(canvasLink(" https://Lime-Devbox-8000.app.github.dev "), "https://lime-devbox-8000.app.github.dev/");
  for (const v of ["http://dev-8000.app.github.dev", "https://dev-8080.app.github.dev",
    "https://dev-8000.app.github.dev:443", "https://dev-8000.app.github.dev/?x=1",
    "https://dev-8000.app.github.dev/#a", "https://dev-8000.app.github.dev/work",
    "https://dev-8000.app.github.dev.evil.test", "https://user@dev-8000.app.github.dev",
    "https://dev-8000.app.github.dev\\@example.test"]) assert.equal(canvasLink(v), null);
});

test("preview rejects credentials and non-HTTPS navigation", () => {
  assert.equal(previewLink("https://example.test/preview"), "https://example.test/preview");
  for (const v of ["javascript:alert(1)", "https://a:b@example.test/", "https://example.test/?x=1",
    "https://example.test/#a", "https://example.test\\@other.test", "http://example.test/"]) assert.equal(previewLink(v), null);
});

test("runs cannot navigate outside the selected GitHub repo", () => {
  assert.equal(repository("user-name/repo.name"), "user-name/repo.name");
  for (const v of ["owner/..", "owner/r/extra", "owner/r?x", "owner/r%2Fx"]) assert.equal(repository(v), null);
  const [item] = runItems({workflow_runs: [{id: 42, name: "<b>demo</b>", status: "queued",
    html_url: "https://example.test"}]}, "owner/repo");
  assert.deepEqual(item, {href:"https://github.com/owner/repo/actions/runs/42", name:"<b>demo</b>", status:"queued"});
  assert.throws(() => runItems({workflow_runs:[{id: "42"}]}, "owner/repo"));
  assert.throws(() => runItems({}, "owner/repo"));
});
