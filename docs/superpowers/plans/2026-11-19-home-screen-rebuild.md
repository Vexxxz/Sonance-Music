# Sonance Home Screen Rebuild Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Completely rebuild `HomeScreen.kt` into a modern, tactile, interactive, and anti-slop music hub, purging wireframe watermarks and fake audiophile badges while integrating Mood Pills, a 2x3 Speed Dial grid, an editorial spotlight hero card, and clean horizontal shelves.

**Architecture:** Refactor `HomeScreen.kt` in Jetpack Compose to orchestrate contextual header, interactive filter pills, 2x3 speed dial, vinyl spotlight card, and curated shelves backed by `HomeViewModel` and `PlayerConnection`.

**Tech Stack:** Kotlin, Jetpack Compose (Material3 Expressive), Coil3, Coroutines/Flow, Hilt, Media3/ExoPlayer.

**Spec:** `docs/superpowers/specs/2026-11-19-home-screen-rebuild-design.md`

## Global Constraints
- Strictly zero em dashes (`—`) in code comments and user-facing copy.
- Git author strictly `Vexxxz <yahya.daputra@gmail.com>`. Zero co-author or AI attribution tags.
- Retain all playback queues, long-press context menus (`SongMenu`, `AlbumMenu`, `YouTubeSongMenu`, etc.), and navigation endpoints.
- No regression on pull-to-refresh or pagination loading.

## Review Focus
1. When offline or during initial cold start, empty shelves must gracefully show shimmer or clean empty states without crashes.
2. Speed Dial must handle between 0 to 6 items without layout clipping or misalignment.
3. Mood chips must update selected visual state immediately upon click with tactile haptic feedback.
4. Editorial Spotlight card must toggle play/pause accurately when the featured track is currently playing.
5. All navigation actions (History, Settings, Album, Artist, Playlist) must navigate correctly without breaking the back stack.

---

### Task 1: Clean Atmosphere Header & Interactive Mood Pills
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/HomeScreen.kt`

- [ ] Remove `ThematicBackgroundWatermark` import and composable call.
- [ ] Implement natural time greeting ("Selamat Pagi", "Selamat Siang", "Selamat Sore", "Selamat Malam") without buzzwords.
- [ ] Retain History and Settings circular buttons with clean styling.
- [ ] Add `HomeMoodPills` composable displaying chips: "Semua", "Santai", "Fokus", "Energi", "Rilis Baru".
- [ ] Connect mood chips to interactive state with tactile click and haptic feedback.

### Task 2: Implement 2x3 Speed Dial Grid
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/HomeScreen.kt`

- [ ] Extract speed dial items from `speedDialItems` or `keepListening` (up to 6 items).
- [ ] Build a 2-column grid displaying compact cards (height ~56dp, rounded 10dp).
- [ ] Render 56dp square artwork on the left, max 2 lines title + subtle artist on the right.
- [ ] Add 1-tap playback on click and long-press menu integration.

### Task 3: Build Editorial Spotlight Hero Card
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/HomeScreen.kt`

- [ ] Redesign the hero section into a clean vinyl-inspired spotlight card.
- [ ] Display "Rekomendasi Hari Ini" badge (clean, subtle border without glowing green/gold buzzword tags).
- [ ] Remove fake telemetry labels ("FLAC 24/96", "Bit-Perfect DSP").
- [ ] Prominent circular play button displaying play/pause icon in sync with `playerConnection.isEffectivelyPlaying`.
- [ ] Add reactive touch scale on press.

### Task 4: Reorganize Curated Shelves & Purge Legacy Framing
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/HomeScreen.kt`

- [ ] Streamline section headers using clean Indonesian typography ("Lanjut Dengar", "Pilihan Cepat", "Favorit & Arsip", "Mix Komunitas").
- [ ] Standardize shelf item spacing (14dp) and card corner radius (14dp).
- [ ] Ensure pagination loading (`loadMoreYouTubeItems`) and pull-to-refresh continue working seamlessly.

### Task 5: Compilation, Deployment & Device Verification
**Files:**
- Test / Verify: Device `095392534E002851`

- [ ] Run `./gradlew assembleArm64FossDebug` to verify compilation.
- [ ] Install APK to device using `adb install -r -d`.
- [ ] Launch `MainActivityAlias` and capture screenshot with `screencap`.
- [ ] Verify visually that the watermark is gone, layout is clean, and interactive elements render properly.
- [ ] Commit all changes with author `Vexxxz <yahya.daputra@gmail.com>`.
