package com.adiraimaji.customkeyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.adiraimaji.customkeyboard.suggestions.BundledWordList;
import com.adiraimaji.customkeyboard.suggestions.ComposingController;
import com.adiraimaji.customkeyboard.suggestions.CompositeSource;
import com.adiraimaji.customkeyboard.suggestions.Gatekeeper;
import com.adiraimaji.customkeyboard.suggestions.SuggestionEngine;
import com.adiraimaji.customkeyboard.suggestions.SuggestionEngine.WordSource;
import com.adiraimaji.customkeyboard.suggestions.UserDictionary;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.StringReader;
import java.util.List;
import org.junit.Test;

/** Tests of the pieces of the autocorrect / composing pipeline that do not
    need an Android device: the bundled word list, the composing controller
    driven against a simulated text field, and the gatekeeper rules. */
public class ImeBatchOneTest
{
  // --- Bundled word list -----------------------------------------------------

  static BundledWordList real() throws Exception
  {
    File words = new File("assets/wordlists/en.txt");
    File bigrams = new File("assets/wordlists/en_bigrams.txt");
    return BundledWordList.parse(new BufferedReader(new FileReader(words)),
        new BufferedReader(new FileReader(bigrams)));
  }

  static String correct(WordSource w, String typed, int level)
  {
    return SuggestionEngine.autocorrect(w, null, typed, level);
  }

  @Test public void bundled_list_loads_and_is_ranked() throws Exception
  {
    BundledWordList l = real();
    assertTrue(l.size() > 40000);
    assertTrue(l.contains("the"));
    assertTrue(l.contains("don't"));
    assertFalse(l.contains("teh"));
    assertFalse(l.contains("dont"));
    assertTrue(l.frequency("the") > l.frequency("zebra"));
    assertTrue(l.frequency("zebra") > 0);
    assertEquals(0, l.frequency("qwxzv"));
  }

  @Test public void bundled_completions_are_frequent_words_first() throws Exception
  {
    BundledWordList l = real();
    String[] c = l.completions("hel", 5);
    assertEquals(5, c.length);
    assertEquals("help", c[0]);
    for (String w : c) assertTrue(w.startsWith("hel") && !w.equals("hel"));
  }

  @Test public void offensive_words_are_known_but_never_suggested() throws Exception
  {
    BundledWordList l = real();
    assertTrue(l.contains("fuck"));
    assertTrue(l.is_offensive("fuck"));
    for (String w : l.completions("fuc", 10)) assertFalse(w.equals("fuck"));
    // Typing it is never "corrected" into something else.
    assertNull(correct(l, "fuck", SuggestionEngine.LEVEL_AGGRESSIVE));
  }

  @Test public void real_world_typos_are_corrected_with_bundled_list() throws Exception
  {
    BundledWordList l = real();
    String[][] cases = {
      { "teh", "the" }, { "recieve", "receive" }, { "wierd", "weird" },
      { "dont", "don't" }, { "becuase", "because" }, { "definately", "definitely" },
      { "seperate", "separate" }, { "thansk", "thanks" }, { "wprld", "world" },
      { "hte", "the" }, { "adn", "and" }, { "taht", "that" }, { "tommorow", "tomorrow" },
      { "occured", "occurred" }, { "goverment", "government" }, { "freind", "friend" },
    };
    int failures = 0;
    StringBuilder bad = new StringBuilder();
    for (String[] c : cases)
    {
      String got = correct(l, c[0], SuggestionEngine.LEVEL_AGGRESSIVE);
      if (!c[1].equals(got)) { failures++; bad.append(c[0]).append("->").append(got).append(' '); }
    }
    // A strong majority must be right; list what is not, to see it in a failure.
    assertTrue("misses: " + bad, failures <= 2);
  }

  @Test public void mild_level_fixes_common_typos() throws Exception
  {
    BundledWordList l = real();
    assertEquals("the", correct(l, "teh", SuggestionEngine.LEVEL_MILD));
    assertEquals("don't", correct(l, "dont", SuggestionEngine.LEVEL_MILD));
    assertEquals("because", correct(l, "becuase", SuggestionEngine.LEVEL_MILD));
  }

  @Test public void valid_words_are_never_changed() throws Exception
  {
    BundledWordList l = real();
    String[] words = { "hello", "world", "keyboard", "okay", "thanks", "i'm", "it's",
      "whatsapp", "its", "lets", "well", "were", "form", "from", "there", "their" };
    for (String w : words)
      assertNull(w, correct(l, w, SuggestionEngine.LEVEL_AGGRESSIVE));
  }

  @Test public void next_word_seeds_and_user_words_combine() throws Exception
  {
    BundledWordList l = real();
    UserDictionary u = new UserDictionary();
    u.learn_pair("thank", "buddy", 1);
    SuggestionEngine.Options o = new SuggestionEngine.Options();
    o.max = 4;
    List<String> w = SuggestionEngine.analyze(l, u, "", "thank", o).words;
    assertEquals("buddy", w.get(0));      // personal first
    assertTrue(w.contains("you"));        // then the bundled seed
  }

  @Test public void composite_source_merges_and_prefers_known() throws Exception
  {
    BundledWordList a = real();
    BundledWordList b = BundledWordList.parse(
        new BufferedReader(new StringReader("zorblat\nhello\n")), null);
    WordSource c = CompositeSource.of(a, b);
    assertTrue(c.contains("zorblat") && c.contains("hello"));
    assertNull(CompositeSource.of((WordSource)null, (WordSource)null));
    assertTrue(CompositeSource.of(a, null) == a);
  }

  @Test public void learning_threshold_controls_trust()
  {
    UserDictionary u = new UserDictionary();
    u.set_threshold(4);
    for (int i = 0; i < 3; i++) u.learn("blorf", i);
    assertFalse(u.is_known("blorf"));
    u.learn("blorf", 9);
    assertTrue(u.is_known("blorf"));
    u.set_threshold(2);
    u.learn("wibble", 1); u.learn("wibble", 2);
    assertTrue(u.is_known("wibble"));
  }

  // --- Composing controller driven against a fake text field -----------------

  /** A one-line text field with a cursor at the end and a composing span. */
  static final class Field implements ComposingController.Editor
  {
    final StringBuilder text = new StringBuilder();
    int comp_start = -1;  // composing span [comp_start, text.length())
    int underlined_calls = 0;

    public void set_composing(CharSequence t)
    {
      int start = (comp_start >= 0) ? comp_start : text.length();
      text.setLength(start);
      text.append(t);
      comp_start = (t.length() == 0) ? -1 : start;
      underlined_calls++;
    }
    public void finish_composing() { comp_start = -1; }
    public void delete_before(int n) { text.setLength(text.length() - n); comp_start = -1; }
    void commit(String t)
    {
      // commitText replaces the composing span.
      if (comp_start >= 0) { text.setLength(comp_start); comp_start = -1; }
      text.append(t);
    }
    String composing() { return comp_start < 0 ? "" : text.substring(comp_start); }
    String word_before_cursor()
    {
      int i = text.length();
      while (i > 0 && Character.isLetterOrDigit(text.charAt(i - 1))) i--;
      return text.substring(i);
    }
  }

  static void type(ComposingController c, Field f, String s)
  {
    for (char ch : s.toCharArray())
    {
      if (!c.type_char(f, ch, c.is_active() ? "" : f.word_before_cursor()))
        { c.finish(f); f.commit(String.valueOf(ch)); }
    }
  }

  @Test public void composing_tracks_the_word_and_finishes_on_break()
  {
    Field f = new Field(); ComposingController c = new ComposingController();
    type(c, f, "hello");
    assertEquals("hello", f.text.toString());
    assertEquals("hello", f.composing());
    assertTrue(c.is_active());
    type(c, f, " ");                         // space ends the word
    assertEquals("hello ", f.text.toString());
    assertEquals("", f.composing());
    assertFalse(c.is_active());
  }

  @Test public void composing_backspace_edits_the_word()
  {
    Field f = new Field(); ComposingController c = new ComposingController();
    type(c, f, "helo");
    assertTrue(c.backspace(f));
    assertEquals("hel", f.text.toString());
    assertEquals("hel", f.composing());
    assertTrue(c.backspace(f)); assertTrue(c.backspace(f));
    assertTrue(c.backspace(f));              // removes the last letter
    assertEquals("", f.text.toString());
    assertFalse(c.is_active());
    assertFalse(c.backspace(f));             // nothing composing: caller deletes normally
  }

  @Test public void composing_reopens_an_existing_word()
  {
    Field f = new Field(); ComposingController c = new ComposingController();
    f.commit("hello wor");                    // text typed earlier, nothing composing
    assertTrue(c.type_char(f, 'l', f.word_before_cursor()));
    assertEquals("hello worl", f.text.toString());
    assertEquals("worl", f.composing());
  }

  @Test public void composing_does_not_start_with_a_digit_or_symbol()
  {
    Field f = new Field(); ComposingController c = new ComposingController();
    assertFalse(c.type_char(f, '7', ""));
    assertFalse(c.type_char(f, '@', ""));
    assertFalse(c.is_active());
    assertTrue(c.type_char(f, 'w', ""));
    assertTrue(c.type_char(f, 'i', ""));
    assertTrue(c.type_char(f, '6', ""));      // digits may continue a word
    assertEquals("wi6", f.composing());
  }

  @Test public void composing_is_dropped_when_cursor_leaves()
  {
    Field f = new Field(); ComposingController c = new ComposingController();
    type(c, f, "word");
    c.selection_changed(f, 4, 4, 0, 4);       // cursor still at the end: kept
    assertTrue(c.is_active());
    c.selection_changed(f, 1, 1, 0, 4);       // cursor moved into the word
    assertFalse(c.is_active());
    assertEquals("word", f.text.toString());  // the text itself is untouched
    type(c, f, "x");
    c.selection_changed(f, 5, 5, -1, -1);     // editor dropped the span
    assertFalse(c.is_active());
  }

  // --- Gatekeeper ----------------------------------------------------------------

  static final int TEXT = 0x1;
  static final int NUMBER = 0x2;
  static final int PHONE = 0x3;
  static final int URI = 0x10, EMAIL = 0x20, NAME = 0x60, PASSWORD = 0x80,
    VIS_PASSWORD = 0x90, WEB_PASSWORD = 0xe0, WEB_EMAIL = 0xd0, FILTER = 0xb0;
  static final int NO_SUGGESTIONS = 0x80000, AUTO_CORRECT = 0x8000;

  @Test public void gatekeeper_blocks_non_prose_fields()
  {
    assertTrue(Gatekeeper.allows_composing(TEXT));
    assertTrue(Gatekeeper.allows_composing(TEXT | 0x4000));             // CAP_SENTENCES
    assertFalse(Gatekeeper.allows_composing(0));                        // TYPE_NULL
    assertFalse(Gatekeeper.allows_composing(NUMBER));
    assertFalse(Gatekeeper.allows_composing(PHONE));
    assertFalse(Gatekeeper.allows_composing(TEXT | URI));
    assertFalse(Gatekeeper.allows_composing(TEXT | EMAIL));
    assertFalse(Gatekeeper.allows_composing(TEXT | WEB_EMAIL));
    assertFalse(Gatekeeper.allows_composing(TEXT | PASSWORD));
    assertFalse(Gatekeeper.allows_composing(TEXT | VIS_PASSWORD));
    assertFalse(Gatekeeper.allows_composing(TEXT | WEB_PASSWORD));
    assertFalse(Gatekeeper.allows_composing(TEXT | NO_SUGGESTIONS));
    // Editors that ask for both are asking for help (Google Keep).
    assertTrue(Gatekeeper.allows_composing(TEXT | NO_SUGGESTIONS | AUTO_CORRECT));
  }

  @Test public void gatekeeper_autocorrect_is_stricter()
  {
    assertTrue(Gatekeeper.allows_autocorrect(TEXT));
    assertFalse(Gatekeeper.allows_autocorrect(TEXT | NAME));
    assertFalse(Gatekeeper.allows_autocorrect(TEXT | FILTER));
    assertFalse(Gatekeeper.allows_autocorrect(TEXT | URI));
  }

  @Test public void gatekeeper_modifiers_and_word_starts()
  {
    assertTrue(Gatekeeper.modifiers_allow_text(0));
    assertFalse(Gatekeeper.modifiers_allow_text(Gatekeeper.META_CTRL_ON));
    assertFalse(Gatekeeper.modifiers_allow_text(Gatekeeper.META_ALT_ON));
    assertFalse(Gatekeeper.modifiers_allow_text(Gatekeeper.META_META_ON));
    assertTrue(Gatekeeper.can_start_word('a'));
    assertFalse(Gatekeeper.can_start_word('5'));
    assertFalse(Gatekeeper.can_start_word('#'));
  }
}
