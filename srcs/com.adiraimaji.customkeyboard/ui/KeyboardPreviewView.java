package com.adiraimaji.customkeyboard.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.ContextThemeWrapper;
import android.view.View;
import com.adiraimaji.customkeyboard.CustomTheme;
import com.adiraimaji.customkeyboard.R;

/** A small drawing of the keyboard that follows the theme and shape
    options live, so they can be tuned without leaving the screen. */
public final class KeyboardPreviewView extends View
{
  /** Everything the drawing depends on. Sizes are in pixels. */
  public static final class Look
  {
    public int keyboard, key, key_action, key_space, key_pressed;
    public int label, sub_label, accent, locked, border;
    public float radius, border_width;
    /** Gaps as a fraction of the key width / the row height. */
    public float gap_x, gap_y;
    public boolean bold;
    public int key_alpha = 255, keyboard_alpha = 255;
  }

  private Look _look = new Look();
  private final Paint _fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint _stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint _text = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF _r = new RectF();

  static final String[] ROW1 = { "q", "w", "e", "r", "t", "y", "u", "i", "o", "p" };
  static final String[] ROW2 = { "a", "s", "d", "f", "g", "h", "j", "k", "l" };
  static final String[] ROW3 = { "z", "x", "c", "v", "b", "n", "m" };
  static final String[] DIGITS = { "1", "2", "3", "4", "5", "6", "7", "8", "9", "0" };

  public KeyboardPreviewView(Context c)
  {
    super(c);
    _stroke.setStyle(Paint.Style.STROKE);
    _text.setTextAlign(Paint.Align.CENTER);
  }

  public void set_look(Look l)
  {
    _look = l;
    invalidate();
  }

  /** The colors and key shape of a built-in theme style. */
  public static Look look_of_style(Context c, int style, float key_width_px)
  {
    ContextThemeWrapper w = new ContextThemeWrapper(c, style);
    TypedArray s = w.getTheme().obtainStyledAttributes(null, R.styleable.keyboard, 0, 0);
    Look l = new Look();
    l.key = s.getColor(R.styleable.keyboard_colorKey, 0);
    l.key_pressed = s.getColor(R.styleable.keyboard_colorKeyActivated, l.key);
    l.key_action = s.getColor(R.styleable.keyboard_colorKeyAction, l.key);
    l.key_space = s.getColor(R.styleable.keyboard_colorKeySpaceBar, l.key);
    l.label = s.getColor(R.styleable.keyboard_colorLabel, 0xFF000000);
    l.sub_label = s.getColor(R.styleable.keyboard_colorSubLabel, l.label);
    l.accent = s.getColor(R.styleable.keyboard_colorLabelActivated, l.label);
    l.locked = s.getColor(R.styleable.keyboard_colorLabelLocked, l.accent);
    l.border = s.getColor(R.styleable.keyboard_keyBorderColorBottom, l.key);
    l.radius = s.getDimension(R.styleable.keyboard_keyBorderRadius, 0);
    l.border_width = s.getDimension(R.styleable.keyboard_keyBorderWidth, 0);
    s.recycle();
    // colorKeyboard is not part of the styleable array read above.
    TypedArray k = w.getTheme().obtainStyledAttributes(new int[] { R.attr.colorKeyboard });
    l.keyboard = k.getColor(0, l.key);
    k.recycle();
    return l;
  }

  public static Look look_of_custom(CustomTheme t)
  {
    Look l = new Look();
    l.keyboard = t.keyboard;
    l.key = t.key;
    l.key_pressed = t.key_pressed;
    l.key_action = t.key_action;
    l.key_space = t.key_space;
    l.label = t.label;
    l.sub_label = t.sub_label;
    l.accent = t.accent;
    l.locked = t.locked;
    l.border = t.border();
    return l;
  }

  @Override
  protected void onMeasure(int wspec, int hspec)
  {
    int w = MeasureSpec.getSize(wspec);
    setMeasuredDimension(w, (int)(w * 0.64f));
  }

  int alpha(int color, int a)
  {
    return (color & 0x00FFFFFF) | ((((color >>> 24) * a) / 255) << 24);
  }

  @Override
  protected void onDraw(Canvas canvas)
  {
    Look l = _look;
    float w = getWidth(), h = getHeight();
    float outer = Ui.dp(getContext(), 20);
    _fill.setColor(alpha(l.keyboard, l.keyboard_alpha));
    _r.set(0, 0, w, h);
    canvas.drawRoundRect(_r, outer, outer, _fill);

    float pad = w * 0.02f;
    float bar_h = h * 0.15f;
    draw_suggestions(canvas, pad, pad * 0.6f, w - pad, bar_h);

    float top = bar_h + pad * 1.4f;
    float rows_h = h - top - pad;
    float row_h = rows_h / 4f;
    float key_w = (w - 2 * pad) / 10f;
    float gx = Math.max(0, l.gap_x) * key_w;
    float gy = Math.max(0, l.gap_y) * row_h;

    // Row 1: ten keys with a digit hint in the corner.
    for (int i = 0; i < 10; i++)
      key(canvas, pad + i * key_w, top, key_w, row_h, gx, gy, l.key,
          ROW1[i], DIGITS[i], false);
    // Row 2: nine keys, centered. The "g" key is shown pressed.
    float off2 = pad + key_w * 0.5f;
    for (int i = 0; i < 9; i++)
      key(canvas, off2 + i * key_w, top + row_h, key_w, row_h, gx, gy,
          i == 4 ? l.key_pressed : l.key, ROW2[i], null, i == 4);
    // Row 3: shift, seven keys, backspace.
    float x3 = pad;
    key(canvas, x3, top + 2 * row_h, key_w * 1.5f, row_h, gx, gy,
        l.key_action, "\u21E7", null, false);
    for (int i = 0; i < 7; i++)
      key(canvas, x3 + key_w * 1.5f + i * key_w, top + 2 * row_h, key_w,
          row_h, gx, gy, l.key, ROW3[i], null, false);
    key(canvas, x3 + key_w * 8.5f, top + 2 * row_h, key_w * 1.5f, row_h, gx,
        gy, l.key_action, "\u232B", null, false);
    // Row 4: ?123, comma, space bar, period, enter.
    float y4 = top + 3 * row_h;
    key(canvas, pad, y4, key_w * 1.5f, row_h, gx, gy, l.key_action, "?123", null, false);
    key(canvas, pad + key_w * 1.5f, y4, key_w, row_h, gx, gy, l.key, ",", null, false);
    key(canvas, pad + key_w * 2.5f, y4, key_w * 4f, row_h, gx, gy, l.key_space, "English", null, false);
    key(canvas, pad + key_w * 6.5f, y4, key_w, row_h, gx, gy, l.key, ".", null, false);
    key(canvas, pad + key_w * 7.5f, y4, key_w * 2.5f, row_h, gx, gy, l.key_action, "\u23CE", null, false);
  }

  void draw_suggestions(Canvas canvas, float x, float y, float right, float bar_h)
  {
    Look l = _look;
    String[] words = { "help", "hello", "held" };
    float gap = bar_h * 0.25f;
    float cw = (right - x - 2 * gap) / 3f;
    for (int i = 0; i < 3; i++)
    {
      float cx = x + i * (cw + gap);
      _fill.setColor(alpha(l.key, l.key_alpha));
      _r.set(cx, y, cx + cw, y + bar_h);
      canvas.drawRoundRect(_r, bar_h / 2f, bar_h / 2f, _fill);
      _text.setColor(l.label);
      _text.setTypeface(i == 1 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
      _text.setTextSize(bar_h * 0.46f);
      canvas.drawText(words[i], cx + cw / 2f, center_y(y, y + bar_h, _text), _text);
    }
  }

  float center_y(float top, float bottom, Paint p)
  {
    Paint.FontMetrics fm = p.getFontMetrics();
    return (top + bottom) / 2f - (fm.ascent + fm.descent) / 2f;
  }

  void key(Canvas canvas, float x, float y, float kw, float kh, float gx,
      float gy, int color, String label, String hint, boolean pressed)
  {
    Look l = _look;
    _r.set(x + gx / 2f, y + gy / 2f, x + kw - gx / 2f, y + kh - gy / 2f);
    float rad = Math.min(l.radius, Math.min(_r.width(), _r.height()) / 2f);
    _fill.setColor(alpha(color, l.key_alpha));
    canvas.drawRoundRect(_r, rad, rad, _fill);
    if (l.border_width > 0.5f)
    {
      _stroke.setStrokeWidth(l.border_width);
      _stroke.setColor(alpha(l.border, l.key_alpha));
      canvas.drawRoundRect(_r, rad, rad, _stroke);
    }
    boolean big = label.length() > 1 && Character.isLetterOrDigit(label.charAt(0));
    _text.setTypeface(l.bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    _text.setColor(pressed ? l.accent : (big ? l.sub_label : l.label));
    _text.setTextSize(kh * (big ? 0.26f : 0.4f));
    canvas.drawText(label, _r.centerX(), center_y(_r.top, _r.bottom, _text), _text);
    if (hint != null)
    {
      _text.setTypeface(Typeface.DEFAULT);
      _text.setColor(l.sub_label);
      _text.setTextSize(kh * 0.2f);
      canvas.drawText(hint, _r.right - kw * 0.2f, _r.top + kh * 0.24f, _text);
    }
  }
}
