package com.adiraimaji.customkeyboard.ui;

import android.content.Context;
import android.content.SharedPreferences;
import com.adiraimaji.customkeyboard.DirectBootAwarePreferences;
import com.adiraimaji.customkeyboard.suggestions.PersonalData;
import com.adiraimaji.customkeyboard.suggestions.UserDictionary;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Export and import of everything the user configured: all settings
    (layouts, keymaps, themes, shortcuts, Tasker automations...) and the
    learned words, as one JSON document. */
public final class BackupManager
{
  public static final String FORMAT = "fpqayoom-backup";
  /** Name used by the first builds; still accepted when restoring. */
  static final String LEGACY_FORMAT = "amck-backup";
  public static final int VERSION = 1;
  /** Keys that describe this device or this install rather than the user's
      choices. */
  static final String[] SKIPPED = { "need_migration" };

  private BackupManager() {}

  static boolean skipped(String key)
  {
    for (String s : SKIPPED)
      if (s.equals(key))
        return true;
    return false;
  }

  public static String create(Context ctx) throws JSONException
  {
    SharedPreferences prefs = Store.prefs(ctx);
    JSONObject root = new JSONObject();
    root.put("format", FORMAT);
    root.put("version", VERSION);
    root.put("created", System.currentTimeMillis());
    JSONObject p = new JSONObject();
    for (Map.Entry<String, ?> e : prefs.getAll().entrySet())
    {
      String k = e.getKey();
      Object v = e.getValue();
      if (skipped(k) || v == null)
        continue;
      JSONObject o = new JSONObject();
      if (v instanceof Boolean) { o.put("t", "b"); o.put("v", v); }
      else if (v instanceof Integer) { o.put("t", "i"); o.put("v", v); }
      else if (v instanceof Long) { o.put("t", "l"); o.put("v", v.toString()); }
      else if (v instanceof Float) { o.put("t", "f"); o.put("v", v.toString()); }
      else if (v instanceof String) { o.put("t", "s"); o.put("v", v); }
      else if (v instanceof Set)
      {
        JSONArray a = new JSONArray();
        for (Object s : (Set<?>)v)
          a.put(String.valueOf(s));
        o.put("t", "ss");
        o.put("v", a);
      }
      else
        continue;
      p.put(k, o);
    }
    root.put("prefs", p);
    UserDictionary ud = PersonalData.dictionary();
    root.put("user_dictionary", (ud == null) ? "" : ud.export_text());
    return root.toString(1);
  }

  /** Replace the settings by those of the backup and merge its learned
      words. Returns the number of settings restored. Throws
      [IllegalArgumentException] if [json] is not a backup of this app,
      before anything is modified. */
  public static int restore(Context ctx, String json) throws JSONException
  {
    JSONObject root = new JSONObject(json);
    String fmt = root.optString("format");
    if (!FORMAT.equals(fmt) && !LEGACY_FORMAT.equals(fmt))
      throw new IllegalArgumentException("Not a backup file");
    if (root.optInt("version", 0) > VERSION)
      throw new IllegalArgumentException("Backup made by a newer version");
    JSONObject p = root.getJSONObject("prefs");

    SharedPreferences prefs = Store.prefs(ctx);
    boolean need_migration = prefs.getBoolean("need_migration", true);
    SharedPreferences.Editor e = prefs.edit();
    e.clear();
    int count = 0;
    Iterator<String> it = p.keys();
    while (it.hasNext())
    {
      String k = it.next();
      if (skipped(k))
        continue;
      JSONObject o = p.getJSONObject(k);
      String t = o.getString("t");
      if (t.equals("b")) e.putBoolean(k, o.getBoolean("v"));
      else if (t.equals("i")) e.putInt(k, o.getInt("v"));
      else if (t.equals("l")) e.putLong(k, Long.parseLong(o.getString("v")));
      else if (t.equals("f")) e.putFloat(k, Float.parseFloat(o.getString("v")));
      else if (t.equals("s")) e.putString(k, o.getString("v"));
      else if (t.equals("ss"))
      {
        JSONArray a = o.getJSONArray("v");
        Set<String> s = new HashSet<String>();
        for (int i = 0; i < a.length(); i++)
          s.add(a.getString(i));
        e.putStringSet(k, s);
      }
      else
        continue;
      count++;
    }
    e.putBoolean("need_migration", need_migration);
    e.commit();

    // The keyboard reads the device protected copy: replace it too so that
    // settings absent from the backup do not survive.
    SharedPreferences protected_prefs =
      DirectBootAwarePreferences.get_shared_preferences(ctx);
    if (protected_prefs != prefs)
      protected_prefs.edit().clear().commit();
    Store.sync(ctx, prefs);

    String words = root.optString("user_dictionary", "");
    if (words.length() > 0)
    {
      UserDictionary ud = PersonalData.dictionary();
      if (ud != null)
      {
        ud.import_text(words);
        PersonalData.flush();
      }
    }
    return count;
  }
}
