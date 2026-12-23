import { act, cleanup, renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createInitialState, useScreenshotManager } from '@/hooks/useScreenshotManager';

const bridge = vi.hoisted(() => ({
  native: vi.fn(), platform: vi.fn(), register: vi.fn(),
  plugin: {
    checkPermissions: vi.fn(), requestStoragePermission: vi.fn(), requestOverlayPermission: vi.fn(),
    startService: vi.fn(), stopService: vi.fn(), deleteFile: vi.fn(),
  },
}));
vi.mock('@capacitor/core', () => ({
  Capacitor: { isNativePlatform: bridge.native, getPlatform: bridge.platform },
  registerPlugin: bridge.register,
}));

beforeEach(() => {
  vi.resetAllMocks();
  localStorage.clear();
  bridge.native.mockReturnValue(true);
  bridge.platform.mockReturnValue('android');
  bridge.register.mockReturnValue(bridge.plugin);
  bridge.plugin.checkPermissions.mockResolvedValue({ storage: true, overlay: false });
});
afterEach(() => { cleanup(); vi.restoreAllMocks(); });

async function ready() {
  const hook = renderHook(() => useScreenshotManager());
  await waitFor(() => expect(hook.result.current.state).not.toBeNull());
  await waitFor(() => expect(bridge.plugin.checkPermissions).toHaveBeenCalled());
  return hook;
}

describe('ScreenshotManager Android integration', () => {
  it('registers the exact plugin and replaces cached permission badges with real grants', async () => {
    const cached = createInitialState(Date.now());
    cached.permissions = { files: false, overlay: true };
    localStorage.setItem('snapkeep:v1', JSON.stringify(cached));
    const { result } = await ready();
    expect(bridge.register).toHaveBeenCalledWith('ScreenshotManager');
    await waitFor(() => expect(result.current.state?.permissions).toEqual({ files: true, overlay: false }));
  });

  it('refreshes permissions only on foreground and removes the listener on unmount', async () => {
    const { result, unmount } = await ready();
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    act(() => document.dispatchEvent(new Event('visibilitychange')));
    expect(bridge.plugin.checkPermissions).toHaveBeenCalledTimes(1);
    bridge.plugin.checkPermissions.mockResolvedValue({ storage: false, overlay: true });
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('visible');
    act(() => document.dispatchEvent(new Event('visibilitychange')));
    await waitFor(() => expect(result.current.state?.permissions).toEqual({ files: false, overlay: true }));
    unmount();
    document.dispatchEvent(new Event('visibilitychange'));
    expect(bridge.plugin.checkPermissions).toHaveBeenCalledTimes(2);
  });

  it.each(['files', 'overlay'] as const)('opens the real %s settings and rechecks rather than toggling grants', async permission => {
    const { result } = await ready();
    await act(async () => result.current.togglePermission(permission));
    expect(permission === 'files' ? bridge.plugin.requestStoragePermission : bridge.plugin.requestOverlayPermission).toHaveBeenCalledTimes(1);
    expect(bridge.plugin.checkPermissions).toHaveBeenCalledTimes(2);
    expect(result.current.state?.permissions).toEqual({ files: true, overlay: false });
  });

  it('stops and starts the service before updating its switch', async () => {
    const { result } = await ready();
    await act(async () => result.current.toggleService());
    expect(bridge.plugin.stopService).toHaveBeenCalledTimes(1);
    expect(result.current.state?.enabled).toBe(false);
    await act(async () => result.current.toggleService());
    expect(bridge.plugin.startService).toHaveBeenCalledTimes(1);
    expect(result.current.state?.enabled).toBe(true);
  });

  it('preserves the switch when a service method rejects', async () => {
    bridge.plugin.stopService.mockRejectedValue(new Error('Unimplemented'));
    const { result } = await ready();
    await act(async () => result.current.toggleService());
    expect(result.current.state?.enabled).toBe(true);
    expect(result.current.notice).toContain('could not be changed');
  });

  it('fails safely when permission methods are missing', async () => {
    bridge.register.mockReturnValue({});
    const { result } = renderHook(() => useScreenshotManager());
    await waitFor(() => expect(result.current.notice).toContain('could not be checked'));
    expect(result.current.state?.permissions).toEqual({ files: false, overlay: false });
    await act(async () => result.current.togglePermission('files'));
    expect(result.current.notice).toContain('could not be opened');
  });

  it('retains filePath across reload data validation and deletes by path before syncing the queue', async () => {
    const cached = createInitialState(Date.now());
    cached.screenshots[0] = { ...cached.screenshots[0]!, filePath: '/storage/emulated/0/Pictures/Screenshots/test.png' };
    localStorage.setItem('snapkeep:v1', JSON.stringify(cached));
    const { result } = await ready();
    const item = result.current.state!.screenshots[0]!;
    expect(item.filePath).toBe(cached.screenshots[0]!.filePath);
    await act(async () => result.current.deleteNow(item));
    expect(bridge.plugin.deleteFile).toHaveBeenCalledWith({ filePath: item.filePath });
    expect(result.current.state?.screenshots.some(value => value.id === item.id)).toBe(false);
    expect(result.current.state?.deletedCount).toBe(1);
  });

  it('keeps a screenshot and its storage stats unchanged if native deletion fails', async () => {
    bridge.plugin.deleteFile.mockRejectedValue(new Error('Unimplemented'));
    const { result } = await ready();
    const item = { ...result.current.state!.screenshots[0]!, filePath: '/native/test.png' };
    await act(async () => result.current.deleteNow(item));
    expect(result.current.state?.screenshots.some(value => value.id === item.id)).toBe(true);
    expect(result.current.state?.deletedCount).toBe(0);
    expect(result.current.notice).toContain('still in your queue');
  });

  it('does not call native deletion for a sample without a file path', async () => {
    const { result } = await ready();
    await act(async () => result.current.deleteNow(result.current.state!.screenshots[0]!));
    expect(bridge.plugin.deleteFile).not.toHaveBeenCalled();
    expect(result.current.state?.deletedCount).toBe(1);
  });

  it('never expires native queue entries locally without a confirmed file deletion', async () => {
    const cached = createInitialState(Date.now() - 8 * 86400000);
    localStorage.setItem('snapkeep:v1', JSON.stringify(cached));
    const { result } = await ready();
    expect(result.current.state?.screenshots).toHaveLength(5);
    expect(result.current.state?.deletedCount).toBe(0);
  });

  it('keeps the web preview local, including permission toggles and persisted service changes', async () => {
    bridge.native.mockReturnValue(false);
    const { result } = renderHook(() => useScreenshotManager());
    await waitFor(() => expect(result.current.state).not.toBeNull());
    await act(async () => result.current.togglePermission('overlay'));
    expect(result.current.state?.permissions.overlay).toBe(true);
    await act(async () => result.current.toggleService());
    expect(JSON.parse(localStorage.getItem('snapkeep:v1')!).enabled).toBe(false);
    expect(bridge.register).not.toHaveBeenCalled();
    expect(bridge.plugin.checkPermissions).not.toHaveBeenCalled();
  });
});