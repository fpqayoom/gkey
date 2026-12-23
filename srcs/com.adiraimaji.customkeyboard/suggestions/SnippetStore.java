package com.adiraimaji.customkeyboard.suggestions;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Text shortcuts: typing a shortcut followed by a space (or punctuation)
    replaces it by its expansion, like the personal dictionary shortcuts of
    other keyboards. Stored as one string so it can live in the preferences.

    Format: one entry per line, "shortcut TAB expansion", where backslash,
    tab, newline and carriage return are escaped in both fields. */
public final class SnippetStore
{
  public static final int MAX_SHORTCUT = 32;
  public static final int MAX_EXPANSION = 4000;
  public static final int MAX_ENTRIES = 500;

  private final LinkedHashMap<String, String> _map =
    new LinkedHashMap<String, String>();

  public SnippetStore() {}

  public static SnippetStore parse(String data)
  {
    SnippetStore s = new SnippetStore();
    if (data == null || data.length() == 0)
      return s;
    for (String line : data.split("\n"))
    {
      int tab = line.indexOf('\t');
      if (tab <= 0)
        continue;
      String sc = unescape(line.substring(0, tab));
      String ex = unescape(line.substring(tab + 1));
      s.put(sc, ex);
    }
    return s;
  }

  public String serialize()
  {
    StringBuilder b = new StringBuilder();
    for (Map.Entry<String, String> e : _map.entrySet())
    {
      b.append(escape(e.getKey())).append('\t')
        .append(escape(e.getValue())).append('\n');
    }
    return b.toString();
  }

  public static boolean valid_shortcut(String s)
  {
    if (s == null || s.length() == 0 || s.length() > MAX_SHORTCUT)
      return false;
    for (int i = 0; i < s.length();)
    {
      int c = s.codePointAt(i);
      i += Character.charCount(c);
      if (!WordUtil.is_word_char(c))
        return false;
    }
    return true;
  }

  /** Add or replace an entry. Returns false when the entry is invalid. */
  public boolean put(String shortcut, String expansion)
  {
    if (!valid_shortcut(shortcut) || expansion == null
        || expansion.length() == 0 || expansion.length() > MAX_EXPANSION)
      return false;
    String k = shortcut.toLowerCase(Locale.ROOT);
    if (!_map.containsKey(k) && _map.size() >= MAX_ENTRIES)
      return false;
    _map.put(k, expansion);
    return true;
  }

  public void remove(String shortcut)
  {
    if (shortcut != null)
      _map.remove(shortcut.toLowerCase(Locale.ROOT));
  }

  /** The expansion for the typed word, or [null]. */
  public String find(String word)
  {
    if (word == null || word.length() == 0 || _map.isEmpty())
      return null;
    return _map.get(word.toLowerCase(Locale.ROOT));
  }

  public int size()
  {
    return _map.size();
  }

  /** Live view, in insertion order. Do not modify. */
  public Map<String, String> entries()
  {
    return _map;
  }

  static String escape(String s)
  {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++)
    {
      char c = s.charAt(i);
      switch (c)
      {
        case '\\': b.append("\\\\"); break;
        case '\t': b.append("\\t"); break;
        case '\n': b.append("\\n"); break;
        case '\r': b.append("\\r"); break;
        default: b.append(c);
      }
    }
    return b.toString();
  }

  static String unescape(String s)
  {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++)
    {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length())
      {
        char n = s.charAt(++i);
        switch (n)
        {
          case 't': b.append('\t'); break;
          case 'n': b.append('\n'); break;
          case 'r': b.append('\r'); break;
          default: b.append(n);
        }
      }
      else
        b.append(c);
    }
    return b.toString();
  }
}
