package com.adiraimaji.customkeyboard.ui;

import android.widget.EditText;
import android.widget.LinearLayout;
import com.adiraimaji.customkeyboard.R;
import com.adiraimaji.customkeyboard.suggestions.PersonalData;
import com.adiraimaji.customkeyboard.suggestions.SnippetStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Text shortcuts: a short word that expands to a longer phrase. */
public class SnippetsActivity extends ModernActivity
{
  @Override
  protected String screen_title()
  {
    return "Text shortcuts";
  }

  SnippetStore copy()
  {
    return SnippetStore.parse(PersonalData.snippets(prefs).serialize());
  }

  void save(SnippetStore s)
  {
    PersonalData.save_snippets(prefs, s);
    sync();
  }

  @Override
  protected void build()
  {
    LinearLayout top = card(null);
    add_row(top, button_row("Add a shortcut", true, () -> edit(null)));
    add_row(top, empty_note("Type a shortcut followed by a space or punctuation and it "
          + "is replaced by the phrase. Press backspace right after to get your "
          + "shortcut back."));

    LinearLayout list = card("Your shortcuts");
    SnippetStore store = PersonalData.snippets(prefs);
    List<Map.Entry<String, String>> entries =
      new ArrayList<Map.Entry<String, String>>(store.entries().entrySet());
    if (entries.isEmpty())
      list.addView(empty_note("No shortcuts yet. For example, \u201comw\u201d could expand to "
            + "\u201cOn my way!\u201d."));
    for (Map.Entry<String, String> e : entries)
    {
      final String shortcut = e.getKey();
      String preview = e.getValue().replace('\n', ' ');
      if (preview.length() > 70)
        preview = preview.substring(0, 70) + "\u2026";
      add_row(list, item_row(shortcut, preview, R.drawable.ic_m_delete,
            () -> {
              SnippetStore s = copy();
              s.remove(shortcut);
              save(s);
              rebuild();
            }, () -> edit(shortcut)));
    }
  }

  /** Add a shortcut, or edit [existing]. */
  void edit(final String existing)
  {
    String old_text = (existing == null) ? "" : PersonalData.snippets(prefs).find(existing);
    final EditText sc = edit_text("Shortcut, e.g. omw", false, existing == null ? "" : existing);
    sc.setSingleLine(true);
    final EditText ex = edit_text("Phrase", true, old_text == null ? "" : old_text);
    new android.app.AlertDialog.Builder(this)
      .setTitle(existing == null ? "New shortcut" : "Edit shortcut")
      .setView(dialog_box(sc, ex))
      .setPositiveButton(android.R.string.ok, (d, w) -> {
        String shortcut = sc.getText().toString().trim();
        String phrase = ex.getText().toString();
        if (!SnippetStore.valid_shortcut(shortcut))
        {
          toast("A shortcut is one word, without spaces");
          return;
        }
        if (phrase.trim().length() == 0)
        {
          toast("Enter the phrase");
          return;
        }
        SnippetStore s = copy();
        if (existing != null)
          s.remove(existing);
        if (!s.put(shortcut, phrase))
        {
          toast("Too many shortcuts or phrase too long");
          return;
        }
        save(s);
        rebuild();
      }).setNegativeButton(android.R.string.cancel, null).show();
  }
}
