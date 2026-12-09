#!/usr/bin/env python3
"""Offline GLSL ES 3.00 compile gate for all Kotlin triple-quoted shaders.

Rationale
---------
JVM/Robolectric unit tests only validate shader *source formatting* (#version,
BOM, line endings); they do not compile GLSL. A real out-of-scope variable or
syntax error therefore survives the whole unit suite and only surfaces at
runtime as a dead render pipeline (broken visual gates, flowTime=null), which
is expensive to diagnose through a 20-minute emulator CI run.

This script extracts every triple-quoted string that begins with
`#version 300 es`, applies the same leading-whitespace/BOM normalization that
ShaderSourceContract.prepare applies at runtime, and compiles it with
glslangValidator. It is intentionally a *syntax/scope* gate only; it does not
attempt to reproduce GLES rendering.

Usage:
    python3 scripts/verify_glsl_offline_compile.py

Requires glslangValidator on PATH (glslang-tools). Exits non-zero on the first
compile error, printing the offending shader name and diagnostics.
"""

from __future__ import annotations

import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
SRC_ROOT = REPO / "app" / "src" / "main" / "java"

# Matches: (const val|val|internal val) NAME = """<body>"""
# The body is captured non-greedily up to the closing triple quote.
ASSIGN = re.compile(
    r'(?:(?:const\s+)?(?:internal\s+)?val)\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*"""(.*?)"""',
    re.DOTALL,
)


def expand_templates(source: str, fragments: dict[str, str], depth: int = 0) -> str:
    """Expand Kotlin string-template references ($NAME) to their GLSL fragment bodies.

    Production shaders compose common GLSL helpers (snoise, invSmoothstep,
    toCoreFrame, ...) via Kotlin interpolation. Reproduce that expansion so the
    offline compiler sees the same source glShaderSource receives at runtime.
    """

    def repl(match: re.Match[str]) -> str:
        name = match.group(1)
        if name in fragments and depth < 8:
            return expand_templates(fragments[name], fragments, depth + 1)
        return ""  # unknown/dynamic template: drop it (never masks scope errors in real code)

    previous = None
    current = source
    for _ in range(8):
        if current == previous:
            break
        previous = current
        current = re.sub(r"\$\{?([A-Za-z_][A-Za-z0-9_]*)\}?", repl, current)
    return current


def normalize(source: str, fragments: dict[str, str]) -> str:
    """Mirror ShaderSourceContract.prepare handling + Kotlin template expansion.

    glslangValidator (es profile) requires `#version` to be the very first
    tokens. Trimming the leading whitespace/BOM is exactly what the production
    ShaderSourceContract does before handing the source to glShaderSource.
    """
    text = source.replace("\r\n", "\n").replace("\r", "\n")
    i = 0
    while i < len(text) and (text[i].isspace() or text[i] == "\ufeff"):
        i += 1
    effective = text[i:]
    effective = expand_templates(effective, fragments)

    # GLSL ES 3.0 requires a default precision for sampler types. Production
    # programs inject these via GlShaderProgram; add them here so the offline
    # compiler matches the effective runtime source. Insert right after the
    # #version line.
    lines = effective.split("\n")
    if lines and lines[0].startswith("#version"):
        needed = []
        joined = "\n".join(lines)
        for sampler in ("sampler3D", "sampler2DArray", "samplerCube", "sampler2D"):
            if re.search(rf"\b{sampler}\b", joined):
                needed.append(f"precision highp {sampler};")
        if needed:
            lines = [lines[0]] + needed + lines[1:]
            effective = "\n".join(lines)
    return effective


def collect_fragments() -> dict[str, str]:
    """Collect every triple-quoted Kotlin constant as a potential template fragment."""
    fragments: dict[str, str] = {}
    for path in sorted(SRC_ROOT.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for match in ASSIGN.finditer(text):
            fragments[match.group(1)] = match.group(2)
    return fragments


def extract_shaders() -> list[tuple[str, str]]:
    fragments = collect_fragments()
    found: list[tuple[str, str]] = []
    for path in sorted(SRC_ROOT.rglob("*.kt")):
        text = path.read_text(encoding="utf-8")
        for match in ASSIGN.finditer(text):
            name, body = match.group(1), match.group(2)
            effective = normalize(body, fragments)
            if effective.startswith("#version 300 es"):
                rel = path.relative_to(REPO).as_posix()
                found.append((f"{rel}:{name}", effective))
    return found


def classify_stage(name: str, source: str) -> str:
    """Infer VERTEX vs FRAGMENT from the name and shader body."""
    upper = name.upper()
    if "VERT" in upper or "VERTEX" in upper:
        return "vert"
    if "FRAG" in upper or "FRAGMENT" in upper:
        return "frag"
    # Fallback: fragment shaders declare a fragment out or gl_FragColor.
    if re.search(r"\bout\s+vec4\b|\bgl_FragColor\b", source):
        return "frag"
    return "vert"


def main() -> int:
    validator = shutil.which("glslangValidator")
    if validator is None:
        print("ERROR: glslangValidator not found (install glslang-tools).", file=sys.stderr)
        return 2

    shaders = extract_shaders()
    if not shaders:
        print("ERROR: no #version 300 es shaders extracted.", file=sys.stderr)
        return 2

    print(f"Extracted {len(shaders)} GLSL ES 3.00 shaders; compiling offline...")
    failures: list[str] = []
    with tempfile.TemporaryDirectory(prefix="glsl-gate-") as tmp:
        tmp_path = Path(tmp)
        for index, (name, source) in enumerate(shaders):
            stage = classify_stage(name, source)
            shader_file = tmp_path / f"shader_{index:03d}.{stage}"
            shader_file.write_text(source, encoding="utf-8")
            result = subprocess.run(
                [validator, "-S", stage, str(shader_file)],
                capture_output=True,
                text=True,
            )
            diagnostics = (result.stdout + result.stderr).strip()
            failed = result.returncode != 0 or "ERROR:" in diagnostics
            if failed:
                failures.append(name)
                print(f"  FAIL  {name} [{stage}]")
                for line in diagnostics.splitlines():
                    print(f"        {line}")
            else:
                print(f"  OK    {name} [{stage}]")

    if failures:
        print(
            f"\nGLSL OFFLINE COMPILE GATE FAILED: {len(failures)} shader(s): "
            + ", ".join(failures),
            file=sys.stderr,
        )
        return 1

    print(f"\nGLSL OFFLINE COMPILE GATE PASS: {len(shaders)} shaders compiled cleanly.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
