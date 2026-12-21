# TV navigation

| Context | Remote action | Expected result |
| --- | --- | --- |
| Playback with controls hidden or Play focused | Up, then OK | Focus Browse, then restore the last menu page |
| Browse button | Down | Return to Play or Pause |
| Playback | Menu | Open Browse at its previous location |
| Playback | Info | Open Sports for the current site |
| Websites tab | Right, then OK | Browse channels across all websites |
| Channel or fixture row | Left | Focus the active tab |
| Tabs | Left or Right, then OK | Choose a tab available on the selected website |
| Row | Right | Jump to Enter URL |
| Enter URL shortcut | Up | Return to the previous row |
| Sport | OK | Load fixtures in device local time |
| Fixture | OK | Show available native feeds |
| Feed list | Back | Return to fixtures with position restored |
| Header | Refresh | Reload and restore the same item if present |
| Website | Back | Return to Websites |
| Top-level list | Back | Close Browse and restore controls |
| Playback failure | OK on Retry | Reconnect without overlapping playback controls |

Remote models may lack Info and Menu. Always verify the Up and OK path. Check that a long list scrolls with focus, an empty guide offers recovery and a delayed response cannot steal focus after closing. Touch users tap Browse and use the same tabs. See [device setup](TESTING.md).
