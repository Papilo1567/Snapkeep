import { describe, expect, it } from 'vitest';
import { countdown, createInitialState, expireScreenshots, removeScreenshots, scheduleScreenshot } from '@/hooks/useScreenshotManager';
const now = 1700000000000;
describe('SnapKeep timer rules', () => {
  it.each([15, 60, 1440, 10080])('schedules deletion after %i minutes', minutes => {
    const item = createInitialState(now).screenshots[0]!;
    expect(scheduleScreenshot(item, minutes, now).deleteAt).toBe(now + minutes * 60000);
  });
  it('supports a custom duration', () => {
    expect(scheduleScreenshot(createInitialState(now).screenshots[0]!, 42, now).deleteAt).toBe(now + 42 * 60000);
  });
  it('rejects invalid durations', () => {
    expect(() => scheduleScreenshot(createInitialState(now).screenshots[0]!, 0, now)).toThrow();
    expect(() => scheduleScreenshot(createInitialState(now).screenshots[0]!, NaN, now)).toThrow();
  });
  it('expires due screenshots and preserves kept screenshots', () => {
    const state = createInitialState(now);
    const next = expireScreenshots(state, now + 7 * 86400000);
    expect(next.screenshots.map(item => item.id)).toEqual(['demo-music']);
    expect(next.savedMB).toBeCloseTo(8.5);
    expect(next.deletedCount).toBe(4);
  });
  it('pauses cleanup with the master service off', () => {
    const state = { ...createInitialState(now), enabled: false };
    expect(expireScreenshots(state, now + 7 * 86400000)).toBe(state);
  });
  it('cannot silently delete without files permission', () => {
    const state = createInitialState(now); state.permissions.files = false;
    expect(expireScreenshots(state, now + 7 * 86400000)).toBe(state);
  });
  it('counts storage only once for deleted screenshots', () => {
    const state = removeScreenshots(createInitialState(now), ['demo-travel']);
    expect(state.savedMB).toBe(2.4);
    expect(removeScreenshots(state, ['demo-travel']).savedMB).toBe(2.4);
  });
  it('shows live minute countdowns', () => {
    expect(countdown(now + 42 * 60000, now)).toBe('Deletes in 42m');
    expect(countdown(now + 42 * 60000, now + 60000)).toBe('Deletes in 41m');
    expect(countdown(now, now)).toBe('Due now');
  });
});
