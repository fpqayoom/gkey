package com.adiraimaji.customkeyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.adiraimaji.customkeyboard.suggestions.SnippetStore;
import com.adiraimaji.customkeyboard.suggestions.SuggestionEngine;
import com.adiraimaji.customkeyboard.suggestions.SuggestionEngine.WordSource;
import com.adiraimaji.customkeyboard.suggestions.UserDictionary;
import com.adiraimaji.customkeyboard.suggestions.WordUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.Test;

public class SuggestionEngineTest
{
  static String[] suggest(WordSource m, UserDictionary u, String typed,
      String prev, boolean predict, int max)
  {
    SuggestionEngine.Options o = new SuggestionEngine.Options();
    o.max = max;
    o.predict_next = predict;
    List<String> w = SuggestionEngine.analyze(m, u, typed, prev, o).words;
    return w.toArray(new String[0]);
  }

  /** A tiny in-memory dictionary. */
  static final class ToyDict implements WordSource
  {
    final TreeMap<String, Integer> w = new TreeMap<String, Integer>();

    ToyDict(String... words)
    {
      for (String s : words)
      {
        String[] p = s.split(":");
        w.put(p[0], p.length > 1 ? Integer.parseInt(p[1]) : 8);
      }
    }

    public boolean contains(String lower) { return w.containsKey(lower); }

    public String canonical(String lower) { return lower; }

    public int frequency(String lower)
    {
      Integer f = w.get(lower);
      return (f == null) ? 0 : f;
    }

    public String[] completions(String lower, int max)
    {
      List<String> out = new ArrayList<String>();
      for (Map.Entry<String, Integer> e : w.subMap(lower, lower + '\uffff').entrySet())
        out.add(e.getKey());
      // Most frequent first, as Cdict does.
      java.util.Collections.sort(out, (a, b) -> w.get(b) - w.get(a));
      return out.subList(0, Math.min(max, out.size())).toArray(new String[0]);
    }

    public String[] near(String lower, int dist, int max)
    {
      List<String> out = new ArrayList<String>();
      for (String k : w.keySet())
      {
        double d = WordUtil.distance(lower, k);
        if (d > dist - 1 + 1e-6 && d <= dist + 1e-6)
          out.add(k);
      }
      return out.subList(0, Math.min(max, out.size())).toArray(new String[0]);
    }
  }

  static ToyDict dict()
  {
    return new ToyDict("the:15", "then:12", "there:13", "they:13", "this:14",
        "hello:13", "help:12", "held:8", "hell:9", "world:12", "word:12",
        "words:10", "work:13", "would:14", "should:12", "could:12",
        "because:13", "receive:9", "definitely:9", "separate:8",
        "don't:14", "dont:1", "i'm:13", "keyboard:9", "typing:9",
        "good:13", "going:13", "morning:11", "thanks:12", "thank:12",
        "you:15", "your:14", "what:14", "which:12", "weird:7", "friend:11");
  }

  // --- Autocorrect -----------------------------------------------------

  @Test public void autocorrect_fixes_transposition()
  {
    assertEquals("the", SuggestionEngine.autocorrect(dict(), null, "teh",
          SuggestionEngine.LEVEL_MILD));
    assertEquals("because", SuggestionEngine.autocorrect(dict(), null, "becuase",
          SuggestionEngine.LEVEL_MILD));
    assertEquals("receive", SuggestionEngine.autocorrect(dict(), null, "recieve",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_fixes_neighbour_key()
  {
    assertEquals("world", SuggestionEngine.autocorrect(dict(), null, "wprld",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_fixes_missing_letter_and_apostrophe()
  {
    assertEquals("thanks", SuggestionEngine.autocorrect(dict(), null, "thansk",
          SuggestionEngine.LEVEL_MILD));
    assertEquals("they", SuggestionEngine.autocorrect(dict(), null, "thye",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_keeps_known_words()
  {
    assertNull(SuggestionEngine.autocorrect(dict(), null, "hello",
          SuggestionEngine.LEVEL_AGGRESSIVE));
    assertNull(SuggestionEngine.autocorrect(dict(), null, "Hello",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_off_does_nothing()
  {
    assertNull(SuggestionEngine.autocorrect(dict(), null, "teh",
          SuggestionEngine.LEVEL_OFF));
  }

  @Test public void autocorrect_preserves_case()
  {
    assertEquals("The", SuggestionEngine.autocorrect(dict(), null, "Teh",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_ignores_acronyms_numbers_and_unknown_names()
  {
    assertNull(SuggestionEngine.autocorrect(dict(), null, "NASA",
          SuggestionEngine.LEVEL_AGGRESSIVE));
    assertNull(SuggestionEngine.autocorrect(dict(), null, "abc123",
          SuggestionEngine.LEVEL_AGGRESSIVE));
    // Far from everything: leave it alone.
    assertNull(SuggestionEngine.autocorrect(dict(), null, "zzqxv",
          SuggestionEngine.LEVEL_AGGRESSIVE));
    // A capitalised word that is not an obvious slip is probably a name.
    assertNull(SuggestionEngine.autocorrect(dict(), null, "Wordy",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_aggressive_fixes_two_slips_in_long_words()
  {
    // "definately" is one edit from "definitely" and should be fixed in both.
    assertEquals("definitely", SuggestionEngine.autocorrect(dict(), null,
          "definately", SuggestionEngine.LEVEL_MILD));
    // "seperate" -> "separate" (one substitution).
    assertEquals("separate", SuggestionEngine.autocorrect(dict(), null,
          "seperate", SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_never_touches_user_known_words()
  {
    UserDictionary u = new UserDictionary();
    u.learn("teh", 1);
    u.learn("teh", 2);
    assertNull(SuggestionEngine.autocorrect(dict(), u, "teh",
          SuggestionEngine.LEVEL_AGGRESSIVE));
  }

  @Test public void typo_typed_once_is_not_trusted()
  {
    UserDictionary u = new UserDictionary();
    u.learn("teh", 1);
    assertEquals("the", SuggestionEngine.autocorrect(dict(), u, "teh",
          SuggestionEngine.LEVEL_MILD));
  }

  @Test public void autocorrect_prefers_user_words()
  {
    UserDictionary u = new UserDictionary();
    u.add_explicit("Adira", 1);
    assertEquals("Adira", SuggestionEngine.autocorrect(dict(), u, "Adria",
          SuggestionEngine.LEVEL_MILD));
  }

  // --- Suggestions -----------------------------------------------------

  @Test public void suggest_completes_by_frequency()
  {
    String[] s = suggest(dict(), null, "hel", null, true, 3);
    assertEquals(3, s.length);
    assertEquals("hello", s[0]);
    assertEquals("help", s[1]);
  }

  @Test public void suggest_puts_exact_word_first()
  {
    String[] s = suggest(dict(), null, "word", null, true, 3);
    assertEquals("word", s[0]);
    assertEquals("words", s[1]);
  }

  @Test public void analysis_offers_typo_fix_and_reports_correction()
  {
    String[] s = suggest(dict(), null, "teh", null, true, 3);
    assertEquals("the", s[0]);
    SuggestionEngine.Options o = new SuggestionEngine.Options();
    o.level = SuggestionEngine.LEVEL_OFF;
    assertNull(SuggestionEngine.analyze(dict(), null, "teh", null, o).correction);
    o.level = SuggestionEngine.LEVEL_MILD;
    SuggestionEngine.Analysis a = SuggestionEngine.analyze(dict(), null, "teh", null, o);
    assertEquals("the", a.correction);
    assertEquals("the", a.words.get(0));
    assertFalse(a.known);
  }

  @Test public void analysis_correction_matches_autocorrect()
  {
    String[] typos = { "teh", "becuase", "wprld", "thansk", "recieve", "hello", "zzqxv" };
    for (String t : typos)
    {
      SuggestionEngine.Options o = new SuggestionEngine.Options();
      o.level = SuggestionEngine.LEVEL_MILD;
      assertEquals(t, SuggestionEngine.autocorrect(dict(), null, t, SuggestionEngine.LEVEL_MILD),
          SuggestionEngine.analyze(dict(), null, t, null, o).correction);
    }
  }

  @Test public void suggest_matches_capitalisation()
  {
    String[] s = suggest(dict(), null, "Hel", null, true, 3);
    assertEquals("Hello", s[0]);
    String[] up = suggest(dict(), null, "HEL", null, true, 3);
    assertEquals("HELLO", up[0]);
  }

  @Test public void suggest_without_any_dictionary_still_uses_user_words()
  {
    UserDictionary u = new UserDictionary();
    u.add_explicit("Adira", 1);
    String[] s = suggest(null, u, "Adi", null, true, 3);
    assertEquals(1, s.length);
    assertEquals("Adira", s[0]);
  }

  @Test public void user_words_beat_dictionary_words()
  {
    UserDictionary u = new UserDictionary();
    u.add_explicit("helloooo", 1);
    String[] s = suggest(dict(), u, "hel", null, true, 3);
    assertEquals("helloooo", s[0]);
  }

  @Test public void next_word_prediction_uses_pairs()
  {
    UserDictionary u = new UserDictionary();
    for (int i = 0; i < 3; i++) u.learn_pair("good", "morning", i);
    u.learn_pair("good", "friend", 10);
    u.learn("morning", 1); u.learn("friend", 1);
    String[] s = suggest(dict(), u, "", "good", true, 3);
    assertEquals("morning", s[0]);
    assertEquals("friend", s[1]);
    assertEquals(0, suggest(dict(), u, "", "good", false, 3).length);
    assertEquals(0, suggest(dict(), u, "", null, true, 3).length);
  }

  // --- UserDictionary --------------------------------------------------

  @Test public void user_dictionary_needs_two_sightings()
  {
    UserDictionary u = new UserDictionary();
    u.learn("blorf", 1);
    assertFalse(u.is_known("blorf"));
    assertEquals(0, u.complete("blo", 3).size());
    u.learn("blorf", 2);
    assertTrue(u.is_known("BLORF"));
    assertEquals("blorf", u.complete("blo", 3).get(0).word);
  }

  @Test public void user_dictionary_rejects_bad_words()
  {
    UserDictionary u = new UserDictionary();
    u.learn("a", 1);
    u.learn("123", 1);
    u.learn("two words", 1);
    u.learn("", 1);
    u.learn(null, 1);
    assertEquals(0, u.size());
  }

  @Test public void user_dictionary_remembers_capitalisation()
  {
    UserDictionary u = new UserDictionary();
    u.learn("Adira", 1); u.learn("Adira", 2);
    assertEquals("Adira", u.complete("adi", 1).get(0).word);
    u.learn("adira", 3);
    assertEquals("adira", u.complete("adi", 1).get(0).word);
  }

  @Test public void user_dictionary_remove_forgets_pairs_too()
  {
    UserDictionary u = new UserDictionary();
    u.learn_pair("good", "morning", 1);
    u.remove("morning");
    assertEquals(0, u.predict_next("good", 3).size());
  }

  @Test public void user_dictionary_roundtrip() throws Exception
  {
    UserDictionary u = new UserDictionary();
    u.add_explicit("Adira", 5);
    u.learn("blorf", 6); u.learn("blorf", 7);
    u.learn_pair("good", "morning", 8);
    File f = File.createTempFile("udtest", ".txt");
    u.save(f);
    UserDictionary v = new UserDictionary();
    assertTrue(v.load(f));
    assertEquals(u.size(), v.size());
    assertTrue(v.is_known("adira"));
    assertEquals("Adira", v.complete("adi", 1).get(0).word);
    assertEquals("morning", v.predict_next("good", 1).get(0));
    // Export and merge into an empty dictionary.
    UserDictionary w = new UserDictionary();
    assertEquals(2, w.import_text(u.export_text()));
    assertTrue(w.is_known("blorf"));
    assertEquals(-1, w.import_text("not a dictionary"));
    f.delete();
  }

  @Test public void user_dictionary_prunes_when_full()
  {
    UserDictionary u = new UserDictionary();
    for (int i = 0; i < UserDictionary.MAX_WORDS + 50; i++)
      u.learn("word" + Integer.toString(i, 36) + "x", i);
    assertTrue(u.size() <= UserDictionary.MAX_WORDS);
  }

  // --- Snippets & utilities --------------------------------------------

  @Test public void snippets_roundtrip_with_special_characters()
  {
    SnippetStore s = new SnippetStore();
    assertTrue(s.put("addr", "12 Main St.\n\tSpringfield \\ USA"));
    assertTrue(s.put("OMW", "On my way!"));
    SnippetStore t = SnippetStore.parse(s.serialize());
    assertEquals("12 Main St.\n\tSpringfield \\ USA", t.find("ADDR"));
    assertEquals("On my way!", t.find("omw"));
    assertNull(t.find("nothing"));
    t.remove("Omw");
    assertNull(t.find("omw"));
  }

  @Test public void snippets_reject_invalid_entries()
  {
    SnippetStore s = new SnippetStore();
    assertFalse(s.put("two words", "x"));
    assertFalse(s.put("", "x"));
    assertFalse(s.put("ok", ""));
    assertFalse(s.put("ok", null));
    assertEquals(0, s.size());
  }

  @Test public void previous_word_helper()
  {
    assertEquals("hello", WordUtil.previous_word("say hello "));
    assertEquals("hello", WordUtil.previous_word("hello"));
    assertNull(WordUtil.previous_word("Done. "));
    assertNull(WordUtil.previous_word("line\n"));
    assertNull(WordUtil.previous_word(""));
    assertNull(WordUtil.previous_word("a, "));
    assertEquals("don't", WordUtil.previous_word("I don't "));
  }

  @Test public void distance_prefers_plausible_typos()
  {
    assertTrue(WordUtil.distance("teh", "the") < 1.0);
    assertTrue(WordUtil.distance("wprld", "world") < 1.0);
    assertTrue(WordUtil.distance("wxrld", "world") >= 1.0);
    assertEquals(0.0, WordUtil.distance("same", "same"), 1e-9);
    assertNotNull(WordUtil.capitalize("élan"));
  }
}
