# Screenshot Keeper

Build a clean, modern mobile-first utility web app called "SnapKeep" designed to manage temporary screenshots so a user's photo gallery doesn't get cluttered. This web app will be wrapped into a standalone Android APK using Capacitor, so keep the UI mobile-sized and structure the native hooks cleanly.
Core Purpose & Flow:
When a user takes a screenshot on their phone, a quick-action bottom-sheet pop-up appears over their screen asking if they want to Keep Forever or Auto-Delete after a chosen timer.
Key Screens & Features to Build:
1. Home Dashboard & Permissions Checklist:
	• Permissions Setup Card: A clean checklist banner at the top showing two required Android permissions: "1. All Files Access (for silent auto-delete)" and "2. Display Over Other Apps (for instant pop-up)". Allow tapping each item in the web preview to toggle its status between "Grant Permission" and "Active (Green Check)" so I can test both states, and keep the click handlers isolated in useScreenshotManager.ts so I can link them to native Android Settings screens later.
	• Master Service Toggle: A prominent switch to turn Screenshot Auto-Cleanup ON/OFF.
	• Default Timer Selector: Clean pill buttons for 15 mins, 1 hour, 24 hours, 7 days, and a Custom time input.
	• Quick Stats: Cards showing how many screenshots are currently pending deletion and estimated storage saved.
	• Test Button: A "Simulate New Screenshot" button at the top so I can trigger and test the pop-up modal directly in the browser using sample screenshot thumbnails.
2. The Screenshot Pop-Up Modal (Bottom Sheet):
	• Triggered by the simulation button (and structured cleanly so I can later connect a native Capacitor listener).
	• Shows a preview thumbnail of the screenshot just taken.
	• Two primary action buttons: "Auto-Delete" (uses the default timer, with quick override pills right below it to pick a different time for this specific image) and "Keep Forever".
3. Pending Queue (Scheduled for Deletion):
	• A visual grid/list of screenshots currently on a countdown timer, each showing a live countdown badge (e.g., "Deletes in 42m").
	• Tapping any item lets the user cancel the timer ("Keep Forever"), change the timer, or "Delete Now".
4. Vault (Kept Screenshots):
	• A clean tab showing screenshots marked as "Keep Forever".
Design & Architecture Preferences:
• Use a sleek dark-mode-first mobile UI with smooth bottom-sheet animations (Tailwind CSS + Lucide icons).
• Persist all settings, permission states, timers, and mock queue items in localStorage so everything stays functional across refreshes.
• Keep all screenshot detection, permission triggers, and file deletion logic isolated inside a single custom hook/service file (src/hooks/useScreenshotManager.ts) with clear comments marking where native Capacitor Android plugins will connect.

This project was built with [Lovable](https://lovable.dev).

## Build with Lovable

Continue developing this project in the [Lovable editor](https://lovable.dev/projects/4099ed27-732f-4d67-bb9a-1c0454100afd).

- **Ship faster**: describe what you want to build and Lovable handles the code.
- **Stay in sync**: every change made in Lovable is committed straight to this repository.
- **Full ownership**: this code is yours. Push to `main` on GitHub and your changes sync back into Lovable, ready for your next prompt.

## Development

Prefer working locally? You need Node.js and npm — [install with nvm](https://github.com/nvm-sh/nvm#installing-and-updating).

```sh
git clone <this-repository-url>
cd <repository-name>
npm i
npm run dev
```
