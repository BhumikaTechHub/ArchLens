import json
import threading
import hashlib
from pathlib import Path
from datetime import datetime
from watchfiles import watch

from analyzer.repository_analyzer import analyze_repository
from analyzer.build_graph import build_graph
from backend.architecture_evolution import (
    compare_architectures,
    load_previous_snapshot,
    save_snapshot_and_report,
)

BASE_DIR = Path(__file__).resolve().parent.parent
STATE_DIR = BASE_DIR / "live_monitor_data"
TMP_DIR = STATE_DIR / "tmp"
STATE_DIR.mkdir(exist_ok=True)
TMP_DIR.mkdir(exist_ok=True)

STATUS_FILE = STATE_DIR / "status.json"
EVENTS_FILE = STATE_DIR / "events.json"

DEBOUNCE_SECONDS = 2
IGNORED_PARTS = {
    ".git", "__pycache__", "venv", ".venv", "node_modules",
    ".pytest_cache", "live_monitor_data", "vector_db",
}


class ArchLensLiveMonitor:

    def __init__(self):
        self.watching = {}
        self.running = {}
        self.analysis_locks = {}
        self.analysis_status = {}
        self.lock = threading.Lock()

    def _is_ignored(self, path: Path) -> bool:
        return any(part in IGNORED_PARTS for part in path.parts)

    def _set_status(self, repository: str, stage: str, changed_files=None, error: str = None):
        with self.lock:
            current = self.analysis_status.get(repository, {})
            self.analysis_status[repository] = {
                "repository": repository,
                "stage": stage,
                "changed_files": changed_files if changed_files is not None else current.get("changed_files", []),
                "last_updated": datetime.now().isoformat(),
                "last_success": (
                    datetime.now().isoformat()
                    if stage == "completed"
                    else current.get("last_success")
                ),
                "error": error,
            }

    def save_status(self):
        with self.lock:
            data = {
                "watching": list(self.watching.keys()),
                "count": len(self.watching),
            }
        STATUS_FILE.write_text(json.dumps(data, indent=4), encoding="utf-8")

    def save_event(self, event):
        events = []
        if EVENTS_FILE.exists():
            try:
                events = json.loads(EVENTS_FILE.read_text(encoding="utf-8"))
            except Exception:
                events = []

        events.insert(0, event)
        EVENTS_FILE.write_text(json.dumps(events[:100], indent=4), encoding="utf-8")

    def process_changes(self, repository, changed_files):
        timestamp = datetime.now().isoformat()

        python_files = sorted({
            str(path)
            for path in changed_files
            if str(path).endswith(".py") and not self._is_ignored(Path(path))
        })

        if not python_files:
            return

        with self.lock:
            repo_path = self.watching.get(repository)
            repo_lock = self.analysis_locks.setdefault(repository, threading.Lock())

        if not repo_path:
            return

        # Prevent duplicate concurrent analysis jobs for the same repo
        if not repo_lock.acquire(blocking=False):
            return

        try:
            self._set_status(repository, "detecting_change", python_files)
            print(f"\n[ArchLens] Change detected in '{repository}': {python_files}")

            # 1. Load previous snapshot before replacing
            old_graph = load_previous_snapshot(repository)

            # 2. Automatic AST re-analysis
            self._set_status(repository, "analyzing", python_files)
            analysis = analyze_repository(repo_path)

            # Fail gracefully if any changed Python file has a syntax error
            syntax_errors = [
                f"{item['file']}: {item['error']}"
                for item in analysis
                if item.get("error") and item.get("file") in python_files
            ]
            if syntax_errors:
                raise SyntaxError("; ".join(syntax_errors))

            temp_analysis = TMP_DIR / f"{repository}_analysis.json"
            temp_analysis.write_text(json.dumps(analysis, indent=2), encoding="utf-8")

            # 3. Rebuild architecture graph
            self._set_status(repository, "rebuilding_graph", python_files)
            new_graph = build_graph(str(temp_analysis))

            # 4. Compare old vs. new architecture
            self._set_status(repository, "comparing_architecture", python_files)
            report = compare_architectures(
                repository=repository,
                old_graph=old_graph,
                new_graph=new_graph,
                changed_files=python_files,
            )

            # 5. Save snapshot, update active graph, and record history
            save_snapshot_and_report(repository, new_graph, report)
            self._set_status(repository, "completed", python_files, error=None)

            self.save_event({
                "repository": repository,
                "timestamp": timestamp,
                "changed_files": python_files,
                "status": "change_detected",
                "analysis_status": "completed",
                "summary": report["summary"],
                "risks_count": len(report["risks"]),
            })
            print(f"[ArchLens] Re-analysis completed for '{repository}': {report['summary']}")

        except Exception as error:
            self._set_status(repository, "failed", python_files, error=str(error))
            self.save_event({
                "repository": repository,
                "timestamp": timestamp,
                "changed_files": python_files,
                "status": "change_detected",
                "analysis_status": "failed",
                "error": str(error),
            })
            print(f"[ArchLens] Re-analysis failed for '{repository}': {error}")

        finally:
            repo_lock.release()

    def watch_repository(self, repository, path):
        repository_path = Path(path).resolve()

        if not repository_path.exists():
            raise FileNotFoundError(f"Repository path does not exist: {repository_path}")
        if not repository_path.is_dir():
            raise NotADirectoryError(f"Expected a directory: {repository_path}")

        with self.lock:
            if repository in self.running:
                return "already_watching"
            self.running[repository] = True
            self.watching[repository] = str(repository_path)

        self._set_status(repository, "idle", [])
        self.save_status()

        def watcher():
            print(f"\n[ArchLens] Watching repository: {repository}")
            try:
                for changes in watch(
                    repository_path,
                    debounce=DEBOUNCE_SECONDS * 1000,
                    step=500,
                    recursive=True,
                ):
                    if not self.running.get(repository):
                        break

                    changed_files = [Path(change[1]) for change in changes]
                    self.process_changes(repository, changed_files)
            except Exception as error:
                print(f"[ArchLens] Watcher error: {error}")
            finally:
                with self.lock:
                    self.running.pop(repository, None)
                    self.watching.pop(repository, None)
                self.save_status()

        thread = threading.Thread(target=watcher, daemon=True)
        thread.start()
        return "started"

    def stop_repository(self, repository):
        with self.lock:
            if repository not in self.running:
                return False
            self.running[repository] = False
        return True

    def get_status(self):
        with self.lock:
            return {
                "watching": list(self.watching.keys()),
                "count": len(self.watching),
            }

    def get_analysis_status(self):
        with self.lock:
            return dict(self.analysis_status)

    def get_events(self):
        if not EVENTS_FILE.exists():
            return []
        try:
            return json.loads(EVENTS_FILE.read_text(encoding="utf-8"))
        except Exception:
            return []


live_monitor = ArchLensLiveMonitor()
