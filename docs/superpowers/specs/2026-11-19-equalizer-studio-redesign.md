# Equalizer Studio Total Redesign Specification

**Date:** 2026-11-19  
**Target:** `app/src/main/kotlin/com/music/echo/ui/screens/equalizer/axion/AxionEqScreen.kt`, `AxionEqViewModel.kt`, `MusicService.kt`  
**Goal:** Eliminate touch/scroll conflicts, clean up AutoEQ search, categorize presets, smarten save button, remove dead system launcher, and ensure real-time audio DSP response without playback glitches.

---

## 1. Problem Statement & Root Cause
1. **Touch vs Scroll Conflict:** Currently, faders (5/10 band) and acoustic graph occupy ~80% of a vertically scrolling screen. Swiping to scroll inadvertently moves faders. In 10-band mode, edge faders conflict with Android system edge-back gestures.
2. **AutoEQ Search Row Broken Typography:** Long label `"Profil Kalibrasi AutoEq (2.500+ Headphone)"` crushes the `"Pilih ›"` text, causing `"Pilih"` and `›` to wrap onto multiple lines awkwardly.
3. **Save Button Friction:** "Simpan Tuning Kustom Ini" button appears aggressively even when a user just tapped an existing custom profile that hasn't been changed.
4. **Preset Clutter:** Presets are dumped into a single long horizontal scroll mixing Flat, Dolby, Dirac, and genres without structure.
5. **Bloatware Feature:** "Buka Dolby Atmos / Panel Sistem HP" is a redundant launcher that clutters the UI and often fails or is unneeded.
6. **Playback Stutter on EQ Change:** `MusicService.kt` calls `player.seekTo(player.currentPosition)` whenever `activeProfile` changes, causing audio skips/stutter when faders are dragged.

---

## 2. Architecture & Redesign

### Two-Tier Tabbed Architecture
The screen is split into two focused, purpose-built tabs using `SonanceSegmentedControl`:
- **Tab 0: "Preset & AutoEQ"** (Daftar Preset & Kalibrasi)
- **Tab 1: "Equalizer"** (Bar Equalizer & Grafik Akustik)

---

### Tab 0: "Preset & AutoEQ" (Scrollable Library)
*Pure scrollable view with zero faders, making browsing effortless and completely safe from accidental slider touches.*

1. **AutoEQ Headphone Calibration Search Bar:**
   - Full-width modern search pill container:
     - Left: Magnifier Icon (`R.drawable.search`).
     - Center: Clean placeholder `"Cari kalibrasi headphone..."` or active model name (e.g. `"Sony WH-1000XM4"`) with `maxLines = 1` and `TextOverflow.Ellipsis`.
     - Right: Subtle arrow icon `›` (`Icons.Rounded.ChevronRight`).
   - Tapping opens the 2,500+ AutoEq bottom sheet.
2. **Profil Kustom Saya (Custom User Profiles):**
   - Clean list of saved profiles with active indicator dot.
   - Action to delete or manage profiles.
3. **Preset Suara Terkategori (Categorized Presets):**
   - Clean card-based sections instead of a messy horizontal row:
     - **Esensial:** Flat, Bass Boost, Treble Boost, Vocal.
     - **Genre & Karakter:** Acoustic, Rock, Jazz, Electronic, V-Shape.
     - **Profil Spasial:** Dolby Atmos (Open, Rich), Dirac HD (Cinema, Music).

---

### Tab 1: "Equalizer" (Zero-Scroll Studio Console)
*Fits 100% in a single viewport on the phone screen with NO vertical scrolling.*

1. **Respon Frekuensi Akustik (Acoustic Canvas):**
   - Header with `"RESPON FREKUENSI AKUSTIK"` on left and compact pill toggle `[5-Band | 10-Band]` on right (clean, non-wrapping).
   - Dynamic bezier curve visualizing real-time filter response.
2. **Fader Rack (Bar Equalizer):**
   - Adaptively fills available height using layout weight/constraints.
   - Safe horizontal margin so edge sliders (31 Hz and 16 kHz) do not conflict with Android system back gestures.
   - Touch drag is locked to tactile fader caps; double-tap on any band resets that band to 0.0 dB.
   - Clean typography for dB gains with proper locale formatting and monospace alignment.
3. **Bottom Action Deck:**
   - Status tag showing current tuning state (`"Tuning Kustom"`, `"Preset: Flat"`, etc.).
   - **Tombol "Simpan Profil":**
     - ONLY enabled when gains are dirty/modified (`isDirty == true`).
     - If user selects an existing custom profile and makes no changes, the button is **disabled** (greyed out/inactive).

---

### Audio Pipeline Fixes
1. **Remove `player.seekTo` in `MusicService.kt`:**
   - Real-time biquad filter updates via `dspController.applyProfile` take effect immediately on the live audio buffer without needing a seek.
   - This eliminates audio hiccups when adjusting sliders.
2. **Remove Dolby Atmos Launcher:**
   - Completely delete the "Buka Dolby Atmos / Panel Sistem HP" surface and dead intent code.
