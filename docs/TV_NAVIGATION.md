# TV navigation

| Context | Remote action | Expected result |
| --- | --- | --- |
| Playback with controls hidden or Play focused | Up, then OK | Focus Browse, then restore the last menu page |
| Browse button | Down | Return to Play or Pause |
| Playback | Menu | Open Browse at its previous location |
| Playback | Info | Open Sports for the current provider |
| Providers | Up from first row, then Down | Focus Refresh and return to the provider |
| Cards | Left or Right | Move across the shelf |
| Cards | Up or Down | Move between rows |
| First card | Left | Move to the sidebar |
| Sidebar | Up or Down, then OK | Jump to Sport guides or Live TV, change section, refresh or return to playback |
| Sidebar | Right | Return to the last focused card |
| Sidebar tabs | Up or Down, then OK | Choose a tab available on the selected provider |
| Sport | OK | Load fixtures in device local time |
| Fixture | OK | Show available native feeds |
| Feed list | Back | Return to fixtures with position restored |
| Header | Refresh | Reload and restore the same item if present |
| Provider | Back | Return to Providers |
| Top-level list | Back | Close Browse and restore controls |
| Visible playback controls | Back | Hide controls |
| Hidden controls | Back | Confirm exit with Cancel focused |
| Playback failure | OK on Retry | Reconnect without overlapping playback controls |

Remote models may lack Info and Menu. Always verify the Up and OK path. Check that a long list scrolls with focus, an empty guide offers recovery and a delayed response cannot steal focus after closing. Touch users tap Browse to see the same provider list. Only a provider with both channels and sports shows tabs. See [device setup](TESTING.md).
