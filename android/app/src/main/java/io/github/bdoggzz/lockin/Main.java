package io.github.bdoggzz.lockin;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import org.json.*;
import java.util.*;

/** Shows the plan (the same pages as the website, stored inside the app) and gives it the alarm and the lock. */
public class Main extends Activity {
  WebView w;
  static final String HOME = "file:///android_asset/index.html";
  @Override protected void onCreate(Bundle s) {
    super.onCreate(s); Plan.channels(this); w = new WebView(this); WebSettings q = w.getSettings(); q.setJavaScriptEnabled(true); q.setDomStorageEnabled(true); q.setTextZoom(Math.round(100 * Math.min(1.3f, getResources().getConfiguration().fontScale)));
    w.setBackgroundColor(Color.TRANSPARENT); w.addJavascriptInterface(new Bridge(), "Phone");
    /* only our own page ever loads in here, so nothing else can reach the bridge */
    w.setWebViewClient(new WebViewClient() { @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { Uri u = r.getUrl(); if ("file".equals(u.getScheme())) return !String.valueOf(u.getPath()).startsWith("/android_asset/"); if ("https".equals(u.getScheme())) try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { } return true; } });
    android.widget.FrameLayout f = new android.widget.FrameLayout(this); f.addView(w); f.setOnApplyWindowInsetsListener((v, in) -> { v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom()); return in.consumeSystemWindowInsets(); });
    setContentView(f); bars(Ui.color(this), Ui.color(this)); w.loadUrl(HOME);
  }
  @Override protected void onResume() { super.onResume(); LockService.resume(this); w.evaluateJavascript("window.onPhone&&onPhone()", null); }
  @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { w.evaluateJavascript("window.onPhone&&onPhone()", null); }
  @SuppressWarnings("deprecation") @Override public void onBackPressed() { w.evaluateJavascript("window.onBack?onBack():false", v -> { if (!"true".equals(v)) moveTaskToBack(true); }); }
  @Override protected void onDestroy() { w.destroy(); super.onDestroy(); }

  /** the strips behind the status bar and the navigation bar match the page */
  @SuppressWarnings("deprecation") void bars(int top, int low) {
    ((View) w.getParent()).setBackground(new android.graphics.drawable.Drawable() { final android.graphics.Paint p = new android.graphics.Paint();
      public void draw(android.graphics.Canvas k) { android.graphics.Rect b = getBounds(); p.setColor(top); k.drawRect(b.left, b.top, b.right, b.centerY(), p); p.setColor(low); k.drawRect(b.left, b.centerY(), b.right, b.bottom, p); }
      public void setAlpha(int a) { } public void setColorFilter(android.graphics.ColorFilter f) { } public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; } });
    Window x = getWindow(); x.setStatusBarColor(top); x.setNavigationBarColor(low); int f = 0; if (Color.luminance(top) > .5f) f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR; if (Color.luminance(low) > .5f) f |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR; x.getDecorView().setSystemUiVisibility(f);
  }

  void open(String a, boolean pkg) { Intent i = new Intent(a); if (pkg) i.setData(Uri.parse("package:" + getPackageName())); try { startActivity(i); } catch (Exception e) { try { startActivity(new Intent(a)); } catch (Exception x) { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } } }

  class Bridge {
    @JavascriptInterface public void save(String json) { try { new JSONObject(json); } catch (JSONException e) { return; } Plan.p(Main.this).edit().putString("cfg", json).commit(); Plan.schedule(Main.this);
      /* moving tomorrow's alarm moves the end of tonight's lock too */
      long wake = Plan.nextWake(Main.this); if (LockService.active(Main.this) && "night".equals(LockService.kind(Main.this)) && wake > 0 && wake - System.currentTimeMillis() < 14 * 60 * Plan.MIN) Plan.p(Main.this).edit().putLong("until", wake).commit();
      if (LockService.active(Main.this)) LockService.go(Main.this); }
    @JavascriptInterface public String state() { try { Context c = Main.this; if (!LockService.kind(c).isEmpty() && !LockService.active(c)) LockService.finishOld(c);
      return new JSONObject().put("kind", LockService.kind(c)).put("label", Plan.p(c).getString("label", "")).put("until", LockService.until(c)).put("since", LockService.since(c)).put("wake", Plan.nextWake(c)).put("night", Plan.nextNight(c)).put("results", new JSONObject(Plan.p(c).getString("results", "{}"))).put("sdk", Build.VERSION.SDK_INT).put("version", BuildConfig.VERSION_NAME)
        .put("can", new JSONObject().put("notif", Plan.notif(c)).put("exact", Plan.exact(c)).put("full", Plan.full(c)).put("usage", Plan.usage(c)).put("overlay", Plan.overlay(c))).toString(); } catch (JSONException e) { return "{}"; } }
    @JavascriptInterface public void lock(String kind, int min) { if (LockService.active(Main.this)) return; long n = System.currentTimeMillis(); LockService.begin(Main.this, kind.matches("focus|family") ? kind : "homework", n, n + Math.max(1, Math.min(180, min)) * Plan.MIN); }
    @JavascriptInterface public void unlock() { LockService.broken(Main.this); }
    @JavascriptInterface public void test() { Plan.ring(Main.this, Plan.TEST, System.currentTimeMillis() + 5000); }
    @JavascriptInterface public void ask(String what) { runOnUiThread(() -> { switch (what) {
      case "notif": if (Build.VERSION.SDK_INT >= 33 && !Plan.p(Main.this).getBoolean("asked", false)) { Plan.p(Main.this).edit().putBoolean("asked", true).apply(); requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1); } else try { startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); } catch (Exception ignored) { } break;
      case "exact": open("android.settings.REQUEST_SCHEDULE_EXACT_ALARM", true); break;
      case "full": open("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", true); break;
      case "usage": open(Settings.ACTION_USAGE_ACCESS_SETTINGS, true); break;
      case "overlay": open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true); break;
      case "info": open(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true); break; } }); }
    /** opens another of these apps when it is installed, or its page when it is not */
    @JavascriptInterface public void app(String name) { if (!name.matches("study|workout|yogadaily")) return; runOnUiThread(() -> { Intent i = getPackageManager().getLaunchIntentForPackage("io.github.bdoggzz." + name); String s = name.replace("yogadaily", "yoga"); try { startActivity(i != null ? i : new Intent(Intent.ACTION_VIEW, Uri.parse("https://bdoggzz.github.io/" + s + "-daily/"))); } catch (Exception ignored) { } }); }
    @JavascriptInterface public boolean has(String name) { return name.matches("study|workout|yogadaily") && getPackageManager().getLaunchIntentForPackage("io.github.bdoggzz." + name) != null; }
    @JavascriptInterface public void share(String t) { runOnUiThread(() -> { try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Save it somewhere safe")); } catch (Exception ignored) { } }); }
    @JavascriptInterface public String apps() { JSONArray a = new JSONArray(); PackageManager m = getPackageManager(); TreeMap<String, String> t = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
      for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) { String p = r.activityInfo.packageName; if (!p.equals(getPackageName())) t.put(r.loadLabel(m) + "\n" + p, p); }
      for (Map.Entry<String, String> e : t.entrySet()) a.put(new JSONArray().put(e.getValue()).put(e.getKey().split("\n")[0])); return a.toString(); }
    @JavascriptInterface public void color(String top, String low) { runOnUiThread(() -> { try { bars(Ui.css(top), Ui.css(low)); } catch (Exception ignored) { } }); }
  }
}
