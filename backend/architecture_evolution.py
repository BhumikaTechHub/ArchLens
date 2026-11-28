import json
from datetime import datetime
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

BASE_DIR = Path(__file__).resolve().parent.parent
STATE_DIR = BASE_DIR / "live_monitor_data"
SNAPSHOTS_DIR = STATE_DIR / "snapshots"
HISTORY_DIR = STATE_DIR / "history"
IMPORTED_GRAPH_DIR = BASE_DIR / "imported_repositories" / "generated"

SNAPSHOTS_DIR.mkdir(parents=True, exist_ok=True)
HISTORY_DIR.mkdir(parents=True, exist_ok=True)


def resolve_active_graph_path(repository: str) -> Path:
    """Locate the active graph file used by /architecture/{repository}."""
    sample_graph = BASE_DIR / f"architecture_graph_{repository}.json"
    imported_graph = IMPORTED_GRAPH_DIR / repository / "architecture_graph.json"

    if sample_graph.is_file():
        return sample_graph
    if imported_graph.is_file():
        return imported_graph
    return sample_graph


def load_previous_snapshot(repository: str) -> Optional[Dict[str, Any]]:
    """Load the latest saved snapshot, falling back to the active graph file."""
    latest_file = SNAPSHOTS_DIR / repository / "latest.json"
    if latest_file.is_file():
        return json.loads(latest_file.read_text(encoding="utf-8"))

    active_graph = resolve_active_graph_path(repository)
    if active_graph.is_file():
        return json.loads(active_graph.read_text(encoding="utf-8"))

    return None


def _normalize_node_key(node: Dict[str, Any]) -> str:
    """Stable component key that ignores line-number shifts from comments/whitespace."""
    node_type = node.get("type", "unknown")
    label = node.get("label", "")
    file_path = node.get("file", "")
    owner_class = node.get("class")

    if node_type == "module":
        return f"module:{label}"
    if node_type == "file":
        return f"file:{file_path}"
    if node_type == "function" and owner_class:
        return f"function:{file_path}:{owner_class}.{label}"
    return f"{node_type}:{file_path}:{label}"


def _extract_structure(graph: Dict[str, Any]) -> Tuple[Dict[str, Dict[str, Any]], set]:
    id_to_key: Dict[str, str] = {}
    components: Dict[str, Dict[str, Any]] = {}

    for node in graph.get("nodes", []):
        key = _normalize_node_key(node)
        id_to_key[node["id"]] = key
        components[key] = {
            "key": key,
            "type": node.get("type"),
            "label": node.get("label"),
            "file": node.get("file", ""),
        }

    dependencies = set()
    for edge in graph.get("edges", []):
        src = id_to_key.get(edge.get("source"))
        tgt = id_to_key.get(edge.get("target"))
        rel = edge.get("relationship", "depends_on")
        if src and tgt and rel != "contains":
            dependencies.add((src, tgt, rel))

    return components, dependencies


def _detect_risks(
    old_graph: Optional[Dict[str, Any]],
    new_graph: Dict[str, Any],
    added_deps: List[Dict[str, str]],
) -> List[Dict[str, Any]]:
    risks: List[Dict[str, Any]] = []

    try:
        from analyzer.architecture_metrics import calculate_architecture_metrics

        new_metrics = calculate_architecture_metrics(new_graph).get("metrics", {})
        old_metrics = (
            calculate_architecture_metrics(old_graph).get("metrics", {})
            if old_graph
            else {}
        )

        old_cycles = old_metrics.get("circular_dependencies", 0)
        new_cycles = new_metrics.get("circular_dependencies", 0)
        if isinstance(old_cycles, int) and isinstance(new_cycles, int) and new_cycles > old_cycles:
            risks.append({
                "type": "new_circular_dependency",
                "severity": "high",
                "message": f"Circular dependencies increased from {old_cycles} to {new_cycles}.",
            })
    except Exception:
        pass

    if len(added_deps) >= 5:
        risks.append({
            "type": "coupling_spike",
            "severity": "medium",
            "message": f"{len(added_deps)} new dependencies introduced in a single change.",
        })

    return risks


def compare_architectures(
    repository: str,
    old_graph: Optional[Dict[str, Any]],
    new_graph: Dict[str, Any],
    changed_files: List[str],
) -> Dict[str, Any]:
    timestamp = datetime.now().isoformat()

    new_components, new_deps = _extract_structure(new_graph)
    if old_graph is None:
        old_components, old_deps = {}, set()
    else:
        old_components, old_deps = _extract_structure(old_graph)

    old_keys = set(old_components.keys())
    new_keys = set(new_components.keys())

    added_comp_keys = sorted(new_keys - old_keys)
    removed_comp_keys = sorted(old_keys - new_keys)
    common_keys = old_keys & new_keys

    added_dep_tuples = sorted(new_deps - old_deps)
    removed_dep_tuples = sorted(old_deps - new_deps)

    # A common component is "modified" only if its outgoing/incoming dependencies changed
    modified_comp_keys = []
    for key in sorted(common_keys):
        old_rel = {d for d in old_deps if d[0] == key or d[1] == key}
        new_rel = {d for d in new_deps if d[0] == key or d[1] == key}
        if old_rel != new_rel:
            modified_comp_keys.append(key)

    added_dependencies = [
        {"source": s, "target": t, "relationship": r}
        for s, t, r in added_dep_tuples
    ]
    removed_dependencies = [
        {"source": s, "target": t, "relationship": r}
        for s, t, r in removed_dep_tuples
    ]

    risks = _detect_risks(old_graph, new_graph, added_dependencies)

    return {
        "repository": repository,
        "timestamp": timestamp,
        "changed_files": changed_files,
        "status": "completed",
        "analysis_status": "completed",
        "summary": {
            "added_components": len(added_comp_keys),
            "removed_components": len(removed_comp_keys),
            "modified_components": len(modified_comp_keys),
            "added_dependencies": len(added_dependencies),
            "removed_dependencies": len(removed_dependencies),
        },
        "changes": {
            "added_components": [new_components[k] for k in added_comp_keys],
            "removed_components": [old_components[k] for k in removed_comp_keys],
            "modified_components": [new_components[k] for k in modified_comp_keys],
            "added_dependencies": added_dependencies,
            "removed_dependencies": removed_dependencies,
        },
        "risks": risks,
    }


def save_snapshot_and_report(
    repository: str,
    new_graph: Dict[str, Any],
    report: Dict[str, Any],
) -> None:
    repo_snap_dir = SNAPSHOTS_DIR / repository
    repo_snap_dir.mkdir(parents=True, exist_ok=True)

    ts_slug = datetime.now().strftime("%Y%m%d_%H%M%S")
    archive_file = repo_snap_dir / f"snapshot_{ts_slug}.json"
    latest_file = repo_snap_dir / "latest.json"

    graph_json = json.dumps(new_graph, indent=2)
    archive_file.write_text(graph_json, encoding="utf-8")
    latest_file.write_text(graph_json, encoding="utf-8")

    # Update the active graph so /architecture/{repo} and /dashboard/{repo} stay live
    active_graph_path = resolve_active_graph_path(repository)
    tmp_path = active_graph_path.with_suffix(".json.tmp")
    tmp_path.write_text(graph_json, encoding="utf-8")
    tmp_path.replace(active_graph_path)

    # Append to chronological history (newest first, capped at 100)
    history_file = HISTORY_DIR / f"{repository}.json"
    history: List[Dict[str, Any]] = []
    if history_file.is_file():
        try:
            history = json.loads(history_file.read_text(encoding="utf-8"))
        except Exception:
            history = []

    history.insert(0, report)
    history_file.write_text(json.dumps(history[:100], indent=2), encoding="utf-8")


def get_change_history(repository: str) -> List[Dict[str, Any]]:
    history_file = HISTORY_DIR / f"{repository}.json"
    if not history_file.is_file():
        return []
    return json.loads(history_file.read_text(encoding="utf-8"))


def get_latest_change(repository: str) -> Optional[Dict[str, Any]]:
    history = get_change_history(repository)
    return history[0] if history else None
