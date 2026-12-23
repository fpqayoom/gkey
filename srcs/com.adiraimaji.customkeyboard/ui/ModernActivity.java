package com.adiraimaji.customkeyboard.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Build.VERSION;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import com.adiraimaji.customkeyboard.Config;
import com.adiraimaji.customkeyboard.R;
import com.adiraimaji.customkeyboard.suggestions.PersonalData;
import java.util.Locale;

/** Base class of the settings screens: a title bar and a scrolling column,
    plus builders for cards and for rows bound to a preference. */
public abstract class ModernActivity extends Activity
{
  protected Ui.Palette pal;
  /** The regular preference file. Call [sync] after writing. */
  protected SharedPreferences prefs;
  protected LinearLayout content;
  private ScrollView _scroll;

  protected abstract String screen_title();

  /** Fill [content]. Called again by [rebuild]. */
  protected abstract void build();

  /** The main screen has no back arrow. */
  protected boolean show_back()
  {
    return true;
  }

  /** A preference was changed through one of the row builders. */
  protected void on_pref_changed() {}

  @Override
  protected void onCreate(Bundle b)
  {
    super.onCreate(b);
    pal = Ui.Palette.of(this);
    prefs = Store.prefs(this);
    PersonalData.init(this);
    try { Config.migrate(prefs); } catch (Exception e) { /* locked storage */ }
    build_shell();
    build();
  }

  @Override
  protected void onStop()
  {
    sync();
    super.onStop();
  }

  protected void sync()
  {
    Store.sync(this, prefs);
  }

  protected void rebuild()
  {
    int y = _scroll.getScrollY();
    content.removeAllViews();
    build();
    _scroll.post(() -> _scroll.scrollTo(0, y));
  }

  // --- Shell ----------------------------------------------------------------

  private void build_shell()
  {
    getWindow().getDecorView().setBackgroundColor(pal.bg);
    if (VERSION.SDK_INT >= 21)
    {
      getWindow().setStatusBarColor(pal.bg);
      getWindow().setNavigationBarColor(pal.bg);
    }
    int flags = getWindow().getDecorView().getSystemUiVisibility();
    if (!pal.dark)
    {
      if (VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
      if (VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
    }
    getWindow().getDecorView().setSystemUiVisibility(flags);

    final LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(pal.bg);
    root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener()
        {
          public WindowInsets onApplyWindowInsets(View v, WindowInsets in)
          {
            v.setPadding(in.getSystemWindowInsetLeft(),
                in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(),
                in.getSystemWindowInsetBottom());
            return in;
          }
        });

    LinearLayout bar = new LinearLayout(this);
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
    if (show_back())
    {
      android.widget.ImageView back =
        Ui.icon(this, R.drawable.ic_m_back, pal.text, 24);
      int pad = Ui.dp(this, 12);
      back.setPadding(pad, pad, pad, pad);
      back.setLayoutParams(Ui.lp(Ui.dp(this, 48), Ui.dp(this, 48)));
      back.setBackground(Ui.ripple(this, Ui.with_alpha(pal.text, 40), null, 24));
      back.setContentDescription(getString(R.string.ui_back));
      back.setOnClickListener(v -> finish());
      bar.addView(back);
    }
    else
      bar.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
    TextView title = Ui.text(this, screen_title(), 26, pal.text, true);
    title.setSingleLine(true);
    title.setPadding(Ui.dp(this, show_back() ? 4 : 0), 0, 0, 0);
    bar.addView(title);
    root.addView(bar);

    _scroll = new ScrollView(this);
    _scroll.setFillViewport(true);
    _scroll.setClipToPadding(false);
    content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 32));
    _scroll.addView(content, new ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.addView(_scroll, Ui.lp_weight(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    setContentView(root);
    root.requestApplyInsets();
  }

  // --- Cards and rows ---------------------------------------------------------

  /** A section title followed by an empty rounded card; returns the card. */
  protected LinearLayout card(String title)
  {
    if (title != null)
    {
      TextView t = Ui.text(this, title, 13, pal.accent, true);
      t.setAllCaps(true);
      t.setLetterSpacing(0.08f);
      t.setPadding(Ui.dp(this, 12), Ui.dp(this, 22), 0, Ui.dp(this, 8));
      content.addView(t);
    }
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.round(this, pal.card, 24));
    c.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
    content.addView(c, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT));
    return c;
  }

  protected void add_row(LinearLayout card, View row)
  {
    if (card.getChildCount() > 0)
      card.addView(Ui.divider(this, pal));
    card.addView(row);
  }

  /** Base row: optional icon badge, title, optional subtitle. The text
      column is returned through [text_col] so callers can add widgets. */
  private LinearLayout base_row(int icon_res, String title, String sub,
      TextView[] sub_view)
  {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
    row.setMinimumHeight(Ui.dp(this, 64));
    if (icon_res != 0)
    {
      View chip = Ui.icon_chip(this, pal, icon_res);
      LinearLayout.LayoutParams l = (LinearLayout.LayoutParams)chip.getLayoutParams();
      l.rightMargin = Ui.dp(this, 14);
      row.addView(chip);
    }
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.addView(Ui.text(this, title, 16, pal.text, false));
    TextView s = Ui.text(this, sub == null ? "" : sub, 13, pal.dim, false);
    s.setVisibility((sub == null || sub.length() == 0) ? View.GONE : View.VISIBLE);
    col.addView(s);
    row.addView(col, Ui.lp_weight(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    if (sub_view != null)
      sub_view[0] = s;
    return row;
  }

  protected View nav_row(int icon_res, String title, String sub, final Runnable go)
  {
    LinearLayout row = base_row(icon_res, title, sub, null);
    row.addView(Ui.icon(this, R.drawable.ic_m_chevron, pal.dim, 22));
    row.setBackground(Ui.ripple(this, Ui.with_alpha(pal.accent, 40), null, 24));
    row.setOnClickListener(v -> go.run());
    return row;
  }

  protected View switch_row(int icon_res, String title, String sub,
      final String key, boolean def)
  {
    LinearLayout row = base_row(icon_res, title, sub, null);
    final Switch sw = new Switch(this);
    Ui.style_switch(sw, pal);
    sw.setChecked(prefs.getBoolean(key, def));
    sw.setOnCheckedChangeListener((b, checked) -> {
      prefs.edit().putBoolean(key, checked).apply();
      sync();
      on_pref_changed();
    });
    row.addView(sw);
    row.setBackground(Ui.ripple(this, Ui.with_alpha(pal.accent, 40), null, 24));
    row.setOnClickListener(v -> sw.toggle());
    return row;
  }

  protected View choice_row(int icon_res, final String title, final String key,
      final String[] labels, final String[] values, final String def)
  {
    final TextView[] sub = new TextView[1];
    final LinearLayout row = base_row(icon_res, title, label_of(key, labels, values, def), sub);
    row.addView(Ui.icon(this, R.drawable.ic_m_chevron, pal.dim, 22));
    row.setBackground(Ui.ripple(this, Ui.with_alpha(pal.accent, 40), null, 24));
    row.setOnClickListener(v -> {
      String cur = prefs.getString(key, def);
      int idx = 0;
      for (int i = 0; i < values.length; i++)
        if (values[i].equals(cur)) idx = i;
      new AlertDialog.Builder(this).setTitle(title)
        .setSingleChoiceItems(labels, idx, (d, which) -> {
          prefs.edit().putString(key, values[which]).apply();
          sync();
          sub[0].setText(labels[which]);
          sub[0].setVisibility(View.VISIBLE);
          d.dismiss();
          on_pref_changed();
        }).setNegativeButton(android.R.string.cancel, null).show();
    });
    return row;
  }

  private String label_of(String key, String[] labels, String[] values, String def)
  {
    String cur = prefs.getString(key, def);
    for (int i = 0; i < values.length; i++)
      if (values[i].equals(cur)) return labels[i];
    return labels[0];
  }

  /** A slider bound to a numeric preference, stored as an int or a float.
      Values go from [min] to [max] in steps of [step]. */
  protected View slider_row(int icon_res, String title, final String key,
      final float min, final float max, final float step, final float def,
      final String unit, final boolean is_float)
  {
    final LinearLayout wrap = new LinearLayout(this);
    wrap.setOrientation(LinearLayout.VERTICAL);
    wrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 8));

    LinearLayout head = new LinearLayout(this);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(Gravity.CENTER_VERTICAL);
    if (icon_res != 0)
    {
      View chip = Ui.icon_chip(this, pal, icon_res);
      ((LinearLayout.LayoutParams)chip.getLayoutParams()).rightMargin = Ui.dp(this, 14);
      head.addView(chip);
    }
    head.addView(Ui.text(this, title, 16, pal.text, false),
        Ui.lp_weight(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    final TextView value = Ui.text(this, "", 14, pal.accent, true);
    head.addView(value);
    wrap.addView(head);

    final SeekBar bar = new SeekBar(this);
    Ui.style_seekbar(bar, pal);
    final int steps = Math.round((max - min) / step);
    bar.setMax(steps);
    float cur = Store.get_number(prefs, key, def);
    bar.setProgress(Math.max(0, Math.min(steps, Math.round((cur - min) / step))));
    value.setText(format(min + bar.getProgress() * step, step, unit));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
          public void onProgressChanged(SeekBar s, int p, boolean user)
          {
            float v = min + p * step;
            value.setText(format(v, step, unit));
            if (!user) return;
            SharedPreferences.Editor e = prefs.edit();
            if (is_float) e.putFloat(key, v); else e.putInt(key, Math.round(v));
            e.apply();
            on_pref_changed();
          }
          public void onStartTrackingTouch(SeekBar s) {}
          public void onStopTrackingTouch(SeekBar s) { sync(); }
        });
    LinearLayout.LayoutParams bl = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
    bl.topMargin = Ui.dp(this, 6);
    wrap.addView(bar, bl);
    return wrap;
  }

  static String format(float v, float step, String unit)
  {
    String n = (step >= 1f || Math.abs(v - Math.round(v)) < 0.001f)
      ? String.valueOf(Math.round(v))
      : String.format(Locale.US, step < 0.1f ? "%.2f" : "%.1f", v);
    return n + unit;
  }

  // --- Dialog helpers -----------------------------------------------------------

  protected void toast(int res)
  {
    Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
  }

  protected void toast(String s)
  {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  protected void confirm(String title, String message, final Runnable yes)
  {
    new AlertDialog.Builder(this).setTitle(title).setMessage(message)
      .setPositiveButton(android.R.string.ok, (d, w) -> yes.run())
      .setNegativeButton(android.R.string.cancel, null).show();
  }

  protected EditText edit_text(String hint, boolean multiline, String initial)
  {
    EditText e = new EditText(this);
    e.setHint(hint);
    e.setText(initial);
    e.setTextColor(pal.text);
    e.setHintTextColor(pal.dim);
    int type = InputType.TYPE_CLASS_TEXT;
    if (multiline)
      type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
    e.setInputType(type);
    if (multiline)
    {
      e.setMinLines(3);
      e.setGravity(Gravity.TOP | Gravity.START);
    }
    return e;
  }

  /** A vertical box with padding, for dialog content. */
  protected LinearLayout dialog_box(View... views)
  {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    int p = Ui.dp(this, 20);
    box.setPadding(p, Ui.dp(this, 8), p, 0);
    for (View v : views)
      box.addView(v, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT));
    return box;
  }

  /** A list entry: title, optional subtitle, and an optional action icon on
      the right (for example delete). [on_click] runs when the row is tapped. */
  protected View item_row(String title, String sub, int action_icon,
      final Runnable on_action, final Runnable on_click)
  {
    LinearLayout row = base_row(0, title, sub, null);
    if (action_icon != 0)
    {
      android.widget.ImageView a = Ui.icon(this, action_icon, pal.dim, 22);
      int pad = Ui.dp(this, 10);
      a.setPadding(pad, pad, pad, pad);
      a.setLayoutParams(Ui.lp(Ui.dp(this, 42), Ui.dp(this, 42)));
      a.setBackground(Ui.ripple(this, Ui.with_alpha(pal.danger, 50), null, 21));
      a.setOnClickListener(v -> on_action.run());
      row.addView(a);
    }
    if (on_click != null)
    {
      row.setBackground(Ui.ripple(this, Ui.with_alpha(pal.accent, 40), null, 24));
      row.setOnClickListener(v -> on_click.run());
    }
    return row;
  }

  /** A full-width action button row, e.g. "Add word". */
  protected View button_row(String label, boolean filled, final Runnable go)
  {
    android.widget.Button b = Ui.button(this, pal, label, filled);
    b.setOnClickListener(v -> go.run());
    LinearLayout box = new LinearLayout(this);
    box.setGravity(Gravity.START);
    box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
    box.addView(b, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    return box;
  }

  /** Text shown inside an empty card. */
  protected View empty_note(String s)
  {
    TextView t = Ui.text(this, s, 14, pal.dim, false);
    t.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
    return t;
  }

  protected static void ignore(DialogInterface d) {}
}
