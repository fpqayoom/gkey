package com.adiraimaji.customkeyboard.suggestions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Several word lists seen as one: for example an installed dictionary and
    the list bundled in the APK. A word is known if any source knows it. */
public final class CompositeSource implements SuggestionEngine.WordSource
{
  private final SuggestionEngine.WordSource[] _sources;

  public CompositeSource(SuggestionEngine.WordSource... sources)
  {
    List<SuggestionEngine.WordSource> l = new ArrayList<SuggestionEngine.WordSource>();
    for (SuggestionEngine.WordSource s : sources)
      if (s != null)
        l.add(s);
    _sources = l.toArray(new SuggestionEngine.WordSource[l.size()]);
  }

  /** The single source, the composite or [null] depending on how many are
      not null. */
  public static SuggestionEngine.WordSource of(SuggestionEngine.WordSource... sources)
  {
    int n = 0;
    SuggestionEngine.WordSource one = null;
    for (SuggestionEngine.WordSource s : sources)
      if (s != null) { n++; one = s; }
    if (n == 0) return null;
    if (n == 1) return one;
    return new CompositeSource(sources);
  }

  public boolean contains(String lower)
  {
    for (SuggestionEngine.WordSource s : _sources)
      if (s.contains(lower))
        return true;
    return false;
  }

  public String canonical(String lower)
  {
    for (SuggestionEngine.WordSource s : _sources)
    {
      String c = s.canonical(lower);
      if (c != null)
        return c;
    }
    return null;
  }

  public int frequency(String lower)
  {
    int f = 0;
    for (SuggestionEngine.WordSource s : _sources)
      f = Math.max(f, s.frequency(lower));
    return f;
  }

  public boolean is_offensive(String lower)
  {
    for (SuggestionEngine.WordSource s : _sources)
      if (s.is_offensive(lower))
        return true;
    return false;
  }

  public String[] completions(final String lower, int max)
  {
    Set<String> all = new LinkedHashSet<String>();
    for (SuggestionEngine.WordSource s : _sources)
      Collections.addAll(all, s.completions(lower, max));
    List<String> l = new ArrayList<String>(all);
    Collections.sort(l, new Comparator<String>()
        {
          public int compare(String a, String b)
          {
            int c = frequency(b.toLowerCase(java.util.Locale.ROOT))
              - frequency(a.toLowerCase(java.util.Locale.ROOT));
            return (c != 0) ? c : a.length() - b.length();
          }
        });
    return l.subList(0, Math.min(max, l.size())).toArray(new String[0]);
  }

  public String[] near(String lower, int dist, int max)
  {
    Set<String> all = new LinkedHashSet<String>();
    for (SuggestionEngine.WordSource s : _sources)
      Collections.addAll(all, s.near(lower, dist, max));
    List<String> l = new ArrayList<String>(all);
    return l.subList(0, Math.min(max, l.size())).toArray(new String[0]);
  }

  public String[] next_words(String prev, int max)
  {
    Set<String> all = new LinkedHashSet<String>();
    for (SuggestionEngine.WordSource s : _sources)
      Collections.addAll(all, s.next_words(prev, max));
    List<String> l = new ArrayList<String>(all);
    return l.subList(0, Math.min(max, l.size())).toArray(new String[0]);
  }
}
