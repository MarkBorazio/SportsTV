---
name: release-version
description: Set the Sports TV Android release version and matching Git tag. Use for version bumps, release tagging and previews. Default to the next minor version.
---

# Set the release version and tag

Follow [repository instructions](../../../AGENTS.md). This workflow ends after the version commit and matching tag are pushed and verified. It requires only Git and Python 3.9 or newer. Skip release pages, notes, APKs and GitHub CLI authentication.

1. Check the working tree, branch and remote. Fetch tags and verify main matches origin/main. Preserve unrelated changes. If the requested version already exists, verify the tag against the version commit and report it without bumping again. Never move or overwrite tags.
2. From the repository root run the [version helper](scripts/prepare.py). Without an argument it increments the minor number and resets patch to zero. Accept major, minor, patch or an exact increasing stable version such as 1.10.1. Compare versions numerically. Stop after preview for a preview request.
3. Apply the same argument once. Review the Gradle diff for the requested versionName and a single versionCode increment. Set the shell variable tag to the v-prefixed version printed by the helper.
4. Stage only the Gradle version change. Commit, tag and push together. On an interrupted run verify the existing commit and tag before resuming. Never bump twice.

```sh
helper=.agents/skills/release-version/scripts/prepare.py
python3 "$helper"
python3 "$helper" --apply
tag=$(awk '$1=="versionName" {gsub(/"/, "", $3); print "v" $3}' app/build.gradle.kts)
git add app/build.gradle.kts
git diff --cached --check
git diff --cached
git commit -m "Release Sports TV $tag"
git tag -a "$tag" -m "Sports TV $tag" HEAD
git push --atomic origin main "refs/tags/$tag"
git rev-parse HEAD
git ls-remote origin refs/heads/main "refs/tags/$tag^{}"
```

Confirm both remote hashes match the version commit. Report versionName, versionCode, tag and commit.
