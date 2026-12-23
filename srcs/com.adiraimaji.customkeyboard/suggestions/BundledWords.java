package com.adiraimaji.customkeyboard.suggestions;

import android.content.Context;
import android.content.res.AssetManager;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;

/** Loads the word list bundled in the APK (assets/wordlists) on a
    background thread. Until loading is done [english] returns [null] and the
    keyboard simply has no bundled suggestions, so typing is never delayed. */
public final class BundledWords
{
  private static volatile BundledWordList _english = null;
  private static boolean _loading = false;

  private BundledWords() {}

  /** Start loading, once. Safe to call from every service start. */
  public static synchronized void load_async(Context ctx)
  {
    if (_english != null || _loading)
      return;
    _loading = true;
    final Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
    Thread t = new Thread(new Runnable()
        {
          public void run()
          {
            try
            {
              AssetManager am = app.getAssets();
              BufferedReader words = reader(am.open("wordlists/en.txt"));
              BufferedReader bigrams = null;
              try { bigrams = reader(am.open("wordlists/en_bigrams.txt")); }
              catch (IOException e) { /* the seed pairs are optional */ }
              try
              {
                _english = BundledWordList.parse(words, bigrams);
              }
              finally
              {
                words.close();
                if (bigrams != null) bigrams.close();
              }
            }
            catch (IOException e)
            {
              // Leave the list unavailable: the keyboard still works.
            }
            finally
            {
              synchronized (BundledWords.class) { _loading = false; }
            }
          }
        }, "bundled-words");
    t.setDaemon(true);
    t.start();
  }

  private static BufferedReader reader(InputStream in) throws IOException
  {
    return new BufferedReader(new InputStreamReader(in, "UTF-8"), 1 << 16);
  }

  /** The bundled English list, or [null] while it is still loading. */
  public static BundledWordList english()
  {
    return _english;
  }
}
