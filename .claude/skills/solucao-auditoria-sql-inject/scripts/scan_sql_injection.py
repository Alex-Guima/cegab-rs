#!/usr/bin/env python3
"""Triagem heurística de candidatos a SQL Injection.

Este scanner não confirma vulnerabilidades. Ele localiza linhas que combinam
sinks SQL, construção dinâmica e APIs raw para orientar revisão manual.
"""

from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Iterable

EXTENSIONS = {
    ".java", ".kt", ".kts", ".cs", ".py", ".js", ".jsx", ".ts", ".tsx",
    ".php", ".go", ".rb", ".c", ".cc", ".cpp", ".h", ".hpp", ".cob",
    ".cbl", ".sql", ".scala", ".groovy", ".rs", ".swift"
}

RULES = [
    ("sql-sink", re.compile(r"\b(executeQuery|executeUpdate|execute|exec|query|createNativeQuery|createQuery|FromSqlRaw|ExecuteSqlRaw|find_by_sql|RawSQL)\s*\(")),
    ("string-interpolation", re.compile(r"(f[\"'].*\b(select|insert|update|delete|merge)\b|`.*\$\{|#\{|String\.format\s*\(|\.format\s*\()", re.I)),
    ("sql-concatenation", re.compile(r"\b(select|insert|update|delete|merge|where|order\s+by|group\s+by)\b.*(?:\+|<<|\.append\s*\()", re.I)),
    ("raw-api", re.compile(r"\b(raw|literal|whereRaw|orderByRaw|DB::raw|unsafe|executeRawUnsafe|queryRawUnsafe)\b", re.I)),
    ("dynamic-identifier", re.compile(r"\b(order\s+by|group\s+by|from|join)\b.*(?:\+|\$\{|#\{|\.format\s*\()", re.I)),
    ("manual-sanitization", re.compile(r"replace(All)?\s*\(.*(?:['\"]|--|;)|escape(Sql|SQL)|sanitize(Sql|SQL)", re.I)),
]

SKIP_DIRS = {".git", ".idea", ".vscode", "node_modules", "target", "build", "dist", "vendor", "venv", ".venv", "__pycache__"}


def iter_files(target: Path) -> Iterable[Path]:
    if target.is_file():
        if target.suffix.lower() in EXTENSIONS:
            yield target
        return
    for path in target.rglob("*"):
        if not path.is_file() or path.suffix.lower() not in EXTENSIONS:
            continue
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        yield path


def scan_file(path: Path) -> list[dict]:
    findings = []
    try:
        text = path.read_text(encoding="utf-8", errors="replace")
    except OSError as exc:
        return [{"rule": "read-error", "file": str(path), "line": 0, "snippet": str(exc)}]
    for number, line in enumerate(text.splitlines(), start=1):
        compact = line.strip()
        if not compact:
            continue
        for rule_name, pattern in RULES:
            if pattern.search(compact):
                findings.append({
                    "rule": rule_name,
                    "file": str(path),
                    "line": number,
                    "snippet": compact[:300],
                })
    return findings


def render_markdown(findings: list[dict], scanned: int) -> str:
    lines = [
        "# Triagem heurística de SQL Injection",
        "",
        f"Arquivos analisados: {scanned}",
        f"Candidatos encontrados: {len(findings)}",
        "",
        "> Estes resultados exigem revisão manual de source, propagação e sink.",
        "",
        "| Regra | Arquivo | Linha | Trecho |",
        "|---|---|---:|---|",
    ]
    for item in findings:
        snippet = item["snippet"].replace("|", "\\|").replace("`", "'")
        lines.append(f"| {item['rule']} | `{item['file']}` | {item['line']} | `{snippet}` |")
    if not findings:
        lines.append("| - | - | - | Nenhum candidato heurístico encontrado |")
    return "\n".join(lines) + "\n"


def main() -> int:
    parser = argparse.ArgumentParser(description="Triagem heurística de candidatos a SQL Injection")
    parser.add_argument("target", help="Arquivo ou diretório a analisar")
    parser.add_argument("--format", choices=("markdown", "json"), default="markdown")
    parser.add_argument("--output", help="Arquivo de saída; omitir para stdout")
    args = parser.parse_args()

    target = Path(args.target).resolve()
    if not target.exists():
        parser.error(f"caminho não encontrado: {target}")

    files = list(iter_files(target))
    findings: list[dict] = []
    for path in files:
        findings.extend(scan_file(path))

    findings.sort(key=lambda x: (x["file"], x["line"], x["rule"]))
    if args.format == "json":
        content = json.dumps({"files_scanned": len(files), "candidate_count": len(findings), "findings": findings}, ensure_ascii=False, indent=2) + "\n"
    else:
        content = render_markdown(findings, len(files))

    if args.output:
        Path(args.output).write_text(content, encoding="utf-8")
    else:
        print(content, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())