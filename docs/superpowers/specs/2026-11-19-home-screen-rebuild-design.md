# Design Specification: Sonance Home Screen Rebuild

**Date:** 2026-11-19  
**Status:** In Review  
**Target:** Rebuild total `HomeScreen.kt` into a modern, tactile, interactive, and anti-slop music hub.

---

## 1. Problem Statement
The current `HomeScreen.kt` suffers from artificial scaffolding and AI-slop patterns:
1. **Wireframe Watermark Clutter:** A 3D wireframe mesh (`ThematicBackgroundWatermark`) floats behind the top bar, distracting from cover artwork.
2. **Fake Audiophile Buzzwords:** Cluttered with pseudo-technical claims ("Ruang Akustik", "Bit-Perfect DSP • Lossless", "FOKUS AKUSTIK HARI INI", "FLAC 24/96") that do not represent genuine user actions.
3. **Repetitive & Rigid Layout:** Repetitive square tiles without visual pacing, lack of quick 1-tap shortcuts for frequently played music, and underutilized ViewModel capabilities.

---

## 2. Proposed Architecture & Combined Concept
Combining the best elements into a cohesive experience:

### A. Atmospheric Natural Header
- **Greeting:** Contextual time-based greeting ("Selamat Pagi", "Selamat Siang", "Selamat Sore", "Selamat Malam") in quiet, elegant typography.
- **Header Actions:** Quick-access circular icon buttons for **Riwayat Mendengarkan** (History) and **Pengaturan** (Settings).
- **Purged:** Completely remove `ThematicBackgroundWatermark`, audio engine status dots, and all fake DSP labels.

### B. Interactive Mood Pills (Filter Chips)
- A horizontally scrollable row of tactile filter pills right beneath the header:
  - `Semua` (default, active)
  - `Santai`
  - `Fokus`
  - `Energi`
  - `Rilis Baru`
- **Interactivity:** Tapping a chip updates active state with high-contrast pill styling and filters feed content dynamically via `HomeViewModel` (leveraging `selectedChip` or local filtering).

### C. Speed Dial Grid (2x3 Compact Tiles)
- 6 compact horizontal tiles arranged in 2 columns (3 rows):
  - Thumbnail on the left (rounded 8dp).
  - Song/Playlist/Album title on the right (max 2 lines, crisp font).
  - Subtle play button indicator or 1-tap immediate playback.
- Sourced from `speedDialItems` / recently played history. If fewer than 6 items are cached, gracefully scales to 2x2 or 4 items without breaking layout.

### D. Editorial Spotlight Card (Featured Track / Daily Discover)
- A hero card inspired by vinyl/editorial music covers:
  - High-res cover art with smooth edge blur and gradient overlay.
  - Natural badge: "Rekomendasi Hari Ini".
  - Track title & artist name with clear typography.
  - Prominent circular play/pause button with instant toggle state.
  - Tactile press animation (`reactiveTouchLoop` with subtle spring scale).

### E. Curated Horizontal Shelves
1. **Lanjut Dengar (Keep Listening):**
   - Displays recently played albums/songs.
   - Square cover art (140dp) with rounded corners (14dp), title, and artist.
2. **Pilihan Cepat (Quick Picks):**
   - Daily personalized recommendations.
3. **Mix Komunitas & Rekomendasi (InnerTube Sections):**
   - Clean horizontal rows with section titles and cover art, free of boxy card clutter.

---

## 3. Anti-Slop Guarantees
- **No Em Dashes:** Strict avoidance of `—` in all user-facing copy and comments.
- **Natural Language:** Friendly, concise Indonesian labels ("Lanjut Dengar", "Pilihan Cepat", "Rekomendasi Hari Ini").
- **Zero Gimmicks:** No fake bit-depth badges, no wireframe background meshes, no nested redundant frames.
- **Performance:** Optimized LazyColumn items with stable keys and remember blocks to prevent unnecessary recompositions.

---

## 4. Acceptance Criteria
1. `ThematicBackgroundWatermark` is 100% removed from the Home Screen.
2. The header displays clean greeting + History and Settings icons.
3. Interactive Mood Chips are operational and responsive to touch.
4. Speed Dial displays up to 6 frequently played items with 1-tap playback.
5. Spotlight Card features a clean vinyl-inspired hero recommendation without fake audio telemetry.
6. Horizontal shelves for recent history, quick picks, and YouTube Music mixes scroll smoothly.
7. Long-press menus (SongMenu, AlbumMenu, PlaylistMenu) remain fully functional.
8. The project compiles with zero errors and runs smoothly on device.
