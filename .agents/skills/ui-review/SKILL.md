---
name: ui-review
description: Review Sports TV screens for visual quality, touch usability and D-pad navigation on Android phones and TV.
---

# Review the interface

Follow [token efficiency](../../../AGENTS.md#token-efficiency) and the [emulator policy](../../../AGENTS.md#emulator-policy). Use an emulator by default unless the user asks to skip it. Physical TV testing requires an explicit request for the current task. Device steps below apply to available, authorized targets. Start with the affected layouts and focus paths. Inspect only relevant screenshots. Label code-only findings as unverified on device.

Read the [design system](../../../docs/DESIGN_SYSTEM.md) and [navigation table](../../../docs/TV_NAVIGATION.md). For a review request, report findings before making edits unless fixes were requested.

Capture the same relevant state on portrait and landscape phones and a Leanback TV using [the device guide](../../../docs/TESTING.md). Inspect actual screenshots for clipping, wrapping, contrast, focus and obstruction of video. Include a long fixture title and a selected row different from the focused row.

Use only remote keys for the TV pass. Traverse tabs, a deep list, a feed, Back, exit confirmation and Retry. Check that returning from a feed restores position and that loading, error and Browse states never overlap transport controls.

Report each reproducible issue with device, state, input sequence, impact and suggested correction. For requested fixes, compare before and after at matching dimensions and recheck both input methods.

Verify the Providers root has no tabs. Test provider-specific channel and sports navigation, live and upcoming sections, the no-live message, local AM/PM labels and bold red Unavailable text with and without focus.

Check TV movement along independent scrolling shelves, between rows and into the sidebar. Verify that TV Browse fills the display. Check that Back to live closes Browse from any guide level, and that Back returns to the previous level. Compare focus before and after availability labels appear. Confirm that a delayed guide cannot steal focus from Refresh or Close.

On TV, verify the first and last cards and rows after scrolling both ways. Check the pulsing indicator, artwork, availability label, source label and neutral loading focus. Test Left during a slow guide request and confirm that Back stays focused when data arrives.

Check that Back hides visible TV controls first, then opens the saved menu on the next press. On phones, Back hides visible controls first, then backgrounds the app. Verify the TV sidebar Exit confirmation starts on Cancel. Check the provider path, inline availability spinner and secondary error details.

Check Settings from Browse on phone and TV and confirm it is absent from the player overlay. Verify version and build, preset grid focus contrast, hex preview, RGB slider labels and persistence after relaunch. Confirm applying a color does not restart playback. Use a black accent to check focused text and outlines.

Verify a single D-pad press changes each RGB slider by one and a sustained hold accelerates. Check launcher and TV banner branding when the default accent changes.
