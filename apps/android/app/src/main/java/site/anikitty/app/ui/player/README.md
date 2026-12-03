# Player layout

Everything under this tree keeps the `site.anikitty.app.ui.player` package; the
folders are for navigation, not for new package boundaries.

| Folder | What lives there |
| --- | --- |
| `screen/` | `PlayerScreen.kt` entry, stage overlays, settings pages, ambient backdrop, watch-below page |
| `chrome/` | Theater top bar and dock, status chips, progress/timeline, skip/quality/subs pills, cast chrome |
| `menu/` | Menu frame and page widgets, episode selector, caption panels, track ladders |
| `gesture/` | Edge volume/brightness, seek gestures, scrubber, scrub preview and thumbnails |
| `playback/` | ExoPlayer/Media3 plumbing, source failover, shadow standby, ABR, session/progress state |
| `cast/` | Chromecast session helper and PiP auto-enter |
| `subtitles/` | Subtitle attach, catalog aggregation and merge helpers |

`PlayerScreen.kt` still owns the long-lived playback controller because its
state and effects share one composition scope. New UI should go in a sibling
file under `screen/` and be called with explicit state/callbacks; new playback
helpers should go under `playback/`.
