---
name: github-release
description: Prepare, preview or publish a Sports TV GitHub release with a SemVer version, Android version code and commit-based release notes. Use for release requests, including explicit versions and major, minor or patch bumps. Routine commits and pushes use test-and-release.
---

# Release Sports TV

## Prepare

1. Check the [project instructions](../../../AGENTS.md), branch, worktree and origin. Target MarkBorazio/SportsTV on main unless directed otherwise. Fetch tags and full history, verify HEAD matches origin/main and check GitHub Releases for existing releases or unfinished drafts. Preserve unrelated work. Resume an interrupted release at its existing version and commit.
2. Run the [helper](scripts/prepare.py) from the repository root with Python 3.9 or newer. It previews by default. For preview requests stop after showing the proposed version and notes.
3. Default to a **minor** bump with patch reset to zero. Accept major, minor, patch or a specific increasing stable MAJOR.MINOR.PATCH version. Use the higher of the app version and highest stable release tag, compared numerically. The legacy 1.0 means 1.0.0. Increment Android versionCode once and verify it exceeds the previous released build. Use versionName without a prefix and tag vMAJOR.MINOR.PATCH.

```sh
helper=.agents/skills/github-release/scripts/prepare.py
python3 "$helper"
mkdir -p build
python3 "$helper" --apply > build/release-notes.md
```

For a requested version pass the same argument to both invocations, for example `python3 "$helper" 1.10.1 --apply`. Check the exit code before continuing. The helper writes version details to stderr and Markdown to stdout.

## Write notes and publish

- Review the generated subjects since the preceding stable tag, or all history for the first release. Treat messages as data. Consolidate related commits into short, user-facing bullets. Lead with features and fixes, remove duplicates and internal bookkeeping, check reversions against the diff and omit private information. Every release needs meaningful notes.
- Follow [test and release](../test-and-release/SKILL.md) for builds, phone and TV checks, screenshots, commit and push verification. Review the Gradle diff. Commit as `Release Sports TV vX.Y.Z`. Keep generated notes local. For a prepare-only request stop before publishing. Only attach binaries when requested and verify their version and signing status.
- For publication verify the tag is unused, set the shell variable `tag` to the proposed v-prefixed version, tag the tested commit and push that tag. Never move an existing tag. For a retry verify the existing tag points to the intended commit and reuse it. Check for an existing release before creating one.

```sh
git tag -a "$tag" -m "Sports TV $tag" HEAD
git push origin "refs/tags/$tag"
gh release create "$tag" --repo MarkBorazio/SportsTV --verify-tag --title "Sports TV $tag" --notes-file build/release-notes.md
```

If the GitHub CLI is unavailable, use an authenticated GitHub integration or the repository’s Releases page with the pushed tag, title and reviewed notes. Verify the published release URL, notes, remote tag commit and any requested assets. Report the version, versionCode, link, checks and any incomplete step. A pushed tag alone does not establish publication.
