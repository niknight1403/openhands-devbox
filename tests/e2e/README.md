# E2E-Test: Android-/GitHub-Kernablauf

Diese Spezifikation beschreibt einen sicheren, nicht automatisch ausführbaren End-to-End-Test für den Kernablauf der Devbox. Der Test verwendet ausschließlich ein dafür freigegebenes Test-Repository und niemals `main` als Ziel für Agentenänderungen.

## Voraussetzungen

- Ein Fine-grained GitHub-Token mit den in `docs/ANDROID-APP.md` beschriebenen Rechten.
- Steuer-Repository: `niknight1403/openhands-devbox`.
- Ein freigegebenes Testziel aus `config/targets.txt`, vorzugsweise ein temporäres öffentliches Repository.
- Ein gültiger Modell-Secret beziehungsweise eine bestätigte kostenlose Route.
- GitHub Actions und Pull Requests sind im Test-Repository aktiviert.

## Testablauf

1. **Token prüfen:** Gegen `GET /user` und `GET /repos/{control-repo}` prüfen; nur HTTP-Status und Berechtigungsflags protokollieren, niemals den Tokenwert.
2. **Projekt wählen:** Ein Ziel aus `config/targets.txt` beziehungsweise der Projektzentrale auswählen und sicherstellen, dass Owner/Repository exakt der freigegebenen Identität entspricht.
3. **Workflow starten:** `workflow_dispatch` für `.github/workflows/openhands-task.yml` mit einem eindeutigen `client_run`, kleinem Testauftrag, Profil `implementer` und dem ausgewählten Ziel auslösen.
4. **Run-ID speichern:** Die von GitHub zurückgegebene Run-ID beziehungsweise den unmittelbar zugeordneten Dispatch-Nachweis verwenden. Keine Zuordnung ausschließlich über Zeitstempel vornehmen.
5. **Run überwachen:** `GET /actions/runs/{run_id}` und `GET /actions/runs/{run_id}/jobs` pollen, bis der Lauf `completed` ist. Status, Conclusion, Jobnamen und Schrittstatus erfassen; Logs nur redigiert speichern.
6. **Draft-PR verifizieren:** Den Branch `agent/app-{client_run}` und den zugehörigen Draft-PR suchen. Prüfen, dass der PR aus dem erwarteten Ziel-Repository stammt, kein direkter `main`-Push erfolgte und der PR weiterhin Draft ist.
7. **Nachweise sichern:** PR-URL, Run-URL, Branch, Conclusion und Testzusammenfassung als Artefakt ausgeben. Tokens, Prompt-Inhalte und private Providerantworten müssen vor jeder Ausgabe entfernt werden.

## Geplantes Skriptgerüst

Ein späteres `tests/e2e/test_github_flow.py` soll diese Funktionen mit einem injizierbaren GitHub-Client implementieren:

```python
class GitHubClient:
    def check_token(self): ...
    def dispatch_task(self, *, task, target, profile, client_run): ...
    def get_run(self, run_id): ...
    def get_jobs(self, run_id): ...
    def find_draft_pr(self, *, target, branch): ...


def test_token_to_draft_pr(client):
    client.check_token()
    client.dispatch_task(
        task="E2E smoke: create or update one harmless proof file",
        target="openhands-devbox",
        profile="implementer",
        client_run="e2e-<unique-id>",
    )
    # Poll by the returned run_id, then verify completed run and draft PR.
```

Das Gerüst führt absichtlich keinen echten Workflow automatisch aus, solange kein explizites Test-Repository und kein Test-Token über die CI-Umgebung bereitgestellt wurden. Dadurch entstehen bei normalen Unit-/PR-Läufen keine Agentenkosten, keine externen Änderungen und keine Secret-Leaks.
