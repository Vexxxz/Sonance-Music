# Sonance Main Player Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign the Main Player (`Player.kt`) into a bespoke Sonance acoustic soundstage with prominent hardware audio telemetry, living artwork with chromatic bloom, precision dual-speed scrubbing, tactile industrial transport controls, and a bespoke Sonance 3-dots sheet.

**Architecture:** Dismantle the legacy Echo layout inside `BottomSheetPlayer` by integrating previously orphan components (`SonanceArtwork.kt`, `SonanceScrubber.kt`), introducing a dedicated `SonanceTelemetryCapsule`, and recomposing transport controls into an industrial soundstage console bound to `LocalSonancePalette`.

**Tech Stack:** Jetpack Compose, Kotlin, Media3 ExoPlayer, Coil3, Sonance Design Tokens (`LocalSonancePalette`, `SonanceTypography`, `SonanceShapes`).

**Spec:** `SONANCE_MEMORIES.md` and `DESIGN.md`.

## Global Constraints

- Application ID strictly preserved: `echo.music.iad1tya`.
- Media3 ExoPlayer playback engine, decoders, buffer pipelines, and DSP strictly untouched.
- Room database schemas and DataStore keys strictly untouched.
- Song vs Video toggle strictly PRESERVED.
- Music Flow strictly REMOVED.
- Anti-Slop Rule R-02: Zero em dashes (`—`) in UI copy, strings, or comments (use colons, hyphens, or parentheses).
- 100% adherence to active palette colors via `LocalSonancePalette.current`.

## Review Focus

1. Play/Pause state desynchronization during rapid toggling between Song and Video views.
2. Dual-speed scrubber seek cancellation when dragging outside touch bounds.
3. Audio quality telemetry fallback when ExoPlayer live track format is temporarily null during track transition.
4. Color contrast compliance on high-emphasis title and telemetry badge across all 5 themes.
5. Bottom sheet clipping on devices with navigation gesture bars or display cutouts.

---

### Task 1: Prominent Hardware Audio Quality Telemetry Capsule

**Files:**
- Create: `app/src/main/kotlin/com/music/echo/ui/player/SonanceTelemetryCapsule.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/player/Player.kt`
- Test: `app/src/test/kotlin/com/music/echo/playback/AudioQualityClassificationTest.kt`

**Interfaces:**
- Consumes: `AudioQualityClassifier.classify(liveFormat, formatEntity, isAddonSource)` -> `AudioQualityInfo(tier, formattedText, codec, bitDepth, sampleRate)`
- Produces: `@Composable fun SonanceTelemetryCapsule(qualityInfo: AudioQualityInfo, dacState: DacDeviceState, modifier: Modifier)`

- [ ] **Step 1: Write unit test validating telemetry formatted output**
Verify existing `AudioQualityClassificationTest` covers FLAC, ALAC, OPUS, AAC, and Bit-Perfect DAC classifications.

- [ ] **Step 2: Run test to verify it passes**
Run: `gradlew.bat :app:testUniversalFossDebugUnitTest --tests com.music.echo.playback.AudioQualityClassificationTest`
Expected: PASS

- [ ] **Step 3: Implement `SonanceTelemetryCapsule`**
Build a hardware capsule component displaying:
- Tactile capsule container (`palette.card`, hairline border `palette.border`, rounded 8dp).
- Active quality tier indicator dot (Emerald for Lossless, Amber for Aura, Frosted Slate for Standard).
- Bold monospace format metrics: `FLAC 24-bit / 96 kHz` or `OPUS 160 kbps` with `Bit-Perfect` badge if DAC is connected.
- Zero em dashes in all labels.

- [ ] **Step 4: Verify component compilation and theme binding**
Ensure capsule consumes `LocalSonancePalette.current`.

- [ ] **Step 5: Commit**
```bash
git add app/src/main/kotlin/com/music/echo/ui/player/SonanceTelemetryCapsule.kt
git commit -m "feat(player): add SonanceTelemetryCapsule for hardware audio display"
```

---

### Task 2: Integrate `SonanceArtwork` Living Soundstage

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/player/Player.kt`
- Reference: `app/src/main/kotlin/com/music/echo/ui/component/SonanceArtwork.kt`

**Interfaces:**
- Consumes: `SonanceArtwork(artworkUrl, isPlaying, bloomColor, enableMicroTilt)`
- Produces: Integrated living soundstage replacing legacy flat image pager in `BottomSheetPlayer`.

- [ ] **Step 1: Locate legacy album art pager in `Player.kt`**
Identify the legacy carousel and gesture pager containers around lines 1800-2000.

- [ ] **Step 2: Wire `SonanceArtwork` into the soundstage**
- Replace the legacy static image box with `SonanceArtwork`.
- Bind `artworkUrl = currentSong?.thumbnailUrl ?: metadata?.thumbnailUrl`.
- Bind `isPlaying = effectiveIsPlaying`.
- Bind `bloomColor = palette.accent`.
- Ensure Song vs Video toggle works: when `selectedOption == PlayerPillOption.VIDEO`, show video container; when `SONG`, show `SonanceArtwork`.

- [ ] **Step 3: Verify micro-tilt and bloom behavior**
Ensure `SonanceArtwork` renders with 1dp hairline border (`palette.border`) and smooth spring snap-back.

- [ ] **Step 4: Commit**
```bash
git add app/src/main/kotlin/com/music/echo/ui/player/Player.kt
git commit -m "feat(player): wire SonanceArtwork living soundstage into BottomSheetPlayer"
```

---

### Task 3: Integrate `SonanceScrubber` Precision Timeline

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/player/Player.kt`
- Reference: `app/src/main/kotlin/com/music/echo/ui/component/SonanceScrubber.kt`

**Interfaces:**
- Consumes: `SonanceScrubber(positionMs, durationMs, onSeek, activeColor, inactiveColor, thumbColor)`
- Produces: Seamless dual-speed precision scrubbing replacing `when (sliderStyle)` in `Player.kt`.

- [ ] **Step 1: Replace legacy slider blocks in `Player.kt`**
Remove `SliderStyle.DEFAULT`, `SliderStyle.WAVY`, `SliderStyle.SLIM` slider blocks around lines 2045-2200.
Replace with `SonanceScrubber`:
```kotlin
SonanceScrubber(
    positionMs = sliderPosition ?: effectivePosition,
    durationMs = duration,
    onSeek = { targetMs ->
        sliderPosition = null
        playerConnection.player.seekTo(targetMs)
    },
    modifier = Modifier.fillMaxWidth().padding(horizontal = PlayerHorizontalPadding)
)
```

- [ ] **Step 2: Wire time text and countdown**
Ensure elapsed and remaining time labels use `SonanceTypography.LabelSmall` with `palette.textMedium`.

- [ ] **Step 3: Verify dual-speed vertical dragging and haptic ticks**
Verify precision dilation (4dp to 8dp) on touch and 1x/0.5x/0.25x micro-stepping.

- [ ] **Step 4: Commit**
```bash
git add app/src/main/kotlin/com/music/echo/ui/player/Player.kt
git commit -m "feat(player): wire SonanceScrubber precision dual-speed acoustic timeline"
```

---

### Task 4: Recompose Transport Controls into Industrial Soundstage Console

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/player/Player.kt`
- Reference: `app/src/main/kotlin/com/music/echo/ui/component/ReactiveTouchLoop.kt`

**Interfaces:**
- Consumes: `LocalSonancePalette.current`, `Modifier.reactiveTouchLoop()`
- Produces: Modernized transport deck with tactile feedback, high contrast indicators, and consistent button hierarchy.

- [ ] **Step 1: Recompose the 5-button transport row**
- Primary Play/Pause: 72dp tactile circular instrument button with `palette.accent` fill, high contrast icon, and bouncy spring press.
- Skip Prev / Next: 52dp tactile secondary squircle buttons with `palette.card` background and hairline border (`palette.border`).
- Shuffle & Repeat: 44dp utility buttons with active dot indicators in `palette.accent`.

- [ ] **Step 2: Bind `reactiveTouchLoop` with dynamic theme accent**
Replace any hardcoded `SonanceColors.AudioGreen` with `palette.accent`.

- [ ] **Step 3: Connect all existing playback actions**
Ensure cast, mute, sleep timer, playback state, and seek back/forward 10s handlers remain 100% operational.

- [ ] **Step 4: Commit**
```bash
git add app/src/main/kotlin/com/music/echo/ui/player/Player.kt
git commit -m "feat(player): recompose transport controls into Sonance industrial soundstage"
```

---

### Task 5: Bespoke Sonance 3-Dots Action Sheet

**Files:**
- Create: `app/src/main/kotlin/com/music/echo/ui/player/SonancePlayerMenuSheet.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/player/Player.kt`

**Interfaces:**
- Consumes: Current track `MediaMetadata`, `PlayerConnection`, `NavController`, `LocalSonancePalette`
- Produces: `@Composable fun SonancePlayerMenuSheet(onDismiss: () -> Unit, ...)` replacing legacy `OldPlayerMenu` / `PlayerMenu`.

- [ ] **Step 1: Build `SonancePlayerMenuSheet`**
- Top drag handle (4dp x 32dp, `palette.border`).
- Header with track thumbnail, title, artist, and audio quality badge.
- Grid/List of acoustic actions:
  - Add to Playlist
  - Equalizer / DSP
  - Sleep Timer
  - View Album / View Artist
  - Share Track
  - Download / Offline Cache
- Every action item wrapped with `reactiveTouchLoop` and styled with `palette.textHigh` and `palette.card`.

- [ ] **Step 2: Wire into `MoreActionsButton` in `Player.kt`**
Replace call to legacy `PlayerMenu` with `SonancePlayerMenuSheet`.

- [ ] **Step 3: Commit**
```bash
git add app/src/main/kotlin/com/music/echo/ui/player/SonancePlayerMenuSheet.kt app/src/main/kotlin/com/music/echo/ui/player/Player.kt
git commit -m "feat(player): implement bespoke SonancePlayerMenuSheet replacing legacy menu"
```

---

### Task 6: Comprehensive Verification & Quality Gate

**Files:**
- Check: All modified player files.

- [ ] **Step 1: Execute Unit Tests**
Run: `gradlew.bat :app:testUniversalFossDebugUnitTest`
Expected: BUILD SUCCESSFUL with 100% green tests.

- [ ] **Step 2: Anti-Slop R-02 Scan**
Scan for any em dash (`—`) characters in the player files.
Ensure 0 em dashes found.

- [ ] **Step 3: Verify Invariants**
- Song vs Video toggle works.
- Music Flow is completely removed.
- Audio playback engine, Room DB, and DataStore are untouched.
