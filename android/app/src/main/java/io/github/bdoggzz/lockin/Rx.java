package io.github.bdoggzz.lockin;

import android.app.*;
import android.content.*;

/** Wakes up at the planned times and after a restart. */
public class Rx extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    Plan.channels(c); String a = i.getAction() == null ? "" : i.getAction(); long now = System.currentTimeMillis();
    /* other apps can send to this receiver, so only our own private intents carry a plan number */
    int what = a.startsWith("lockin.") ? i.getIntExtra("what", 0) : 0;
    if (what == Plan.WAKE || what == Plan.TEST) {
      if (what == Plan.WAKE && !Plan.on(Plan.cfg(c), "alarm", false)) return;
      AlarmService.start(c, what == Plan.TEST);
      if (what == Plan.WAKE && Plan.on(Plan.cfg(c), "morningLock", true)) { LockService.finishOld(c); LockService.begin(c, "morning", now, now + 60 * Plan.MIN); }
    } else if (what == Plan.NIGHT) { long w = Plan.nextWake(c); if (w > now && w - now < 11 * 60 * Plan.MIN) { LockService.finishOld(c); LockService.begin(c, "night", now, w); }
    } else if (what == Plan.PREP) { long n = Plan.nextNight(c); note(c, 21, "Your phone locks at " + Plan.clock(c, n > now ? n : now + 30 * Plan.MIN), "Check tomorrow's alarm, then grab your book and some paper.");
    } else if (what == Plan.AFTER) note(c, 22, "School is out", "Get outside or active for at least 30 minutes, then start your homework hour.");
    else if (what >= Plan.EXTRA && what < Plan.EXTRA + 5) { org.json.JSONObject o = Plan.extra(c, what - Plan.EXTRA); if (o != null && !LockService.active(c)) { LockService.finishOld(c); Plan.p(c).edit().putString("label", o.optString("n", "Phone away")).commit(); LockService.begin(c, "extra", now, now + Plan.length(o)); } }
    else if (a.equals(Intent.ACTION_LOCKED_BOOT_COMPLETED)) { Plan.schedule(c); return; }
    else if (a.equals(Intent.ACTION_BOOT_COMPLETED) || a.equals(Intent.ACTION_MY_PACKAGE_REPLACED)) LockService.resume(c);
    if (what != Plan.TEST) Plan.schedule(c);
  }
  static void note(Context c, int id, String t, String b) {
    if (!Plan.notif(c)) return;
    c.getSystemService(NotificationManager.class).notify(id, new Notification.Builder(c, "remind").setSmallIcon(R.drawable.ic_lock).setColor(0xFF0D5C75).setContentTitle(t).setContentText(b).setStyle(new Notification.BigTextStyle().bigText(b)).setAutoCancel(true)
      .setContentIntent(PendingIntent.getActivity(c, 91, new Intent(c, Main.class), PendingIntent.FLAG_IMMUTABLE)).build());
  }
}
