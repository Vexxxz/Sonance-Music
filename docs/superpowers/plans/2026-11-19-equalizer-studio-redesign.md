# Equalizer Studio Redesign Implementation Plan

**Spec:** `docs/superpowers/specs/2026-11-19-equalizer-studio-redesign.md`  
**Git Author:** `Vexxxz <yahya.daputra@gmail.com>`  
**Constraint:** DO NOT BUILD YET until user explicitly gives instructions to build.

---

### Task 1: Fix Playback Audio Stutter on EQ Parameter Change
- **File:** `app/src/main/kotlin/com/music/echo/playback/MusicService.kt`
- **Details:**
  - Locate `eqProfileRepository.activeProfile.collect` around lines 820-833.
  - Remove `player.seekTo(player.currentPosition)`. The `CustomEqualizerAudioProcessor` updates filter coefficients dynamically per audio buffer; seeking on every fader drag causes buffer underruns, clicks, and playback stutter.

---

### Task 2: Enhance ViewModel Profile Tracking & Smart Dirty State
- **File:** `app/src/main/kotlin/com/music/echo/ui/screens/equalizer/axion/AxionEqViewModel.kt`
- **Details:**
  - Track `activeProfileId: StateFlow<String?>` or determine if `_bandGains` differs from the currently selected profile.
  - When a custom profile or factory preset is applied, `_isDirty` becomes `false`.
  - When the user modifies any slider, `_isDirty` becomes `true`.
  - This allows the UI to disable the "Simpan Profil" button when the profile is already saved and unmodified.

---

### Task 3: Overhaul `AxionEqScreen.kt` Structure
- **File:** `app/src/main/kotlin/com/music/echo/ui/screens/equalizer/axion/AxionEqScreen.kt`
- **Details:**
  1. **Top Bar & Master Switch:**
     - Clean TopAppBar with back navigation, screen title, and master DSP switch (Bypass / Active).
     - Segmented control with 2 distinct tabs:
       - Tab 0: `"Preset & AutoEQ"`
       - Tab 1: `"Bar Equalizer"`
  2. **Tab 0 Implementation ("Preset & AutoEQ"):**
     - Full-width modern AutoEQ Search Bar:
       - Search icon + placeholder `"Cari kalibrasi headphone..."` or active headphone name + chevron right.
       - Tapping opens `AutoEqBottomSheet`.
     - Saved Custom Profiles Section:
       - List of custom profiles with active dot indicator and "Kelola" action.
     - Categorized Presets Sections:
       - Esensial (Flat, Bass Boost, Treble Boost, Vocal).
       - Genre & Karakter (Rock, Jazz, Acoustic, Electronic, V-Shape).
       - Spasial (Dolby Atmos Open/Rich, Dirac Cinema/Music).
     - Standard vertical scroll, safely isolated from any faders.
  3. **Tab 1 Implementation ("Bar Equalizer"):**
     - Single viewport layout (NO page scroll).
     - Respon Frekuensi Akustik:
       - Title `"RESPON FREKUENSI AKUSTIK"` + compact non-wrapping toggle `[5-Band | 10-Band]`.
       - Interactive/visual bezier curve.
     - Fader Rack:
       - Takes available vertical height adaptively via `weight(1f)`.
       - Horizontal padding ensuring safe distance from system edge-back gestures.
       - 5-Band: clean tactile columns with dB label, beam, and cap.
       - 10-Band: 10 precision columns with monospace dB labels and compact caps.
     - Bottom Action Bar:
       - Current profile label badge.
       - "Simpan Tuning" button with `enabled = isDirty`.
  4. **Delete Bloat:**
     - Remove "Buka Dolby Atmos / Panel Sistem HP" row and `openSystemEqualizer()` dead code.

---

### Task 4: Verification
- Verify layout components and code syntax without triggering full build until approved.
- When approved, build debug APK and install to connected Infinix ZERO 5G (`095392534E002851`).
