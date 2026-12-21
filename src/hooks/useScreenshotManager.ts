import { useCallback, useEffect, useState } from 'react';
import { z } from 'zod';

export const TIMER_OPTIONS = [{ label: '15 mins', minutes: 15 }, { label: '1 hour', minutes: 60 }, { label: '24 hours', minutes: 1440 }, { label: '7 days', minutes: 10080 }];
const screenshotSchema = z.object({ id: z.string(), name: z.string(), kind: z.enum(['travel', 'receipt', 'recipe', 'design', 'music']), size: z.number().positive(), createdAt: z.number(), deleteAt: z.number().nullable() });
const stateSchema = z.object({ enabled: z.boolean(), permissions: z.object({ files: z.boolean(), overlay: z.boolean() }), defaultMinutes: z.number().min(1).max(525600), screenshots: z.array(screenshotSchema), savedMB: z.number().nonnegative(), deletedCount: z.number().nonnegative() });
export type Screenshot = z.infer<typeof screenshotSchema>;
export type ManagerState = z.infer<typeof stateSchema>;
export type Permission = 'files' | 'overlay';
const STORAGE_KEY = 'snapkeep:v1';

// Native integration boundary: provide an implementation from your Capacitor Android plugin.
// Detection/overlay require a native Android service; a browser cannot observe other apps.
export interface ScreenshotNativeBridge {
  openPermissionSettings: (permission: Permission) => Promise<void>;
  deleteFile: (screenshotId: string) => Promise<void>;
  setServiceEnabled: (enabled: boolean) => Promise<void>;
  listenForScreenshots: (listener: (screenshot: Screenshot) => void) => (() => void);
}
// Connect your Capacitor plugin here. Never interpret mock permission states as OS grants.
const nativeBridge: ScreenshotNativeBridge | null = null;

export function createInitialState(now: number): ManagerState {
  return { enabled: true, permissions: { files: true, overlay: false }, defaultMinutes: 1440, savedMB: 0, deletedCount: 0, screenshots: [
    { id: 'demo-travel', name: 'A little getaway', kind: 'travel', size: 2.4, createdAt: now - 120000, deleteAt: now + 42 * 60000 },
    { id: 'demo-receipt', name: 'Coffee & company', kind: 'receipt', size: 1.2, createdAt: now - 3600000, deleteAt: now + 3 * 3600000 },
    { id: 'demo-recipe', name: 'Something delicious', kind: 'recipe', size: 3.1, createdAt: now - 7200000, deleteAt: now + 18 * 3600000 },
    { id: 'demo-design', name: 'A spark of inspiration', kind: 'design', size: 1.8, createdAt: now - 180000, deleteAt: now + 6 * 86400000 },
    { id: 'demo-music', name: 'On repeat', kind: 'music', size: 2, createdAt: now - 86400000, deleteAt: null },
  ] };
}
export function scheduleScreenshot(screenshot: Screenshot, minutes: number, now: number): Screenshot {
  if (!Number.isFinite(minutes) || minutes < 1 || minutes > 525600) throw new Error('Choose between 1 and 525,600 minutes.');
  return { ...screenshot, deleteAt: now + minutes * 60000 };
}
export function removeScreenshots(state: ManagerState, ids: string[]): ManagerState {
  const removed = state.screenshots.filter(item => ids.includes(item.id));
  return { ...state, screenshots: state.screenshots.filter(item => !ids.includes(item.id)), savedMB: state.savedMB + removed.reduce((sum, item) => sum + item.size, 0), deletedCount: state.deletedCount + removed.length };
}
export function expireScreenshots(state: ManagerState, now: number): ManagerState {
  if (!state.enabled || !state.permissions.files) return state;
  const ids = state.screenshots.filter(item => item.deleteAt !== null && item.deleteAt <= now).map(item => item.id);
  return ids.length ? removeScreenshots(state, ids) : state;
}
export function countdown(deleteAt: number, now: number): string {
  const minutes = Math.max(0, Math.ceil((deleteAt - now) / 60000));
  if (minutes === 0) return 'Due now';
  if (minutes < 60) return `Deletes in ${minutes}m`;
  if (minutes < 1440) return `Deletes in ${Math.ceil(minutes / 60)}h`;
  return `Deletes in ${Math.ceil(minutes / 1440)}d`;
}

export function useScreenshotManager() {
  const [state, setState] = useState<ManagerState | null>(null);
  const [now, setNow] = useState(0);
  const [activeScreenshot, setActiveScreenshot] = useState<Screenshot | null>(null);
  const [notice, setNotice] = useState('');
  useEffect(() => {
    const time = Date.now();
    setNow(time);
    let initial = createInitialState(time);
    try { const raw = localStorage.getItem(STORAGE_KEY); if (raw) { const result = stateSchema.safeParse(JSON.parse(raw)); if (result.success) initial = result.data; } } catch { setNotice('Your saved data could not be read. A fresh demo is ready.'); }
    setState(nativeBridge ? initial : expireScreenshots(initial, time));
  }, []);
  useEffect(() => {
    if (!state) return;
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch { setNotice('Storage is unavailable. Changes will not survive a refresh.'); }
  }, [state]);
  useEffect(() => {
    const interval = window.setInterval(() => {
      const time = Date.now(); setNow(time);
      // Browser demo expiry. Android must schedule deletions in its background service,
      // including while this web view is closed, and report successful deletions back here.
      if (!nativeBridge) setState(current => current ? expireScreenshots(current, time) : current);
    }, 1000);
    return () => window.clearInterval(interval);
  }, []);
  useEffect(() => {
    // CAPACITOR: subscribe to screenshotDetected; native code owns the cross-app overlay.
    if (nativeBridge) return nativeBridge.listenForScreenshots(setActiveScreenshot);
    return undefined;
  }, []);
  const togglePermission = useCallback(async (permission: Permission) => {
    if (nativeBridge) { await nativeBridge.openPermissionSettings(permission); return; }
    // CAPACITOR: open MANAGE_APP_ALL_FILES_ACCESS_PERMISSION / ACTION_MANAGE_OVERLAY_PERMISSION.
    // On return, read actual Android permission status instead of toggling this demo boolean.
    setState(current => current ? { ...current, permissions: { ...current.permissions, [permission]: !current.permissions[permission] } } : current);
  }, []);
  const toggleService = useCallback(async () => {
    if (!state) return;
    try {
      if (nativeBridge) await nativeBridge.setServiceEnabled(!state.enabled);
      setState(current => current ? { ...current, enabled: !current.enabled } : current);
    } catch { setNotice('The Android service could not be changed. Please try again.'); }
  }, [state]);
  const setDefaultMinutes = (minutes: number) => {
    if (!Number.isFinite(minutes) || minutes < 1 || minutes > 525600) return;
    setState(current => current ? { ...current, defaultMinutes: minutes } : current);
  };
  const simulateScreenshot = () => {
    const time = Date.now();
    const kinds: Screenshot['kind'][] = ['travel', 'recipe', 'design', 'receipt', 'music'];
    setActiveScreenshot({ id: crypto.randomUUID(), name: 'New screenshot', kind: kinds[(state?.screenshots.length ?? 0) % kinds.length] ?? 'travel', size: 2.4, createdAt: time, deleteAt: null });
  };
  const saveScreenshot = (screenshot: Screenshot, minutes: number | null) => {
    const updated = minutes === null ? { ...screenshot, deleteAt: null } : scheduleScreenshot(screenshot, minutes, Date.now());
    // CAPACITOR: schedule/cancel native background deletion here, retaining the native file ID.
    setState(current => current ? { ...current, screenshots: [updated, ...current.screenshots.filter(item => item.id !== updated.id)] } : current);
    setActiveScreenshot(null);
    setNotice(minutes === null ? 'Safe in your vault. This one is a keeper.' : 'Timer set. We’ll take care of the cleanup.');
  };
  const deleteNow = async (screenshot: Screenshot) => {
    try {
      // CAPACITOR: delete via native file API; only update the queue after successful deletion.
      if (nativeBridge) await nativeBridge.deleteFile(screenshot.id);
      setState(current => current ? removeScreenshots(current, [screenshot.id]) : current);
      setActiveScreenshot(null); setNotice('Screenshot deleted. A little more breathing room.');
    } catch { setNotice('This screenshot could not be deleted. It is still in your queue.'); }
  };
  return { state, now, activeScreenshot, setActiveScreenshot, notice, setNotice, togglePermission, toggleService, setDefaultMinutes, simulateScreenshot, saveScreenshot, deleteNow };
}
