
import logging
import os
import threading
from pathlib import Path
from typing import Callable, Optional

from watchdog.events import FileSystemEventHandler
from watchdog.observers import Observer

logger = logging.getLogger(__name__)

# File types ArchLens should monitor
SUPPORTED_EXTENSIONS = {
    ".py", ".java", ".kt", ".js", ".ts",
    ".jsx", ".tsx", ".go", ".cpp", ".c",
    ".h", ".hpp", ".cs", ".rb", ".php"
}

IGNORED_DIRECTORIES = {
    ".git",
    "__pycache__",
    ".venv",
    "venv",
    "node_modules",
    ".idea",
    ".gradle",
    "vector_db",
    "chroma",
    "dist",
    "build"
}

class RepositoryChangeHandler(FileSystemEventHandler):

    def __init__(
        self,
        repository_name: str,
        on_change: Callable[[str], None],
        debounce_seconds: int = 2
    ):
        self.repository_name = repository_name
        self.on_change = on_change
        self.debounce_seconds = debounce_seconds

        self.timer: Optional[threading.Timer] = None
        self.lock = threading.Lock()

    def should_monitor(self, file_path: str) -> bool:
        path = Path(file_path)

        if path.suffix.lower() not in SUPPORTED_EXTENSIONS:
            return False

        if any(part in IGNORED_DIRECTORIES for part in path.parts):
            return False

        return True

    def on_any_event(self, event):

        if event.is_directory:
            return

        if event.event_type not in {
            "created",
            "modified",
            "deleted",
            "moved"
        }:
            return

        if not self.should_monitor(event.src_path):
            return

        if event.event_type == "moved":
            destination = getattr(event, "dest_path", "")
            if destination and not self.should_monitor(destination):
                return

        logger.info(
            "Repository change detected: %s (%s)",
            self.repository_name,
            event.src_path
        )

        self.schedule_analysis()

    def schedule_analysis(self):

        with self.lock:

            if self.timer is not None:
                self.timer.cancel()

            self.timer = threading.Timer(
                self.debounce_seconds,
                self.run_callback
            )

            self.timer.daemon = True
            self.timer.start()

    def run_callback(self):

        try:
            logger.info(
                "Change batch completed for repository: %s",
                self.repository_name
            )

            self.on_change(self.repository_name)

        except Exception:
            logger.exception(
                "Repository change callback failed: %s",
                self.repository_name
            )

class RepositoryWatcher:

    def __init__(
        self,
        repository_name: str,
        repository_path: str,
        on_change: Callable[[str], None]
    ):

        self.repository_name = repository_name
        self.repository_path = Path(repository_path).resolve()
        self.on_change = on_change

        self.observer = Observer()
        self.started = False

    def start(self):

        if self.started:
            return

        if not self.repository_path.exists():
            raise FileNotFoundError(
                f"Repository folder does not exist: {self.repository_path}"
            )

        handler = RepositoryChangeHandler(
            repository_name=self.repository_name,
            on_change=self.on_change,
            debounce_seconds=2
        )

        self.observer.schedule(
            handler,
            str(self.repository_path),
            recursive=True
        )

        self.observer.start()
        self.started = True

        logger.info(
            "Watching repository %s at %s",
            self.repository_name,
            self.repository_path
        )

    def stop(self):

        if not self.started:
            return

        self.observer.stop()
        self.observer.join(timeout=5)

        self.started = False

        logger.info(
            "Stopped watching repository: %s",
            self.repository_name
        )
