package io.github.bdoggzz.lockin;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.util.Locale;

/** Rings until the person says they are up, then reads out what to do first. */
public class AlarmService extends Service {
  static volatile boolean ringing;
  MediaPlayer mp; Vibrator vib; TextToSpeech tts; PowerManager.WakeLock wl; final Handler h = new Handler(Looper.getMainLooper());
  static final AudioAttributes AA = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();

  static void start(Context c, boolean test) { c.startForegroundService(new Intent(c, AlarmService.class).setAction("ring").putExtra("test", test)); }
  static void up(Context c) { if (ringing) c.startService(new Intent(c, AlarmService.class).setAction("up")); }

  @Override public IBinder onBind(Intent i) { return null; }
  @Override public int onStartCommand(Intent i, int f, int id) {
    if (i != null && "up".equals(i.getAction())) { stopRing(); speak(); return START_NOT_STICKY; }
    boolean test = i != null && i.getBooleanExtra("test", false); Plan.channels(this); ringing = true;
    PendingIntent open = PendingIntent.getActivity(this, 80, new Intent(this, AlarmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("test", test), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    PendingIntent up = PendingIntent.getService(this, 81, new Intent(this, AlarmService.class).setAction("up"), PendingIntent.FLAG_IMMUTABLE);
    Notification n = new Notification.Builder(this, "alarm").setSmallIcon(R.drawable.ic_lock).setColor(0xFF0D5C75).setContentTitle(test ? "This is a test alarm" : "Time to get up").setContentText("Get ready, then pray, meditate or journal.")
      .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setContentIntent(open).setFullScreenIntent(open, true).addAction(new Notification.Action.Builder(null, "I'm up", up).build()).build();
    if (Build.VERSION.SDK_INT >= 34) startForeground(11, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); else startForeground(11, n);
    if (wl == null) { wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lockin:alarm"); wl.acquire(12 * Plan.MIN); }
    if (mp == null) { loud(); ring(); }
    if (Plan.overlay(this)) try { startActivity(new Intent(this, AlarmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("test", test)); } catch (Exception ignored) { }
    h.postDelayed(() -> { stopRing(); stopSelf(); }, 10 * Plan.MIN);
    return START_NOT_STICKY;
  }
  /* an alarm nobody can hear is no alarm: bring the alarm volume up to 70% while it rings, then put it back */
  int was = -1;
  void loud() { try { AudioManager a = getSystemService(AudioManager.class); int v = a.getStreamVolume(AudioManager.STREAM_ALARM), t = Math.round(a.getStreamMaxVolume(AudioManager.STREAM_ALARM) * .7f); if (v < t) { a.setStreamVolume(AudioManager.STREAM_ALARM, t, 0); was = v; } } catch (Exception ignored) { } }
  void ring() {
    for (int t : new int[]{RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE, RingtoneManager.TYPE_NOTIFICATION}) {
      try { android.net.Uri u = RingtoneManager.getActualDefaultRingtoneUri(this, t); if (u == null) u = RingtoneManager.getDefaultUri(t); if (u == null) continue;
        MediaPlayer m = new MediaPlayer(); m.setAudioAttributes(AA); m.setDataSource(this, u); m.setLooping(true); m.prepare(); m.start(); mp = m; break; } catch (Exception ignored) { }
    }
    if (mp == null) beep.run();
    vib = getSystemService(Vibrator.class); if (vib != null) vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 600, 500}, 0), AA);
  }
  /* if the phone has no usable alarm sound, make one */
  ToneGenerator tone; final Runnable beep = new Runnable() { public void run() { if (!ringing) return; try { if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100); tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 900); } catch (Exception ignored) { } h.postDelayed(this, 1400); } };
  void stopRing() { ringing = false; h.removeCallbacksAndMessages(null); if (mp != null) { try { mp.stop(); } catch (Exception ignored) { } mp.release(); mp = null; } if (tone != null) { tone.release(); tone = null; } if (vib != null) vib.cancel(); }
  void speak() {
    h.postDelayed(this::stopSelf, 25_000);
    if (!Plan.on(Plan.cfg(this), "voice", true)) { stopSelf(); return; }
    tts = new TextToSpeech(this, s -> { if (s != TextToSpeech.SUCCESS || tts == null) { stopSelf(); return; } tts.setAudioAttributes(AA); tts.setLanguage(Locale.US); tts.setSpeechRate(.95f);
      tts.setOnUtteranceProgressListener(new UtteranceProgressListener() { public void onStart(String u) { } public void onDone(String u) { h.post(() -> stopSelf()); } public void onError(String u) { h.post(() -> stopSelf()); } });
      tts.speak("Good morning. First, get ready for the day. Then pray, meditate, or journal. Leave your phone alone for the first hour.", TextToSpeech.QUEUE_FLUSH, null, "am"); });
  }
  @Override public void onDestroy() { stopRing(); if (was >= 0) try { getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, was, 0); } catch (Exception ignored) { } if (tts != null) { tts.shutdown(); tts = null; } if (wl != null && wl.isHeld()) wl.release(); super.onDestroy(); }
}
