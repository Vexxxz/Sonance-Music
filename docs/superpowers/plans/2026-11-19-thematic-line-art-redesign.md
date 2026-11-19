# Thematic Line Art Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement authentic, organic vector line art for all 8 Sonance themes in `SonanceThemeArt.kt` and expand layout presentation in `ThemeScreen.kt`.

**Architecture:** Pure vector Jetpack Compose `Canvas` (`DrawScope.drawThemeArt`). Redesign each theme motif to authentically reflect its namesake with rich multi-element composition (e.g. 5-petal notched Sakura blossom with drifting petals, faceted crystal prism for Obsidian, planet with rings and stars for Cosmic). Expand card watermark canvas in `ThemeScreen.kt` for organic composition.

**Tech Stack:** Jetpack Compose Canvas, Path, DrawScope, Android Studio adopted JDK 21.

**Spec:** `docs/superpowers/specs/2026-11-19-thematic-line-art-redesign.md`

## Global Constraints
- Zero external raster or SVG assets (0 KB asset footprint, 100% vector code).
- Strict Anti-Slop: clean geometry, authentic botanical/architectural silhouettes, zero random bezier noodles.
- Git commit author: `Vexxxz <yahya.daputra@gmail.com>` with no AI attribution or co-author tags.
- Non-blocking: Do not initiate Gradle build until user gives explicit instruction.

## Review Focus
- Sakura flower petals must feature the authentic Japanese cherry blossom cleft/notch at the petal tips.
- Watermark line art must not overlap or reduce contrast with text labels or selection checks on `ThemeScreen`.
- Vector coordinates must scale proportionally with `w` and `h` (`size.width` and `size.height`).
- Stroke joins and caps must use `StrokeJoin.Round` and `StrokeCap.Round` for smooth rendering at any DPI.
- Ensure light and dark theme alpha contrast stays subtle (`0.18f - 0.22f`).

---

### Task 1: Redesign `drawThemeArt` in `SonanceThemeArt.kt`
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/theme/SonanceThemeArt.kt`

**Interfaces:**
- Produces: `DrawScope.drawThemeArt(themeId: SonanceThemeId, strokeColor: Color, strokeWidth: Dp)`
- Hand-crafted vector paths for all 8 `SonanceThemeId` entries.

- [ ] **Step 1: Implement SAKURA_PETAL with authentic 5 notched petals, central stamens, branch twig, and drifting falling petals**
- [ ] **Step 2: Implement OBSIDIAN with faceted crystalline gem prism and optical refraction facets**
- [ ] **Step 3: Implement COSMIC_AMETHYST with Saturn planet, dual tilted rings, orbit trajectory, and 4-point twinkle stars**
- [ ] **Step 4: Implement MIDNIGHT_ABYSS with flowing depth currents, drifting jellyfish dome with flowing tentacles, and micro-bubbles**
- [ ] **Step 5: Implement ALPINE_GLADE with layered snowcapped peaks, jagged ridgelines, and geometric evergreen pine trees**
- [ ] **Step 6: Implement MATCHA_MIST with botanical tea branch, lanceolate leaves with central veins, and rising steam ribbons**
- [ ] **Step 7: Implement ROAST_TIMBER with organic annual tree rings fusing with acoustic vinyl groove arcs**
- [ ] **Step 8: Implement TERRACOTTA_DAWN with architectural archway, radiant dawn sunburst, and sweeping sand dunes**
- [ ] **Step 9: Commit changes to `SonanceThemeArt.kt`**

---

### Task 2: Expand Card Canvas in `ThemeScreen.kt`
**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/settings/ThemeScreen.kt:195-206`

**Interfaces:**
- Adjust watermark dimensions from `160.dp x 120.dp` to `200.dp x 135.dp` aligned `CenterEnd` inside `SonanceThemeCard`.

- [ ] **Step 1: Update `ThematicBackgroundWatermark` sizing and padding inside `SonanceThemeCard`**
- [ ] **Step 2: Verify visual padding to ensure title and tagline on the left remain unhindered**
- [ ] **Step 3: Commit changes to `ThemeScreen.kt`**
