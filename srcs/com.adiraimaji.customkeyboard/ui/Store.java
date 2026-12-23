package com.adiraimaji.customkeyboard.ui;

import android.content.Context;
import android.content.SharedPreferences;
import com.adiraimaji.customkeyboard.DirectBootAwarePreferences;

/** The settings screens edit the regular preference file (the one the
    classic preference screen also uses) and mirror it to the device
    protected copy the keyboard reads, so that changes apply immediately. */
public final class Store
{
  private Store() {}

  /** Same file as [PreferenceManager.getDefaultSharedPreferences]. */
  public static SharedPreferences prefs(Context c)
  {
    return c.getSharedPreferences(c.getPackageName() + "_preferences",
        Context.MODE_PRIVATE);
  }

  /** Push the preferences to the copy read by the keyboard service. */
  public static void sync(Context c, SharedPreferences p)
  {
    DirectBootAwarePreferences.copy_preferences_to_protected_storage(c, p);
  }

  /** Read a number stored either as a float or as an int. */
  public static float get_number(SharedPreferences p, String key, float def)
  {
    try
    {
      return p.getFloat(key, def);
    }
    catch (ClassCastException e)
    {
      try { return p.getInt(key, (int)def); }
      catch (ClassCastException e2) { return def; }
    }
  }
}
