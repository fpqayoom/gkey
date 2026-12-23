package com.adiraimaji.customkeyboard.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import com.adiraimaji.customkeyboard.R;
import com.adiraimaji.customkeyboard.suggestions.PersonalData;
import com.adiraimaji.customkeyboard.suggestions.UserDictionary;
import java.util.List;
import java.util.Locale;

/** The words learned from the user, with search, add and delete. */
public class PersonalDictionaryActivity extends ModernActivity
{
  static final int MAX_SHOWN = 300;

  private String _filter = "";
  private LinearLayout _list;

  @Override
  protected String screen_title()
  {
    return "Personal dictionary";
  }

  @Override
  protected void onPause()
  {
    super.onPause();
    PersonalData.flush();
  }

  @Override
  protected void build()
  {
    final UserDictionary d = PersonalData.dictionary();
    if (d == null)
    {
      LinearLayout c = card(null);
      add_row(c, empty_note("The dictionary is available once the device has been "
            + "unlocked for the first time after a restart."));
      return;
    }

    LinearLayout actions = card(null);
    add_row(actions, button_row("Add a word", true, () -> add_word(d)));

    EditText search = edit_text("Search words", false, "");
    search.setSingleLine(true);
    search.addTextChangedListener(new TextWatcher()
        {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
          public void onTextChanged(CharSequence s, int a, int b, int c) {}
          public void afterTextChanged(Editable e)
          {
            _filter = e.toString().trim().toLowerCase(Locale.ROOT);
            fill(d);
          }
        });
    LinearLayout box = new LinearLayout(this);
    box.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 4));
    box.addView(search, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT));
    actions.addView(box);

    _list = card("Learned words");
    fill(d);
  }

  void fill(final UserDictionary d)
  {
    _list.removeAllViews();
    List<UserDictionary.Item> items = d.items();
    int shown = 0, total = 0;
    for (final UserDictionary.Item it : items)
    {
      if (it.count < UserDictionary.KNOWN_THRESHOLD)
        continue;
      total++;
      if (_filter.length() > 0 && !it.word.toLowerCase(Locale.ROOT).contains(_filter))
        continue;
      if (shown >= MAX_SHOWN)
        continue;
      shown++;
      add_row(_list, item_row(it.word, "Used " + it.count + (it.count == 1 ? " time" : " times"),
            R.drawable.ic_m_delete, () -> {
              d.remove(it.word);
              PersonalData.flush();
              fill(d);
            }, null));
    }
    if (shown == 0)
      _list.addView(empty_note(total == 0
            ? "Nothing learned yet. Words you type a few times appear here."
            : "No match."));
    else if (total > shown && _filter.length() == 0)
      _list.addView(empty_note("Showing the " + shown + " most used of " + total
            + " words. Use search to find the others."));
  }

  void add_word(final UserDictionary d)
  {
    final EditText e = edit_text("Word", false, "");
    e.setSingleLine(true);
    new android.app.AlertDialog.Builder(this).setTitle("Add a word")
      .setView(dialog_box(e))
      .setPositiveButton(android.R.string.ok, (dlg, w) -> {
        String word = e.getText().toString().trim();
        if (!UserDictionary.valid(word))
        {
          toast("Enter a single word, at least 2 characters");
          return;
        }
        d.add_explicit(word, System.currentTimeMillis());
        PersonalData.flush();
        fill(d);
      }).setNegativeButton(android.R.string.cancel, null).show();
  }

  @Override
  protected void on_pref_changed() {}

  static void ignore(View v) {}
}
