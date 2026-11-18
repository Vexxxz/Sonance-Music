# Thematic Line Art Watermark Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Menghadirkan atmospheric line art watermark yang unik dan anti-slop untuk masing-masing tema Sonance di seluruh layar utama aplikasi Echo Music (Home, Library, Search, Settings).

**Architecture:** Mengekstrak grafis vektor garis 8 tema ke dalam satu shared component `SonanceThemeArt.kt`, lalu membuat composable `ThematicBackgroundWatermark` dengan opasitas sangat halus (4% - 6% alpha, hairline 1.25dp stroke) di pojok kanan atas layar. Menempatkannya di layer latar belakang layar utama (`HomeScreen`, `LibraryScreen`, `SearchScreen`, `SettingsScreen`) sehingga menyatu estetik dengan header tanpa mengganggu keterbacaan teks atau performa.

**Tech Stack:** Kotlin, Jetpack Compose Canvas, Compose Path & DrawScope, Android Gradle Plugin.

**Spec:** [PRD_Thematic_Line_Art_Watermark.md](file:///C:/Users/Hanin/.gemini/antigravity/brain/2e570081-d19b-4b23-b72c-a0ab2211bea4/PRD_Thematic_Line_Art_Watermark.md)

## Global Constraints

- ZERO em dashes anywhere in code, comments, or documentation (use hyphens `-`, colons `:`, or parentheses `()`).
- No bitmaps or heavy asset files (0 KB overhead, pure Compose Canvas vector paths).
- Anti-slop: opasitas sangat halus (4% - 6% alpha di layar utama) agar tetap elegan dan tidak berlebihan (*lebay*).
- Non-interactive: watermark tidak boleh memblokir klik atau sentuhan pengguna (`pointerInput` transparan).
- Build target: `assembleArm64FossDebug`.

## Review Focus

- Watermark opacity: harus cukup terlihat saat diperhatikan namun tidak mengalihkan fokus dari judul atau teks menu.
- Theme switching: saat tema diubah di Settings, watermark di seluruh layar langsung berganti sesuai motif tema yang dipilih.
- Touch pass-through: list lagu, tombol back, search bar, dan kartu menu harus tetap 100% responsif terhadap sentuhan.
- Performance: 0 memory allocation dan 0 FPS drop saat scrolling daftar lagu.
- Night mode contrast: garis aksen tidak boleh menurunkan kontras teks putih pada tema gelap.

---

### Task 1: Create Shared `SonanceThemeArt.kt` & `ThematicBackgroundWatermark` Component

**Files:**
- Create: `app/src/main/kotlin/com/music/echo/ui/theme/SonanceThemeArt.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/settings/ThemeScreen.kt`

**Interfaces:**
- Produces: `drawThemeArt(themeId: SonanceThemeId, strokeColor: Color, style: Stroke)`
- Produces: `ThematicBackgroundWatermark(themeId: SonanceThemeId, modifier: Modifier, alpha: Float)`

- [ ] **Step 1: Implement `SonanceThemeArt.kt` with vector drawing paths for all 8 Sonance themes**
  - Crystalline facets for `OBSIDIAN`
  - Oceanic swell waves for `MIDNIGHT_ABYSS`
  - Cosmic orbital rings for `COSMIC_AMETHYST`
  - Natural wood rings for `ROAST_TIMBER`
  - Alpine topographic ridges for `ALPINE_GLADE`
  - Zen garden ripples for `MATCHA_MIST`
  - Dune horizons & sun arc for `TERRACOTTA_DAWN`
  - Floating petal contours for `SAKURA_PETAL`
  - Provide `ThematicBackgroundWatermark` composable with default alpha `0.05f` and hairline stroke `1.25.dp`.

- [ ] **Step 2: Refactor `ThemeScreen.kt` to use the shared `drawThemeArt` / `ThematicBackgroundWatermark`**
  - Replace local `ThemeLineGraphic` in `ThemeScreen.kt` with the shared implementation.

- [ ] **Step 3: Verify compilation**
  Run: `cmd /c "set JAVA_HOME=C:\Users\Hanin\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2&& gradlew assembleArm64FossDebug"`
  Expected: BUILD SUCCESSFUL

---

### Task 2: Integrate `ThematicBackgroundWatermark` into Core Screens

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/HomeScreen.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/library/LibraryScreen.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/search/SearchScreen.kt`
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/settings/SettingsScreen.kt`

**Interfaces:**
- Consumes: `ThematicBackgroundWatermark` from `echo.music.iad1tya.ui.theme`

- [ ] **Step 1: Add `ThematicBackgroundWatermark` to `HomeScreen.kt`**
  - Position at `Alignment.TopEnd` with size `width = 260.dp, height = 220.dp` inside root container, under top window insets.
  - Set alpha to `0.06f` (subtle and aesthetic, non-intrusive).

- [ ] **Step 2: Add `ThematicBackgroundWatermark` to `LibraryScreen.kt`**
  - Position at top right corner behind the library tab bar.

- [ ] **Step 3: Add `ThematicBackgroundWatermark` to `SearchScreen.kt`**
  - Position at top right corner behind search interface.

- [ ] **Step 4: Add `ThematicBackgroundWatermark` to `SettingsScreen.kt`**
  - Position at top right corner behind the settings header.

- [ ] **Step 5: Verify build & compilation**
  Run: `cmd /c "set JAVA_HOME=C:\Users\Hanin\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2&& gradlew assembleArm64FossDebug"`
  Expected: BUILD SUCCESSFUL

---

### Task 3: Deploy & Verify on Device

**Files:**
- Target: APK install on connected device `095392534E002851`.

- [ ] **Step 1: Install APK to device via ADB**
  Run: `adb -s 095392534E002851 install -r app/build/outputs/apk/arm64Foss/debug/app-arm64-foss-debug.apk`
  Expected: Success

- [ ] **Step 2: Verify touch responsiveness and appearance across themes**
  - Confirm touch pass-through works smoothly.
  - Confirm watermark changes dynamically when picking different themes.
