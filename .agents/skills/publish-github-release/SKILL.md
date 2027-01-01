---
name: publish-github-release
description: Publish a Sports TV APK to the GitHub Releases page and verify its public download link. Use when the owner requests an APK download or GitHub release.
---

# Publish an APK to GitHub Releases

Check the working tree, branch and origin. Follow [testing](../../../docs/TESTING.md) and the emulator policy in [AGENTS.md](../../../AGENTS.md). Verify the intended commit is on MarkBorazio/SportsTV main before publishing.

Use the existing [Publish debug APK workflow](../../../.github/workflows/publish-apk.yml). It runs on changes to the workflow on main and supports manual dispatch. When authorized and authenticated, dispatch it with `gh workflow run publish-apk.yml --repo MarkBorazio/SportsTV --ref main`. Track the run for the intended commit and inspect failures. Do not create duplicate releases for the same SHA.

Verify the release contains `sports-tv-debug.apk` and return its public asset URL. The runner uses a debug signing key, so it may not update an installation signed with another key. Explain this limitation. Keep signing keys and credentials out of Git. Production updates require a stable signing key managed separately.

If workflow dispatch is unavailable, a requested change to the workflow on main triggers publication. Avoid empty commits or changing unrelated files just to trigger a release. If authentication or repository permissions block publication, report the blocker and the verified local APK location.


For updates that install in place, use [Publish signed APK](../../../.github/workflows/publish-signed-apk.yml). Follow the [signing setup](../../../docs/RELEASING.md). Dispatch the signed workflow after its repository secrets are configured, then verify the release contains `sports-tv.apk`. The Settings updater lists these assets. Keep the signing key and passwords out of Git. Debug releases remain available for development.

The signed workflow assigns the next sequential build number from published signed releases. Android version codes retain their offset for update compatibility.
