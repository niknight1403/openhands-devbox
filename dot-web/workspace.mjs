import { evaluateAtlas, nextEnabled, summarizeRuns } from "./atlas-policy.mjs";

const ownerPattern = /^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$/;
const repoPattern = /^[A-Za-z0-9_.][A-Za-z0-9_.-]{0,99}$/;
const canvasPattern = /^https:\/\/([a-z0-9](?:[a-z0-9-]{0,60}[a-z0-9])?-8000\.app\.github\.dev)\/?$/i;

export function canvasLink(raw) {
  const match = canvasPattern.exec(raw.trim());
  return match ? `https://${match[1].toLowerCase()}/` : null;
}

export function previewLink(raw) {
  // A preview link is a public navigation address, not a way to pass credentials.
  const text = raw.trim();
  if (!/^https:\/\/[^?#\\\x00-\x20]+$/i.test(text)) return null;
  try {
    const url = new URL(text);
    return url.hostname && !url.username && !url.password ? url.href : null;
  } catch {
    return null;
  }
}

export function repository(raw) {
  const parts = raw.trim().split("/");
  if (parts.length !== 2 || !ownerPattern.test(parts[0]) || !repoPattern.test(parts[1]) ||
      [".", ".."].includes(parts[1])) return null;
  return parts.join("/");
}

export function runItems(data, repo) {
  if (!repository(repo) || !Array.isArray(data?.workflow_runs)) throw new Error("invalid response");
  return data.workflow_runs.slice(0, 8).map(run => {
    if (!Number.isSafeInteger(run?.id) || run.id <= 0) throw new Error("invalid run");
    return {
      href: `https://github.com/${repo}/actions/runs/${run.id}`,
      name: typeof run.name === "string" ? run.name.slice(0, 160) : "GitHub-Lauf",
      status: [run.conclusion, run.status].find(v => typeof v === "string" && /^[a-z_]{1,32}$/.test(v)) ?? "unbekannt"
    };
  });
}

function bindOrbit(doc, browser, evidence) {
  const canvas = doc.getElementById("atlas-map");
  const control = doc.getElementById("atlas-motion");
  const ctx = canvas.getContext("2d");
  if (!ctx) return () => {};
  const reduced = browser.matchMedia("(prefers-reduced-motion: reduce)");
  let paused = false;
  let visible = true;
  let frame = 0;
  let previous = 0;
  let phase = 0;
  const colors = ["#78efe2", "#a9b5ff", "#78cfff"];

  function draw() {
    const box = canvas.getBoundingClientRect();
    const width = box.width;
    const height = box.height;
    if (!width || !height) return;
    const ratio = Math.min(browser.devicePixelRatio || 1, 2);
    const w = Math.round(width * ratio);
    const h = Math.round(height * ratio);
    if (canvas.width !== w || canvas.height !== h) {
      canvas.width = w;
      canvas.height = h;
    }
    ctx.setTransform(w / width, 0, 0, h / height, 0, 0);
    ctx.clearRect(0, 0, width, height);
    const state = evidence();
    const valid = [state.canvasConfigured, state.runsLoaded && state.runCount > 0, state.previewConfigured];
    const orbit = Math.min(width * .32, height * .47);
    const center = [width / 2, height * .52];
    function point(angle, tilt, turn, radius = orbit) {
      const rx = radius * Math.cos(angle);
      const ry = radius * Math.sin(angle) * Math.sin(tilt);
      const depth = radius * Math.sin(angle) * Math.cos(tilt);
      const scale = 1 / (1 - depth / (3.4 * orbit));
      return [
        center[0] + (rx * Math.cos(turn) - ry * Math.sin(turn)) * scale,
        center[1] + (rx * Math.sin(turn) + ry * Math.cos(turn)) * scale,
        depth, scale,
      ];
    }
    const tracks = [[.38, -.43], [.71, .12], [.48, .62]];
    const nodes = tracks.map(([tilt, turn], index) => {
      ctx.beginPath();
      for (let step = 0; step <= 64; step++) {
        const [x, y] = point(step * Math.PI / 32, tilt, turn);
        if (step === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.strokeStyle = valid[index] ? colors[index] : "#53728d";
      ctx.globalAlpha = valid[index] ? .38 : .27;
      ctx.lineWidth = valid[index] ? 1.25 : 1;
      ctx.stroke();
      const mark = point(phase * (1 + index * .12) + index * 2.45 + .6, tilt, turn);
      return { mark, index };
    }).sort((a, b) => a.mark[2] - b.mark[2]);
    ctx.globalAlpha = 1;

    function marker({ mark: [x, y, , scale], index }) {
      ctx.save();
      const color = valid[index] ? colors[index] : "#6e8aa3";
      ctx.fillStyle = color;
      if (valid[index]) { ctx.shadowBlur = 12; ctx.shadowColor = color; }
      ctx.beginPath();
      ctx.arc(x, y, (valid[index] ? 4.7 : 3.2) * scale, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    }
    nodes.filter(n => n.mark[2] < 0).forEach(marker);
    const radius = orbit * .39;
    const glow = ctx.createRadialGradient(center[0], center[1], radius * .15, center[0], center[1], radius * 2.1);
    glow.addColorStop(0, "#83f2d753");
    glow.addColorStop(1, "#83f2d700");
    ctx.fillStyle = glow;
    ctx.beginPath();
    ctx.arc(...center, radius * 2.1, 0, Math.PI * 2);
    ctx.fill();
    const core = ctx.createRadialGradient(center[0] - radius / 3, center[1] - radius / 3, 0, ...center, radius * 1.05);
    core.addColorStop(0, "#d5ffff");
    core.addColorStop(.24, "#79e4df");
    core.addColorStop(.64, "#2c7d9c");
    core.addColorStop(1, "#1c335a");
    ctx.fillStyle = core;
    ctx.strokeStyle = "#b0faff99";
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.arc(...center, radius, 0, Math.PI * 2);
    ctx.fill();
    ctx.stroke();
    ctx.fillStyle = "#09253b";
    ctx.font = `700 ${Math.max(9, radius * .41)}px system-ui, sans-serif`;
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText("DOT", ...center);
    nodes.filter(n => n.mark[2] >= 0).forEach(marker);
  }
  const running = () => !paused && !reduced.matches && visible && !doc.hidden;
  function tick(now) {
    frame = 0;
    if (!running()) return;
    if (!previous || now - previous >= 32) {
      if (previous) phase = (phase + Math.min(now - previous, 64) / 3800) % (Math.PI * 2 * 50);
      previous = now;
      draw();
    }
    frame = browser.requestAnimationFrame(tick);
  }
  function syncMotion() {
    control.hidden = reduced.matches;
    control.setAttribute("aria-pressed", String(paused));
    if (!running() && frame) {
      browser.cancelAnimationFrame(frame);
      frame = 0;
      previous = 0;
    }
    draw();
    if (running() && !frame) frame = browser.requestAnimationFrame(tick);
  }
  control.onclick = () => { paused = !paused; syncMotion(); };
  reduced.addEventListener("change", syncMotion);
  doc.addEventListener("visibilitychange", syncMotion);
  browser.addEventListener("resize", draw);
  if (typeof browser.IntersectionObserver === "function") {
    new browser.IntersectionObserver(([entry]) => { visible = entry.isIntersecting; syncMotion(); }).observe(canvas);
  }
  syncMotion();
  return draw;
}

function bind(doc, browser) {
  const el = id => doc.getElementById(id);
  const external = href => browser.open(href, "_blank", "noopener,noreferrer");
  const open = (input, message, validator, error) => {
    const href = validator(el(input).value);
    el(message).textContent = href ? "Externer Link im Browser geöffnet." : error;
    if (href) external(href);
  };
  el("open-canvas").onclick = () => open("canvas", "canvas-status", canvasLink, "Gültige Codespace-Portadresse für Port 8000 eingeben.");
  el("open-preview").onclick = () => open("preview", "preview-status", previewLink, "HTTPS-Adresse ohne Zugangsdaten oder URL-Parameter eingeben.");
  const refresh = el("refresh");
  let active;
  let summary = null;
  const atlasAuto = el("atlas-auto");
  const preference = "openhands.atlas.auto.v1";
  try { atlasAuto.checked = browser.localStorage.getItem(preference) === "true"; } catch { /* storage disabled */ }
  let enabled = [];
  const evidence = () => ({
    canvasConfigured: canvasLink(el("canvas").value) !== null,
    runsLoaded: summary !== null,
    runCount: summary?.count ?? 0,
    previewConfigured: previewLink(el("preview").value) !== null,
  });
  const drawOrbit = bindOrbit(doc, browser, evidence);
  const packActions = {
    canvas: ["#computer", "Zum Computer"],
    "run-insight": ["#workspace", "Zum Workspace"],
    preview: ["#web", "Zur Live-Vorschau"],
    lab: ["#atlas-lab", "Vergleich ansehen"],
  };
  const statuses = { ready: "Bereit", missing: "Daten fehlen", approval: "Freigabe nötig" };
  function renderAtlas() {
    const state = evidence();
    enabled = atlasAuto.checked ? nextEnabled(enabled, state) : [];
    el("atlas-canvas-state").textContent = state.canvasConfigured ? "Adresse geprüft" : "Nicht konfiguriert";
    el("atlas-runs-state").textContent = state.runsLoaded ? `${state.runCount} abgerufen` : "Nicht geladen";
    el("atlas-preview-state").textContent = state.previewConfigured ? "Adresse geprüft" : "Nicht konfiguriert";
    const status = atlasAuto.checked ? `Automatik an. ${enabled.length} Packs in dieser Ansicht aktiv.` : "Automatik aus.";
    if (el("atlas-status").textContent !== status) el("atlas-status").textContent = status;
    const items = evaluateAtlas(state).map(pack => {
      const item = doc.createElement("li");
      item.className = "atlas-pack";
      item.dataset.pack = pack.id;
      const copy = doc.createElement("div");
      copy.className = "atlas-pack-copy";
      const heading = doc.createElement("h3");
      heading.textContent = pack.title;
      const description = doc.createElement("p");
      description.textContent = pack.description;
      copy.append(heading, description);
      if (pack.missing.length) {
        const note = doc.createElement("p");
        note.textContent = pack.missing.join(" · ");
        copy.append(note);
      }
      const isActive = enabled.includes(pack.id);
      const action = packActions[pack.id];
      if (isActive && action) {
        const link = doc.createElement("a");
        link.href = action[0];
        link.textContent = action[1];
        copy.append(link);
      }
      const tag = doc.createElement("span");
      tag.className = "atlas-tag";
      tag.dataset.status = isActive ? "active" : pack.status;
      tag.textContent = isActive ? "Aktiv" : statuses[pack.status];
      item.append(copy, tag);
      return item;
    });
    el("atlas-packs").replaceChildren(...items);
    const lab = el("atlas-lab");
    lab.hidden = !enabled.includes("lab") || !summary;
    if (lab.hidden) el("atlas-lab-summary").replaceChildren();
    else {
      const duration = summary.medianSeconds === null ? "Keine Zeitangaben" : `ca. ${Math.round(summary.medianSeconds)} s`;
      const metrics = [["Abgerufen", summary.count], ["Abgeschlossen", summary.completed], ["Erfolgreich", summary.succeeded],
        ["Fehlgeschlagen", summary.failed], ["Median bis letzte Aktualisierung", duration]];
      el("atlas-lab-summary").replaceChildren(...metrics.map(([label, value]) => {
        const group = doc.createElement("div");
        const term = doc.createElement("dt");
        const definition = doc.createElement("dd");
        term.textContent = label;
        definition.textContent = String(value);
        group.append(term, definition);
        return group;
      }));
    }
    drawOrbit();
  }
  atlasAuto.onchange = () => {
    try { browser.localStorage.setItem(preference, String(atlasAuto.checked)); } catch { /* remains effective for this page */ }
    renderAtlas();
  };
  el("canvas").addEventListener("input", renderAtlas);
  el("preview").addEventListener("input", renderAtlas);
  const repoInput = el("repo");
  function reset() {
    active?.abort();
    active = undefined;
    summary = null;
    const valid = repository(repoInput.value);
    refresh.disabled = !valid;
    const builds = el("open-builds");
    if (valid) builds.href = `https://github.com/${valid}/actions`;
    else builds.removeAttribute("href");
    el("runs").replaceChildren();
    el("runs-status").textContent = valid ? "Noch keine Läufe abgefragt." : "Repository im Format owner/repo eingeben.";
    renderAtlas();
  }
  repoInput.oninput = reset;
  refresh.onclick = async () => {
    const repo = repository(repoInput.value);
    if (!repo || active) return;
    const request = new AbortController();
    active = request;
    summary = null;
    refresh.disabled = true;
    el("runs").replaceChildren();
    el("runs-status").textContent = "GitHub-Läufe werden geladen …";
    renderAtlas();
    const timeout = setTimeout(() => request.abort(), 12000);
    try {
      const response = await browser.fetch(`https://api.github.com/repos/${repo}/actions/runs?per_page=8`, {
        headers: { Accept: "application/vnd.github+json" },
        credentials: "omit", redirect: "error", signal: request.signal
      });
      if (!response.ok) throw new Error("GitHub request failed");
      const data = await response.json();
      const items = runItems(data, repo);
      if (request !== active) return;
      summary = summarizeRuns(data);
      for (const item of items) {
        const li = doc.createElement("li");
        const a = doc.createElement("a");
        a.href = item.href;
        a.target = "_blank";
        a.rel = "noopener noreferrer";
        a.textContent = item.name;
        li.append(a, ` · ${item.status}`);
        el("runs").append(li);
      }
      el("runs-status").textContent = items.length ? `${items.length} aktuelle Läufe für ${repo}.` : "GitHub meldet keine Läufe.";
      renderAtlas();
    } catch {
      if (request === active) el("runs-status").textContent = "Läufe nicht verfügbar. Repository und Zugriff direkt in GitHub prüfen.";
    } finally {
      clearTimeout(timeout);
      if (request === active) {
        active = undefined;
        refresh.disabled = false;
      }
    }
  };
  reset();
}

if (typeof document !== "undefined") bind(document, window);
