# 📱 SnapKeep

**Auto-Delete Temporary Screenshots on Android.**

Stop letting one-time OTP codes, payment receipts, memes, and temporary notes clutter your photo gallery. **SnapKeep** detects new screenshots the moment you capture them, pops up a quick-action prompt over whatever app you're using, and silently deletes expired screenshots from your device once your chosen timer runs out.

[![Download APK](https://shields.io)](https://github.com)
![Platform](https://shields.io)
![Built With](https://shields.io)

---

## ✨ Features

* **Real-Time Screenshot Detection:** Uses a dual-engine native Android watcher (`FileObserver` + `MediaStore ContentObserver`) to detect new screenshots immediately across `Pictures/Screenshots`, `DCIM/Screenshots`, and `ScreenCapture` folders.
* **Instant Prompt Over Any App:** Displays an immediate heads-up banner / overlay over whatever app you are currently using—no need to open SnapKeep first.
* **One-Tap Decision:** Choose **Auto-Delete** (using your default timer) or **Keep Forever** right from the prompt.
* **Custom Cleanup Timers:** Pick `15 mins`, `1 hour`, `24 hours`, `7 days`, or set a custom countdown.
* **Silent Background Cleanup:** Powered by Android `WorkManager` to permanently remove expired screenshots and refresh your gallery automatically.
* **100% Offline & Private:** Runs completely locally on your device. No accounts, no cloud uploads, and no tracking.

---

## 📥 Download & Installation

1. Go to the [**Releases**](https://github.com) page and download **`SnapKeep-v1.0.apk`**.
2. Open the APK file on your Android phone and tap **Install** *(enable "Install from unknown sources" if prompted by your browser or file manager)*.

---

## ⚙️ First-Time Setup Guide

Open **SnapKeep** after installing and complete these **3 quick steps**:

1. **Grant All Files Access:** Tap **All Files Access** on the dashboard and toggle it **ON**. This allows SnapKeep to silently delete expired screenshots from your gallery without repeated confirmation dialogs.
2. **Allow Notifications & Overlay:**
   * Enable **Display Over Other Apps** and **Notifications** when prompted.
   * Ensure **Pop on screen / Banner notifications** are enabled for SnapKeep in your phone's notification settings so prompts appear immediately while you're in other apps.
3. **Turn On Screenshot Auto-Cleanup:** Flip the master toggle **ON**. A low-priority persistent notification will appear confirming SnapKeep is actively watching for new screenshots.

### 💡 Important Tip for TECNO, Infinix, Xiaomi, Oppo & Vivo Users
Some Android interfaces aggressively pause background utility apps to save battery. To ensure SnapKeep keeps detecting screenshots reliably:
* Long-press the **SnapKeep** app icon -> **App info** -> **Battery** -> select **Unrestricted** (or **Don't optimize**).
* *(Optional)* Lock SnapKeep in your **Recent Apps** overview so your phone's memory cleaner doesn't close the background service.

---

## 🛠️ Tech Stack & Architecture

* **Frontend UI:** React, TypeScript, Tailwind CSS, Vite
* **Native Bridge:** Capacitor (`ScreenshotManager` custom plugin)
* **Android Native Backend (Kotlin):**
  * `ScreenshotWatcherService`: Foreground service combining `FileObserver` and `MediaStore` `ContentObserver` with timestamp filtering and path deduplication.
  * `ScreenshotActionReceiver`: Handles one-tap `Auto-Delete` and `Keep Forever` actions directly from heads-up notifications.
  * `DeleteScreenshotWorker`: `WorkManager` background worker that deletes expired files and triggers `MediaScannerConnection` to update the gallery immediately.

---

## 💻 Local Development

```bash
# 1. Install web dependencies
npm install

# 2. Build static web bundle
npm run build

# 3. Sync web assets to Android project
npx cap sync

# 4. Open in Android Studio
npx cap open android

## ❤️ Support the Developer

If you love **Pantry to Plate** and want to support its ongoing development, you can send tips directly using the details below:

### 🇳🇬 Direct Bank Transfer (Nigeria)
* **Bank Name:** Opay / First Bank of Nigeria
* **Account Number:** 9068482561(opay) 3193069371(Firstbank)
* **Account Name:** OLABODE OLUWATOBILOBA JESSE

### 🪙 Crypto Donations (Global)
* **USDT (TRON Network / TRC-20):** TLPUSo5hDjhCHH1Df8vHw4Nrs1bNZFAeLu

### 🎁 Digital Gift Cards (International)
You can send digital gift card codes directly to my email at: **jesseolabode2011@gmail.com**
*(Highly appreciated: Amazon, Google Play, Apple, or Steam gift cards!)*

Thank you so much for backing independent apps! 🙏
