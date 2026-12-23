package com.adiraimaji.customkeyboard.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.adiraimaji.customkeyboard.Config;
import com.adiraimaji.customkeyboard.CustomTheme;
import com.adiraimaji.customkeyboard.R;
import java.util.Arrays;
import java.util.Locale;

/** Everything about how the keyboard looks: ready-made palettes, a custom
    color editor, key shape and size. A drawing of the keyboard at the top
    follows every change. */
public class ThemeStudioActivity extends ModernActivity
{
  static final class Preset
  {
    final String name;
    /** In the order of [CustomTheme.FIELDS]. */
    final int[] colors;
    Preset(String n, int... c) { name = n; colors = c; }
  }

  static final Preset[] PRESETS = {
    new Preset("Midnight", 0xFF0F1420, 0xFF1B2335, 0xFF31426B, 0xFF26324B,
        0xFF1F2A40, 0xFFEAF0FF, 0xFF8FA3C8, 0xFF6EA8FF, 0xFF5BE0A5),
    new Preset("Ocean", 0xFFE8F1FB, 0xFFFFFFFF, 0xFFCFE2F7, 0xFFD6E6F8,
        0xFFF3F8FD, 0xFF10243E, 0xFF5B7390, 0xFF1E6FE0, 0xFF0E9F6E),
    new Preset("Sakura", 0xFFFCEEF2, 0xFFFFFFFF, 0xFFF8D3DF, 0xFFF9DDE6,
        0xFFFFF7F9, 0xFF3A1A26, 0xFF9A6577, 0xFFD6336C, 0xFF2F9E6B),
    new Preset("Mocha", 0xFF1E1713, 0xFF2E241E, 0xFF4A3A30, 0xFF3A2D25,
        0xFF33281F, 0xFFF3E6DA, 0xFFB39C89, 0xFFE0A15A, 0xFF8FCB7A),
    new Preset("Forest", 0xFF0E1A14, 0xFF18271F, 0xFF2A4538, 0xFF1F3329,
        0xFF1B2D23, 0xFFE4F4EA, 0xFF86A898, 0xFF4ADE80, 0xFFFBBF24),
    new Preset("AMOLED", 0xFF000000, 0xFF121212, 0xFF2A2A2A, 0xFF0A0A0A,
        0xFF161616, 0xFFFFFFFF, 0xFF9E9E9E, 0xFF82B1FF, 0xFF69F0AE),
    new Preset("Sunset", 0xFF1A1325, 0xFF2A1F3D, 0xFF45325F, 0xFF33264A,
        0xFF2E2343, 0xFFFFEFE5, 0xFFB7A3C9, 0xFFFF8A5B, 0xFFFFD166),
    new Preset("Paper", 0xFFEDEDED, 0xFFFAFAFA, 0xFFD9D9D9, 0xFFE2E2E2,
        0xFFF3F3F3, 0xFF1B1B1B, 0xFF666666, 0xFF3366CC, 0xFF2E8B57),
  };

  static final String[] COLOR_TITLES = {
    "Keyboard background", "Keys", "Pressed key", "Action keys (shift, enter\u2026)",
    "Space bar", "Key labels", "Corner hints", "Accent (active modifier)",
    "Locked modifier"
  };

  private KeyboardPreviewView _preview;

  @Override
  protected String screen_title()
  {
    return "Theme studio";
  }

  @Override
  protected void build()
  {
    _preview = new KeyboardPreviewView(this);
    LinearLayout.LayoutParams pl = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
    pl.topMargin = Ui.dp(this, 4);
    content.addView(_preview, pl);
    refresh_preview();

    build_palettes();

    LinearLayout base = card("Theme");
    String[] labels = getResources().getStringArray(R.array.pref_theme_entries);
    String[] values = getResources().getStringArray(R.array.pref_theme_values);
    String[] l2 = Arrays.copyOf(labels, labels.length + 1);
    String[] v2 = Arrays.copyOf(values, values.length + 1);
    l2[labels.length] = "Custom colors";
    v2[values.length] = "custom";
    add_row(base, choice_row(R.drawable.ic_m_palette, "Base theme", "theme", l2, v2, "system"));
    add_row(base, nav_row(R.drawable.ic_m_edit, "Edit from this theme",
          "Copy its colors into the custom palette and tweak them",
          () -> copy_current_to_custom()));

    LinearLayout colors = card("Custom colors");
    CustomTheme ct = CustomTheme.load(prefs);
    final int[] v = ct.values();
    for (int i = 0; i < v.length; i++)
    {
      final int index = i;
      LinearLayout row = (LinearLayout)item_row(COLOR_TITLES[i],
          String.format(Locale.US, "#%06X", v[i] & 0xFFFFFF), 0, null,
          () -> pick_color(index));
      View sw = new View(this);
      sw.setBackground(swatch_bg(v[i]));
      row.addView(sw, Ui.lp(Ui.dp(this, 32), Ui.dp(this, 32)));
      add_row(colors, row);
    }
    add_row(colors, nav_row(R.drawable.ic_m_back, "Reset custom colors",
          "Back to the Midnight palette", () -> apply_preset(PRESETS[0], false)));

    LinearLayout shape = card("Key shape");
    add_row(shape, switch_row(R.drawable.ic_m_tune, "Custom key shape",
          "Override the roundness and outline of the theme", "border_config", false));
    add_row(shape, slider_row(R.drawable.ic_m_tune, "Corner roundness",
          "custom_border_radius", 0, 50, 1, 15, "%", false));
    add_row(shape, slider_row(R.drawable.ic_m_tune, "Outline width",
          "custom_border_line_width", 0, 4, 0.2f, 0, "dp", true));
    add_row(shape, shape_buttons());
    add_row(shape, switch_row(R.drawable.ic_cat_typing, "Bold labels",
          "Heavier letters on the keys", "key_labels_bold", false));

    LinearLayout size = card("Size & spacing");
    add_row(size, slider_row(R.drawable.ic_m_tune, "Keyboard height",
          "keyboard_height", 20, 60, 1, 35, "%", false));
    add_row(size, slider_row(R.drawable.ic_m_tune, "Key spacing, horizontal",
          "key_horizontal_margin", 0, 8, 0.25f, 2, "", true));
    add_row(size, slider_row(R.drawable.ic_m_tune, "Key spacing, vertical",
          "key_vertical_margin", 0, 8, 0.25f, 1.5f, "", true));
    add_row(size, slider_row(R.drawable.ic_m_tune, "Label size",
          "character_size", 0.8f, 1.6f, 0.05f, 1.15f, "\u00D7", true));

    LinearLayout see = card("Transparency");
    add_row(see, slider_row(R.drawable.ic_m_tune, "Key opacity",
          "key_opacity", 20, 100, 1, 100, "%", false));
    add_row(see, slider_row(R.drawable.ic_m_tune, "Keyboard opacity",
          "keyboard_opacity", 0, 100, 1, 100, "%", false));
  }

  @Override
  protected void on_pref_changed()
  {
    refresh_preview();
  }

  // --- Preview ---------------------------------------------------------------------

  void refresh_preview()
  {
    if (_preview != null)
      _preview.set_look(compute_look());
  }

  KeyboardPreviewView.Look compute_look()
  {
    DisplayMetrics dm = getResources().getDisplayMetrics();
    float preview_w = dm.widthPixels - Ui.dp(this, 32);
    float key_w = preview_w * 0.96f / 10f;
    String theme = prefs.getString("theme", "system");
    KeyboardPreviewView.Look l;
    if ("custom".equals(theme))
    {
      l = KeyboardPreviewView.look_of_custom(CustomTheme.load(prefs));
      l.radius = Ui.dp(this, 8);
      l.border_width = 0;
    }
    else
    {
      l = KeyboardPreviewView.look_of_style(this,
          Config.theme_style(getResources(), theme, null), key_w);
    }
    if (prefs.getBoolean("border_config", false))
    {
      l.radius = Store.get_number(prefs, "custom_border_radius", 15) / 100f * key_w;
      l.border_width = Ui.dp(this, 1) * Store.get_number(prefs, "custom_border_line_width", 0);
    }
    l.gap_x = Store.get_number(prefs, "key_horizontal_margin", 2) * dm.density / 100f;
    l.gap_y = Store.get_number(prefs, "key_vertical_margin", 1.5f) * dm.density / 100f;
    l.bold = prefs.getBoolean("key_labels_bold", false);
    l.key_alpha = Math.round(255 * Store.get_number(prefs, "key_opacity", 100) / 100f);
    l.keyboard_alpha = Math.round(255 * Store.get_number(prefs, "keyboard_opacity", 100) / 100f);
    return l;
  }

  // --- Palettes ---------------------------------------------------------------------

  void build_palettes()
  {
    TextView t = Ui.text(this, "Palettes", 13, pal.accent, true);
    t.setAllCaps(true);
    t.setLetterSpacing(0.08f);
    t.setPadding(Ui.dp(this, 12), Ui.dp(this, 22), 0, Ui.dp(this, 8));
    content.addView(t);

    HorizontalScrollView hs = new HorizontalScrollView(this);
    hs.setHorizontalScrollBarEnabled(false);
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    boolean custom_active = "custom".equals(prefs.getString("theme", "system"));
    int[] current = CustomTheme.load(prefs).values();
    for (final Preset p : PRESETS)
    {
      boolean selected = custom_active && Arrays.equals(p.colors, current);
      row.addView(preset_tile(p, selected));
    }
    hs.addView(row);
    content.addView(hs, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT));
  }

  View preset_tile(final Preset p, boolean selected)
  {
    final Context c = this;
    LinearLayout tile = new LinearLayout(this);
    tile.setOrientation(LinearLayout.VERTICAL);
    tile.setGravity(Gravity.CENTER_HORIZONTAL);
    int pad = Ui.dp(this, 8);
    tile.setPadding(pad, pad, pad, pad);
    tile.setBackground(Ui.ripple(this, Ui.with_alpha(pal.accent, 50),
          selected ? Ui.round(this, pal.soft, 18) : null, 18));
    LinearLayout.LayoutParams tl = Ui.lp(Ui.dp(this, 104), ViewGroup.LayoutParams.WRAP_CONTENT);
    tl.rightMargin = Ui.dp(this, 8);
    tile.setLayoutParams(tl);

    View mini = new View(this)
    {
      final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      final RectF r = new RectF();

      @Override
      protected void onDraw(Canvas cv)
      {
        float w = getWidth(), h = getHeight();
        paint.setColor(p.colors[0]);
        r.set(0, 0, w, h);
        cv.drawRoundRect(r, Ui.dp(c, 10), Ui.dp(c, 10), paint);
        float m = w * 0.07f;
        float kh = (h - 2 * m) / 3f;
        for (int row = 0; row < 3; row++)
        {
          int n = (row == 1) ? 4 : 5;
          float kw = (w - 2 * m) / n;
          for (int i = 0; i < n; i++)
          {
            paint.setColor(row == 2 && i == n - 1 ? p.colors[7]
                : (row == 1 && i == 1 ? p.colors[2] : p.colors[1]));
            float g = kw * 0.1f;
            r.set(m + i * kw + g, m + row * kh + g, m + (i + 1) * kw - g,
                m + (row + 1) * kh - g);
            cv.drawRoundRect(r, Ui.dp(c, 3), Ui.dp(c, 3), paint);
          }
        }
      }
    };
    tile.addView(mini, Ui.lp(Ui.dp(this, 88), Ui.dp(this, 56)));
    TextView name = Ui.text(this, p.name, 12, pal.text, selected);
    name.setPadding(0, Ui.dp(this, 6), 0, 0);
    tile.addView(name);
    tile.setOnClickListener(v -> apply_preset(p, true));
    return tile;
  }

  void apply_preset(Preset p, boolean select)
  {
    CustomTheme ct = new CustomTheme();
    ct.set_values(p.colors);
    SharedPreferences.Editor e = prefs.edit();
    ct.save(e);
    if (select)
      e.putString("theme", "custom");
    e.apply();
    sync();
    rebuild();
  }

  void copy_current_to_custom()
  {
    String theme = prefs.getString("theme", "system");
    KeyboardPreviewView.Look l;
    if ("custom".equals(theme))
      l = KeyboardPreviewView.look_of_custom(CustomTheme.load(prefs));
    else
      l = KeyboardPreviewView.look_of_style(this,
          Config.theme_style(getResources(), theme, null), 0);
    CustomTheme ct = new CustomTheme();
    ct.set_values(new int[] { l.keyboard | 0xFF000000, l.key | 0xFF000000,
      l.key_pressed | 0xFF000000, l.key_action | 0xFF000000,
      l.key_space | 0xFF000000, l.label | 0xFF000000, l.sub_label | 0xFF000000,
      l.accent | 0xFF000000, l.locked | 0xFF000000 });
    SharedPreferences.Editor e = prefs.edit();
    ct.save(e);
    e.putString("theme", "custom");
    e.apply();
    sync();
    toast("Colors copied. Tap one to change it.");
    rebuild();
  }

  void pick_color(final int index)
  {
    int current = CustomTheme.load(prefs).values()[index];
    ColorPickerDialog.show(this, pal, COLOR_TITLES[index], current, color -> {
      CustomTheme ct = CustomTheme.load(prefs);
      int[] v = ct.values();
      v[index] = color;
      ct.set_values(v);
      SharedPreferences.Editor e = prefs.edit();
      ct.save(e);
      e.putString("theme", "custom");
      e.apply();
      sync();
      rebuild();
    });
  }

  android.graphics.drawable.Drawable swatch_bg(int color)
  {
    android.graphics.drawable.GradientDrawable g = Ui.round(this, color, 16);
    g.setStroke(Ui.dp(this, 1), Ui.with_alpha(pal.dim, 120));
    return g;
  }

  // --- Shape presets -------------------------------------------------------------------

  View shape_buttons()
  {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
    String[] names = { "Square", "Rounded", "Pill" };
    final int[] radius = { 3, 18, 50 };
    for (int i = 0; i < 3; i++)
    {
      final int r = radius[i];
      android.widget.Button b = Ui.button(this, pal, names[i], false);
      b.setOnClickListener(v -> {
        prefs.edit().putBoolean("border_config", true)
          .putInt("custom_border_radius", r).apply();
        sync();
        rebuild();
        refresh_preview();
      });
      LinearLayout.LayoutParams l = Ui.lp_weight(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
      l.rightMargin = Ui.dp(this, 8);
      row.addView(b, l);
    }
    return row;
  }
}
