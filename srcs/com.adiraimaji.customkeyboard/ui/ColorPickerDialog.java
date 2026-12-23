package com.adiraimaji.customkeyboard.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;

/** A color chooser made of a preview, hue / saturation / brightness
    sliders, a hexadecimal field and a few ready-made swatches. */
public final class ColorPickerDialog
{
  public interface Listener
  {
    void on_color(int argb);
  }

  static final int[] SWATCHES = {
    0xFFFFFFFF, 0xFFE6E8EE, 0xFF9AA0AC, 0xFF3A3F4B, 0xFF1B1E25, 0xFF000000,
    0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1, 0xFF1E88E5,
    0xFF5E35B1, 0xFFD81B60, 0xFF6D4C41, 0xFF546E7A,
  };

  private final Context _c;
  private final Ui.Palette _p;
  private final float[] _hsv = new float[3];
  private View _preview;
  private EditText _hex;
  private SeekBar _h, _s, _v;
  private boolean _updating = false;

  private ColorPickerDialog(Context c, Ui.Palette p, int initial)
  {
    _c = c;
    _p = p;
    Color.colorToHSV(initial, _hsv);
  }

  public static void show(Context c, Ui.Palette p, String title, int initial,
      final Listener l)
  {
    final ColorPickerDialog d = new ColorPickerDialog(c, p, initial);
    new AlertDialog.Builder(c).setTitle(title).setView(d.build())
      .setPositiveButton(android.R.string.ok, (dlg, w) -> l.on_color(d.color()))
      .setNegativeButton(android.R.string.cancel, null).show();
  }

  int color()
  {
    return Color.HSVToColor(0xFF, _hsv);
  }

  View build()
  {
    LinearLayout box = new LinearLayout(_c);
    box.setOrientation(LinearLayout.VERTICAL);
    int pad = Ui.dp(_c, 20);
    box.setPadding(pad, Ui.dp(_c, 8), pad, 0);

    _preview = new View(_c);
    box.addView(_preview, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(_c, 56)));

    _h = slider(box, "Hue", 360);
    _s = slider(box, "Saturation", 100);
    _v = slider(box, "Brightness", 100);

    _hex = new EditText(_c);
    _hex.setSingleLine(true);
    _hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    _hex.setTextColor(_p.text);
    _hex.setHintTextColor(_p.dim);
    _hex.setHint("#RRGGBB");
    _hex.addTextChangedListener(new TextWatcher()
        {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
          public void onTextChanged(CharSequence s, int a, int b, int c) {}
          public void afterTextChanged(Editable e)
          {
            if (_updating) return;
            String t = e.toString().trim();
            if (t.startsWith("#")) t = t.substring(1);
            if (t.length() != 6) return;
            try
            {
              int rgb = (int)Long.parseLong(t, 16);
              Color.colorToHSV(0xFF000000 | rgb, _hsv);
              sync(false);
            }
            catch (NumberFormatException ex) { /* keep typing */ }
          }
        });
    LinearLayout.LayoutParams hl = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
    hl.topMargin = Ui.dp(_c, 8);
    box.addView(_hex, hl);

    // Swatches, two rows of eight.
    for (int row = 0; row < 2; row++)
    {
      LinearLayout line = new LinearLayout(_c);
      line.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams ll = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT);
      ll.topMargin = Ui.dp(_c, 10);
      for (int i = 0; i < 8; i++)
      {
        final int color = SWATCHES[row * 8 + i];
        View sw = new View(_c);
        sw.setBackground(Ui.round(_c, color, 14));
        LinearLayout.LayoutParams sl = Ui.lp_weight(0, Ui.dp(_c, 28), 1f);
        sl.leftMargin = sl.rightMargin = Ui.dp(_c, 3);
        sw.setOnClickListener(v -> {
          Color.colorToHSV(color, _hsv);
          sync(true);
        });
        line.addView(sw, sl);
      }
      box.addView(line, ll);
    }
    sync(true);
    return box;
  }

  SeekBar slider(LinearLayout box, String name, int max)
  {
    TextView t = Ui.text(_c, name, 12, _p.dim, false);
    t.setPadding(0, Ui.dp(_c, 10), 0, 0);
    box.addView(t);
    SeekBar s = new SeekBar(_c);
    Ui.style_seekbar(s, _p);
    s.setMax(max);
    s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener()
        {
          public void onProgressChanged(SeekBar b, int p, boolean user)
          {
            if (!user) return;
            _hsv[0] = _h.getProgress();
            _hsv[1] = _s.getProgress() / 100f;
            _hsv[2] = _v.getProgress() / 100f;
            sync(false, true);
          }
          public void onStartTrackingTouch(SeekBar b) {}
          public void onStopTrackingTouch(SeekBar b) {}
        });
    box.addView(s);
    return s;
  }

  void sync(boolean move_sliders)
  {
    sync(move_sliders, false);
  }

  /** Refresh the widgets from [_hsv]. [from_sliders] is true when a slider
      just changed, in which case the hex field is the only one updated
      besides the preview. */
  void sync(boolean move_sliders, boolean from_sliders)
  {
    _updating = true;
    int c = color();
    _preview.setBackground(Ui.round(_c, c, 14));
    if (move_sliders || !from_sliders)
    {
      _h.setProgress(Math.round(_hsv[0]));
      _s.setProgress(Math.round(_hsv[1] * 100));
      _v.setProgress(Math.round(_hsv[2] * 100));
    }
    if (move_sliders || from_sliders)
      _hex.setText(String.format(Locale.US, "#%06X", c & 0xFFFFFF));
    _updating = false;
  }
}
