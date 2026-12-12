# Genre Title Effects

Animated, per-genre treatment for the saga title (`Genre.stylisedText`). Explored in the
[Genre titles lab](../prototypes/README.md) (WebGL prototype). **Built** for all nine genres (API 33+);
see [Implementation status](#implementation-status) and [Editing a shader](#editing-a-shader).

## Principles (agreed during prototyping)

1. **One color drives everything.** Each effect derives its whole palette from a single text color
   (the genre `primaryColor`, or `adaptiveColor` where a screen provides one). No gradient on top.
2. **Contained in the text.** The title is one layout box, so an effect must not look like a box
   being clipped. The composable reserves headroom in layout (margin per genre, in multiples of the
   text height) and every effect fades to nothing at the box edge. Effect extents are measured
   against the text height, not the screen.
3. **Always draw with alpha, never an opaque background.** `Modifier.gradientFill` and
   `Modifier.reactiveShimmer` both draw their brush with `BlendMode.SrcAtop` over an offscreen
   layer, i.e. they recolor every non-transparent pixel. An effect that paints a background rect
   would turn into a gradient/shimmer box; one that paints only its own pixels is safe.
4. **No stacking.** Titles for the six effect genres should not also get `genreVfx` inside
   `stylisedText`, and should not get `gradientFill` from the caller (pass a `color` instead).
   `reactiveShimmer` can stay: over transparent effect pixels it is only a moving highlight.
5. **One event at a time.** Effects that fire events (Shinobi cut, Cowboy mark) are a single
   unified animation, not layers of unrelated ones.

## Per genre

| Genre | Today | Proposed | Notes |
|---|---|---|---|
| Fantasy | `levitate` + `divineAura` | Flames rising from the letters, streaks that blend into the glyphs (no outline), color from the text color. Few sparks. | Needs the most headroom (top ~1.6× text height). |
| Horror | `psychosis` (jitter + ooze) | Cold haunting in the genre's cold palette: ground fog, breath rising off letters, ghost double image, short possession glitches that tear a band sideways. Optional ectoplasm drips. | The palette is cold (`#748B97`, `#4ADEFF`), so blood-red drips clashed; red stays as a swatch. |
| Cowboy | `cowboyBurn` (full-surface "fireplace") | A freshly applied brand: letters flash white-hot and cool over ~8 s to a dark scorch; only a few thin wisps of smoke around the text. Repeats every ~11 s. | Not fire. No background, leather surface or ambient glow behind the text, only the letters, a tight bloom and the smoke. `cowboyBurn` repaints everything and hurts legibility (see `BookRecapCard` note). |
| Shinobi | `levitate` + `sakuraWind` | No backdrop, subtle smoke wisps, and a random katana cut: the blade crosses the text and the halves open like scissors (wider in the middle). The negative (white paper, black ink, speed lines) is exactly the gap between the halves, with a red edge and a faint scar that lingers. A single cut from edge to edge of the text; the y entry point, angle and side it comes from are random. (An earlier version fired 1–3 short random cuts in a row, which read as several small animations.) | Replaced earlier ink-splat and full-frame impact-frame layers, which felt like separate animations. The slit used to be an independent lens shape, now it is tied to the gap. Inspiration: high-contrast anime impact frames. |
| Crime | `vhs` + `dreamySparkle` | **Heat map** (replaces the Euphoria-style gradient): four colour blobs (yellow, light pink, violet, blue) blended mesh-style and clipped to the letters, a deep edge and a tight blue glow, 80s film grain, no glitter. See [Crime heat-map variant](#crime-heat-map-variant-prototype). | `vhs` already covers an "aged tape" look, so the aged-print idea was dropped. Watch it next to Cyberpunk (both neon). |
| Heroes | `WordArtText` extrusion + outline + `levitate` + `lightningStorm` | Keeps extrusion/outline. Adds a soft pulsing glow, halftone shading **only inside** the letters, metallic sweep, gold glints. | A square impact ring, outside halftone and speed lines around the title were tried and rejected. |
| Cyberpunk | `glitch` + `crtScreen(Dream)` | **A VHS tape on a CRT**: interlaced scanlines, per-line wobble, a tracking bar rolling up the screen, RGB channel bleed, static and glitch bursts. Optional CRT screen rectangle filling the layout box. | The first prototype felt too weak. Entry: the signal locks in while a beam walks down the text. |
| Space Opera | `crtScreen(Element)` | **A phosphor monitor**: RGB triads, scanline gaps, light tube curvature, a refresh bar rolling down, twinkling stars and a sweep of light. Optional CRT screen rectangle. | Entry: a TV power-on line that opens to the text height. |
| Punk Rock | ransom note + `chromaticAberration` + `glitch` | **Unchanged.** Optional: xerox grain. | Already covers the idea; it just must follow rules 3-4. |

## Interaction (prototyped)

**Design rule: the touch must be nearly invisible, an Easter egg.** Nothing marks where the finger is (no ring, no spark, no visible lens rim). The effect only shows as the text itself reacting. The titles can react to touch. The prototype feeds the shader the finger position, its velocity and a
short fading trail of recent positions.

| Genre | Interaction |
|---|---|
| Shinobi | Fruit-Ninja style: while dragging, a blade trail follows the finger; on release the cut plays along the gesture (direction and place), still edge to edge. Only a mostly horizontal, long enough drag that starts on the text counts, otherwise it is a scroll. |
| Cowboy | Smoke is pushed by the finger velocity and appears where it passes; the letters re-heat where touched. |
| Fantasy | Only the flames above the text lean and heat up near the finger (the base stays still), as if the fire senses the presence. No extra sparks. |
| Crime | Letters and gradient deform like liquid around the trail and relax slowly. |
| Horror | A very light magnification and a small clearing of the fog around the finger, no visible rim. |
| Heroes | A tap fires a punch; the glow lights up where the finger passes. |

The prototype also has Cyberpunk, Space Opera and Punk Rock tabs. They reproduce what the app already
does (with stand-in fonts) so the interaction can be tried there too: Cyberpunk, slices of text jump and
the RGB channels split only around the finger; Space Opera, the sweep of light follows the finger with a
very light lens warp; Punk Rock, ransom-note letters drift away and tilt slightly when the finger nears.
The Punk Rock tab renders its cut-out letters on a 2D canvas (per-letter font, case, tile colour, tilt)
and feeds it to the shader as a colour texture.

Compose notes: observe the pointer in `PointerEventPass.Initial` **without consuming**, so scroll,
`clickable` and pagers keep working (the saga detail title is already clickable). Keep the state in a
holder read in the draw phase, not in recomposition. Gate the Shinobi cut on: the drag starts inside the
effect box, is mostly horizontal (about < 55 degrees) and longer than about 30% of the text width,
otherwise it is a scroll. Pair the cut with the genre `vibrationPattern` haptics. Add an `interactive`
parameter, off by default, on only for hero titles (`HeroHeader`, `SagaDetailInitialView`, `StorySheet`),
and soften it with the system reduce-motion setting. Discoverability needs a hint (for example a one-time
sheen when the screen opens); the effect has to look good without interaction anyway.

## Entry animations

*Prototyped in the lab: each tab plays its entry when opened, with a "Reproduzir entrada" button and a switch to turn it off. The pointer interaction only turns on after the entry and the ignition finish. In the prototype the handwriting reveal is approximated by a pen sweeping left to right (outline first, fill behind it); in the app it is the real `HandwrittenText`.*

Today only two titles have an entry animation: Fantasy and Crime use `HandwrittenText` (a handwriting
reveal of the glyph outlines, 3.8 s by default, with a shadow that fades in after `onAnimationFinished`).
`TypewriterText` / `SimpleTypewriterText` exist but are used for body text (terminal pages, story beats,
chat), not for titles. The new effects should keep those entries and treat them as the *birth* of the
effect, not replace them.

Proposed sequence: **entry animation, then the effect ignites** (a ramp of about 1 s). Interaction is
enabled once the effect is lit.

| Genre | Entry | Then |
|---|---|---|
| Fantasy | Ignition, like the Cowboy mark: the letters appear white-hot with a small press, the fire bursts in a flare and settles. Replaces the handwriting reveal for this genre | Steady fire |
| Crime | Existing handwriting reveal | The iridescent gradient floods the letters, glitter starts |
| Cowboy | The brand press itself (heat starts at the first frame) | Cools, wisps leave |
| Shinobi | Handwriting reveal in white ink, like Crime | The red floods the letters, smoke appears, first cut after a few seconds |
| Horror | Materializes out of the fog with a flicker | Ghost double, breath and glitches |
| Heroes | A slam: scale-in with the impact pulse | Glow settles |
| Cyberpunk | Typewriter or decode (random glyphs resolving) with glitch | Neon, scanlines and glitch bursts |
| Space Opera | Typewriter, like the terminal boot, then phosphor power-on | Gradient, stars, sweep |
| Punk Rock | Letters slap in one by one in stop motion | Ransom-note jitter |

Technical notes:
- The effect must not depend on how the text is drawn. Capture the composable's final frame
  (`rememberGraphicsLayer()` + `GraphicsLayer.toImageBitmap()`, or draw the glyph path into a bitmap) once
  the entry finishes, then build the mask and the small field from that bitmap. This keeps custom fonts
  and `HandwrittenText` outlines exact, and works for typewriter text too. Check that the Compose version
  in the project has `GraphicsLayer.toImageBitmap()`.
- Reserve the margin (headroom) in layout from the first frame, so the layout does not jump when the
  effect starts.
- Entries play once per appearance and only when the caller asks for animation (hero titles). In lists
  and repeated screens skip the entry and go straight to the lit state (or no effect), as `isAnimated`
  already does for `HandwrittenText`.
- Below API 33 the entry animations still work (handwriting and typewriter are not AGSL), so the
  fallback for Fantasy and Crime stays the handwriting reveal plus shadow and shimmer. Fantasy loses the
  handwriting only on API 33+, where the ignition replaces it.
- Phase 2: let the effect follow the entry (flames growing from the strokes as they are written). It
  needs the mask and the field per frame, so it is more expensive; start with the sequential version.

## Note on the CRT screen rectangle (Cyberpunk, Space Opera)

**In the app it is off** (`opts.x = 0` in `TitleFxConfig`): a blurred dark panel behind the title read badly
over the hero art, so the title is only the letters and their effect. The lab keeps the switch.

The optional screen rectangle paints the layout box (rounded corners, vignette, scanlines). It is the one
place where an effect draws a surface on purpose, which goes against rule 3 (draw only what you paint). It
must stay a flag, and it must not be combined with `gradientFill`, which would tint the whole rectangle
through `SrcAtop`. With it off, the scanlines and phosphor only show on the letters and their glow.

## Known gotchas in the current code

- `gradientFill` also drops opacity to 0.90 and recolors outlines/extrusion (already visible on
  Heroes' white outline). Call sites combining it with `stylisedText`: `HeroHeader.kt` (`heroTitleOverlay`),
  `SagaDetailInitialView.kt` (two places). `reactiveShimmer` is also used on `HeroHeader.kt:190`, `StorySheet.kt`.
- `ChaptersGalleryContent.kt` passes `.genreVfx(genre)` into `stylisedText`, which already applies it
  internally, so the effect runs twice.
- `genreVfx` is also used on icons (`CosmicBook`, `BookReader`, `ReviewIntroAnimationPage`,
  `SectionLoading`) and as `themeVfx` (Horror police tape). Cowboy's `cowboyBurn` and Horror's
  `psychosis` repaint the whole surface there too. Icon effects are a second phase; the same mask
  approach works with the icon alpha as the mask, but needs a "lite" variant at 50–80 dp.
- Fonts come from remote config as URLs (`headerFontUrl`), so the prototype used Google Fonts
  stand-ins. The prototype has a file input to load the real font file.

## Implementation notes (for Compose)

- Needs `RuntimeShader` (AGSL, API 33+). The project `minSdk` is 27, so a fallback is required.
  **Decision:** below API 33 the title is a simple styled text: the genre font plus simple modifiers
  (for example `Shadow`) and the `reactiveShimmer` animation on top. No `genreVfx`, no Canvas
  re-implementation of the effects; everything else is left to AGSL. The existing code already follows
  this pattern (`Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU` in `CrtScreen.kt`, `Filters.kt`,
  `HeatHaze.kt`), so Cyberpunk, Space Opera and Punk Rock keep their current behavior.
- The text mask comes from the same `TextLayoutResult` `WordArtText` already uses; a small
  precomputed field (text smeared along one direction, wide glow, tight halo) feeds the shader and is
  rebuilt only when the text changes.
- Stop animating with `rememberLifecycleAnimationsActive()`; consider a static first frame for
  list items.

## Implementation status

Done: all nine genre titles (API 33+), in `ui/components/titlefx/` plus
`assets/genre_title_<genre>.agsl`. Checked on a device (2026-10-16) frame by frame against the lab:
entry, the effect over several seconds, and touch.

- `stylisedText(..., color, interactive, playEntry)` picks `GenreTitleFx` when `Genre.usesTitleFx()`;
  otherwise (or if the shader cannot be built) the old styled text without `genreVfx`.
- Shaders are the lab's GLSL ported to AGSL and made **emissive**: output is premultiplied light on a
  transparent layer (`finish()`), `boxMask()` fades everything to nothing at the composable's bounds, so
  the title sits on any background. Background colours and the debug box from the lab are gone.
- `GenreTitleFx` is a custom `Layout` that reserves the per-genre margin (pad t/b/s x text height),
  measures with `TextMeasurer` (shrinks up to 8x to fit two lines), draws the white-on-black mask
  with `CanvasDrawScope`, builds the small field bitmap on the CPU (`TitleFxField.kt`, port of
  `buildField`) and draws through a `Paint` with the `RuntimeShader` (`mask` and `field` as
  `BitmapShader` children). Clock: `withFrameNanos`, ~30 fps, paused with
  `rememberLifecycleAnimationsActive()`.
- Events and touch live in `TitleFxState` (cowboy brand every 11 s, shinobi cut every 7 s after the
  entry, drag cut on release, heroes tap punch, 8-point finger trail). Touch is observed in the
  `Initial` pass without consuming, so scrolling parents keep working. Only hero titles pass
  `interactive = true`.
- Call sites: `gradientFill` **and `reactiveShimmer`** are applied only when `!genre.usesTitleFx()`
  (`HeroHeader.kt` x2, `SagaDetailInitialView.kt` x2, `StorySheet.kt`). Both draw with `SrcAtop`, so over the emissive
  layer they recolour the glow, halftone and ghost pixels too (Heroes looked flat blue, Horror lost its
  pale letters). The duplicate `genreVfx` in `ChaptersGalleryContent.kt` is gone.
- Cyberpunk and Space Opera are the lab's VHS and phosphor shaders without the CRT screen. Punk Rock
  draws its ransom-note tiles on the CPU (`RansomNotePainter.kt`, port of `paintRansom`/`ransomStep`):
  a mask and a colour layer (`uCol`) repainted on a new 5 s identity, the 2 fps jitter, each letter of
  the entry, or when the finger pushes the tiles. Tile fonts are the genre header font plus system faces.
- The mask fill is drawn with an explicit `drawStyle = Fill`: `drawText` keeps the previous call's
  `Stroke` otherwise, and every title was only an outline.
- Extents in the field (glow, halo, smear) are measured per text line, so a title wrapped on two lines
  keeps the lab's glow size. A word is never broken between letters; the font shrinks instead.
- Palettes (`TitleFxPalette.kt`) derive from the title colour; Crime, Heroes, Cyberpunk and Space Opera
  use the remote `colorPalette` when it has enough entries, like the lab did with the app's own colours.
- A title can take a colour of its own (`stylisedText(color = ...)`; the character screen passes the
  character's). Fantasy, Horror, Cowboy, Shinobi and Punk Rock derive their whole palette from it.
  Crime, Heroes, Cyberpunk and Space Opera use the remote genre palette, so for them an explicit colour
  turns the hue of that palette toward the colour's (`TitleFxPalette.turnedToward`: same saturation and
  lightness, the halo stays). With no colour passed (every saga title) nothing changes.
- Fake bold (`stroke`) is 0 for Cyberpunk, Space Opera and Punk Rock: their header fonts are already
  heavy, and the extra ink saturated the halo.

Deviations / not done yet:
- Horror never compiled until 2026-10-16 (a second `cov` declared by the port script; now `fxCov`), so
  before that it always showed the simple title. Check logcat for `Title effect shader ... failed` after
  any shader change.
- Tweaks made after the lab was published (Fantasy white letters and flames fading behind them, Crime
  less white, stronger touch on Fantasy/Horror/Cowboy/Crime/Heroes) live in the repo lab
  (`docs/prototypes/genre-titles/genre-titles.html`); the published artifact is older.
- The entry animation does not follow `HandwrittenText`'s own writing; the shader draws its own
  handwriting/ignition. Letter bounds are estimated (72% of the layout height) for the margins.
- Icon `genreVfx` replacements are still phase two.

## Using it in code

- Call `genre.stylisedText(text, modifier, fontSize, color, interactive, playEntry)`; do not call
  `GenreTitleFx` directly. `Genre.usesTitleFx()` says whether the genre gets the AGSL title (API 33+
  and a genre with a config in `titlefx/TitleFxConfig.kt`).
- **Never put `gradientFill` on the modifier when `genre.usesTitleFx()`**: the shader draws its own
  colour and a gradient over the composable would tint the whole box. Pass the colour with `color`
  and apply the gradient only to the fallback and to genres without the effect (see `HeroHeader.kt`,
  `SagaDetailInitialView.kt`). The same goes for `reactiveShimmer`.
- Do not add `genreVfx` on top of these titles; the effect replaces it. Icon VFX is a separate thing.
- `interactive = true` only for hero titles (touch easter egg); lists and cards leave it off.
- The composable reserves a per-genre margin around the letters (pads in `TitleFxConfig`, in text
  heights); the effect fades out inside it. Account for that extra space in layouts.
- Shader failures are caught (`createTitleShader`) and fall back to the simple title; look for
  `Title effect shader ... failed` in Timber.

## Editing a shader

The shaders are written and tuned in the browser lab, then converted:

1. Edit the `FS_*` template literals in `docs/prototypes/genre-titles/genre-titles.html` (`FS_FIRE` is
   the Fantasy shader) and open the file in a browser to see the result.
2. Run `python3 scripts/genre-titles/port_agsl.py`. It reads the lab and rewrites
   `app/src/main/assets/genre_title_<genre>.agsl` (`--only CYBER,SPACE` rewrites just those): GLSL to AGSL (`vecN` to `floatN`, `texture2D` to the
   child-shader helpers `sM`/`sS`), the emissive model (transparent background, `finish()` outputs
   premultiplied light, `boxMask()` fades to nothing at the box edge), grain gated by luminance.
   `scripts/genre-titles/boxmask.glsl` is the box-fade snippet it injects.
3. Build and run on an API 33+ device. AGSL compiles at runtime, so a typo shows up only there (log:
   `Title effect shader ... failed`, and the title falls back to plain text).

Do not hand-edit the `.agsl` files: the next conversion overwrites them. Uniforms and their units
(`uBox`, `uFw`, `uPtr`, `uTrail`, `uCut`, entry/event times) are set in `titlefx/GenreTitleFx.kt` and must
match the lab's `frame()` function.

## Crime heat-map variant (prototype)

Tab "Crime · mapa de calor" in the lab (`FS_CRIMEHEAT`), next to the current Crime tab with a split view and
36 / 24 / 14 dp size presets (density 2.75). Nothing is ported to AGSL yet. Reference: the Spotify 2026 Wrapped title.

**Look.** Four large soft blocks of the Crime palette (pale mint `#7FFFEE`, primary `#E91E63`, light pink `#FF6B9D`,
violet `#9B5DE5`) warped by two-octave smooth noise and drifting slowly, in text-height units so the same 3-4
blocks span the word at any size, clipped to the sharp letter mask. Around it: a deep violet edge (`#2A0F5E`, palette[0]
darkened to `#2A0F5E`, a saturated violet) from the field's tight halo with a wide falloff so it reads as a soft glow, a violet glow (`#8F5BEA`) from the field's wide blur, film grain over all of it. No glitter. The touch
warp is the current Crime's (mask, field and gradient all sampled at the warped coordinates).

**Font.** Crime's header font (VelomiJuice) is a thin brush script with one weight, so the weight is part of the
legibility problem: hairline joins disappear at 14 dp, and the app's fake bold (`stroke` 0.035) is not enough for a
gradient fill separated by an edge. 0.055 reads clearly at 14 dp; 0.08 starts to fill the counters of `a` and `d`.

**What hurts legibility at 14-24 dp (checked in the lab, not on a phone):**

| Setting | Result |
|---|---|
| Edge off or very thin (width 0) | Worst. The violet and pink blocks melt into the violet glow. The edge is what makes the title readable. |
| Grain 0.15 and above | Noise shows inside the glow; at 0.25 the title looks muddy. Keep it at or below 0.08. |
| Glow radius 2.2x | Fine while the edge is on, the haze just gets bigger. It stops being fine without the edge. |
| Gradient contrast 0 / brightness floor 0 | Hue-only blocks still read because of the edge; the floor mostly protects the violet block. |
| Weight 0 to 0.035 | Thin script strokes, weakest at 14 dp. |

**Recommended values** (lab defaults): grain 0.07, glow strength 0.9 with radius 0.4x (the first 1.0x was too big), edge opacity 0.9, edge width 0.5
(halo threshold 0.4, falloff 0.75) with softness 1.6x, gradient contrast 1.0, brightness floor 0.30, extra weight (stroke) 0.055,
fake italic 0 (the script is already slanted). Grain at card size and below could go to about 0.04.

**What the port needs.** The lab shader draws the title on an opaque dark background; the app's shaders are emissive
(premultiplied light on transparency), and a dark edge is subtraction, so the Crime heat-map `finish()` has to output
the edge as alpha-composited dark colour (not additive), over a transparent layer, still faded by `boxMask()`.
Texture taps: the mask (1, sampled at the warped coordinate), the field (1, same coordinate) and a second sample of
the field at the unwarped coordinate for the handwriting entry; no extra blur passes at draw time, since glow and
edge come from the existing CPU field (`TitleFxField.kt`). The field for this variant needs a smaller smear
(`smearLen` about 0.02) and a glow and edge radius that scale with the text height, so `TitleFxConfig` gets new
radius fields. Still API 33+ only, like the other titles. Cost is in the noise: two `sn` fields for the warp, one
for the blocks, two `fbm` for the liquid warp (the current Crime also does them), so it is comparable to today's Crime.

**Round 2 (feedback):** glow radius cut from 1.0x to 0.4x, block transitions widened (each colour now blends over about half the range instead of a narrow band) and the edge changed from a near-black ring to a saturated violet with a wide falloff. Re-checked at 14 and 24 dp: still readable.

**Round 3:** the gradient looked weak because the blocks were not ordered like a heat map (mint, hot pink, light pink, violet) and the brightness floor washed colours towards white. Now ordered hot to cool (mint, light pink, hot pink, violet), the floor scales brightness instead of mixing white, and saturation is boosted by 18%. All four blocks show up over time. The Crime palette has only one cool bright colour (mint) and otherwise pinks and violets, so it will never be as varied as the Spotify reference (orange/yellow, green, violet).

**Round 4 (Remote Config colours only):** blocks are mint `#7FFFEE`, light pink `#FF6B9D`, `#E91E63`, `#C2185B`; the shadow/edge is palette[0] `#1A0F2E` and the glow is palette[last] `#7FFFEE` (strength 0.6). Earlier rounds used a violet `#9B5DE5` (and derived glow/edge colours) that is not in the remote palette, so the notes above that say "violet" refer to those rounds. Result: reads as 80s neon, still legible, but the letters are mostly pink and the gradient varies less.

**Round 5 (extended palette test):** the lab has a palette selector for this tab: Remote Config (current), "Quente → violeta" (adds `#FFE066` yellow, `#FF8A3D` orange, `#9B5DE5` violet), "Neon psicodélico" (adds `#FFE066`, `#9B5DE5`, `#3A86FF` electric blue) and "Referência Spotify" (outside the Crime identity, for comparison only). Nothing is in Remote Config yet; if one is approved, the new colours have to be added to `crime_visual_config.colorPalette` (the app reads colours by index, so appending is safe, but check what else reads the Crime palette, e.g. gradients and cards, before publishing).

**Round 6 (blending):** the gradient was a chain of `mix` steps over one noise value, so colours switched in bands and, in thin strokes, per letter. It is now a mesh-style gradient: four colour blobs drift across the word and each pixel is the weighted average of all four (Gaussian weights, wide overlap), warped by smooth noise and by the touch. Colours always blend into their neighbours. Cost: four `exp` per pixel instead of a noise-driven ramp, so no extra texture taps.

**Chosen by the user (round 7), now the lab defaults:** palette "Neon psicodélico" (blocks `#FFE066` `#FF6B9D` `#9B5DE5` `#3A86FF`, glow `#5B8CFF`, shadow `#1A0F2E`), grain 0.15, glow strength 0.6, glow radius 0.3x, edge opacity 0.9, edge width 0, edge softness 0.5x, gradient contrast 1.0, brightness floor 0.40, fake italic 0.10, extra weight (stroke) 0.06. These supersede the "recommended values" above. Re-checked at 36, 24 and 14 dp: still readable. It goes against two findings from round 1 (thin edge and grain of 0.15 or more hurt readability); it works here because the glow is now small (0.3x) and the gradient is bright, so the letters no longer sit on a big violet haze. Grain 0.15 is visible inside the glow at 14 dp. The new colours (`#FFE066`, `#9B5DE5`, `#3A86FF`) are not in Remote Config yet.

**Implemented (round 8, not yet run on a device):** `FS_CRIMEHEAT` is what `port_agsl.py` now writes to `genre_title_crime.agsl` (the lab's older `FS_CRIME` stays for comparison and is not ported). The heat-map shader composes premultiplied layers (glow, edge, letters) so the title is drawn over a transparent layer, unlike the other shaders' purely additive output; the two lab-only lines that composite over the lab's background are removed by the script. Kotlin: `TitleFxConfig` has `glowK`, `haloK`, `skew` and `heat` (settings for `uHM`/`uHM2`), `buildTitleField` takes the two radius multipliers, `buildTitleMask` skews the mask, `paletteCrime` reads the extended remote palette.

**Remote Config palette (Crime `colorPalette`, 9 entries, appended):** `#1A0F2E #3D1B5C #C2185B #E91E63 #FF6B9D #7FFFEE` + `#FFE066` (yellow, index 6) + `#9B5DE5` (violet, 7) + `#3A86FF` (blue, 8). The title reads: blocks = [6], [4], [7], [8]; edge = [0]; glow = [8] lightened. With only 6 entries it falls back to mint, light pink, hot pink and pink blocks with a mint glow; with fewer than 6 it derives the colours from the title colour. Other screens that read the Crime palette get three more colours at the end (and `.last()` becomes the blue); the user accepted that.
