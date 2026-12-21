# TV navigation

| Context | Remote action | Expected result |
| --- | --- | --- |
| Playback with controls hidden or Play focused | Up, then OK | Focus Browse, then open Channels |
| Browse button | Down | Return to Play or Pause |
| Playback | Menu | Open Channels directly |
| Playback | Info | Open the Sports list |
| Channel or fixture row | Left | Focus the active tab |
| Tabs | Left or Right, then OK | Choose Channels, Sports or Search |
| Row | Right | Jump to Enter URL |
| Enter URL shortcut | Up | Return to the previous row |
| Sport | OK | Load fixtures in device local time |
| Fixture | OK | Show available native feeds |
| Feed list | Back | Return to fixtures with position restored |
| Top-level list | Back | Close Browse and restore controls |
| Playback failure | OK on Retry | Reconnect without overlapping playback controls |

Remote models may lack Info and Menu. Always verify the Up and OK path. Check that a long list scrolls with focus, an empty guide offers recovery and a delayed response cannot steal focus after closing. Touch users tap Browse and use the same tabs. See [device setup](TESTING.md).
