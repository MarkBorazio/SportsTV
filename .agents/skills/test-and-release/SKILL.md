---
name: test-and-release
description: Build, smoke-test and deliver Sports TV changes through the existing GitHub repository. Use for local APK checks, verification and pushing completed changes.
---

# Verify and deliver

Follow [token efficiency](../../../AGENTS.md#token-efficiency) and the [emulator policy](../../../AGENTS.md#emulator-policy). Use an emulator by default unless the user asks to skip it. Physical TV testing requires an explicit request for the current task. Device steps below apply to available, authorized targets. Run local checks quietly. Report outcomes and relevant errors. Check device targets before running connected tasks or sweep scripts.

Follow [project instructions](../../../AGENTS.md) and the [test matrix](../../../docs/TESTING.md). Match validation to the diff. For app changes run the wrapper build, test and lint tasks. Record skipped or absent tests and exercise affected paths on both device types.

Capture screenshots for every device test and link them in the report. For playback, select the exact game through Browse and capture the feed list followed by two frames several seconds apart, or the failure. Record the AVD name and Android version. An instrumentation test using a placeholder surface cannot supply video screenshots. Repeat that path in the app. Keep images under app/build/reports and out of Git. Avoid capturing sensitive URLs or unrelated apps.

Review `git status -sb`, `git remote -v` and the diff. Stage only intended files. Inspect `git diff --cached` and run `git diff --cached --check`. Keep unrelated staged changes out of the commit. Stop on unresolved build failures or conflicting work.

For successful changes follow the owner’s automatic push preference. Verify the branch and destination before pushing. On main, compare `git rev-parse HEAD` with `git ls-remote origin refs/heads/main`. If rejected, inspect divergence and preserve both histories. Never force an update.

Report the commit, checks, remaining limitations and local debug APK when relevant. This workflow does not publish binaries, sign production builds or create GitHub releases without a separate request.
