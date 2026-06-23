# CrewDNA Android — Build & Publish Guide

## What This Is

A native Android WebView wrapper for [crewdna.vercel.app](https://crewdna.vercel.app). Feels native with splash screen, pull-to-refresh, back navigation, file upload (camera + gallery), network error handling, and deep linking.

---

## Prerequisites

- **Android Studio** Hedgehog (2023.1.1) or newer — [download](https://developer.android.com/studio)
- **JDK 17** (bundled with Android Studio)
- **Google Play Developer account** ($25 one-time) — [register](https://play.google.com/console/signup)

---

## Step 1: Open in Android Studio

1. Open Android Studio
2. File → Open → select the `crewdna-android` folder
3. Wait for Gradle sync to complete (first time takes a few minutes)
4. If prompted to update Gradle or AGP versions, click **Update**

---

## Step 2: Generate App Icon (Optional — Better Quality)

The project includes vector drawable icons, but for best Play Store quality:

1. Right-click `app/src/main/res` → New → Image Asset
2. Select **Launcher Icons (Adaptive and Legacy)**
3. For foreground: use a 512x512 CrewDNA logo PNG (orange clapboard on transparent)
4. For background: set color to `#1C1210`
5. Click **Next** → **Finish**

---

## Step 3: Test on Device/Emulator

1. Connect an Android device via USB (enable Developer Options + USB Debugging) OR create an emulator (Tools → Device Manager → Create Device)
2. Click the green **Run** button (▶) in the toolbar
3. Test these features:
   - Pull-to-refresh (swipe down at top)
   - Back button navigation
   - File upload (profile picture)
   - Network error screen (toggle airplane mode)
   - Deep link: `adb shell am start -a android.intent.action.VIEW -d "https://crewdna.vercel.app/explore"`

---

## Step 4: Build Release APK/AAB

### Option A: Signed AAB (for Play Store)

1. Build → Generate Signed Bundle/APK
2. Select **Android App Bundle**
3. Create a new keystore:
   - Key store path: choose a safe location (BACK THIS UP — you can never publish updates without it)
   - Password: choose a strong password
   - Key alias: `crewdna`
   - Key password: same or different
   - Fill in certificate info (your name, org, etc.)
4. Select **release** build variant
5. Click **Create**
6. AAB file will be at: `app/build/outputs/bundle/release/app-release.aab`

### Option B: APK (for direct install / testing)

1. Build → Generate Signed Bundle/APK
2. Select **APK**
3. Use the same keystore from above
4. Select **release**
5. APK at: `app/build/outputs/apk/release/app-release.apk`

---

## Step 5: Publish to Google Play

### 5.1 Create the App Listing

1. Go to [Google Play Console](https://play.google.com/console)
2. **Create app** → fill in:
   - App name: **CrewDNA**
   - Default language: English
   - App or game: **App**
   - Free or paid: **Free**
3. Accept policies

### 5.2 Store Listing

Fill in these fields:

| Field | Value |
|-------|-------|
| **Short description** | Find your creative crew. Collaborate on films, music, and content. |
| **Full description** | CrewDNA is the platform where filmmakers, musicians, actors, editors, DOPs, and creators find their perfect creative match. Post projects, discover collaborators, and build your crew — whether you're in Dallas, Mumbai, London, or anywhere between. Features: Creative DNA matching, Project Wall for collaboration, Professional toolkit (shot lists, call sheets, split sheets), Gear guide and learning tracks, Cross-border crew building for the global creative diaspora. |
| **Category** | Social |
| **Tags** | filmmaking, collaboration, creative, music production |

### 5.3 Screenshots

You need at least 2 screenshots. Take them from the emulator:
- Landing page (scrolled to hero)
- Toolkit page
- Explore/Feed page
- Profile page

Use a Pixel 7 emulator for phone screenshots (1080x2400).

### 5.4 Upload the AAB

1. Go to **Production** → **Create new release**
2. Upload the `.aab` file
3. Add release notes: "Initial release — find your creative crew"
4. **Review release** → **Start rollout to Production**

### 5.5 Content Rating

Complete the content rating questionnaire (it's straightforward — the app has no violence, gambling, etc.)

### 5.6 Privacy Policy

You'll need a privacy policy URL. Create one at [privacypolicies.com](https://www.privacypolicies.com/) or host a simple page.

---

## App Architecture

```
crewdna-android/
├── app/
│   ├── build.gradle.kts          # Dependencies & SDK config
│   ├── proguard-rules.pro        # R8 shrinking rules
│   └── src/main/
│       ├── AndroidManifest.xml   # Permissions, activities, deep links
│       ├── java/io/crewdna/app/
│       │   └── MainActivity.kt  # WebView + all native features
│       └── res/
│           ├── layout/activity_main.xml
│           ├── drawable/         # Icons, progress bar
│           ├── mipmap-*/         # Launcher icons
│           ├── values/           # Colors, themes, strings
│           └── xml/              # FileProvider paths
├── build.gradle.kts              # Root build config
├── settings.gradle.kts           # Project settings
├── gradle.properties             # Gradle config
└── gradle/wrapper/               # Gradle wrapper
```

## Key Features

| Feature | Implementation |
|---------|---------------|
| **Splash screen** | AndroidX SplashScreen API — shows until first page load |
| **Pull-to-refresh** | SwipeRefreshLayout with CrewDNA brand colors |
| **Back navigation** | WebView history navigation, then app exit |
| **File upload** | Camera + gallery picker via WebChromeClient |
| **Fullscreen video** | Custom view handling for embedded videos |
| **Network error** | Custom error screen with retry button |
| **Deep linking** | Handles crewdna.vercel.app URLs |
| **OAuth** | Google/GitHub login flows stay in WebView |
| **Progress bar** | Orange-to-magenta gradient at top |
| **Status bar** | Matches app background color |

## Updating the App

When you update the web app, the Android app automatically shows the latest version — no app update needed. Only update the Android app for:
- New native features
- Icon/splash changes
- Permission changes
- Play Store metadata updates

When releasing an update, increment `versionCode` and `versionName` in `app/build.gradle.kts`.
