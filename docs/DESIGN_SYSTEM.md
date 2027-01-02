# Design system

Keep the video dominant. Browse uses a charcoal panel with a configurable accent, blue by default. Reuse the helpers in [SportsMenu.kt](../app/src/main/java/com/example/sportstv/SportsMenu.kt) and the player header in [MainActivity.kt](../app/src/main/java/com/example/sportstv/MainActivity.kt).

| Role | Value |
| --- | --- |
| Panel and focused text | #101319 |
| Active tab background | #28332A |
| Selected row background | #222F26 |
| Focus, current feed and timing accents | #2364FF |
| Primary and secondary text | White and #A5ADBB |
| Type | 22sp wordmark, 17sp rows, 14sp details, 15sp tabs |
| Geometry | 14dp row corners, 48dp actions, 58dp minimum rows |

Portrait phones keep the video visible above a full-width Browse panel. Landscape phones use a right panel up to 430dp wide. Reserve the panel space beside or below the player. Use a hamburger button to open Browse on phones. Compact heights below 440dp reduce padding. The playback overlay shows just the channel name and controls. Keep the header visible while scrolling. Hide single tabs. Show one parent destination per page. Focused error actions use the accent with a white outline, other actions use white. The bottom gradient extends behind the transport controls.

Phones use a TextureView for smooth video resizing alongside Browse. TV retains the default Media3 surface. Let fullscreen phone video, player scrims and the Browse panel background reach the screen edges. Inset interactive controls for display cutouts and visible system bars. While Browse is open, keep the video within the safe area. Allow Browse scroll content to pass behind the bottom safe area, with padding so the last item can scroll fully into view.

When landscape Browse reduces the player width, fit the complete video frame into the available safe space. Preserve its aspect ratio and allow letterboxing when needed.

Distinguish the persistent current selection from transient D-pad focus. Selected rows use a dark tint and marker. Focus uses the accent fill with a contrasting foreground. Give fixtures room to wrap and keep the league and date subordinate. Use device-local 12-hour times with AM or PM. Omit the local time and channel feeds captions. Use bold red for Unavailable with a darker red on focused rows. Use one fixture layout for every sport. On TV, place the local time at the top right of the tile and center the left-aligned image, title and subtitle stack vertically. On phones, place the icon beside the title and subtitle. Use readable errors with a recovery action. Keep technical exceptions out of viewer messages.

Review the launcher icon and TV banner together when branding changes. Inspect both touch and [remote states](TV_NAVIGATION.md) before signing off.

On Leanback devices, use a full-screen browser with a persistent left sidebar, a provider / sport / fixture path above the focused title and independent horizontally scrolling card rows. Keep section labels full width. TV cards share a charcoal gradient from #292E37 to #191D24. The focused card has an accent gradient and white outline. Phone menus keep their vertical list.

Align TV sidebar action icons and labels to the same left inset. Use a door and arrow for Exit and retain the focused action’s accent fill.

Show Back to live as a separate TV sidebar action. Highlight the currently selected channel or broadcast when its guide loads.

Show a pulsing red dot at the top right of the playing tile. Omit tile numbers and navigation arrows. Keep horizontal stops aligned with whole cards and reserve equal side margins. Move vertically to the closest visible card in the adjacent row. Use short scroll transitions. On phones and TV, show an inline spinner and “Checking availability…” only while a channel check is pending.

TV scroll views span the full browsing area. Put the 28dp horizontal insets on each horizontal scroll view and the vertical insets on its scrolling parent. Disable clipping to padding on both axes. Calculate card widths and scroll limits using the space inside the padding.

TV artwork uses CardArt mappings and local drawable-nodpi assets. Tile thumbnails load in the background and are cached to keep Browse responsive. Use the guide sport for matches. Leave unknown sports and unbranded providers text-only. Record artwork sources in app/src/main/assets/card-artwork.txt.

On phones, use compact list rows with a 40dp icon on the left, a title and subtitle stacked beside it, and a red playing indicator vertically centered at the right of the currently selected stream row only. Availability remains in the subtitle. Use a neutral list icon when artwork is missing. Rows grow for wrapped text and have a subtle divider at the row boundary with even vertical spacing around the content.

TV Browse tiles have a consistent height. Allow one image, up to two title lines and up to two subtitle lines. Center the visible content vertically and align it to the left. Omit the image space when artwork is missing so the title and subtitle are centered together. Overlay the live dot in the top right with equal top and right insets. The overlay does not affect the centered content stack. Show fixture times at the top right. Keep the artwork size fixed. Show one image at the top left of each tile. Prefer the broadcaster logo when available, then use the sport pictogram as a fallback. Keep artwork decorative for accessibility and use the title as the accessible label.

Single-channel live TV providers show availability on the Providers screen. Show the inline checking indicator while probing, then Live, Unavailable or Availability unknown. Selecting the card opens the channel directly. Providers with multiple channels or sports retain their guide navigation.

Hide playback controls after five seconds without interaction on phones and TV. Keep them visible while a transport dialog is open or a phone is casting.

Playback controls use separate top and bottom gradients. Place the back-to-providers action before the stream title. Place Play/Pause, rewind 15 seconds and forward 15 seconds on the left. Place playback speed and available audio and subtitle selectors on the right. Phones and TV share 48dp circular controls with white backgrounds and black symbols. Focus uses the accent with a white outline. Omit the scrub bar. Keep the centre of the video clear and omit elapsed time from the overlay.

On phones, show a landscape or portrait toggle in the playback controls, including the compact controls over Browse. The button temporarily selects the requested orientation. When the phone physically reaches it with auto rotation enabled, return control to Android so turning the phone works normally. Keep it off TV. On phones and TV, animate the top and bottom controls from their respective screen edges with a fade when showing or hiding them. Apply the same fade and bottom slide to the compact Browse controls. On phones, keep the playback overlay visible while casting. Tapping the player or waiting for the controls timeout must not hide it. In either orientation with Browse open, tapping the video reveals compact playback controls without a title or Browse button. Show play, 15-second seeking, speed and individual audio and subtitle selectors using the same availability rules as fullscreen. Keep Browse open while using the controls. Close Browse with its X button.

Show the status and navigation bars throughout portrait Browse, even when the compact player controls are hidden. Outside Browse, show both bars in portrait while player controls are visible. Hide both in landscape. Inset controls and Browse content for visible system bars and display cutouts, and reclaim the space when the bars are hidden.

Settings includes a Check for updates action that opens the GitHub release list. Use a Material top app bar with a Back action and safe area padding. Show release actions for downloading an APK or installing an update, progress, and confirmation before opening the Android installer. Match the update dialog to the playback speed and captions dialogs with a dark rounded panel, charcoal rows, white text, and the accent and white outline for focus. Explain manual installation for older builds.

On TV, place the Sports TV wordmark above Back in the sidebar. Settings covers Browse without closing it. From the Settings Back button, Down moves to Check for updates and Up returns to Back. Use a contrasting black or white foreground on every accent fill, including pressed and focused controls. Keep watched and unwatched card titles white on the dark unfocused surface. Use the live dot and outline to mark the playing card. Refresh sidebar and card colors in place when the accent changes. Settings spans the full available width in both orientations, with 48dp side padding on TV. Open it from the cog in Browse with a vertical slide from the bottom. On phones, use a plain back arrow. Dim the background behind the custom color dialog with black. Show the installed version and build, a grid of accent presets and a custom RGB picker with a hex preview and three sliders labeled with decimal and hexadecimal values. Persist the selected color. Use black or white foregrounds according to contrast on accent fills. Lighten accent text on dark surfaces when necessary for readability. Apply the accent to focus gradients, controls, selection and decorative pitch markings.

Playback speed is always visible. Show audio selection when multiple audio tracks are supported and subtitles when at least one text track is supported. Local playback starts with captions off. Each selector opens its own dialog with Back to the left of the title. Keep TV focus on visible controls throughout the slide and fade, and return focus to the player when hiding them. The TV header pitch shows both penalty areas and goal areas.

TV provider cards show the name below the artwork. Phone rows show the name beside the artwork. Both use a small muted HTML, API or Direct label underneath the name. When availability is known, show it before the source label, separated by a middle dot. On TV, availability and source form one subtitle that wraps naturally to two lines. Keep the checking spinner beside the subtitle. Omit channel counts and sport names from provider tiles. HTML means the app reads the listing from page markup, including JSON embedded in a page. API means the guide comes from a separate JSON endpoint. Direct means the channel catalogue contains a stream address. These labels describe how the app finds streams and do not indicate current availability.

The default accent and launcher and TV banner branding use #2364FF. On the custom RGB picker, a D-pad tap changes one value by one. Holding a direction accelerates repeats after 900 ms. The first launch after the default changes applies the new blue once, and subsequent selections persist.

During TV transport navigation, move focus directly between visible controls and extend the controller timeout without showing it again. Use the controls’ own focus outlines without an additional system highlight.

Show Refresh on fixture and match feed screens. Hide it on bundled provider, channel and sports lists.
