# Welcome Dialog Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redesign Sonance WelcomeDialog into a compact, anti-slop monolithic card with updated Vexxxz developer links, Star repo action, and Indonesian support platforms (Tako and Trakteer).

**Architecture:** Replace legacy multi-card scroll layout in `WelcomeDialog.kt` with a single unified card structure featuring a 64dp Frequency Matrix squircle header, integrated GitHub/Star action row, 2-column support grid (Tako/Trakteer), and a prominent Continue button. Add vector drawables for Tako and Trakteer.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Android Vector Drawables.

**Spec:** `docs/superpowers/specs/2026-11-19-welcome-dialog-redesign-design.md`

## Global Constraints
- No em dashes in UI copy or documentation (R-02 compliance).
- Touch target sizes for all interactive items must meet or exceed 48dp (R-03 compliance).
- Clean obsidian palette matching Sonance dark theme with subtle borders (`outlineVariant` copy alpha 0.20f).
- All commits must strictly use author `Vexxxz <yahya.daputra@gmail.com>` with no AI attribution or co-author tags.

## Review Focus
1. Small screen or landscape orientation: Dialog Column includes `verticalScroll` fallback so Continue button is never unreachable.
2. Web intent launch: `LocalUriHandler` safely opens external links (`https://github.com/Vexxxz`, `https://github.com/Vexxxz/Sonance`, `https://tako.id/Vexxx`, `https://trakteer.id/Vexxxx`).
3. Dark and Light theme contrast: All text and surface tokens use `MaterialTheme.colorScheme` (`onSurface`, `onSurfaceVariant`, `primary`, `surfaceContainerLow`) for WCAG AA compliance.
4. Touch feedback: Interactive elements (creator row, star chip, tako card, trakteer card) use clear ripple feedback.
5. Dismiss persistence: Tapping Continue or outside dialog records `LastOpenedVersionCodeKey` in DataStore and invokes `onDismissRequest`.

---

### Task 1: Create Vector Drawables for Tako and Trakteer

**Files:**
- Create: `app/src/main/res/drawable/ic_tako.xml`
- Create: `app/src/main/res/drawable/ic_trakteer.xml`

**Interfaces:**
- Produces: `R.drawable.ic_tako`, `R.drawable.ic_trakteer` as 24dp VectorDrawables compatible with Compose `painterResource`.

- [ ] **Step 1: Create `app/src/main/res/drawable/ic_tako.xml`**
Vector drawable for Tako (custom clean 24dp support emblem).

- [ ] **Step 2: Create `app/src/main/res/drawable/ic_trakteer.xml`**
Vector drawable for Trakteer (clean 24dp coffee cup with heart accent).

- [ ] **Step 3: Verify drawables compile with a dry-run check**
Run: `powershell -Command "Test-Path app/src/main/res/drawable/ic_tako.xml, app/src/main/res/drawable/ic_trakteer.xml"`
Expected: Both return `True`.

- [ ] **Step 4: Commit assets**
Run:
```bash
git add app/src/main/res/drawable/ic_tako.xml app/src/main/res/drawable/ic_trakteer.xml
git commit -m "feat: add vector drawables for Tako and Trakteer"
```

---

### Task 2: Redesign WelcomeDialog.kt with Studio Pass Layout

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/WelcomeDialog.kt`

**Interfaces:**
- Consumes: `R.drawable.ic_launcher_preview`, `R.drawable.github`, `R.drawable.star`, `R.drawable.ic_tako`, `R.drawable.ic_trakteer`
- Produces: `WelcomeDialog(onDismissRequest: () -> Unit)` composable

- [ ] **Step 1: Replace legacy card-stack implementation with clean monolithic Studio Pass layout**
Implement:
1. `WelcomeDialog(onDismissRequest: () -> Unit)` with single card container, max width 400dp, `RoundedCornerShape(28.dp)`.
2. Header: 64dp squircle icon, app title "Sonance", version pill (`BuildConfig.VERSION_NAME`).
3. Creator & Star Row: GitHub icon + `@Vexxxz` link on left, "Star Repo" chip button on right pointing to `https://github.com/Vexxxz/Sonance`.
4. Support Grid (2 columns):
   - Tako card: `https://tako.id/Vexxx`, subtitle "Dukung kreator"
   - Trakteer card: `https://trakteer.id/Vexxxx`, subtitle "Traktir kopi"
5. Action: Full-width "Lanjutkan" primary button with 16dp radius.

- [ ] **Step 2: Build APK to verify Kotlin compilation**
Run: `cmd /c "set JAVA_HOME=C:\Users\Hanin\.gradle\jdks\eclipse_adoptium-21-x64-windows.21.0.8.7-hotspot&& gradlew.bat assembleArm64FossDebug"`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit code changes**
Run:
```bash
git add app/src/main/kotlin/com/music/echo/ui/screens/WelcomeDialog.kt
git commit -m "feat: redesign WelcomeDialog into clean anti-slop Studio Pass card"
```

---

### Task 3: Device Verification & Visual Inspection

**Files:**
- APK: `app/build/outputs/apk/arm64Foss/debug/app-arm64-foss-debug.apk`

- [ ] **Step 1: Install APK to connected phone via ADB**
Run: `cmd /c "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 install -r app\build\outputs\apk\arm64Foss\debug\app-arm64-foss-debug.apk"`
Expected: `Success`

- [ ] **Step 2: Launch app on device**
Run: `cmd /c "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 shell am start -n echo.music.iad1tya.debug/echo.music.iad1tya.MainActivityAlias"`
Expected: Activity starts cleanly.

- [ ] **Step 3: Capture screenshot to verify dialog presentation**
Run: `cmd /c "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 shell screencap -p /sdcard/screen_welcome_new.png && %LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 pull /sdcard/screen_welcome_new.png C:\Users\Hanin\.gemini\antigravity\brain\308e73ac-7205-4b54-9f93-a8e2443dcbe4\screen_welcome_new.png"`
Expected: Screenshot saved and visually inspectable.
