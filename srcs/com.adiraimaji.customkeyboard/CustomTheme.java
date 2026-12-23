package com.adiraimaji.customkeyboard;

import android.content.SharedPreferences;
import android.graphics.Color;
import java.util.Arrays;

/** User defined colors, selected with the "custom" theme. They replace the
    colors of the base style at run time, which XML styles cannot do. */
public final class CustomTheme
{
  public int keyboard;
  public int key;
  public int key_pressed;
  public int key_action;
  public int key_space;
  public int label;
  public int sub_label;
  public int accent;
  public int locked;

  public static final String PREF_PREFIX = "ct_";

  /** Preference key suffixes, in the order of [values()]. */
  public static final String[] FIELDS = {
    "keyboard", "key", "key_pressed", "key_action", "key_space", "label",
    "sub_label", "accent", "locked"
  };

  public static CustomTheme defaults()
  {
    CustomTheme t = new CustomTheme();
    t.keyboard = 0xFF0F1420;
    t.key = 0xFF1B2335;
    t.key_pressed = 0xFF31426B;
    t.key_action = 0xFF26324B;
    t.key_space = 0xFF1F2A40;
    t.label = 0xFFEAF0FF;
    t.sub_label = 0xFF8FA3C8;
    t.accent = 0xFF6EA8FF;
    t.locked = 0xFF5BE0A5;
    return t;
  }

  public CustomTheme copy()
  {
    CustomTheme t = new CustomTheme();
    t.set_values(values());
    return t;
  }

  public int[] values()
  {
    return new int[] { keyboard, key, key_pressed, key_action, key_space,
      label, sub_label, accent, locked };
  }

  public void set_values(int[] v)
  {
    keyboard = v[0]; key = v[1]; key_pressed = v[2]; key_action = v[3];
    key_space = v[4]; label = v[5]; sub_label = v[6]; accent = v[7];
    locked = v[8];
  }

  public static CustomTheme load(SharedPreferences p)
  {
    CustomTheme t = defaults();
    int[] v = t.values();
    for (int i = 0; i < FIELDS.length; i++)
    {
      try { v[i] = p.getInt(PREF_PREFIX + FIELDS[i], v[i]); }
      catch (ClassCastException e) { /* keep default */ }
    }
    t.set_values(v);
    return t;
  }

  public void save(SharedPreferences.Editor e)
  {
    int[] v = values();
    for (int i = 0; i < FIELDS.length; i++)
      e.putInt(PREF_PREFIX + FIELDS[i], v[i]);
  }

  public boolean is_dark()
  {
    return luminance(keyboard) < 0.5f;
  }

  /** Subtle outline color between the key color and the label color. */
  public int border()
  {
    return blend(key, label, 0.14f);
  }

  public static float luminance(int c)
  {
    return (0.299f * Color.red(c) + 0.587f * Color.green(c)
        + 0.114f * Color.blue(c)) / 255f;
  }

  public static int blend(int a, int b, float t)
  {
    return Color.argb(
        (int)(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
        (int)(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
        (int)(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
        (int)(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
  }

  /** The custom colors in use, or [null] when another theme is selected. */
  public static CustomTheme active()
  {
    Config c = Config.globalConfig();
    return (c == null) ? null : c.custom_theme;
  }

  @Override
  public boolean equals(Object o)
  {
    return o instanceof CustomTheme
      && Arrays.equals(values(), ((CustomTheme)o).values());
  }

  @Override
  public int hashCode()
  {
    return Arrays.hashCode(values());
  }
}
