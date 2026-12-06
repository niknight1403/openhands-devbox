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
  const repoInput = el("repo");
  function reset() {
    active?.abort();
    active = undefined;
    const valid = repository(repoInput.value);
    refresh.disabled = !valid;
    const builds = el("open-builds");
    if (valid) builds.href = `https://github.com/${valid}/actions`;
    else builds.removeAttribute("href");
    el("runs").replaceChildren();
    el("runs-status").textContent = valid ? "Noch keine Läufe abgefragt." : "Repository im Format owner/repo eingeben.";
  }
  repoInput.oninput = reset;
  refresh.onclick = async () => {
    const repo = repository(repoInput.value);
    if (!repo || active) return;
    const request = new AbortController();
    active = request;
    refresh.disabled = true;
    el("runs").replaceChildren();
    el("runs-status").textContent = "GitHub-Läufe werden geladen …";
    const timeout = setTimeout(() => request.abort(), 12000);
    try {
      const response = await browser.fetch(`https://api.github.com/repos/${repo}/actions/runs?per_page=8`, {
        headers: { Accept: "application/vnd.github+json" },
        credentials: "omit", redirect: "error", signal: request.signal
      });
      if (!response.ok) throw new Error("GitHub request failed");
      const items = runItems(await response.json(), repo);
      if (request !== active) return;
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
