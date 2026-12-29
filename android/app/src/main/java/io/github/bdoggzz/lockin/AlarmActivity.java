package io.github.bdoggzz.lockin;

import android.app.Activity;
import android.app.KeyguardManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

/** The full screen alarm. No snooze on purpose. */
public class AlarmActivity extends Activity {
  Typeface big, body; TextView time, head, sub; LinearLayout list; Button b; boolean up, test; final Handler h = new Handler(Looper.getMainLooper());
  @Override protected void onCreate(Bundle s) {
    super.onCreate(s); if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    test = getIntent().getBooleanExtra("test", false); big = Ui.big(this); body = Ui.body(this); int c = Ui.color(this);
    getWindow().setStatusBarColor(c); getWindow().setNavigationBarColor(c);
    LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); v.setBackgroundColor(c); int p = Ui.dp(this, 26); v.setPadding(p, p, p, p);
    v.setOnApplyWindowInsetsListener((x, in) -> { x.setPadding(p, p + in.getSystemWindowInsetTop(), p, p + in.getSystemWindowInsetBottom()); return in; });
    time = Ui.text(this, "", 104, big, Color.WHITE); v.addView(time); head = Ui.text(this, test ? "Test alarm" : "Time to get up", 34, big, Color.WHITE); v.addView(head);
    sub = Ui.text(this, "Your alarm rings until you tap the button.", 18, body, 0xDDFFFFFF); sub.setPadding(0, Ui.dp(this, 6), 0, 0); v.addView(sub);
    list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setVisibility(View.GONE); list.setPadding(0, Ui.dp(this, 18), 0, 0);
    String[] t = {"Get ready for the day", "Pray, meditate or journal", "Eat a healthy, nutritious breakfast", "Make your bed and clean your room", "Get 5 minutes of sunshine"};
    for (int i = 0; i < t.length; i++) { TextView r = Ui.text(this, (i + 1) + "   " + t[i], 20, body, Color.WHITE); r.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9)); list.addView(r); }
    ScrollView sc = new ScrollView(this); sc.addView(list); v.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
    b = Ui.button(this, "I'm up", c); v.addView(b, new LinearLayout.LayoutParams(-1, Ui.dp(this, 72)));
    b.setOnClickListener(x -> { if (up) { finish(); return; } AlarmService.up(this); awake(); });
    setContentView(v); tick(); if (!AlarmService.ringing && !test) h.postDelayed(() -> { if (!AlarmService.ringing && !up) awake(); }, 1500);
  }
  void awake() { up = true; head.setText(test ? "The alarm works" : "Good morning"); boolean lock = Plan.on(Plan.cfg(this), "morningLock", true); sub.setText(test ? "This is what you will see each morning." : lock ? "Your phone is locked for the first hour. Go in this order:" : "Leave your phone alone for the first hour. Go in this order:"); list.setVisibility(View.VISIBLE); b.setText(test ? "Close" : "Put the phone down"); }
  void tick() { time.setText(Plan.clock(this, System.currentTimeMillis())); h.postDelayed(this::tick, 1000); }
  @Override public void onBackPressed() { if (up) super.onBackPressed(); }
  @Override public boolean dispatchKeyEvent(KeyEvent e) { return !up && e.getKeyCode() == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e); }
  @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
