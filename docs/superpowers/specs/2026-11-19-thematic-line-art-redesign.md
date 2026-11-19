# Design Spec: Sonance Authentic Organic Thematic Line Art

## 1. Intent & Context
Sonance features 8 curated color themes (`Obsidian`, `Midnight Abyss`, `Cosmic Amethyst`, `Roast Timber`, `Alpine Glade`, `Matcha Mist`, `Terracotta Dawn`, `Sakura Petal`). Each theme currently has a minimal line art vector drawing in `SonanceThemeArt.kt`, displayed as a background motif on `ThemeScreen.kt` cards.

However, the existing motifs are:
1. **Too sparse & minimal**: Only a couple of rough bezier curves in a tiny 160x120 corner box.
2. **Unrepresentative of theme names**: For instance, `Sakura Petal` drew two arbitrary oval loops instead of an authentic 5-petal Japanese cherry blossom with notched petals and floating blossom petals.
3. **Rigid placement**: Confined to a small static top-right box rather than an expressive, organic spread.

The goal is to redesign all 8 theme vector illustrations in `SonanceThemeArt.kt` using Approach A (Rich Organic Spread), providing authentic, recognizable, and elegant artistic line drawings with zero bitmap memory overhead.

---

## 2. Goals, Non-Goals, Anti-Goals
* **Goals**:
  - Authentically represent each theme's namesake (Sakura has true 5 notched petals + drifting blossom petals, Obsidian has true faceted crystal gem lines, Cosmic has Saturn planet with rings and stars, etc.).
  - Organic multi-element composition spanning gracefully across the card background.
  - 100% vector Canvas drawing (`DrawScope`) with zero asset overhead (0 KB external PNG/SVG files, 0 bitmap decodes).
  - Clear visual contrast and hierarchy with `alpha = 0.18f - 0.24f` so text and radio checks remain perfectly legible.
* **Non-Goals**:
  - Interactive or physics-based animated line art (keep it light and performant; no battery drain).
  - Heavy raster bitmaps or external vector XML assets.
* **Anti-Goals**:
  - No generic AI-slop doodles or blobby curves that don't look like the actual subject.
  - No visual clutter that obscures theme titles or color preview circles.

---

## 3. Approaches Considered

### Approach A: Rich Organic Multi-Element Composition (Selected)
* Each theme gets a complete, beautifully composed scene:
  - Branch + full flower + buds + drifting petals for Sakura
  - Layered peaks + evergreen pine trees for Alpine
  - Planet + rings + stars for Cosmic
  - Mineral prism + faceted refraction lines for Obsidian
* Expanded canvas layout in `ThemeScreen.kt` so the art stretches gracefully across the right and bottom edge of the card.
* **Why Selected**: Directly answers user request ("boleh yg A"), makes each theme feel bespoke, luxurious, and instantly recognizable.

### Approach B: Multiple Alternating Single Motifs
* 2-3 isolated single icons per theme (e.g. Motif 1 = single flower, Motif 2 = twig, Motif 3 = leaf) cycled dynamically.
* **Trade-off**: Requires state management and still leaves individual cards looking sparse.

---

## 4. Technical Specifications per Theme

1. **🌸 SAKURA_PETAL (Sakura Blossom & Drifting Petals)**
   - Center coordinate `(w * 0.68, h * 0.42)`.
   - 5 authentic cherry blossom petals at 72° angles, each with the characteristic notched/cleft tip (`indent` dip at the apex).
   - Delicate stamen starburst lines in the flower center with small rounded anther dots.
   - Organic twig branch leading into the card from the top-right.
   - 3 separate drifting petals fluttering downward towards `(w * 0.35, h * 0.85)` and `(w * 0.52, h * 0.70)`.

2. **💎 OBSIDIAN (Faceted Crystalline Gem Prism)**
   - Sharp geometric crystal diamond with isometric facets radiating from a central focal apex.
   - Primary outer polygon contour with inner refraction lines connecting corner vertices to the apex.
   - Surrounding microscopic crystalline shimmer lines.

3. **🪐 COSMIC_AMETHYST (Celestial Saturn & Starlight Orbit)**
   - Planet sphere with dual elliptical rings tilted at 25°.
   - Orbital transit ellipse arching across the card background.
   - 3 crisp four-pointed twinkle stars and small circular celestial nodes.

4. **🌊 MIDNIGHT_ABYSS (Deep Ocean Swell & Bioluminescent Grace)**
   - Gentle oceanic contour waves with dual frequency curves.
   - Floating minimalist jellyfish dome with flowing filament tentacles drifting through the current.
   - Subtle rising air bubble rings.

5. **🏔️ ALPINE_GLADE (Majestic Peaks & Evergreen Forest)**
   - Two majestic layered mountain peaks with sharp snowline ridges.
   - Minimalist geometric pine/fir trees clustered along the alpine foothills.
   - Stylized horizon ridge contour.

6. **🍵 MATCHA_MIST (Botanical Tea Branch & Zen Steam)**
   - Elegant slender tea plant branch with 4 stylized pointed tea leaves showing central vein lines.
   - Two sweeping, serene steam vapor ribbon curves rising gracefully from the base.

7. **🪵 ROAST_TIMBER (Wood Grain & Vinyl Acoustic Rosette)**
   - Concentric natural tree ring contours intersecting with precision vinyl grooves.
   - Organic undulating wood grain ripples creating an acoustic soundhole aesthetic.

8. **🏺 TERRACOTTA_DAWN (Mediterranean Archway & Desert Sun)**
   - Slender architectural arched portal.
   - Radiant sun with fine ray arcs rising over sweeping desert sand dune contours.

---

## 5. UI Integration
- **File touched**: `app/src/main/kotlin/com/music/echo/ui/theme/SonanceThemeArt.kt`
- **File touched**: `app/src/main/kotlin/com/music/echo/ui/screens/settings/ThemeScreen.kt`
  - Adjust watermark dimensions inside `SonanceThemeCard`:
    Increase size to `width = 200.dp, height = 135.dp` with right-aligned positioning so the composition breathes across the card without overlapping the left text.
