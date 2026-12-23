package com.adiraimaji.customkeyboard.suggestions;

/** Decides when the keyboard may touch the text the user types: compose it
    (underlined word), replace it (autocorrect) or learn it.

    The rule of thumb is that anything that is not ordinary prose is left
    exactly as typed: passwords, URLs, e-mail addresses, numbers, editors that
    ask for no suggestions, and key presses combined with Ctrl, Alt or Meta.

    The constants are copies of [android.text.InputType] and
    [android.view.KeyEvent] values so this class stays free of Android
    dependencies and can be unit tested on a plain JVM. */
public final class Gatekeeper
{
  private Gatekeeper() {}

  static final int TYPE_MASK_CLASS = 0x0000000f;
  static final int TYPE_MASK_VARIATION = 0x00000ff0;
  static final int TYPE_MASK_FLAGS = 0x00fff000;
  static final int TYPE_CLASS_TEXT = 0x00000001;

  static final int TYPE_TEXT_FLAG_AUTO_CORRECT = 0x00008000;
  static final int TYPE_TEXT_FLAG_NO_SUGGESTIONS = 0x00080000;

  static final int VAR_URI = 0x00000010;
  static final int VAR_EMAIL_ADDRESS = 0x00000020;
  static final int VAR_PERSON_NAME = 0x00000060;
  static final int VAR_POSTAL_ADDRESS = 0x00000070;
  static final int VAR_PASSWORD = 0x00000080;
  static final int VAR_VISIBLE_PASSWORD = 0x00000090;
  static final int VAR_WEB_EDIT_TEXT = 0x000000a0;
  static final int VAR_FILTER = 0x000000b0;
  static final int VAR_WEB_EMAIL_ADDRESS = 0x000000d0;
  static final int VAR_WEB_PASSWORD = 0x000000e0;

  public static final int META_ALT_ON = 0x02;
  public static final int META_CTRL_ON = 0x1000;
  public static final int META_META_ON = 0x10000;

  /** The editor holds prose: the typed word may be underlined as composing
      text and suggestions may be shown. */
  public static boolean allows_composing(int input_type)
  {
    if ((input_type & TYPE_MASK_CLASS) != TYPE_CLASS_TEXT)
      return false; // Number, phone, date and TYPE_NULL (terminals).
    switch (input_type & TYPE_MASK_VARIATION)
    {
      case VAR_URI:
      case VAR_EMAIL_ADDRESS:
      case VAR_WEB_EMAIL_ADDRESS:
      case VAR_PASSWORD:
      case VAR_VISIBLE_PASSWORD:
      case VAR_WEB_PASSWORD:
        return false;
      default:
        break;
    }
    int flags = input_type & TYPE_MASK_FLAGS;
    // Some editors (Google Keep) set NO_SUGGESTIONS together with
    // AUTO_CORRECT: they do want help with the text.
    if ((flags & (TYPE_TEXT_FLAG_NO_SUGGESTIONS | TYPE_TEXT_FLAG_AUTO_CORRECT))
        == TYPE_TEXT_FLAG_NO_SUGGESTIONS)
      return false;
    return true;
  }

  /** Autocorrect may replace what was typed. Stricter than composing: names
      and addresses are full of words that are not in a dictionary. */
  public static boolean allows_autocorrect(int input_type)
  {
    if (!allows_composing(input_type))
      return false;
    switch (input_type & TYPE_MASK_VARIATION)
    {
      case VAR_PERSON_NAME:
      case VAR_POSTAL_ADDRESS:
      case VAR_FILTER:
        return false;
      default:
        return true;
    }
  }

  /** Key presses with these modifiers are shortcuts, not text. */
  public static boolean modifiers_allow_text(int meta_state)
  {
    return (meta_state & (META_CTRL_ON | META_ALT_ON | META_META_ON)) == 0;
  }

  /** A character that may begin a composed word. Digits and symbols may
      continue one ("wifi6") but never start one. */
  public static boolean can_start_word(int c)
  {
    return Character.isLetter(c);
  }
}
