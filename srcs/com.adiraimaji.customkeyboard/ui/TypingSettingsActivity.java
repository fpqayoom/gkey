package com.adiraimaji.customkeyboard.ui;

import android.content.Intent;
import android.widget.LinearLayout;
import com.adiraimaji.customkeyboard.R;
import com.adiraimaji.customkeyboard.suggestions.PersonalData;
import com.adiraimaji.customkeyboard.suggestions.UserDictionary;

/** Autocorrect, suggestions, learning and privacy options. */
public class TypingSettingsActivity extends ModernActivity
{
  @Override
  protected String screen_title()
  {
    return "Typing & suggestions";
  }

  @Override
  protected void build()
  {
    LinearLayout s = card("Suggestions");
    add_row(s, switch_row(R.drawable.ic_cat_suggestions, "Show suggestions",
          "A word bar above the keys", "suggestions", true));
    add_row(s, switch_row(R.drawable.ic_m_check, "Next-word prediction",
          "Offer the word you usually write next", "next_word_prediction", true));
    add_row(s, switch_row(R.drawable.ic_m_check, "Space after a suggestion",
          "Add a space when you tap a suggested word", "space_after_suggestion", true));
    add_row(s, choice_row(R.drawable.ic_cat_suggestions, "Suggestion bar style",
          "suggestion_style", new String[] { "Gboard (flat row with dividers)", "Chips" },
          new String[] { "gboard", "chips" }, "gboard"));
    add_row(s, switch_row(R.drawable.ic_m_check, "Underline the word being typed",
          "Keep it as composing text so apps and the bar can work on it",
          "composing_text", true));
    add_row(s, switch_row(R.drawable.ic_m_check, "Space bar picks the best word",
          "Pressing space completes the word with the first suggestion",
          "space_bar_auto_complete", false));

    LinearLayout a = card("Autocorrect");
    add_row(a, choice_row(R.drawable.ic_cat_typing, "Autocorrect", "autocorrect_level",
          new String[] { "Off", "Mild \u2013 obvious typos only", "Aggressive \u2013 fix more" },
          new String[] { "off", "mild", "aggressive" }, "off"));
    add_row(a, empty_note("Off until you turn it on. When on, the bold word in the "
          + "suggestion bar is what a space inserts. "
          + "Corrections happen when you type a space or punctuation. "
          + "Press backspace right after one to undo it; the keyboard then keeps "
          + "your spelling. Not used in password, URL, e-mail and name fields, "
          + "nor while a keymap is transliterating."));

    LinearLayout l = card("Learning & privacy");
    add_row(l, switch_row(R.drawable.ic_m_book, "Learn new words",
          "Remember words and phrases you type, on this device only",
          "learn_words", true));
    add_row(l, choice_row(R.drawable.ic_m_book, "Learning strength", "learning_level",
          new String[] { "Low \u2013 only words you use a lot",
            "Medium \u2013 balanced", "High \u2013 learns quickly" },
          new String[] { "low", "medium", "high" }, "medium"));
    add_row(l, switch_row(R.drawable.ic_cat_behavior, "Incognito mode",
          "Do not learn anything while this is on", "incognito_mode", false));
    add_row(l, nav_row(R.drawable.ic_m_book, "Personal dictionary",
          "View, add or remove learned words",
          () -> startActivity(new Intent(this, PersonalDictionaryActivity.class))));
    add_row(l, nav_row(R.drawable.ic_m_delete, "Forget everything learned",
          "Delete all learned words and phrases", () -> confirm_forget()));

    LinearLayout t = card("Text shortcuts");
    add_row(t, switch_row(R.drawable.ic_m_bolt, "Expand text shortcuts",
          "Replace a shortcut by its phrase when you type a space",
          "snippets_enabled", true));
    add_row(t, nav_row(R.drawable.ic_m_bolt, "Manage shortcuts", "Add, edit or delete",
          () -> startActivity(new Intent(this, SnippetsActivity.class))));
  }

  void confirm_forget()
  {
    confirm("Forget learned words?",
        "Everything the keyboard learned from you will be deleted. "
        + "Words you added by hand are deleted too.",
        () -> {
          UserDictionary d = PersonalData.dictionary();
          if (d == null)
          {
            toast("Not available until the device is unlocked");
            return;
          }
          d.clear();
          PersonalData.flush();
          toast("Done");
        });
  }
}
