#!/usr/bin/env python3
"""Validate the portable Leaf2Games2D project data and manifest."""
import json
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
def main():
    manifest = json.loads((ROOT / "project.leaf").read_text(encoding="utf-8"))
    assert manifest["project"]["id"] == "leaf2games2d"
    assert manifest["runtime"]["native_core"] == "engine"
    checked = 0
    for path in (ROOT / "data").rglob("*.json"):
        json.loads(path.read_text(encoding="utf-8"))
        checked += 1
    print(f"OK: manifeste valide, {checked} fichiers JSON valides.")
if __name__ == "__main__":
    main()
