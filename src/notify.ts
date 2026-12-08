import * as Notifications from 'expo-notifications';
import * as TaskManager from 'expo-task-manager';
import * as BackgroundTask from 'expo-background-task';
import { Platform } from 'react-native';
import { readJSON } from './storage';
import type { Settings } from './settings';
import { loadWeather, forecastLine } from './api/weather';
import { loadNews } from './api/news';

export const BG_TASK = 'haberfinans-refresh';

try {
  Notifications.setNotificationHandler({
    handleNotification: async () => ({ shouldShowBanner: true, shouldShowList: true, shouldPlaySound: false, shouldSetBadge: false }),
  });
} catch (e) {
  console.warn('notification handler', e);
}

export async function ensurePermission() {
  if (Platform.OS === 'android') {
    await Notifications.setNotificationChannelAsync('weather', { name: 'Hava durumu', importance: Notifications.AndroidImportance.DEFAULT });
  }
  const cur = await Notifications.getPermissionsAsync();
  if (cur.granted) return true;
  const req = await Notifications.requestPermissionsAsync();
  return req.granted;
}

/** Refresh forecasts and (re)schedule the daily morning weather notification. */
export async function refreshWeatherNotification(settings?: Settings) {
  const s = settings ?? readJSON<Settings | null>('settings', null);
  if (!s) return;
  const cities = s.cities.filter((c) => c.notify);
  await Notifications.cancelAllScheduledNotificationsAsync();
  if (!cities.length) return;
  const { data } = await loadWeather(s.cities);
  const lines = (data ?? []).filter((f) => cities.some((c) => c.name === f.name)).map(forecastLine);
  await Notifications.scheduleNotificationAsync({
    content: { title: 'Günün hava durumu', body: lines.length ? lines.join('\n') : 'Hava durumunu görmek için dokunun.' },
    trigger: { type: Notifications.SchedulableTriggerInputTypes.DAILY, hour: s.notifyHour, minute: s.notifyMinute, channelId: 'weather' },
  });
}

try {
TaskManager.defineTask(BG_TASK, async () => {
  try {
    await Promise.allSettled([refreshWeatherNotification(), loadNews()]);
    return BackgroundTask.BackgroundTaskResult.Success;
  } catch {
    return BackgroundTask.BackgroundTaskResult.Failed;
  }
});
} catch (e) {
  console.warn('defineTask', e);
}

export async function registerBackground() {
  try {
    const status = await BackgroundTask.getStatusAsync();
    if (status === BackgroundTask.BackgroundTaskStatus.Available && !(await TaskManager.isTaskRegisteredAsync(BG_TASK))) {
      await BackgroundTask.registerTaskAsync(BG_TASK, { minimumInterval: 60 * 3 });
    }
  } catch {}
}
