package com.adiraimaji.customkeyboard.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build.VERSION;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Colors and small view builders shared by the settings screens. The
    screens are built in code, in the spirit of Material 3: tonal cards,
    large corner radii, and colors taken from the wallpaper on Android 12+. */
public final class Ui
{
  private Ui() {}

  public static final class Palette
  {
    public int bg, card, text, dim, accent, on_accent, soft, on_soft,
               outline, danger;
    public boolean dark;

    public static Palette of(Context c)
    {
      Palette p = new Palette();
      int night = c.getResources().getConfiguration().uiMode
        & Configuration.UI_MODE_NIGHT_MASK;
      p.dark = night == Configuration.UI_MODE_NIGHT_YES;
      if (VERSION.SDK_INT >= 31)
      {
        if (p.dark)
        {
          p.bg = c.getColor(android.R.color.system_neutral1_900);
          p.card = c.getColor(android.R.color.system_neutral1_800);
          p.text = c.getColor(android.R.color.system_neutral1_50);
          p.dim = c.getColor(android.R.color.system_neutral2_300);
          p.accent = c.getColor(android.R.color.system_accent1_200);
          p.on_accent = c.getColor(android.R.color.system_accent1_800);
          p.soft = c.getColor(android.R.color.system_accent1_700);
          p.on_soft = c.getColor(android.R.color.system_accent1_100);
          p.outline = c.getColor(android.R.color.system_neutral2_700);
        }
        else
        {
          p.bg = c.getColor(android.R.color.system_neutral1_50);
          p.card = c.getColor(android.R.color.system_neutral1_0);
          p.text = c.getColor(android.R.color.system_neutral1_900);
          p.dim = c.getColor(android.R.color.system_neutral2_600);
          p.accent = c.getColor(android.R.color.system_accent1_600);
          p.on_accent = c.getColor(android.R.color.system_accent1_0);
          p.soft = c.getColor(android.R.color.system_accent1_100);
          p.on_soft = c.getColor(android.R.color.system_accent1_900);
          p.outline = c.getColor(android.R.color.system_neutral2_200);
        }
      }
      else if (p.dark)
      {
        p.bg = 0xFF101216; p.card = 0xFF1B1E25; p.text = 0xFFE6E8EE;
        p.dim = 0xFFA3A9B6; p.accent = 0xFF8AB0FF; p.on_accent = 0xFF0B2A78;
        p.soft = 0xFF1F3A7A; p.on_soft = 0xFFD8E3FF; p.outline = 0xFF343944;
      }
      else
      {
        p.bg = 0xFFF4F6FB; p.card = 0xFFFFFFFF; p.text = 0xFF1B1D23;
        p.dim = 0xFF5F6471; p.accent = 0xFF2F6BFF; p.on_accent = 0xFFFFFFFF;
        p.soft = 0xFFDCE6FF; p.on_soft = 0xFF0B2A78; p.outline = 0xFFE0E4EC;
      }
      p.danger = p.dark ? 0xFFFFB4AB : 0xFFBA1A1A;
      return p;
    }
  }

  public static int dp(Context c, float v)
  {
    return Math.round(v * c.getResources().getDisplayMetrics().density);
  }

  public static GradientDrawable round(Context c, int color, float radius_dp)
  {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(c, radius_dp));
    return g;
  }

  /** [content] with a touch ripple, clipped by a rounded mask. */
  public static RippleDrawable ripple(Context c, int ripple_color,
      android.graphics.drawable.Drawable content, float radius_dp)
  {
    GradientDrawable mask = round(c, 0xFFFFFFFF, radius_dp);
    return new RippleDrawable(ColorStateList.valueOf(ripple_color), content,
        mask);
  }

  public static TextView text(Context c, CharSequence s, float sp, int color,
      boolean bold)
  {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(sp);
    t.setTextColor(color);
    if (bold)
      t.setTypeface(Typeface.DEFAULT_BOLD);
    return t;
  }

  public static LinearLayout.LayoutParams lp(int w, int h)
  {
    return new LinearLayout.LayoutParams(w, h);
  }

  public static LinearLayout.LayoutParams lp_weight(int w, int h, float weight)
  {
    return new LinearLayout.LayoutParams(w, h, weight);
  }

  public static ImageView icon(Context c, int res, int tint, int size_dp)
  {
    ImageView v = new ImageView(c);
    v.setImageResource(res);
    v.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
    int s = dp(c, size_dp);
    v.setLayoutParams(new LinearLayout.LayoutParams(s, s));
    return v;
  }

  /** A round tonal badge holding an icon. */
  public static View icon_chip(Context c, Palette p, int res)
  {
    FrameLayout f = new FrameLayout(c);
    int s = dp(c, 40);
    f.setLayoutParams(new LinearLayout.LayoutParams(s, s));
    f.setBackground(round(c, p.soft, 20));
    ImageView i = icon(c, res, p.on_soft, 22);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(dp(c, 22), dp(c, 22));
    l.gravity = Gravity.CENTER;
    i.setLayoutParams(l);
    f.addView(i);
    return f;
  }

  public static Button button(Context c, Palette p, CharSequence label,
      boolean filled)
  {
    Button b = new Button(c);
    b.setText(label);
    b.setAllCaps(false);
    b.setTextSize(14);
    b.setTypeface(Typeface.DEFAULT_BOLD);
    b.setTextColor(filled ? p.on_accent : p.accent);
    b.setStateListAnimator(null);
    b.setMinHeight(0);
    b.setMinimumHeight(0);
    b.setPadding(dp(c, 18), dp(c, 10), dp(c, 18), dp(c, 10));
    GradientDrawable bg = round(c, filled ? p.accent : p.soft, 20);
    if (!filled)
      bg.setColor(p.soft);
    b.setBackground(ripple(c, 0x33FFFFFF & (p.text | 0xFF000000), bg, 20));
    return b;
  }

  private static ColorStateList checked(int on, int off)
  {
    return new ColorStateList(
        new int[][] { new int[] { android.R.attr.state_checked }, new int[0] },
        new int[] { on, off });
  }

  public static void style_switch(Switch s, Palette p)
  {
    if (VERSION.SDK_INT >= 23)
    {
      s.setThumbTintList(checked(p.on_accent, p.dim));
      s.setTrackTintList(checked(p.accent, p.outline));
    }
  }

  public static void style_seekbar(SeekBar s, Palette p)
  {
    s.setProgressTintList(ColorStateList.valueOf(p.accent));
    s.setProgressBackgroundTintList(ColorStateList.valueOf(p.outline));
    s.setThumbTintList(ColorStateList.valueOf(p.accent));
  }

  public static int with_alpha(int color, int alpha)
  {
    return Color.argb(alpha, Color.red(color), Color.green(color),
        Color.blue(color));
  }

  public static View divider(Context c, Palette p)
  {
    View v = new View(c);
    LinearLayout.LayoutParams l = lp(ViewGroup.LayoutParams.MATCH_PARENT, 1);
    l.leftMargin = dp(c, 68);
    v.setLayoutParams(l);
    v.setBackgroundColor(with_alpha(p.outline, 160));
    return v;
  }

  public static void ignore(ColorDrawable d) {}
}
