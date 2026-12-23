package com.adiraimaji.customkeyboard.suggestions;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/** Words (and word pairs) learned from what the user types.

    A word only becomes a trusted suggestion after it has been seen
    [KNOWN_THRESHOLD] times, so a typo typed once is never offered back and
    never protected from autocorrect. Words added by hand, or words kept
    after an autocorrect was undone, are trusted immediately.

    Pairs (previous word -> next word) power next-word prediction.

    The class is thread safe and has no Android dependency. */
public final class UserDictionary
{
  public static final int MAX_WORDS = 20000;
  public static final int MAX_PAIRS = 40000;
  public static final int KNOWN_THRESHOLD = 2;
  public static final int EXPLICIT_COUNT = 6;
  static final int MAX_WORD_LEN = 40;
  static final String HEADER = "AMKB-UD1";

  static final class Entry
  {
    int count;
    long last;
    /** Times the word was typed entirely in lower case. */
    int lower;
    /** Last non lower case spelling seen (e.g. "Adira", "NASA"). */
    String form;
  }

  static final class PairEntry
  {
    int count;
    long last;
  }

  public static final class Scored
  {
    public final String word;
    public final double score;
    Scored(String w, double s) { word = w; score = s; }
  }

  public static final class Near
  {
    public final String word;
    public final double dist;
    public final int count;
    Near(String w, double d, int c) { word = w; dist = d; count = c; }
  }

  public static final class Item
  {
    public final String word;
    public final int count;
    Item(String w, int c) { word = w; count = c; }
  }

  private final TreeMap<String, Entry> _words = new TreeMap<String, Entry>();
  private final HashMap<String, HashMap<String, PairEntry>> _next =
    new HashMap<String, HashMap<String, PairEntry>>();
  private int _pair_count = 0;
  private boolean _dirty = false;
  private int _changes = 0;
  /** Times a word must be seen before it is trusted. */
  private int _threshold = KNOWN_THRESHOLD;

  public UserDictionary() {}

  // --- Helpers ----------------------------------------------------------

  static String key(String w)
  {
    return w.toLowerCase(Locale.ROOT);
  }

  /** Whether [w] is acceptable as a learnable word. */
  public static boolean valid(String w)
  {
    if (w == null)
      return false;
    int len = WordUtil.length(w);
    if (len < 2 || len > MAX_WORD_LEN)
      return false;
    if (!WordUtil.has_letter(w))
      return false;
    for (int i = 0; i < w.length();)
    {
      int c = w.codePointAt(i);
      i += Character.charCount(c);
      if (!WordUtil.is_word_char(c))
        return false;
    }
    // Strip pure number-like tokens such as "2024" or "3rd".
    return true;
  }

  static String display(String key, Entry e)
  {
    if (e.lower > 0)
      return key;
    return (e.form != null) ? e.form : key;
  }

  static double score_of(Entry e)
  {
    // Words added by hand rank clearly above words merely seen often.
    return Math.log(1 + e.count) * 20.0 + (e.count >= EXPLICIT_COUNT ? 60 : 0);
  }

  /** How many times a word must be typed before it is suggested or
      protected from autocorrect. Lower is more eager to learn. */
  public synchronized void set_threshold(int times)
  {
    _threshold = Math.max(1, Math.min(times, EXPLICIT_COUNT));
  }

  public synchronized int threshold()
  {
    return _threshold;
  }

  void mark_changed()
  {
    _dirty = true;
    _changes++;
  }

  // --- Learning ---------------------------------------------------------

  public synchronized void learn(String word, long now)
  {
    if (!valid(word))
      return;
    String k = key(word);
    Entry e = _words.get(k);
    if (e == null)
    {
      e = new Entry();
      _words.put(k, e);
    }
    e.count++;
    e.last = now;
    if (word.equals(k))
      e.lower++;
    else
      e.form = word;
    mark_changed();
    if (_words.size() > MAX_WORDS)
      prune_words();
  }

  /** Trust [word] right away. */
  public synchronized void add_explicit(String word, long now)
  {
    if (!valid(word))
      return;
    learn(word, now);
    Entry e = _words.get(key(word));
    if (e != null && e.count < EXPLICIT_COUNT)
    {
      e.count = EXPLICIT_COUNT;
      mark_changed();
    }
  }

  public synchronized void learn_pair(String prev, String next, long now)
  {
    if (!valid(prev) || !valid(next))
      return;
    String pk = key(prev), nk = key(next);
    HashMap<String, PairEntry> m = _next.get(pk);
    if (m == null)
    {
      m = new HashMap<String, PairEntry>();
      _next.put(pk, m);
    }
    PairEntry p = m.get(nk);
    if (p == null)
    {
      p = new PairEntry();
      m.put(nk, p);
      _pair_count++;
    }
    p.count++;
    p.last = now;
    mark_changed();
    if (_pair_count > MAX_PAIRS)
      prune_pairs();
  }

  public synchronized void remove(String word)
  {
    if (word == null)
      return;
    String k = key(word);
    boolean changed = _words.remove(k) != null;
    HashMap<String, PairEntry> as_prev = _next.remove(k);
    if (as_prev != null)
    {
      _pair_count -= as_prev.size();
      changed = true;
    }
    for (HashMap<String, PairEntry> m : _next.values())
    {
      if (m.remove(k) != null)
      {
        _pair_count--;
        changed = true;
      }
    }
    if (changed)
      mark_changed();
  }

  public synchronized void clear()
  {
    _words.clear();
    _next.clear();
    _pair_count = 0;
    mark_changed();
  }

  // --- Queries ----------------------------------------------------------

  public synchronized int size()
  {
    return _words.size();
  }

  public synchronized int count(String word)
  {
    Entry e = _words.get(key(word));
    return (e == null) ? 0 : e.count;
  }

  /** The word was typed often enough (or added by hand) to be trusted. */
  public synchronized boolean is_known(String word)
  {
    Entry e = _words.get(key(word));
    return e != null && e.count >= _threshold;
  }

  /** Trusted words that start with [prefix] and are strictly longer. */
  public synchronized List<Scored> complete(String prefix, int max)
  {
    List<Scored> out = new ArrayList<Scored>();
    String p = key(prefix);
    if (p.length() == 0)
      return out;
    NavigableMap<String, Entry> sub =
      _words.subMap(p, true, p + '\uffff', true);
    for (Map.Entry<String, Entry> me : sub.entrySet())
    {
      Entry e = me.getValue();
      if (e.count < _threshold || me.getKey().length() == p.length())
        continue;
      out.add(new Scored(display(me.getKey(), e), score_of(e)));
    }
    Collections.sort(out, BY_SCORE);
    return (out.size() > max) ? new ArrayList<Scored>(out.subList(0, max)) : out;
  }

  /** Trusted words that are close to [typed] (lower case) according to
      [WordUtil.distance]. */
  public synchronized List<Near> near(String typed, double max_dist, int max)
  {
    List<Near> out = new ArrayList<Near>();
    int tlen = typed.length();
    if (tlen < 2)
      return out;
    char first = typed.charAt(0);
    char last = typed.charAt(tlen - 1);
    for (Map.Entry<String, Entry> me : _words.entrySet())
    {
      String k = me.getKey();
      Entry e = me.getValue();
      if (e.count < _threshold)
        continue;
      if (Math.abs(k.length() - tlen) > 2)
        continue;
      // Cheap pre-filter: typos rarely change both ends of the word.
      if (k.charAt(0) != first && k.charAt(k.length() - 1) != last)
        continue;
      double d = WordUtil.distance(typed, k);
      if (d <= max_dist && d > 0)
        out.add(new Near(display(k, e), d, e.count));
    }
    Collections.sort(out, new Comparator<Near>()
        {
          public int compare(Near a, Near b)
          {
            int c = Double.compare(a.dist, b.dist);
            return (c != 0) ? c : b.count - a.count;
          }
        });
    return (out.size() > max) ? new ArrayList<Near>(out.subList(0, max)) : out;
  }

  /** Words most likely to follow [prev]. */
  public synchronized List<String> predict_next(String prev, int max)
  {
    List<String> out = new ArrayList<String>();
    if (prev == null)
      return out;
    HashMap<String, PairEntry> m = _next.get(key(prev));
    if (m == null || m.isEmpty())
      return out;
    List<Map.Entry<String, PairEntry>> l =
      new ArrayList<Map.Entry<String, PairEntry>>(m.entrySet());
    Collections.sort(l, new Comparator<Map.Entry<String, PairEntry>>()
        {
          public int compare(Map.Entry<String, PairEntry> a,
              Map.Entry<String, PairEntry> b)
          {
            int c = b.getValue().count - a.getValue().count;
            if (c != 0) return c;
            return Long.compare(b.getValue().last, a.getValue().last);
          }
        });
    for (Map.Entry<String, PairEntry> me : l)
    {
      Entry w = _words.get(me.getKey());
      out.add((w == null) ? me.getKey() : display(me.getKey(), w));
      if (out.size() >= max)
        break;
    }
    return out;
  }

  /** All trusted words, most used first. Used by the management screen. */
  public synchronized List<Item> items()
  {
    List<Item> out = new ArrayList<Item>();
    for (Map.Entry<String, Entry> me : _words.entrySet())
      out.add(new Item(display(me.getKey(), me.getValue()),
            me.getValue().count));
    Collections.sort(out, new Comparator<Item>()
        {
          public int compare(Item a, Item b)
          {
            int c = b.count - a.count;
            return (c != 0) ? c : a.word.compareToIgnoreCase(b.word);
          }
        });
    return out;
  }

  static final Comparator<Scored> BY_SCORE = new Comparator<Scored>()
  {
    public int compare(Scored a, Scored b)
    {
      return Double.compare(b.score, a.score);
    }
  };

  // --- Pruning ----------------------------------------------------------

  void prune_words()
  {
    // Drop the least used and oldest untrusted words first.
    List<Map.Entry<String, Entry>> l =
      new ArrayList<Map.Entry<String, Entry>>(_words.entrySet());
    Collections.sort(l, new Comparator<Map.Entry<String, Entry>>()
        {
          public int compare(Map.Entry<String, Entry> a,
              Map.Entry<String, Entry> b)
          {
            int c = a.getValue().count - b.getValue().count;
            if (c != 0) return c;
            return Long.compare(a.getValue().last, b.getValue().last);
          }
        });
    int to_remove = Math.max(1, _words.size() / 10);
    for (int i = 0; i < to_remove && i < l.size(); i++)
      _words.remove(l.get(i).getKey());
  }

  void prune_pairs()
  {
    List<Object[]> l = new ArrayList<Object[]>();
    for (Map.Entry<String, HashMap<String, PairEntry>> o : _next.entrySet())
      for (Map.Entry<String, PairEntry> i : o.getValue().entrySet())
        l.add(new Object[] { o.getKey(), i.getKey(), i.getValue() });
    Collections.sort(l, new Comparator<Object[]>()
        {
          public int compare(Object[] a, Object[] b)
          {
            PairEntry pa = (PairEntry)a[2], pb = (PairEntry)b[2];
            int c = pa.count - pb.count;
            if (c != 0) return c;
            return Long.compare(pa.last, pb.last);
          }
        });
    int to_remove = Math.max(1, l.size() / 5);
    for (int i = 0; i < to_remove && i < l.size(); i++)
    {
      Object[] o = l.get(i);
      HashMap<String, PairEntry> m = _next.get((String)o[0]);
      if (m != null && m.remove((String)o[1]) != null)
      {
        _pair_count--;
        if (m.isEmpty())
          _next.remove((String)o[0]);
      }
    }
  }

  // --- Persistence ------------------------------------------------------

  /** Whether something changed since the last [save] or [load]. */
  public synchronized boolean is_dirty()
  {
    return _dirty;
  }

  /** Number of modifications since the last save. */
  public synchronized int pending_changes()
  {
    return _changes;
  }

  public synchronized void save(File f) throws IOException
  {
    File tmp = new File(f.getPath() + ".tmp");
    Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
    try
    {
      write_to(w);
    }
    finally
    {
      w.close();
    }
    if (!tmp.renameTo(f))
    {
      f.delete();
      if (!tmp.renameTo(f))
        throw new IOException("Cannot replace " + f);
    }
    _dirty = false;
    _changes = 0;
  }

  /** Replace the content with the file's. Returns false if unreadable. */
  public synchronized boolean load(File f)
  {
    if (!f.exists())
    {
      _dirty = false;
      return true;
    }
    try
    {
      BufferedReader r = new BufferedReader(
          new InputStreamReader(new FileInputStream(f), "UTF-8"));
      try
      {
        _words.clear();
        _next.clear();
        _pair_count = 0;
        read_from(r, false);
      }
      finally
      {
        r.close();
      }
      _dirty = false;
      _changes = 0;
      return true;
    }
    catch (IOException e)
    {
      return false;
    }
  }

  public synchronized String export_text()
  {
    StringWriter w = new StringWriter();
    try { write_to(w); } catch (IOException e) { /* StringWriter */ }
    return w.toString();
  }

  /** Merge the exported text into this dictionary, keeping the larger of
      the two counts for words in both. Returns the number of words read, or
      -1 when [text] is not a user dictionary export. */
  public synchronized int import_text(String text)
  {
    try
    {
      BufferedReader r = new BufferedReader(new StringReader(text));
      return read_from(r, true);
    }
    catch (IOException e)
    {
      return -1;
    }
  }

  void write_to(Writer w) throws IOException
  {
    w.write(HEADER);
    w.write('\n');
    for (Map.Entry<String, Entry> me : _words.entrySet())
    {
      Entry e = me.getValue();
      w.write("W\t" + me.getKey() + "\t" + e.count + "\t" + e.last + "\t"
          + e.lower + "\t" + (e.form == null ? "" : e.form) + "\n");
    }
    for (Map.Entry<String, HashMap<String, PairEntry>> o : _next.entrySet())
      for (Map.Entry<String, PairEntry> i : o.getValue().entrySet())
        w.write("B\t" + o.getKey() + "\t" + i.getKey() + "\t"
            + i.getValue().count + "\t" + i.getValue().last + "\n");
  }

  int read_from(BufferedReader r, boolean merge) throws IOException
  {
    String line = r.readLine();
    if (line == null || !line.trim().equals(HEADER))
      return -1;
    int words = 0;
    while ((line = r.readLine()) != null)
    {
      String[] p = line.split("\t", -1);
      try
      {
        if (p.length >= 6 && p[0].equals("W") && valid(p[1]))
        {
          Entry e = _words.get(p[1]);
          int count = Integer.parseInt(p[2]);
          if (e == null)
          {
            e = new Entry();
            _words.put(p[1], e);
            e.count = count;
            e.last = Long.parseLong(p[3]);
            e.lower = Integer.parseInt(p[4]);
            e.form = p[5].length() == 0 ? null : p[5];
          }
          else if (merge)
          {
            e.count = Math.max(e.count, count);
            e.last = Math.max(e.last, Long.parseLong(p[3]));
            e.lower = Math.max(e.lower, Integer.parseInt(p[4]));
            if (e.form == null && p[5].length() > 0) e.form = p[5];
          }
          words++;
        }
        else if (p.length >= 5 && p[0].equals("B") && valid(p[1]) && valid(p[2]))
        {
          HashMap<String, PairEntry> m = _next.get(p[1]);
          if (m == null)
          {
            m = new HashMap<String, PairEntry>();
            _next.put(p[1], m);
          }
          PairEntry pe = m.get(p[2]);
          int count = Integer.parseInt(p[3]);
          if (pe == null)
          {
            pe = new PairEntry();
            m.put(p[2], pe);
            _pair_count++;
            pe.count = count;
            pe.last = Long.parseLong(p[4]);
          }
          else if (merge)
          {
            pe.count = Math.max(pe.count, count);
            pe.last = Math.max(pe.last, Long.parseLong(p[4]));
          }
        }
      }
      catch (NumberFormatException e)
      {
        // Skip corrupted lines.
      }
    }
    if (merge && words > 0)
      mark_changed();
    while (_words.size() > MAX_WORDS)
      prune_words();
    return words;
  }
}
