package com.adiraimaji.customkeyboard.suggestions;

import java.util.Locale;

/** Small, dependency-free text helpers shared by the suggestion engine, the
    user dictionary and the snippet store. Nothing in here touches Android
    APIs so it can be unit tested on a plain JVM. */
public final class WordUtil
{
  private WordUtil() {}

  /** Same definition of a "word character" as
      [CurrentlyTypedWord.is_word_char]: letters, digits, apostrophes and the
      combining marks that belong to the syllable they follow. */
  public static boolean is_word_char(int c)
  {
    if (Character.isLetterOrDigit(c) || c == '\'')
      return true;
    int type = Character.getType(c);
    return type == Character.NON_SPACING_MARK
      || type == Character.COMBINING_SPACING_MARK;
  }

  public static int[] code_points(String s)
  {
    int[] tmp = new int[s.length()];
    int n = 0;
    for (int i = 0; i < s.length();)
    {
      int c = s.codePointAt(i);
      tmp[n++] = c;
      i += Character.charCount(c);
    }
    int[] out = new int[n];
    System.arraycopy(tmp, 0, out, 0, n);
    return out;
  }

  public static int length(String s)
  {
    return s.codePointCount(0, s.length());
  }

  public static boolean has_digit(String s)
  {
    for (int i = 0; i < s.length(); i++)
      if (Character.isDigit(s.charAt(i)))
        return true;
    return false;
  }

  public static boolean has_letter(String s)
  {
    for (int i = 0; i < s.length();)
    {
      int c = s.codePointAt(i);
      if (Character.isLetter(c))
        return true;
      i += Character.charCount(c);
    }
    return false;
  }

  public static boolean starts_upper(String s)
  {
    return s.length() > 0 && Character.isUpperCase(s.codePointAt(0));
  }

  /** At least two letters and every letter is upper case (an acronym). */
  public static boolean is_all_upper(String s)
  {
    int letters = 0;
    for (int i = 0; i < s.length();)
    {
      int c = s.codePointAt(i);
      i += Character.charCount(c);
      if (!Character.isLetter(c))
        continue;
      letters++;
      if (!Character.isUpperCase(c))
        return false;
    }
    return letters >= 2;
  }

  public static String capitalize(String s)
  {
    if (s.length() == 0)
      return s;
    int first = s.codePointAt(0);
    int n = Character.charCount(first);
    return new String(Character.toChars(Character.toUpperCase(first)))
      + s.substring(n);
  }

  /** Give [candidate] the same capitalisation pattern as what was [typed]. */
  public static String match_case(String typed, String candidate)
  {
    if (is_all_upper(typed))
      return candidate.toUpperCase(Locale.ROOT);
    if (starts_upper(typed))
      return capitalize(candidate);
    return candidate;
  }

  /** Whitespace or punctuation that ends a word. Apostrophes belong to
      words. Symbols and surrogate halves of emoji are not separators. */
  public static boolean is_separator(int c)
  {
    if (c == '\'')
      return false;
    if (Character.isWhitespace(c))
      return true;
    switch (Character.getType(c))
    {
      case Character.CONNECTOR_PUNCTUATION:
      case Character.DASH_PUNCTUATION:
      case Character.START_PUNCTUATION:
      case Character.END_PUNCTUATION:
      case Character.INITIAL_QUOTE_PUNCTUATION:
      case Character.FINAL_QUOTE_PUNCTUATION:
      case Character.OTHER_PUNCTUATION:
        return true;
      default:
        return false;
    }
  }

  public static boolean is_sentence_end(int c)
  {
    return c == '.' || c == '!' || c == '?' || c == '\u2026' || c == '\n'
      || c == '\u0964' /* danda */ || c == '\u061F' /* arabic ? */;
  }

  /** The word that precedes the end of [before], skipping trailing blanks.
      Returns [null] at the start of a sentence or when the text before the
      cursor does not end with a word, which means there is no usable
      context for next-word prediction. */
  public static String previous_word(CharSequence before)
  {
    if (before == null)
      return null;
    int end = before.length();
    boolean skipped_blank = false;
    while (end > 0 && Character.isWhitespace(before.charAt(end - 1)))
    {
      if (before.charAt(end - 1) == '\n')
        return null;
      end--;
      skipped_blank = true;
    }
    if (end == 0)
      return null;
    int last = Character.codePointBefore(before, end);
    if (!is_word_char(last))
      return null;
    int start = end;
    while (start > 0)
    {
      int c = Character.codePointBefore(before, start);
      if (!is_word_char(c))
        break;
      start -= Character.charCount(c);
    }
    // Trim apostrophes used as quotes.
    String w = before.subSequence(start, end).toString();
    while (w.startsWith("'")) w = w.substring(1);
    while (w.endsWith("'")) w = w.substring(0, w.length() - 1);
    if (!skipped_blank && w.length() == 0)
      return null;
    return w.length() == 0 ? null : w;
  }

  // --- Typo-aware distance ------------------------------------------------

  static final String[] QWERTY_ROWS = { "qwertyuiop", "asdfghjkl", "zxcvbnm" };

  /** True when the two (lower case) characters are neighbours on a QWERTY
      keyboard. Only meaningful for Latin text. */
  public static boolean adjacent_keys(int a, int b)
  {
    if (a == b)
      return false;
    int ra = -1, ca = -1, rb = -1, cb = -1;
    for (int r = 0; r < QWERTY_ROWS.length; r++)
    {
      int ia = QWERTY_ROWS[r].indexOf(a);
      if (ia >= 0) { ra = r; ca = ia; }
      int ib = QWERTY_ROWS[r].indexOf(b);
      if (ib >= 0) { rb = r; cb = ib; }
    }
    if (ra < 0 || rb < 0)
      return false;
    if (ra == rb)
      return Math.abs(ca - cb) == 1;
    if (Math.abs(ra - rb) != 1)
      return false;
    int up_c = (ra < rb) ? ca : cb;
    int low_c = (ra < rb) ? cb : ca;
    return up_c == low_c || up_c == low_c + 1;
  }

  /** Cost of inserting or deleting [c]: a forgotten apostrophe ("dont") is
      the most common slip of all and must beat any other candidate. */
  static double indel(int c)
  {
    return (c == '\'') ? 0.4 : 1.0;
  }

  /** Weighted optimal-string-alignment distance. Inserting or deleting a
      letter costs 1, swapping two neighbouring letters costs 0.8,
      substituting a letter by a neighbouring key costs 0.6 and any other
      substitution costs 1. Both arguments should already be lower case. */
  public static double distance(String a, String b)
  {
    int[] x = code_points(a);
    int[] y = code_points(b);
    int n = x.length, m = y.length;
    double[][] d = new double[n + 1][m + 1];
    for (int i = 1; i <= n; i++) d[i][0] = d[i - 1][0] + indel(x[i - 1]);
    for (int j = 1; j <= m; j++) d[0][j] = d[0][j - 1] + indel(y[j - 1]);
    for (int i = 1; i <= n; i++)
    {
      for (int j = 1; j <= m; j++)
      {
        double sub;
        if (x[i - 1] == y[j - 1]) sub = 0;
        else if (adjacent_keys(x[i - 1], y[j - 1])) sub = 0.6;
        else sub = 1.0;
        double best = Math.min(d[i - 1][j] + indel(x[i - 1]),
            Math.min(d[i][j - 1] + indel(y[j - 1]), d[i - 1][j - 1] + sub));
        if (i > 1 && j > 1 && x[i - 1] == y[j - 2] && x[i - 2] == y[j - 1])
          best = Math.min(best, d[i - 2][j - 2] + 0.8);
        d[i][j] = best;
      }
    }
    return d[n][m];
  }
}
