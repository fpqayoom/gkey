package com.adiraimaji.customkeyboard.suggestions;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build.VERSION;
import android.os.UserManager;
import java.io.File;
import java.io.IOException;

/** Process-wide access to what the user taught the keyboard: the learned
    words (a private file) and the text shortcuts (a preference). Shared by
    the input method service and the settings screens, which run in the same
    process.

    The learned words live in credential-protected storage, so they are not
    readable before the first unlock. Until the storage is available nothing
    is learned and nothing is written, which also guarantees that an empty
    in-memory dictionary can never overwrite the real file. */
public final class PersonalData
{
  public static final String SNIPPETS_PREF = "snippets_data";
  static final String FILE_NAME = "user_dictionary.txt";
  static final int FLUSH_EVERY = 25;

  private static Context _app = null;
  private static final UserDictionary _dict = new UserDictionary();
  private static boolean _loaded = false;
  private static File _file = null;

  /** Times a word must be seen before it is trusted, per learning level. */
  static final int[] THRESHOLDS = { 5, 3, 2 };
  private static int _threshold = THRESHOLDS[1];

  private static String _snippets_raw = null;
  private static SnippetStore _snippets = new SnippetStore();

  private PersonalData() {}

  public static synchronized void init(Context ctx)
  {
    if (_app == null)
    {
      Context a = ctx.getApplicationContext();
      _app = (a != null) ? a : ctx;
    }
    ensure_loaded();
  }

  static boolean storage_available()
  {
    if (VERSION.SDK_INT < 24)
      return true;
    UserManager um = (UserManager)_app.getSystemService(Context.USER_SERVICE);
    return um != null && um.isUserUnlocked();
  }

  /** 0 = low, 1 = medium, 2 = high: how soon a typed word is trusted. */
  public static synchronized void set_learning_level(int level)
  {
    _threshold = THRESHOLDS[Math.max(0, Math.min(2, level))];
    _dict.set_threshold(_threshold);
  }

  /** Try to load the dictionary. Safe to call repeatedly. */
  public static synchronized boolean ensure_loaded()
  {
    if (_loaded)
      return true;
    if (_app == null || !storage_available())
      return false;
    _file = new File(_app.getFilesDir(), FILE_NAME);
    _loaded = _dict.load(_file);
    return _loaded;
  }

  public static synchronized boolean is_ready()
  {
    return _loaded;
  }

  /** The user dictionary, or [null] while the storage is not available. */
  public static synchronized UserDictionary dictionary()
  {
    return ensure_loaded() ? _dict : null;
  }

  /** Write pending changes to disk. */
  public static synchronized void flush()
  {
    if (!_loaded || _file == null || !_dict.is_dirty())
      return;
    try
    {
      _dict.save(_file);
    }
    catch (IOException e)
    {
      // Keep the data in memory; the next flush retries.
    }
  }

  public static synchronized void flush_if_needed()
  {
    if (_loaded && _dict.pending_changes() >= FLUSH_EVERY)
      flush();
  }

  // --- Snippets ----------------------------------------------------------

  public static synchronized SnippetStore snippets(SharedPreferences prefs)
  {
    String raw = prefs.getString(SNIPPETS_PREF, "");
    if (_snippets_raw == null || !_snippets_raw.equals(raw))
    {
      _snippets = SnippetStore.parse(raw);
      _snippets_raw = raw;
    }
    return _snippets;
  }

  public static synchronized void save_snippets(SharedPreferences prefs,
      SnippetStore s)
  {
    String raw = s.serialize();
    _snippets_raw = raw;
    _snippets = SnippetStore.parse(raw);
    prefs.edit().putString(SNIPPETS_PREF, raw).apply();
  }
}
