"""Where Gradle puts the build and game folders, mirroring build.gradle: `fate_out_dir` in
~/.gradle/gradle.properties when set (kept outside OneDrive, which turns generated files into
placeholders Gradle cannot read), else the repo itself."""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def _out_dir() -> Path:
    props = Path.home() / ".gradle" / "gradle.properties"
    if props.exists():
        for line in props.read_text(encoding="utf-8").splitlines():
            key, _, value = line.partition("=")
            if key.strip() == "fate_out_dir" and value.strip():
                return Path(value.strip())
    return ROOT


OUT = _out_dir()
