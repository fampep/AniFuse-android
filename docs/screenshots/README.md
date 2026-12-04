# Screenshots

## CI renders (current)

`framed/` holds the shots the project README uses. They are real renders of
the app's Compose screens, not mock-ups and not emulator captures:

- Made in Forgejo Actions by the **Screenshots** workflow
  (`.forgejo/workflows/screenshots.yml` on the `feature/screenshot-renders`
  branch, PR "Screenshot renders (do not merge yet)").
- Robolectric (native graphics) + Roborazzi, phone canvas `w384dp-h832dp`,
  night theme, xxhdpi (1152 × 2496 px; the player is the same phone turned
  sideways).
- The app runs in its built-in demo mode with a local fixture server and no
  internet. Artwork is the bundled placeholder art; titles, people, comments
  and numbers are sample data. Extension rows use neutral placeholder names
  (Source One, Source Two, ...).
- The video surface is a TextureView, which Robolectric can't draw, so the
  picture area in the player shots is black.
- `framed/` adds a plain black phone outline around each render
  (transparent outside the frame).

Re-run: Actions → Screenshots → Run workflow, then download the
`screenshots` artifact.

## Older emulator captures

Raw captures live in `raw/`. The PNGs next to this file are the same shots
composited onto Google's Pixel 8 device art (2× supersampled, system nav
cropped, soft contact shadow).

`python3 scripts/frame_screenshots.py` also writes cinematic 16:9 stages to
`site/assets/screens/` for anikitty.moe — full device on a dark glow canvas,
never a weird top-crop of a tall phone dump.

These framed phones are for the project README / marketing site only. Google's
device art must not be used in Play Store listings. Bezel files download when
the frame script runs; they are not stored in the repo.

## Launch

Night mode, then the public catalog. The `browse` extra opens without forcing
sign-in.

```bash
adb shell cmd uimode night yes
adb shell am start -n site.anikitty.app/.MainActivity --ez browse true
```

Wait until poster art has painted. Dismiss any welcome card and the update
banner before capturing Home.

## Status bar

```bash
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide
adb shell screencap -p /sdcard/anifuse-home.png
adb pull /sdcard/anifuse-home.png docs/screenshots/raw/home.png
adb shell am broadcast -a com.android.systemui.demo -e command exit
```

Use `adb shell screencap -p /sdcard/...` + `adb pull` on Windows — PowerShell
redirects corrupt PNG bytes.

Suggested taps after Home:

| File | How to reach it |
| --- | --- |
| `raw/home.png` | Home tab, scrolled to the top |
| `raw/title.png` | Open a title from Spotlight / Trending |
| `raw/player.png` | Watch Now on that title |
| `raw/library.png` | Library tab on the floating dock |
| `raw/profile.png` | Profile avatar in the Home bar, or Profile tab |

## Frame

```bash
python3 scripts/frame_screenshots.py
```

| File | Screen |
| --- | --- |
| `home.png` | Home — glass bar, spotlight, floating dock |
| `title.png` | Title page — glass actions, episodes |
| `player.png` | Media3 player — Source / Quality / Audio card |
| `library.png` | Library — week goal, AniList lists |
| `profile.png` | Profile — AniList card, stats, settings hub |
