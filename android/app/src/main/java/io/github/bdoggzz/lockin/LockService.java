package io.github.bdoggzz.lockin;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.provider.*;
import android.telecom.TelecomManager;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;
import java.util.*;

/** While a lock is on, covers every app that is not allowed. Calls, texts, settings and emergency screens always work. */
public class LockService extends Service {
  final Handler h = new Handler(Looper.getMainLooper()); final Set<String> ok = new HashSet<>();
  View cover; TextView left; Button esc; String front; long seen; long escAt; BroadcastReceiver scr; boolean awake = true;

  static String kind(Context c) { return Plan.p(c).getString("kind", ""); }
  static long until(Context c) { return Plan.p(c).getLong("until", 0); }
  static long since(Context c) { return Plan.p(c).getLong("since", 0); }
  static boolean active(Context c) { return !kind(c).isEmpty() && until(c) > System.currentTimeMillis(); }
  static void begin(Context c, String kind, long from, long to) { Plan.p(c).edit().putString("kind", kind).putLong("since", from).putLong("until", to).commit(); go(c); }
  static void go(Context c) { try { c.startForegroundService(new Intent(c, LockService.class)); } catch (Exception ignored) { } }
  static void resume(Context c) { if (active(c)) go(c); else finishOld(c); }
  /** close a lock that ran out */
  static void finishOld(Context c) { String k = kind(c); if (k.isEmpty()) return; Plan.result(c, k, since(c), until(c) <= System.currentTimeMillis() + 5000 ? "done" : "cut"); clear(c); }
  static void clear(Context c) { Plan.p(c).edit().remove("kind").remove("since").remove("until").commit(); }
  static void broken(Context c) { String k = kind(c); if (!k.isEmpty()) Plan.result(c, k, since(c), "broken"); clear(c); c.stopService(new Intent(c, LockService.class)); }

  @Override public IBinder onBind(Intent i) { return null; }
  @Override public int onStartCommand(Intent i, int f, int id) {
    Plan.channels(this); Notification n = new Notification.Builder(this, "lock").setSmallIcon(R.drawable.ic_lock).setColor(0xFF0D5C75).setContentTitle("Locked in until " + Plan.clock(this, until(this))).setContentText(what()).setOngoing(true)
      .setContentIntent(PendingIntent.getActivity(this, 92, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE)).build();
    if (Build.VERSION.SDK_INT >= 34) startForeground(12, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(12, n);
    if (!active(this)) { finishOld(this); stopSelf(); return START_NOT_STICKY; }
    allowed(); seen = System.currentTimeMillis() - 6 * 60 * Plan.MIN;
    if (scr == null) { scr = new BroadcastReceiver() { public void onReceive(Context c, Intent x) { awake = Intent.ACTION_SCREEN_ON.equals(x.getAction()); h.removeCallbacks(loop); h.post(loop); } }; IntentFilter q = new IntentFilter(Intent.ACTION_SCREEN_ON); q.addAction(Intent.ACTION_SCREEN_OFF); registerReceiver(scr, q); }
    awake = getSystemService(PowerManager.class).isInteractive(); h.removeCallbacks(loop); h.post(loop); return START_STICKY;
  }
  String what() { switch (kind(this)) { case "morning": return "First hour of the day, no phone."; case "homework": return "Homework time."; case "focus": return "Focus time. One thing at a time."; case "family": return "Family time."; case "extra": return Plan.p(this).getString("label", "Phone away") + "."; default: return "Read, write, then sleep."; } }

  void allowed() {
    ok.clear(); Collections.addAll(ok, getPackageName(), "android", "com.android.systemui", "com.android.settings", "com.android.phone", "com.android.server.telecom", "com.android.incallui", "com.samsung.android.incallui", "com.android.emergency", "com.google.android.apps.safetyhub", "com.sec.android.app.safetyassurance",
      "com.android.permissioncontroller", "com.google.android.permissioncontroller", "com.android.packageinstaller", "com.google.android.packageinstaller", "com.android.contacts", "com.google.android.contacts", "com.samsung.android.app.contacts", "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage");
    TelecomManager t = getSystemService(TelecomManager.class); if (t != null && t.getDefaultDialerPackage() != null) ok.add(t.getDefaultDialerPackage());
    String sms = Telephony.Sms.getDefaultSmsPackage(this); if (sms != null) ok.add(sms);
    for (ResolveInfo r : getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL)) ok.add(r.activityInfo.packageName);
    String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD); if (ime != null && ime.contains("/")) ok.add(ime.substring(0, ime.indexOf('/')));
    if (kind(this).matches("homework|focus")) ok.add("io.github.bdoggzz.study");
    JSONArray a = Plan.cfg(this).optJSONArray("allow"); if (a != null) for (int i = 0; i < a.length(); i++) ok.add(a.optString(i));
  }
  final Runnable loop = new Runnable() { public void run() {
    if (!active(LockService.this)) { finishOld(LockService.this); hide(); done(); stopSelf(); return; }
    long l = until(LockService.this) - System.currentTimeMillis();
    if (!awake) { hide(); h.postDelayed(this, Math.min(l + 200, 5 * Plan.MIN)); return; }
    look(); if (front != null && !ok.contains(front) && Plan.overlay(LockService.this)) show(); else hide();
    h.postDelayed(this, 600);
  } };
  void look() {
    if (!Plan.usage(this)) { front = null; return; } long now = System.currentTimeMillis();
    UsageEvents e = getSystemService(UsageStatsManager.class).queryEvents(seen, now); if (e == null) return; UsageEvents.Event x = new UsageEvents.Event();
    while (e.hasNextEvent()) { e.getNextEvent(x); if (x.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) { front = x.getPackageName(); seen = x.getTimeStamp(); } }
    seen = Math.max(seen, now - 10_000);
  }
  void done() { if (kind(this).isEmpty()) Rx.note(this, 23, "Lock finished", "You made it the whole way. Open Lock In to see what is next."); }

  void show() {
    if (cover != null) { paint(); return; } int c = Ui.color(this), p = Ui.dp(this, 26); LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); v.setGravity(Gravity.CENTER_VERTICAL); v.setBackgroundColor(c); v.setPadding(p, p * 2, p, p * 2); v.setClickable(true);
    left = Ui.text(this, "", 96, Ui.big(this), Color.WHITE); v.addView(left); v.addView(Ui.text(this, "Locked in", 36, Ui.big(this), Color.WHITE));
    TextView t = Ui.text(this, what() + " Calls and texts still work.", 19, Ui.body(this), 0xE6FFFFFF); t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 30)); v.addView(t);
    Button b = Ui.button(this, "Back to it", c); b.setOnClickListener(x -> { hide(); front = null; startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }); v.addView(b, new LinearLayout.LayoutParams(-1, Ui.dp(this, 68)));
    esc = new Button(this, null, android.R.attr.borderlessButtonStyle); esc.setAllCaps(false); esc.setTypeface(Ui.body(this)); esc.setTextSize(17); esc.setTextColor(Color.WHITE); esc.setText("I need my phone"); escAt = 0;
    esc.setOnClickListener(x -> { if (escAt == 0) { escAt = SystemClock.elapsedRealtime() + 60_000; paint(); } else if (SystemClock.elapsedRealtime() >= escAt) { hide(); broken(this); } }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 64)); lp.topMargin = Ui.dp(this, 10); v.addView(esc, lp);
    WindowManager.LayoutParams w = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
    try { getSystemService(WindowManager.class).addView(v, w); cover = v; paint(); } catch (Exception ignored) { }
  }
  void paint() {
    long l = Math.max(0, until(this) - System.currentTimeMillis()) / 1000; left.setText(l >= 3600 ? l / 3600 + "h " + String.format(Locale.US, "%02dm", l % 3600 / 60) : l / 60 + ":" + String.format(Locale.US, "%02d", l % 60));
    if (escAt > 0) { long s = (escAt - SystemClock.elapsedRealtime() + 999) / 1000; esc.setText(s > 0 ? "Think it over. You can unlock in " + s : "Unlock and end this session"); }
  }
  void hide() { if (cover == null) return; try { getSystemService(WindowManager.class).removeView(cover); } catch (Exception ignored) { } cover = null; }
  @Override public void onDestroy() { h.removeCallbacksAndMessages(null); hide(); if (scr != null) { unregisterReceiver(scr); scr = null; } super.onDestroy(); }
}
