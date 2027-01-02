# TV navigation

| Context | Remote action | Expected result |
| --- | --- | --- |
| Playback with controls hidden or a transport control focused | Up, then OK | Focus Back to providers, then open Browse |
| Back to providers button | Down | Return to Play or Pause |
| Playback | Menu | Open Browse at its previous location |
| Playback | Info | Open Sports for the current provider |
| Guide loading | Left | Move from the neutral loading state to Back |
| Cards | Left or Right | Move across the shelf |
| Cards | Up or Down | Focus the visible card closest to the current horizontal position in the adjacent row |
| First card | Left | Move to the sidebar |
| Sidebar | Up or Down, then OK | Back is at the top. Back to live, Settings and Exit are at the bottom, with Refresh above them on fixture and feed screens |
| Sidebar | Right | Return to the last focused card |
| Mixed provider | Down past channels | Reach match guides without opening a tab |
| Sport | OK | Load fixtures in device local time |
| Fixture | OK | Show available native feeds |
| Feed list | Back | Return to fixtures with position restored |
| Fixture or feed screen | Refresh | Reload the current provider request |
| Single-channel live TV provider | OK | Open the stream directly from Providers |
| Provider | Back | Return to Providers |
| Top-level list | Back | Close Browse and restore controls |
| Playback on TV with controls visible | Back | Hide the controls and keep playing |
| Playback on TV with controls hidden | Back | Open Browse at the saved selection |
| Playback on mobile | Back | Hide visible controls, then background the app |
| Sidebar | Exit | Confirm exit with Cancel focused |
| Playback failure | OK on Retry | Reconnect without overlapping playback controls |

Remote models may lack Info and Menu. Always verify the Up and OK path. Check that a long list scrolls with focus, an empty guide offers recovery and a delayed response cannot steal focus after closing. Touch users tap Browse to see the same provider list. Only a provider with both channels and sports shows tabs. See [device setup](TESTING.md).

Each row scrolls independently. Up and Down follow the card’s visible position on the screen, including after horizontal scrolling. Returning from the sidebar still restores the last focused card.

Back moves to the previous guide level. Back to live closes Browse from any level. When a guide finishes loading, focus the currently selected broadcast or channel if present, unless the user has moved focus to the sidebar.

Settings opens over the existing Browse screen and closes with a vertical slide. From Back, Down focuses Check for updates and Up returns to Back. In Settings, move with the D-pad through the preset grid and Custom color. In the custom dialog, move to each RGB slider and use Left or Right to adjust it. Back dismisses the dialog.

On TV, move right across the transport row to Playback speed and any visible Audio track or Subtitles selectors. Open a selector with OK. Back closes its dialog. The dialog’s Back button sits to the left of its title. Up from the transport row focuses the back-to-providers action.

At the top of a card shelf, Up focuses Back. At the bottom, Down focuses Back to live. In Settings, Back accepts only Down to Check for updates. Check for updates accepts Up to Back and Down to the accent grid. Left and Right leave both controls focused.

Browse fades and slides in and out. On phones it enters from the bottom in portrait and from the right in landscape. TV Browse fades and slides from the left.

On phones, Browse and the video viewport resize together during the slide. Keep the system navigation bar backing black when portrait system bars are visible.
