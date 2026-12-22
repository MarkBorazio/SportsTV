"""Preview a release from the repository root. Only --apply changes Gradle."""
import argparse
import re
import subprocess
import sys
from pathlib import Path

NUMBER = r"(0|[1-9][0-9]*)"
VERSION = re.compile(r"\.".join([NUMBER] * 3))
GRADLE = Path("app/build.gradle.kts")


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def parse(value):
    match = VERSION.fullmatch(value)
    if not match:
        raise SystemExit("Expected a stable version such as 1.10.1")
    return tuple(map(int, match.groups()))


def next_version(base, request):
    major, minor, patch = base
    increments = {"major": (major + 1, 0, 0), "minor": (major, minor + 1, 0),
                  "patch": (major, minor, patch + 1)}
    result = increments.get(request) or parse(request.removeprefix("v"))
    if result <= base:
        raise SystemExit("Version must increase")
    return ".".join(map(str, result))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", nargs="?", default="minor")
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    if git("rev-parse", "--is-shallow-repository") != "false":
        raise SystemExit("Fetch full history and tags first")
    if args.apply and git("status", "--porcelain"):
        raise SystemExit("Apply requires a clean working tree")
    text = GRADLE.read_text()
    name, = re.findall(r'(?m)^\s*versionName\s*=\s*"([^"]+)"\s*$', text)
    code, = re.findall(r"(?m)^\s*versionCode\s*=\s*(\d+)\s*$", text)
    current = parse("1.0.0" if name == "1.0" else name)
    tags = [(parse(tag.removeprefix("v")), tag) for tag in git("tag").splitlines()
            if VERSION.fullmatch(tag.removeprefix("v"))]
    previous, tag = max(tags, default=((0, 0, 0), None))
    if tag and tag not in git("tag", "--merged", "HEAD").splitlines():
        raise SystemExit("Latest version tag is outside this history. Check the release branch.")
    version = next_version(max(previous, current), args.version)
    subjects = git("log", "--reverse", "--no-merges", "--format=%s",
                   f"{tag}..HEAD" if tag else "HEAD").splitlines()
    changes = list(dict.fromkeys(s for s in subjects if s and not re.fullmatch(
        r"Release Sports TV v[0-9.]+", s)))
    if not changes:
        raise SystemExit("No new changes since the previous release")
    build = int(code) + 1
    print(f"Base: {tag or 'initial history'} | Release: v{version} | versionCode: {build}",
          file=sys.stderr)
    if args.apply:
        text = re.sub(r'(?m)^(\s*versionName\s*=\s*)"[^"]+"', rf'\g<1>"{version}"', text)
        text = re.sub(r"(?m)^(\s*versionCode\s*=\s*)\d+", rf"\g<1>{build}", text)
        GRADLE.write_text(text)
    print("## What's changed\n")
    for change in changes:
        print(f"- {change}")


if __name__ == "__main__":
    main()
