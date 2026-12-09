# Anime4K-Ultra port to the AniFuse player

Status: **not started**. This is the plan, plus everything verified about the
target so the port does not start from guesses.

The plumbing already exists on `main`: `media3-effect:1.5.0`, a `PlayerUpscale`
seam that owns the preference and builds the effect chain, and a Player
settings toggle wired to `PlayerUpscale.KEY_ENABLED`. The chain is empty, so
nothing renders differently today.

## What was verified

| Fact | How |
|---|---|
| `ExoPlayer.setVideoEffects(List<Effect>)` exists in Media3 1.5.0 | read `ExoPlayer`, `ExoPlayerImpl`, `SimpleExoPlayer`, `DefaultVideoSink` from the cached AAR |
| `media3-effect:1.5.0` ships the GL pipeline | downloaded the AAR; `BaseGlShaderProgram`, `GlShaderProgram`, `DefaultVideoFrameProcessor` present |
| Shader contract | `assets/shaders/fragment_shader_transformation_es2.glsl`: GLSL ES 1.00, `uniform sampler2D uTexSampler`, `varying vec2 vTexSamplingCoord`, `gl_FragColor` |
| `Effect` is `androidx.media3.common.Effect`; the GL one is `androidx.media3.effect.GlEffect` | class dump; `toGlShaderProgram(Context, boolean): GlShaderProgram` |
| Everything Media3 marks unstable needs an opt-in | `Effect` carries `@UnstableApi`; five files in the player package already use `@file:OptIn(...)` |

## The shader

`Anime4K-Ultra_DbL.glsl` — 97 KB, 1029 lines, MIT (Anime4K + FSR + Ultra).

- **25 `//!DESC` passes**, **59 `//!BIND`**, **22 `//!SAVE`**, **10 `//!WHEN`**.
- Pass 1 saves the native-resolution frame.
- Passes 2–11 are the Anime4K v3.2 CNN x2 (L): eight conv passes writing named
  intermediates (`conv2d_tf` … `conv2d_last_tf2`), each binding one to four
  textures, then a depth-to-space pass that writes back to `MAIN`. Every one is
  gated by `//!WHEN OUTPUT.w MAIN.w / 1.200 > OUTPUT.h MAIN.h / 1.200 > *`,
  so the CNN only runs when the output is genuinely larger than the source.
- Passes 12+ are the Ultra chain: luma sharpen, Sobel X/Y, line thinning,
  de-aliasing and a gated deblur.
- CNN weights are embedded as GLSL arrays.

## What the port has to build

Media3 chains `GlShaderProgram`s, and each program gets **one** input sampler.
This shader needs mpv's hook semantics, so the port is a small renderer, not a
shader translation:

1. **Pass parser** — split the file on `//!DESC`, read `BIND` / `SAVE` /
   `WHEN` / `COMPONENTS` per pass.
2. **Texture registry** — allocate named intermediates through
   `GlObjectsProvider`, keep `MAIN` / `HOOKED` / `NATIVE_RES` mapped, release
   them on `release()`.
3. **WHEN evaluator** — evaluate the resolution conditions per frame so the CNN
   is skipped when it would be a no-op.
4. **GLSL translation** — mpv targets desktop GLSL; GLES needs `#version 300 es`,
   explicit precision, no implicit int/float conversions.
5. **A `GlShaderProgram`** implementing the Media3 lifecycle (`configure`,
   `drawFrame`, `release`, `InputListener` / `OutputListener`) around that.
6. **Output size** — effects do not upscale on their own; the frame processor's
   output size must be set to the target.

## Hard risks

- **Float render targets.** The CNN passes use 4-component float intermediates.
  On GLES that needs `GL_RGBA16F`/`32F` plus `EXT_color_buffer_float`, and
  Media3's `GlObjectsProvider` may only hand out RGBA8888. If it does, the CNN
  has to be reworked or the Ultra (non-CNN) passes used alone.
- **Performance.** 25 passes per frame. The `L` CNN variant is the heavy one;
  on a phone GPU 1080p→1440p is plausible only on flagships, and 4K output will
  not hold real time. The Fast/M variant may be the only shippable one.
- **No compiler or device in the authoring loop.** Every shader change has to
  be validated visually on a phone; a wrong pass shows as green or garbage
  frames in the app's most critical feature.

## Staged plan

1. **Runtime skeleton** — one trivial pass end to end (copy with a tint), on the
   device, behind the existing toggle. Proves texture registry, lifecycle and
   output size before any real shader.
2. **Ultra chain only** — the non-CNN passes (thinning, de-aliasing, deblur).
   Cheap, no float targets, immediate visual gain.
3. **CNN x2** — only after 2 is stable, starting with the M variant, and only if
   float render targets are available.
4. **Gating** — source height, GPU class, automatic fallback to no effects, and
   a frame-time watchdog that drops the chain if it cannot keep up.

## Test plan

Every stage: 1080p source, toggle on and off, compare frames; check the log for
shader compile errors; watch dropped frames; confirm the fallback path when the
chain is disabled mid-playback.
