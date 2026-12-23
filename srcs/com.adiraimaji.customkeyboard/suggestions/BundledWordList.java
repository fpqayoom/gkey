package com.adiraimaji.customkeyboard.suggestions;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

/** A frequency-ranked word list shipped inside the APK, so that
    suggestions, completion and autocorrect work before any dictionary has
    been downloaded.

    File format, one word per line, most frequent first. A leading "!" marks
    an offensive word: it is recognised (so it is never "corrected") but
    never suggested. Bigram seed format: "word next1 next2 ...".

    Lookups use binary search over a sorted array, which keeps the memory
    footprint small (a few MB for 50 000 words) and needs no per-word
    objects at run time. No Android API is used. */
public final class BundledWordList implements SuggestionEngine.WordSource
{
  private final String[] _words;      // sorted ascending
  private final int[] _rank;          // frequency rank of _words[i], 0 = most frequent
  private final boolean[] _offensive;
  private final HashMap<String, String[]> _next;

  static final int MAX_PREFIX_SCAN = 8000;

  BundledWordList(String[] words, int[] rank, boolean[] offensive,
      HashMap<String, String[]> next)
  {
    _words = words;
    _rank = rank;
    _offensive = offensive;
    _next = next;
  }

  private static final class Row
  {
    String w;
    int rank;
    boolean off;
  }

  /** Parse the two files. [bigrams] may be null. */
  public static BundledWordList parse(BufferedReader words, BufferedReader bigrams)
    throws IOException
  {
    List<Row> rows = new ArrayList<Row>();
    String line;
    int rank = 0;
    while ((line = words.readLine()) != null)
    {
      line = line.trim();
      if (line.length() == 0 || line.charAt(0) == '#')
        continue;
      Row r = new Row();
      r.off = line.charAt(0) == '!';
      r.w = r.off ? line.substring(1) : line;
      r.rank = rank++;
      if (r.w.length() > 0)
        rows.add(r);
    }
    Collections_sort(rows);
    int n = rows.size();
    String[] w = new String[n];
    int[] rk = new int[n];
    boolean[] off = new boolean[n];
    for (int i = 0; i < n; i++)
    {
      w[i] = rows.get(i).w;
      rk[i] = rows.get(i).rank;
      off[i] = rows.get(i).off;
    }
    HashMap<String, String[]> next = new HashMap<String, String[]>();
    if (bigrams != null)
    {
      while ((line = bigrams.readLine()) != null)
      {
        line = line.trim();
        if (line.length() == 0 || line.charAt(0) == '#')
          continue;
        String[] p = line.split("\\s+");
        if (p.length < 2)
          continue;
        String[] following = Arrays.copyOfRange(p, 1, p.length);
        String[] old = next.get(p[0]);
        if (old != null)
          following = merge(old, following);
        next.put(p[0], following);
      }
    }
    return new BundledWordList(w, rk, off, next);
  }

  private static void Collections_sort(List<Row> rows)
  {
    java.util.Collections.sort(rows, new Comparator<Row>()
        {
          public int compare(Row a, Row b)
          {
            return a.w.compareTo(b.w);
          }
        });
  }

  private static String[] merge(String[] a, String[] b)
  {
    List<String> out = new ArrayList<String>(Arrays.asList(a));
    for (String s : b)
      if (!out.contains(s))
        out.add(s);
    return out.toArray(new String[out.size()]);
  }

  public int size()
  {
    return _words.length;
  }

  int index_of(String w)
  {
    int i = Arrays.binarySearch(_words, w);
    return (i >= 0) ? i : -1;
  }

  /** 15 for the most common words down to 1 for the rarest. */
  static int freq_of_rank(int rank)
  {
    double l = Math.log(rank + 1.0) / Math.log(2.0);
    return Math.max(1, 15 - (int)Math.floor(0.9 * l));
  }

  // --- WordSource -------------------------------------------------------

  public boolean contains(String lower)
  {
    return index_of(lower) >= 0;
  }

  public String canonical(String lower)
  {
    return contains(lower) ? lower : null;
  }

  public int frequency(String lower)
  {
    int i = index_of(lower);
    return (i < 0) ? 0 : freq_of_rank(_rank[i]);
  }

  public boolean is_offensive(String lower)
  {
    int i = index_of(lower);
    return i >= 0 && _offensive[i];
  }

  public String[] completions(String lower, int max)
  {
    if (lower.length() == 0 || max <= 0)
      return new String[0];
    int start = Arrays.binarySearch(_words, lower);
    if (start < 0)
      start = -start - 1;
    // Keep the [max] best-ranked words among those with the prefix.
    int[] best = new int[max];
    int count = 0;
    int scanned = 0;
    for (int i = start; i < _words.length && scanned < MAX_PREFIX_SCAN; i++, scanned++)
    {
      String w = _words[i];
      if (!w.startsWith(lower))
        break;
      if (_offensive[i] || w.length() == lower.length())
        continue;
      // Insert i into [best], ordered by rank ascending.
      int pos = count;
      while (pos > 0 && _rank[best[pos - 1]] > _rank[i])
        pos--;
      if (pos >= max)
        continue;
      int last = Math.min(count, max - 1);
      for (int k = last; k > pos; k--)
        best[k] = best[k - 1];
      best[pos] = i;
      if (count < max)
        count++;
    }
    String[] out = new String[count];
    for (int k = 0; k < count; k++)
      out[k] = _words[best[k]];
    return out;
  }

  /** Words roughly two edits away. One-edit candidates are found by the
      engine by probing [contains], which is faster than scanning. */
  public String[] near(String lower, int dist, int max)
  {
    if (dist < 2 || lower.length() < 4 || max <= 0)
      return new String[0];
    List<int[]> found = new ArrayList<int[]>();
    int len = lower.length();
    char first = lower.charAt(0);
    char last = lower.charAt(len - 1);
    for (int i = 0; i < _words.length; i++)
    {
      String w = _words[i];
      if (_offensive[i] || Math.abs(w.length() - len) > 2)
        continue;
      if (w.charAt(0) != first && w.charAt(w.length() - 1) != last)
        continue;
      double d = WordUtil.distance(lower, w);
      if (d > 1.0 + 1e-6 && d <= 2.0 + 1e-6)
        found.add(new int[] { i, _rank[i] });
    }
    java.util.Collections.sort(found, new Comparator<int[]>()
        {
          public int compare(int[] a, int[] b) { return a[1] - b[1]; }
        });
    int n = Math.min(max, found.size());
    String[] out = new String[n];
    for (int k = 0; k < n; k++)
      out[k] = _words[found.get(k)[0]];
    return out;
  }

  public String[] next_words(String prev, int max)
  {
    String[] n = _next.get(prev);
    if (n == null)
      return new String[0];
    return (n.length <= max) ? n : Arrays.copyOf(n, max);
  }
}
