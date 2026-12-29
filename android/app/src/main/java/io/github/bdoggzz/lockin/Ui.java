package io.github.bdoggzz.lockin;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;

final class Ui {
  static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }
  static Typeface font(Context c, String f, int w) { try { return new Typeface.Builder(c.getAssets(), f).setFontVariationSettings("'wght' " + w).build(); } catch (Exception e) { return Typeface.DEFAULT_BOLD; } }
  static Typeface big(Context c) { Typeface t = font(c, "fonts/big.ttf", 800); return t == null ? Typeface.DEFAULT_BOLD : t; }
  static Typeface body(Context c) { Typeface t = font(c, "fonts/body.ttf", 500); return t == null ? Typeface.DEFAULT : t; }
  static int color(Context c) { try { return Color.parseColor(Plan.cfg(c).optString("color", "#0D5C75")); } catch (Exception e) { return 0xFF0D5C75; } }
  /** reads #RRGGBB or the rgb(r, g, b) a web page gives */
  static int css(String s) { if (s.startsWith("#")) return Color.parseColor(s); String[] p = s.replaceAll("[^0-9,. ]", "").trim().split("[, ]+"); return Color.rgb(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])); }
  static TextView text(Context c, String s, float size, Typeface t, int col) { TextView v = new TextView(c); v.setText(s); v.setTextSize(size); v.setTypeface(t); v.setTextColor(col); v.setLineSpacing(0, size > 30 ? .95f : 1.12f); return v; }
  static Button button(Context c, String s, int ink) { Button b = new Button(c); b.setText(s); b.setAllCaps(false); b.setTypeface(big(c)); b.setTextSize(27); b.setTextColor(ink); GradientDrawable g = new GradientDrawable(); g.setColor(Color.WHITE); g.setCornerRadius(dp(c, 14)); b.setBackground(g); b.setStateListAnimator(null); return b; }
}
