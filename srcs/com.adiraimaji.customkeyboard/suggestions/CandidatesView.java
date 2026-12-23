package com.adiraimaji.customkeyboard.suggestions;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build.VERSION;
import android.text.InputType;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.adiraimaji.customkeyboard.Config;
import com.adiraimaji.customkeyboard.CustomTheme;
import com.adiraimaji.customkeyboard.KeyValue;
import com.adiraimaji.customkeyboard.Pointers;
import com.adiraimaji.customkeyboard.R;
import java.util.List;
import java.util.Locale;

/** The suggestion strip above the keyboard, in the manner of Gboard.

    A row of candidates scrolls horizontally. The word that a space would
    insert is bold, the text as typed is shown in quotes and kept one tap
    away, and thin dividers separate the words. A chevron on the right opens
    a panel with all the candidates, wrapped over several lines.

    The strip is built in code: it only needs a [candidates_view] element in
    the keyboard layout. */
public class CandidatesView extends LinearLayout
{
  /** Candidates are shown in the row as soon as there are at least this many
      of them; the expand toggle appears with them. */
  static final int EXPAND_MIN_CANDIDATES = 4;

  // Strip
  final LinearLayout _strip;
  final TextView _emoji;
  final HorizontalScrollView _scroll;
  final LinearLayout _row;
  final ImageView _expand;
  final Button _dictionary_switch_button;
  // Expanded panel
  final ScrollView _panel;
  final FlowLayout _flow;
  /** Message when no dictionary is installed. Might be [null]. */
  View _status_no_dict = null;

  boolean _expanded = false;
  boolean should_show_dictionary_switch = false;
  /** Text size and strip height, set by [set_sizes]. */
  float _text_px = 40;
  int _row_height_px = 100;
  boolean _chip_style = false;
  Suggestions _last = null;
  String _emoji_text = null;

  public CandidatesView(Context context, AttributeSet attrs)
  {
    super(context, attrs);
    setOrientation(VERTICAL);
    final Context c = context;

    _strip = new LinearLayout(c);
    _strip.setOrientation(HORIZONTAL);
    _strip.setGravity(Gravity.CENTER_VERTICAL);
    addView(_strip, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100));

    _emoji = new TextView(c);
    _emoji.setGravity(Gravity.CENTER);
    _emoji.setVisibility(GONE);
    _emoji.setOnClickListener(new OnClickListener()
        {
          public void onClick(View v)
          {
            if (_emoji_text != null)
              Config.globalConfig().handler.suggestion_entered(_emoji_text);
          }
        });
    _strip.addView(_emoji, new LayoutParams(dp(40), ViewGroup.LayoutParams.MATCH_PARENT));

    _scroll = new HorizontalScrollView(c);
    _scroll.setHorizontalScrollBarEnabled(false);
    _scroll.setOverScrollMode(OVER_SCROLL_NEVER);
    _scroll.setFillViewport(true);
    _row = new LinearLayout(c);
    _row.setOrientation(HORIZONTAL);
    _row.setGravity(Gravity.CENTER_VERTICAL);
    _scroll.addView(_row, new ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    _strip.addView(_scroll, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

    _dictionary_switch_button = new Button(c);
    _dictionary_switch_button.setBackgroundResource(R.drawable.btn_change_dictionary);
    _dictionary_switch_button.setVisibility(GONE);
    _dictionary_switch_button.setOnClickListener(new OnClickListener()
        {
          public void onClick(View v)
          {
            Config.globalConfig().handler.key_up(
                KeyValue.getKeyByName("change_dictionary"),
                Pointers.Modifiers.EMPTY);
          }
        });
    LayoutParams bp = new LayoutParams(dp(25), dp(25));
    bp.gravity = Gravity.CENTER_VERTICAL;
    bp.rightMargin = dp(8);
    _strip.addView(_dictionary_switch_button, bp);

    _expand = new ImageView(c);
    _expand.setImageResource(R.drawable.ic_m_chevron);
    _expand.setRotation(90);
    _expand.setPadding(dp(8), dp(8), dp(8), dp(8));
    _expand.setVisibility(GONE);
    _expand.setContentDescription(c.getString(R.string.candidates_expand));
    _expand.setOnClickListener(new OnClickListener()
        {
          public void onClick(View v)
          {
            set_expanded(!_expanded);
          }
        });
    _strip.addView(_expand, new LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT));

    _panel = new ScrollView(c);
    _panel.setVisibility(GONE);
    _panel.setOverScrollMode(OVER_SCROLL_NEVER);
    _flow = new FlowLayout(c);
    _flow.setPadding(dp(8), dp(4), dp(8), dp(8));
    _flow.set_gaps(dp(6), dp(6));
    _panel.addView(_flow, new ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    addView(_panel, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100));
  }

  int dp(float v)
  {
    return Math.round(v * getResources().getDisplayMetrics().density);
  }

  // --- Content -----------------------------------------------------------------------

  /** Show the candidates of [s]. */
  public void set_candidates(Suggestions s)
  {
    _last = s;
    List<String> items = s.candidates;
    _emoji_text = s.emoji_suggestion;
    _emoji.setText(_emoji_text);
    _emoji.setVisibility(_emoji_text != null ? VISIBLE : GONE);
    if (!items.isEmpty() && _status_no_dict != null)
      _status_no_dict.setVisibility(GONE);

    _row.removeAllViews();
    for (int i = 0; i < items.size(); i++)
    {
      if (i > 0 && !_chip_style)
        _row.addView(divider());
      _row.addView(chip(items.get(i), i == s.best_index, i == s.literal_index, false));
    }
    _scroll.scrollTo(0, 0);

    boolean can_expand = items.size() >= EXPAND_MIN_CANDIDATES;
    _expand.setVisibility(can_expand ? VISIBLE : GONE);
    if (!can_expand)
      set_expanded(false);
    else if (_expanded)
      fill_panel(s);
    _dictionary_switch_button.setVisibility(
        (should_show_dictionary_switch && items.isEmpty()) ? VISIBLE : GONE);
  }

  void clear_candidates()
  {
    _row.removeAllViews();
    _flow.removeAllViews();
    _emoji.setVisibility(GONE);
    _expand.setVisibility(GONE);
    set_expanded(false);
  }

  void set_expanded(boolean expanded)
  {
    _expanded = expanded;
    _expand.setRotation(expanded ? 270 : 90);
    _panel.setVisibility(expanded ? VISIBLE : GONE);
    if (expanded && _last != null)
      fill_panel(_last);
  }

  void fill_panel(Suggestions s)
  {
    _flow.removeAllViews();
    for (int i = 0; i < s.candidates.size(); i++)
      _flow.addView(chip(s.candidates.get(i), i == s.best_index, i == s.literal_index, true));
  }

  TextView chip(final String word, boolean best, boolean literal, boolean in_panel)
  {
    TextView v = new TextView(getContext());
    v.setText(literal ? "\u201C" + word + "\u201D" : word);
    v.setTextSize(TypedValue.COMPLEX_UNIT_PX, _text_px);
    v.setTextColor(label_color());
    v.setTypeface(null, best ? Typeface.BOLD : Typeface.NORMAL);
    v.setSingleLine(true);
    v.setEllipsize(TextUtils.TruncateAt.END);
    v.setGravity(Gravity.CENTER);
    int pad = dp(14);
    v.setPadding(pad, 0, pad, 0);
    v.setMinWidth(in_panel ? 0 : dp(64));
    if (_chip_style || in_panel)
      v.setBackground(chip_background());
    else
      v.setBackground(ripple(null));
    LinearLayout.LayoutParams lp = in_panel
      ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, _row_height_px)
      : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
          ViewGroup.LayoutParams.MATCH_PARENT);
    if (_chip_style && !in_panel)
    {
      lp.leftMargin = dp(4);
      lp.rightMargin = dp(4);
      lp.topMargin = dp(6);
      lp.bottomMargin = dp(6);
    }
    v.setLayoutParams(lp);
    v.setOnClickListener(new OnClickListener()
        {
          public void onClick(View _v)
          {
            Config.globalConfig().handler.suggestion_entered(word);
          }
        });
    return v;
  }

  View divider()
  {
    View d = new View(getContext());
    d.setBackgroundColor(Color.argb(90, Color.red(sub_label_color()),
          Color.green(sub_label_color()), Color.blue(sub_label_color())));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(22));
    lp.gravity = Gravity.CENTER_VERTICAL;
    d.setLayoutParams(lp);
    return d;
  }

  android.graphics.drawable.Drawable chip_background()
  {
    CustomTheme ct = Config.globalConfig().custom_theme;
    GradientDrawable g = new GradientDrawable();
    g.setCornerRadius(dp(18));
    if (ct != null)
      g.setColor(ct.key);
    else
      return ripple(getContext().getDrawable(R.drawable.suggestions_item_background));
    return ripple(g);
  }

  android.graphics.drawable.Drawable ripple(android.graphics.drawable.Drawable content)
  {
    int c = label_color();
    int rc = Color.argb(48, Color.red(c), Color.green(c), Color.blue(c));
    return new RippleDrawable(ColorStateList.valueOf(rc), content, new ColorDrawable(Color.WHITE));
  }

  // --- Colors -----------------------------------------------------------------------------

  int resolve_color(int attr, int fallback)
  {
    TypedValue tv = new TypedValue();
    if (getContext().getTheme().resolveAttribute(attr, tv, true))
      return tv.data;
    return fallback;
  }

  int label_color()
  {
    CustomTheme ct = Config.globalConfig().custom_theme;
    return (ct != null) ? ct.label : resolve_color(R.attr.colorLabel, Color.WHITE);
  }

  int sub_label_color()
  {
    CustomTheme ct = Config.globalConfig().custom_theme;
    return (ct != null) ? ct.sub_label : resolve_color(R.attr.colorSubLabel, Color.GRAY);
  }

  // --- Configuration -------------------------------------------------------------------------

  public void refresh_config(Config config)
  {
    clear_candidates();
    // The status message indicates whether the dictionaries should be
    // installed. English works without: its word list is bundled.
    if (config.current_dictionary == null && !uses_bundled_language(config))
      inflate_status_no_dict(config);
    else if (_status_no_dict != null)
      _status_no_dict.setVisibility(GONE);
    should_show_dictionary_switch = config.should_show_dictionary_switch;
    _chip_style = "chips".equals(config.suggestion_style);
    _expand.setColorFilter(label_color());
    set_sizes(config);
  }

  static boolean uses_bundled_language(Config config)
  {
    if (config.device_locales.default_ == null)
      return true;
    return Locale.forLanguageTag(config.device_locales.default_.lang_tag)
      .getLanguage().equals("en");
  }

  /** Set the height of the suggestion row and the text size. */
  void set_sizes(Config config)
  {
    // Make the strip about as high as a keyboard row.
    float row_height = config.keyboard_rows_height_pixels * (1 - config.key_vertical_margin);
    _row_height_px = (int)row_height;
    LayoutParams sp = (LayoutParams)_strip.getLayoutParams();
    sp.height = _row_height_px;
    _strip.setLayoutParams(sp);
    // Match the size of labels on the keyboard, within what fits the row.
    _text_px = Math.min(row_height * config.characterSize * config.labelTextSize,
        row_height * 0.5f);
    _emoji.setTextSize(TypedValue.COMPLEX_UNIT_PX, _text_px);
    // The expanded panel shows about three lines of candidates.
    LayoutParams pp = (LayoutParams)_panel.getLayoutParams();
    pp.height = (int)(row_height * 3);
    _panel.setLayoutParams(pp);
    // Candidates already shown use the old sizes: draw them again.
    if (_last != null)
      set_candidates(_last);
  }

  void inflate_status_no_dict(Config config)
  {
    if (_status_no_dict == null)
    {
      _status_no_dict = View.inflate(getContext(),
          R.layout.candidates_status_no_dict, null);
      _strip.addView(_status_no_dict, 1,
          new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
    }
    Locale current_locale = (config.device_locales.default_ != null) ?
      Locale.forLanguageTag(config.device_locales.default_.lang_tag) : null;
    TextView tv = _status_no_dict.findViewById(android.R.id.text1);
    if (tv != null && current_locale != null)
      tv.setText(getResources().getString(
            R.string.candidates_status_click_to_install,
            current_locale.getDisplayName()));
    _status_no_dict.setVisibility(VISIBLE);
  }

  /** Whether the candidates view should be shown for a given editor. */
  public static boolean should_show(EditorInfo info)
  {
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    int flags = info.inputType & InputType.TYPE_MASK_FLAGS;
    switch (info.inputType & InputType.TYPE_MASK_CLASS)
    {
      case InputType.TYPE_CLASS_TEXT:
        switch (variation)
        {
          case InputType.TYPE_TEXT_VARIATION_PASSWORD:
          case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
          case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
            return false;
          default:
            /* Editor requested that we don't show suggestions. Enable
               suggestions anyway when the flags [NO_SUGGESTIONS] and
               [AUTO_CORRECT] are present at the same time. This happens with
               Google Keep. */
            if ((flags &
                  (InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                   | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT))
                == InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
              return false;
            return true;
        }
      case InputType.TYPE_CLASS_NUMBER:
        // Beware of TYPE_NUMBER_VARIATION_PASSWORD
        return false;
      default: return false;
    }
  }
}
