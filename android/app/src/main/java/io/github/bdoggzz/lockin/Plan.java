package io.github.bdoggzz.lockin;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import org.json.*;
import java.time.*;

/** Settings, times and permissions. Everything here stays on the phone. */
final class Plan {
  static final int WAKE = 1, NIGHT = 2, PREP = 3, AFTER = 4, TEST = 5, EXTRA = 10;
  static final long MIN = 60_000L;

  private static boolean moved;
  /** kept where the phone can read it before the first unlock, so the alarm still rings after an overnight restart */
  static SharedPreferences p(Context c) {
    Context d = c.createDeviceProtectedStorageContext();
    if (!moved && c.getSystemService(UserManager.class).isUserUnlocked()) { moved = true; if (!d.getSharedPreferences("lockin", 0).contains("cfg")) d.moveSharedPreferencesFrom(c, "lockin"); }
    return d.getSharedPreferences("lockin", 0);
  }
  static JSONObject cfg(Context c) { try { return new JSONObject(p(c).getString("cfg", "{}")); } catch (JSONException e) { return new JSONObject(); } }
  static LocalTime time(String s, String d) { try { return LocalTime.parse(s); } catch (Exception e) { return LocalTime.parse(d); } }
  static long at(LocalDate d, LocalTime t) { return d.atTime(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }
  static boolean on(JSONObject o, String k, boolean d) { return o.optBoolean(k, d); }

  /** days is seven 0 or 1 characters starting on Sunday */
  static boolean day(String mask, LocalDate d) { int i = d.getDayOfWeek().getValue() % 7; return mask.length() == 7 && mask.charAt(i) == '1'; }

  static long nextWake(Context c) {
    JSONObject o = cfg(c); if (!on(o, "alarm", false)) return 0;
    long now = System.currentTimeMillis(); LocalDate d = LocalDate.now();
    JSONObject one = o.optJSONObject("once");
    for (int i = 0; i < 9; i++, d = d.plusDays(1)) {
      boolean single = one != null && d.toString().equals(one.optString("d"));
      if (!single && !day(o.optString("days", "1111111"), d)) continue;
      long t = at(d, time(single ? one.optString("t") : o.optString("wake"), "06:00"));
      if (t > now + 1000) return t;
    }
    return 0;
  }
  static long nextNight(Context c) {
    JSONObject o = cfg(c); long w = nextWake(c); if (w == 0 || !on(o, "nightLock", true)) return 0;
    double h = Math.max(8, Math.min(9, o.optDouble("sleep", 8.5)));
    return w - (long) (h * 60) * MIN - 60 * MIN;
  }

  static PendingIntent pi(Context c, int what) {
    return PendingIntent.getBroadcast(c, what, new Intent(c, Rx.class).setAction("lockin." + what).putExtra("what", what), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }
  static boolean exact(Context c) { return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms(); }
  static void set(Context c, int what, long t) {
    AlarmManager m = c.getSystemService(AlarmManager.class); if (t <= System.currentTimeMillis()) return;
    if (exact(c)) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c, what)); else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi(c, what));
  }
  static void ring(Context c, int what, long t) {
    PendingIntent show = PendingIntent.getActivity(c, 90, new Intent(c, Main.class), PendingIntent.FLAG_IMMUTABLE);
    if (exact(c)) c.getSystemService(AlarmManager.class).setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), pi(c, what)); else set(c, what, t);
  }

  static void schedule(Context c) {
    AlarmManager m = c.getSystemService(AlarmManager.class);
    for (int i = WAKE; i <= AFTER; i++) m.cancel(pi(c, i)); for (int i = 0; i < 5; i++) m.cancel(pi(c, EXTRA + i));
    JSONObject o = cfg(c); long w = nextWake(c), now = System.currentTimeMillis();
    if (w > 0) ring(c, WAKE, w); scheduleExtra(c, now);
    long n = nextNight(c); if (n > 0) { set(c, NIGHT, n); set(c, PREP, n - 30 * MIN); }
    if (on(o, "alarm", false)) { LocalDate d = LocalDate.now();
      for (int i = 0; i < 8; i++, d = d.plusDays(1)) { long t = at(d, time(o.optString("out"), "15:00")) + 15 * MIN; if (day(o.optString("school", "0111110"), d) && t > now) { set(c, AFTER, t); break; } } }
  }

  /** locks the person planned themselves, like family dinner */
  static JSONObject extra(Context c, int i) { JSONArray a = cfg(c).optJSONArray("locks"); JSONObject o = a == null ? null : a.optJSONObject(i); return o == null || !o.optBoolean("on", true) ? null : o; }
  static long length(JSONObject o) { return Math.max(5, Math.min(180, o.optInt("min", 45))) * MIN; }
  static void scheduleExtra(Context c, long now) {
    for (int i = 0; i < 5; i++) { JSONObject o = extra(c, i); if (o == null) continue; LocalDate d = LocalDate.now();
      for (int k = 0; k < 8; k++, d = d.plusDays(1)) { long t = at(d, time(o.optString("at"), "18:00")); if (day(o.optString("days"), d) && t > now + 1000) { set(c, EXTRA + i, t); break; } } }
  }

  /** a finished or broken lock is written down so the plan can tick itself */
  static void result(Context c, String kind, long start, String r) {
    try { JSONObject all = new JSONObject(p(c).getString("results", "{}")); String d = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDateTime().minusHours(4).toLocalDate().toString();
      JSONObject x = all.optJSONObject(d); if (x == null) all.put(d, x = new JSONObject()); x.put(kind, r);
      while (all.length() > 20) { String min = null; for (java.util.Iterator<String> i = all.keys(); i.hasNext(); ) { String k = i.next(); if (min == null || k.compareTo(min) < 0) min = k; } all.remove(min); }
      p(c).edit().putString("results", all.toString()).apply(); } catch (JSONException ignored) { }
  }

  static boolean usage(Context c) { return c.getSystemService(AppOpsManager.class).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED; }
  static boolean overlay(Context c) { return Settings.canDrawOverlays(c); }
  static boolean notif(Context c) { return c.getSystemService(NotificationManager.class).areNotificationsEnabled(); }
  static boolean full(Context c) { return Build.VERSION.SDK_INT < 34 || c.getSystemService(NotificationManager.class).canUseFullScreenIntent(); }

  static void channels(Context c) {
    NotificationManager m = c.getSystemService(NotificationManager.class);
    NotificationChannel a = new NotificationChannel("alarm", "Morning alarm", NotificationManager.IMPORTANCE_HIGH); a.setSound(null, null); a.setBypassDnd(true); a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC); m.createNotificationChannel(a);
    NotificationChannel l = new NotificationChannel("lock", "Phone lock", NotificationManager.IMPORTANCE_LOW); m.createNotificationChannel(l);
    m.createNotificationChannel(new NotificationChannel("remind", "Reminders", NotificationManager.IMPORTANCE_DEFAULT));
  }
  static String clock(Context c, long t) { return android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(t)); }
}
