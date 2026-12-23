package com.adiraimaji.customkeyboard.suggestions;

/** The word being typed, as "composing text": the underlined word that the
    editor knows is still being edited by the keyboard.

    The controller only decides *what* to tell the editor, through the small
    [Editor] interface, so the behaviour can be tested without Android. The
    Android implementation of [Editor] forwards to [InputConnection].

    Life cycle of a word: letters are appended with [type_char] and each call
    re-sends the whole word as composing text; backspace removes the last
    letter; anything else ends the word with [finish], which turns the
    composing text into normal text.

    It is always safe to call [finish] or [reset]: the text itself is never
    changed by them. */
public final class ComposingController
{
  /** What the controller needs from the editor. */
  public interface Editor
  {
    /** setComposingText(text, 1). An empty text removes the composing text. */
    void set_composing(CharSequence text);
    /** finishComposingText(): keep the text, drop the underline. */
    void finish_composing();
    /** deleteSurroundingText(n, 0). */
    void delete_before(int n);
  }

  private final StringBuilder _buf = new StringBuilder();
  private boolean _active = false;

  public boolean is_active()
  {
    return _active;
  }

  /** The composing word. Empty when not active. */
  public String text()
  {
    return _active ? _buf.toString() : "";
  }

  /** Append [c] to the word. [existing] is the word already in the editor
      just before the cursor, which is adopted when no word is being
      composed (for example after the cursor was moved to the end of a word).
      Returns whether the character was taken. */
  public boolean type_char(Editor e, char c, String existing)
  {
    if (!WordUtil.is_word_char(c))
      return false;
    if (!_active)
    {
      if (existing == null)
        existing = "";
      if (existing.length() == 0 && !Gatekeeper.can_start_word(c))
        return false;
      _buf.setLength(0);
      if (existing.length() > 0)
      {
        // Re-open the word: remove it and send it again as composing text.
        e.delete_before(existing.length());
        _buf.append(existing);
      }
      _active = true;
    }
    _buf.append(c);
    e.set_composing(_buf);
    return true;
  }

  /** Backspace inside the composing word. Returns false when there is no
      composing word, so the caller deletes normally. */
  public boolean backspace(Editor e)
  {
    if (!_active || _buf.length() == 0)
      return false;
    int cut = _buf.length() - 1;
    if (cut > 0 && Character.isLowSurrogate(_buf.charAt(cut))
        && Character.isHighSurrogate(_buf.charAt(cut - 1)))
      cut--;
    _buf.setLength(cut);
    if (_buf.length() == 0)
    {
      e.set_composing("");
      _active = false;
    }
    else
      e.set_composing(_buf);
    return true;
  }

  /** End the word, keeping its text. */
  public void finish(Editor e)
  {
    if (_active)
      e.finish_composing();
    reset();
  }

  /** Forget the word without talking to the editor, for example because the
      input connection changed. */
  public void reset()
  {
    _active = false;
    _buf.setLength(0);
  }

  /** The editor reported its selection and composing span. The word is
      dropped when the cursor left it or the editor discarded it. */
  public void selection_changed(Editor e, int sel_start, int sel_end,
      int composing_start, int composing_end)
  {
    if (!_active)
      return;
    boolean cursor_at_end = sel_start == sel_end && sel_start == composing_end;
    if (composing_start < 0 || !cursor_at_end)
      finish(e);
  }
}
