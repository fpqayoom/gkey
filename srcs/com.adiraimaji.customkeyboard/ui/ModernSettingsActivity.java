package com.adiraimaji.customkeyboard.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.adiraimaji.customkeyboard.R;
import com.adiraimaji.customkeyboard.SettingsActivity;
import com.adiraimaji.customkeyboard.dict.DictionariesActivity;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The home of the settings: setup status, a place to try the keyboard and
    entry points to every other screen. */
public class ModernSettingsActivity extends ModernActivity
{
  static final int REQ_EXPORT = 41;
  static final int REQ_IMPORT = 42;
  static final String REPO_URL = "https://github.com/fpqayoom/fpqayoom";

  private boolean _built = false;

  @Override
  protected String screen_title()
  {
    return getString(R.string.app_name);
  }

  @Override
  protected boolean show_back()
  {
    return false;
  }

  @Override
  protected void onResume()
  {
    super.onResume();
    // The setup status may have changed while another screen was open.
    if (_built)
      rebuild();
    _built = true;
  }

  boolean is_enabled()
  {
    InputMethodManager imm = (InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
    if (imm == null)
      return false;
    for (InputMethodInfo i : imm.getEnabledInputMethodList())
      if (getPackageName().equals(i.getPackageName()))
        return true;
    return false;
  }

  boolean is_selected()
  {
    String cur = Settings.Secure.getString(getContentResolver(),
        Settings.Secure.DEFAULT_INPUT_METHOD);
    return cur != null && cur.startsWith(getPackageName() + "/");
  }

  @Override
  protected void build()
  {
    build_hero();

    LinearLayout look = card("Customize");
    add_row(look, nav_row(R.drawable.ic_m_palette, "Theme studio",
          "Themes, custom colors, key shape and size",
          () -> open(ThemeStudioActivity.class)));
    add_row(look, nav_row(R.drawable.ic_m_keyboard, "Typing & suggestions",
          "Autocorrect, next-word prediction, learning",
          () -> open(TypingSettingsActivity.class)));

    LinearLayout data = card("Your data");
    add_row(data, nav_row(R.drawable.ic_m_book, "Personal dictionary",
          "Words the keyboard learned from you",
          () -> open(PersonalDictionaryActivity.class)));
    add_row(data, nav_row(R.drawable.ic_m_bolt, "Text shortcuts",
          "Type a short word, get a full phrase",
          () -> open(SnippetsActivity.class)));
    add_row(data, nav_row(R.drawable.ic_m_backup, "Back up settings",
          "Save layouts, keymaps, themes and words to a file",
          () -> start_export()));
    add_row(data, nav_row(R.drawable.ic_m_backup, "Restore settings",
          "Load a backup file made earlier",
          () -> start_import()));

    LinearLayout more = card("More");
    add_row(more, nav_row(R.drawable.ic_m_tune, "Layouts, keymaps & advanced",
          "Alternate layouts, keymap builder, clipboard, Tasker",
          () -> open(SettingsActivity.class)));
    add_row(more, nav_row(R.drawable.ic_m_language, "Language dictionaries",
          "Download word lists for suggestions",
          () -> open(DictionariesActivity.class)));
    add_row(more, nav_row(R.drawable.ic_cat_behavior, "Source code",
          REPO_URL, () -> open_url(REPO_URL)));

    TextView version = Ui.text(this, version_text(), 12, pal.dim, false);
    version.setGravity(Gravity.CENTER);
    version.setPadding(0, Ui.dp(this, 24), 0, 0);
    content.addView(version);
  }

  void build_hero()
  {
    boolean enabled = is_enabled();
    boolean selected = enabled && is_selected();

    LinearLayout hero = new LinearLayout(this);
    hero.setOrientation(LinearLayout.VERTICAL);
    hero.setBackground(Ui.round(this, pal.soft, 28));
    hero.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22));

    String headline;
    String detail;
    if (!enabled)
    {
      headline = "Let\u2019s set up your keyboard";
      detail = "Step 1 of 2: turn fpqayoom on in the system settings.";
    }
    else if (!selected)
    {
      headline = "Almost there";
      detail = "Step 2 of 2: choose fpqayoom as your active keyboard.";
    }
    else
    {
      headline = "You\u2019re all set";
      detail = "Type below to try autocorrect, suggestions and your shortcuts.";
    }
    hero.addView(Ui.text(this, headline, 22, pal.on_soft, true));
    TextView d = Ui.text(this, detail, 14, pal.on_soft, false);
    d.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
    hero.addView(d);

    if (!enabled)
    {
      android.widget.Button b = Ui.button(this, pal, "Enable keyboard", true);
      b.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
      hero.addView(b, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
    else if (!selected)
    {
      android.widget.Button b = Ui.button(this, pal, "Switch keyboard", true);
      b.setOnClickListener(v -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
          .showInputMethodPicker());
      hero.addView(b, Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
    else
    {
      EditText t = new EditText(this);
      t.setHint("Try typing here\u2026");
      t.setTextColor(pal.text);
      t.setHintTextColor(pal.dim);
      t.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
          | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
      t.setMinLines(2);
      t.setGravity(Gravity.TOP | Gravity.START);
      t.setBackground(Ui.round(this, pal.card, 18));
      int pad = Ui.dp(this, 14);
      t.setPadding(pad, pad, pad, pad);
      hero.addView(t, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }
    content.addView(hero, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
  }

  String version_text()
  {
    try
    {
      PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
      return "Version " + pi.versionName;
    }
    catch (Exception e)
    {
      return "";
    }
  }

  void open(Class<?> cls)
  {
    startActivity(new Intent(this, cls));
  }

  void open_url(String url)
  {
    try
    {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }
    catch (ActivityNotFoundException e)
    {
      toast("No browser found");
    }
  }

  // --- Backup and restore -------------------------------------------------------

  void start_export()
  {
    String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    i.addCategory(Intent.CATEGORY_OPENABLE);
    i.setType("application/json");
    i.putExtra(Intent.EXTRA_TITLE, "fpqayoom-backup-" + stamp + ".json");
    try { startActivityForResult(i, REQ_EXPORT); }
    catch (ActivityNotFoundException e) { toast("No file manager found"); }
  }

  void start_import()
  {
    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    i.addCategory(Intent.CATEGORY_OPENABLE);
    i.setType("*/*");
    try { startActivityForResult(i, REQ_IMPORT); }
    catch (ActivityNotFoundException e) { toast("No file manager found"); }
  }

  @Override
  protected void onActivityResult(int req, int result, Intent data)
  {
    super.onActivityResult(req, result, data);
    if (result != RESULT_OK || data == null || data.getData() == null)
      return;
    Uri uri = data.getData();
    if (req == REQ_EXPORT)
      do_export(uri);
    else if (req == REQ_IMPORT)
      do_import(uri);
  }

  void do_export(Uri uri)
  {
    try
    {
      String json = BackupManager.create(this);
      OutputStream out = getContentResolver().openOutputStream(uri, "wt");
      if (out == null)
        throw new java.io.IOException("No stream");
      try { out.write(json.getBytes(Charset.forName("UTF-8"))); }
      finally { out.close(); }
      toast("Backup saved");
    }
    catch (Exception e)
    {
      toast("Backup failed: " + e.getMessage());
    }
  }

  void do_import(final Uri uri)
  {
    final String json;
    try
    {
      InputStream in = getContentResolver().openInputStream(uri);
      if (in == null)
        throw new java.io.IOException("No stream");
      ByteArrayOutputStream buf = new ByteArrayOutputStream();
      try
      {
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0)
        {
          buf.write(b, 0, n);
          if (buf.size() > 16 * 1024 * 1024)
            throw new java.io.IOException("File too large");
        }
      }
      finally { in.close(); }
      json = new String(buf.toByteArray(), Charset.forName("UTF-8"));
    }
    catch (Exception e)
    {
      toast("Cannot read the file: " + e.getMessage());
      return;
    }
    confirm("Restore settings?",
        "Your current settings will be replaced by the ones in this file. "
        + "Learned words are merged.",
        () -> {
          try
          {
            int n = BackupManager.restore(this, json);
            toast("Restored " + n + " settings");
            rebuild();
          }
          catch (IllegalArgumentException e)
          {
            toast(e.getMessage());
          }
          catch (Exception e)
          {
            toast("Restore failed: " + e.getMessage());
          }
        });
  }
}
