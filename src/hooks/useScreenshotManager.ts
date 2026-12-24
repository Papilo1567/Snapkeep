import { useCallback, useEffect, useRef, useState } from 'react';
import { Capacitor, registerPlugin } from '@capacitor/core';
import { z } from 'zod';

export const TIMER_OPTIONS = [{ label: '15 mins', minutes: 15 }, { label: '1 hour', minutes: 60 }, { label: '24 hours', minutes: 1440 }, { label: '7 days', minutes: 10080 }];
const screenshotSchema = z.object({ id: z.string(), name: z.string(), kind: z.enum(['travel', 'receipt', 'recipe', 'design', 'music']), size: z.number().positive(), createdAt: z.number(), deleteAt: z.number().nullable(), filePath: z.string().min(1).optional() });
const stateSchema = z.object({ enabled: z.boolean(), permissions: z.object({ files: z.boolean(), overlay: z.boolean() }), defaultMinutes: z.number().min(1).max(525600), screenshots: z.array(screenshotSchema), savedMB: z.number().nonnegative(), deletedCount: z.number().nonnegative() });
export type Screenshot = z.infer<typeof screenshotSchema>;
export type ManagerState = z.infer<typeof stateSchema>;
export type Permission = 'files' | 'overlay';
const STORAGE_KEY = 'snapkeep:v1';

// The Android implementation registers under 'ScreenshotManager'
export interface ScreenshotNativeBridge {
  checkPermissions: () => Promise<{
    hasStoragePermission?: boolean;
    hasOverlayPermission?: boolean;
    isServiceRunning?: boolean;
    storage?: boolean;
    overlay?: boolean;
  }>;
  requestStoragePermission: () => Promise<void>;
  requestOverlayPermission: () => Promise<void>;
  startService: () => Promise<void>;
  stopService: () => Promise<void>;
  deleteFile: (options: { filePath: string }) => Promise<void>;
  addListener?: (
    eventName: 'onScreenshotDetected',
    listenerFunc: (data: { filePath: string; timestamp?: number }) => void
  ) => Promise<{ remove: () => void }>;
}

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
  const nativeAndroid = useRef(false);
  const nativeBridge = useRef<ScreenshotNativeBridge | null>(null);
  const serviceBusy = useRef(false);

  const refreshPermissions = useCallback(async () => {
    if (!nativeAndroid.current) return;
    try {
      if (!nativeBridge.current) throw new Error('ScreenshotManager is unavailable');
      const res = await nativeBridge.current.checkPermissions();
      const storage = Boolean(res.hasStoragePermission ?? res.storage);
      const overlay = Boolean(res.hasOverlayPermission ?? res.overlay);
      const serviceRunning = Boolean(res.isServiceRunning);

      setState(current => current ? {
        ...current,
        enabled: serviceRunning || current.enabled,
        permissions: { files: storage, overlay }
      } : current);
    } catch {
      // Never display cached mock permissions as Android grants when a check fails.
      setState(current => current ? { ...current, permissions: { files: false, overlay: false } } : current);
      setNotice('Android permissions could not be checked. Make sure ScreenshotManager is installed, then try again.');
    }
  }, []);

  useEffect(() => {
    try {
      nativeAndroid.current = Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';
      if (nativeAndroid.current) {
        nativeBridge.current = registerPlugin<ScreenshotNativeBridge>('ScreenshotManager');
      }
    } catch { setNotice('The Android connection is unavailable. Please reopen the app.'); }

    const time = Date.now();
    setNow(time);
    let initial = createInitialState(time);
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const result = stateSchema.safeParse(JSON.parse(raw));
        if (result.success) initial = result.data;
      }
    } catch { setNotice('Your saved data could not be read. A fresh demo is ready.'); }

    setState(nativeAndroid.current ? { ...initial, permissions: { files: false, overlay: false } } : expireScreenshots(initial, time));
    void refreshPermissions();

    const onAppResumeOrFocus = () => {
      void refreshPermissions();
    };

    const onVisibilityChange = () => {
      if (document.visibilityState === 'visible') void refreshPermissions();
    };

    document.addEventListener('visibilitychange', onVisibilityChange);
    window.addEventListener('focus', onAppResumeOrFocus);

    let listenerHandle: { remove: () => void } | null = null;
    if (nativeAndroid.current && nativeBridge.current?.addListener) {
      nativeBridge.current.addListener('onScreenshotDetected', (data) => {
        if (!data.filePath) return;
        const nowTime = Date.now();
        const filename = data.filePath.split(/[/\\]/).pop() || 'New Screenshot';
        const newScreenshot: Screenshot = {
          id: crypto.randomUUID(),
          name: filename,
          kind: 'travel',
          size: 2.5,
          createdAt: nowTime,
          deleteAt: null,
          filePath: data.filePath,
        };
        setActiveScreenshot(newScreenshot);
      }).then(handle => {
        listenerHandle = handle;
      }).catch(() => {});
    }

    return () => {
      document.removeEventListener('visibilitychange', onVisibilityChange);
      window.removeEventListener('focus', onAppResumeOrFocus);
      listenerHandle?.remove();
    };
  }, [refreshPermissions]);

  useEffect(() => {
    if (!state) return;
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch { setNotice('Storage is unavailable. Changes will not survive a refresh.'); }
  }, [state]);

  useEffect(() => {
    const interval = window.setInterval(() => {
      const time = Date.now(); setNow(time);
      if (!nativeAndroid.current) setState(current => current ? expireScreenshots(current, time) : current);
    }, 1000);
    return () => window.clearInterval(interval);
  }, []);

  const togglePermission = useCallback(async (permission: Permission) => {
    if (nativeAndroid.current) {
      try {
        if (!nativeBridge.current) throw new Error('ScreenshotManager is unavailable');
        if (permission === 'files') await nativeBridge.current.requestStoragePermission();
        else await nativeBridge.current.requestOverlayPermission();
        await refreshPermissions();
      } catch { setNotice('Android permission settings could not be opened. Please try again.'); }
      return;
    }
    setState(current => current ? { ...current, permissions: { ...current.permissions, [permission]: !current.permissions[permission] } } : current);
  }, [refreshPermissions]);

  const toggleService = useCallback(async () => {
    if (!state || serviceBusy.current) return;
    serviceBusy.current = true;
    const enabled = !state.enabled;
    try {
      if (nativeAndroid.current) {
        if (!nativeBridge.current) throw new Error('ScreenshotManager is unavailable');
        if (enabled) await nativeBridge.current.startService();
        else await nativeBridge.current.stopService();
      }
      setState(current => current ? { ...current, enabled } : current);
    } catch { setNotice('The Android service could not be changed. Please try again.'); }
    finally { serviceBusy.current = false; }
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
    setState(current => current ? { ...current, screenshots: [updated, ...current.screenshots.filter(item => item.id !== updated.id)] } : current);
    setActiveScreenshot(null);
    setNotice(minutes === null ? 'Safe in your vault. This one is a keeper.' : 'Timer set. We’ll take care of the cleanup.');
  };

  const deleteNow = async (screenshot: Screenshot) => {
    try {
      if (nativeAndroid.current && screenshot.filePath) {
        if (!nativeBridge.current) throw new Error('ScreenshotManager is unavailable');
        await nativeBridge.current.deleteFile({ filePath: screenshot.filePath });
      }
      setState(current => current ? removeScreenshots(current, [screenshot.id]) : current);
      setActiveScreenshot(null); setNotice('Screenshot deleted. A little more breathing room.');
    } catch { setNotice('This screenshot could not be deleted. It is still in your queue.'); }
  };

  return { state, now, activeScreenshot, setActiveScreenshot, notice, setNotice, togglePermission, toggleService, setDefaultMinutes, simulateScreenshot, saveScreenshot, deleteNow };
}
