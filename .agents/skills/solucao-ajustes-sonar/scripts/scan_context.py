#!/usr/bin/env python3
"""Inspeciona somente metadados de um projeto para orientar a validacao Sonar."""
from __future__ import annotations
import argparse
import json
from pathlib import Path

MARKERS = {
    "maven": ["pom.xml", "mvnw"],
    "gradle": ["build.gradle", "build.gradle.kts", "gradlew"],
    "node": ["package.json"],
    "dotnet": ["*.sln", "*.csproj"],
    "python": ["pyproject.toml", "requirements.txt", "setup.py", "tox.ini"],
    "go": ["go.mod"],
    "sonar": ["sonar-project.properties", ".sonarlint"],
}

def detect(root: Path) -> dict[str, list[str]]:
    found: dict[str, list[str]] = {}
    for group, patterns in MARKERS.items():
        matches: list[str] = []
        for pattern in patterns:
            if "*" in pattern:
                matches.extend(str(p.relative_to(root)) for p in root.glob(pattern) if p.is_file())
            else:
                p = root / pattern
                if p.exists():
                    matches.append(pattern)
        if matches:
            found[group] = sorted(set(matches))
    return found

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--path", required=True, help="Pasta autorizada do projeto")
    args = parser.parse_args()
    root = Path(args.path).expanduser().resolve()
    if not root.exists():
        parser.error(f"pasta inexistente: {root}")
    if not root.is_dir():
        parser.error(f"o caminho nao e uma pasta: {root}")
    payload = {"root": str(root), "markers": detect(root)}
    print(json.dumps(payload, ensure_ascii=False, indent=2))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
