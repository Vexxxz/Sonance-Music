# About Screen Alignment and Updater Clean Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Unlink legacy EchoMusicApp endpoints, set app version to 1.0, update AboutScreen (GitHub repo, remove Discord/Telegram, repoint issues, add Vexxxz as contributor), and redesign UpdateSettings with an anti-slop in-app update checker.

**Architecture:** Update Gradle build config for version 1.0, update AboutScreen links and contributor list, rewire GitHub endpoints in echomusicupdater to `Vexxxz/Sonance`, and redesign UpdateSettings with a quiet, functional layout free of ads or permanent banners.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Android WorkManager.

**Spec:** `docs/superpowers/specs/2026-11-19-about-and-updater-clean-design.md`

## Global Constraints
- No em dashes in UI copy or documentation (R-02 compliance).
- Touch target sizes must meet or exceed 48dp (R-03 compliance).
- All commits must strictly use author `Vexxxz <yahya.daputra@gmail.com>` with no AI attribution or co-author tags.

## Review Focus
1. GitHub API rate limiting: When checking updates, handle HTTP 403 / 404 gracefully with a friendly message instead of crashing.
2. Contributor loading error: If offline, display Vexxxz static contributor card without failing.
3. In-app download workflow: If a new APK asset exists on GitHub, trigger in-app download and prompt PackageInstaller without external browser redirection.

---

### Task 1: Update App Version in Gradle

**Files:**
- Modify: `app/build.gradle.kts:36-37`

**Interfaces:**
- Produces: `BuildConfig.VERSION_NAME = "1.0"`, `BuildConfig.VERSION_CODE = 1`

- [ ] **Step 1: Set versionName to "1.0" and versionCode to 1 in `app/build.gradle.kts`**
- [ ] **Step 2: Commit version change**
```bash
git add app/build.gradle.kts
git commit -m "build: set app version to 1.0"
```

---

### Task 2: Align AboutScreen with Vexxxz Repository and Clean Links

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/settings/AboutScreen.kt`

**Interfaces:**
- Produces: Updated AboutScreen with Vexxxz repo link, removed Discord and Telegram, updated issues link, and Vexxxz added as lead contributor.

- [ ] **Step 1: Update contributors list logic in AboutScreen.kt to include Vexxxz**
- [ ] **Step 2: Update repository and issues links to `Vexxxz/Sonance` and remove Discord/Telegram rows**
- [ ] **Step 3: Commit AboutScreen changes**
```bash
git add app/src/main/kotlin/com/music/echo/ui/screens/settings/AboutScreen.kt
git commit -m "feat: align AboutScreen with Vexxxz repo, add lead contributor, and remove legacy channels"
```

---

### Task 3: Unlink Echo Endpoints in Updater and Screens

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/echomusic/updater/echomusicupdater.kt`
- Modify: `app/src/main/kotlin/com/music/echo/echomusic/commitscreen/commitscreen.kt`
- Modify: `app/src/main/kotlin/com/music/echo/echomusic/changelog/changelogscreen.kt`

**Interfaces:**
- Replaces `EchoMusicApp/Echo-Music` with `Vexxxz/Sonance` in all GitHub API endpoints.

- [ ] **Step 1: Update GitHub API URLs in echomusicupdater.kt to `Vexxxz/Sonance`**
- [ ] **Step 2: Update commit and changelog screens to `Vexxxz/Sonance`**
- [ ] **Step 3: Commit endpoint unlinking**
```bash
git add app/src/main/kotlin/com/music/echo/echomusic/updater/echomusicupdater.kt app/src/main/kotlin/com/music/echo/echomusic/commitscreen/commitscreen.kt app/src/main/kotlin/com/music/echo/echomusic/changelog/changelogscreen.kt
git commit -m "refactor: unlink EchoMusicApp endpoints and repoint updater to Vexxxz/Sonance"
```

---

### Task 4: Redesign UpdateSettings.kt into Clean Anti-Slop Screen

**Files:**
- Modify: `app/src/main/kotlin/com/music/echo/ui/screens/settings/UpdateSettings.kt`

**Interfaces:**
- Produces: Clean, ad-free `UpdateSettings` composable with current version details, check update button, in-app download progress, and auto-check toggle.

- [ ] **Step 1: Remove all ads and `echomusic.fun` redirects from UpdateSettings.kt**
- [ ] **Step 2: Implement anti-slop quiet layout with direct GitHub update checker and in-app download trigger**
- [ ] **Step 3: Commit UpdateSettings redesign**
```bash
git add app/src/main/kotlin/com/music/echo/ui/screens/settings/UpdateSettings.kt
git commit -m "feat: redesign UpdateSettings with clean anti-slop in-app update experience"
```

---

### Task 5: Build, Install, and Verify on Device

**Files:**
- Output: `app/build/outputs/apk/arm64Foss/debug/app-arm64-foss-debug.apk`

- [ ] **Step 1: Assemble debug APK**
Run: `cmd /c "set JAVA_HOME=C:\Users\Hanin\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2&& gradlew.bat assembleArm64FossDebug"`
Expected: `BUILD SUCCESSFUL`

- [ ] **Step 2: Install APK to device**
Run: `cmd /c "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 install -r app\build\outputs\apk\arm64Foss\debug\app-arm64-foss-debug.apk"`
Expected: `Success`

- [ ] **Step 3: Launch app and capture verification screenshot**
Run: `cmd /c "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe -s 095392534E002851 shell am start -n echo.music.iad1tya.debug/echo.music.iad1tya.MainActivityAlias"`
