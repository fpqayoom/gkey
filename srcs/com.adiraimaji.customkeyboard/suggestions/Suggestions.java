package com.adiraimaji.customkeyboard.suggestions;

import adiraimaji.cdict.Cdict;
import android.os.Handler;
import android.os.Looper;
import com.adiraimaji.customkeyboard.ComposeKey;
import com.adiraimaji.customkeyboard.ComposeKeyData;
import com.adiraimaji.customkeyboard.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** Keeps track of the word being typed and provides candidates for
    [CandidatesView].

    Candidates are computed on a worker thread and published on the main
    thread. Each request carries a sequence number so that an answer that
    arrives after the user typed another letter is dropped. The ranking,
    autocorrect and learning logic lives in [SuggestionEngine] and
    [UserDictionary]; this class connects them to the dictionaries, the
    editor and the settings. */
public final class Suggestions
{
  /** Most candidates kept for the strip and its expanded panel. */
  public static final int MAX_CANDIDATES = 14;

  Callback _callback;
  Config _config;
  boolean _enabled;

  // --- Published state, read and written on the main thread only -------------

  /** What the strip shows, left to right. */
  public final List<String> candidates = new ArrayList<String>();
  /** Index in [candidates] of the word inserted by autocorrect / a tap on
      space, shown in bold. [-1] for none. */
  public int best_index = -1;
  /** Index of the chip holding the text as typed, shown in quotes. [-1] for
      none. Tapping it keeps the word and teaches it to the keyboard. */
  public int literal_index = -1;
  public String emoji_suggestion = null;

  /** The word before the one being typed, for next-word prediction. */
  String _context_word = null;

  // --- Asynchronous pipeline ---------------------------------------------------

  final ExecutorService _executor = Executors.newSingleThreadExecutor(new ThreadFactory()
      {
        public Thread newThread(Runnable r)
        {
          Thread t = new Thread(r, "suggestions");
          t.setDaemon(true);
          return t;
        }
      });
  final Handler _main = new Handler(Looper.getMainLooper());
  volatile int _seq = 0;

  /** Result of the last published analysis: lets the space bar apply the
      correction without recomputing it. */
  String _analysed_word = null;
  String _analysed_correction = null;
  int _analysed_level = SuggestionEngine.LEVEL_OFF;

  public Suggestions(Callback c, Config conf)
  {
    _callback = c;
    _config = conf;
  }

  public void started()
  {
    _enabled = _config.editor_config.should_show_candidates_view;
    _context_word = null;
    _seq++;
    _analysed_word = null;
    clear();
  }

  /** Whether the current editor accepts suggestions. */
  public boolean is_enabled()
  {
    return _enabled;
  }

  /** Autocorrect applies in this editor and is turned on. */
  public boolean autocorrect_active()
  {
    return _enabled && _config.autocorrect_level != SuggestionEngine.LEVEL_OFF
      && _config.editor_config.autocorrect_allowed;
  }

  /** Words may be learned from this editor. */
  public boolean can_learn()
  {
    return _enabled && _config.learn_words && !_config.incognito_mode
      && !_config.editor_config.no_personalized_learning
      && PersonalData.is_ready();
  }

  /** Set the word that precedes the cursor. Used for next-word prediction
      and for learning word pairs. */
  public void set_context_word(String w)
  {
    _context_word = w;
  }

  /** The candidate a tap on space would insert, or [null]. */
  public String best()
  {
    return (best_index >= 0 && best_index < candidates.size())
      ? candidates.get(best_index) : null;
  }

  /** The [n]th candidate that is a real suggestion, i.e. not the quoted
      typed text. [null] if there are fewer. */
  public String word_choice(int n)
  {
    int seen = 0;
    for (int i = 0; i < candidates.size(); i++)
    {
      if (i == literal_index)
        continue;
      if (seen++ == n)
        return candidates.get(i);
    }
    return null;
  }

  public int count()
  {
    return candidates.size();
  }

  public void currently_typed_word(String word)
  {
    if (!_enabled)
      return;
    if (!_config.suggestions_enabled
        || (word.length() == 0 && (!_config.next_word_prediction || _context_word == null)))
    {
      _seq++; // Cancels any request in flight.
      _analysed_word = null;
      if (!candidates.isEmpty() || emoji_suggestion != null)
      {
        clear();
        _callback.set_suggestions(this);
      }
      return;
    }
    request(word);
  }

  void clear()
  {
    candidates.clear();
    best_index = -1;
    literal_index = -1;
    emoji_suggestion = null;
  }

  // --- Request / publish -----------------------------------------------------------

  void request(final String word)
  {
    final int seq = ++_seq;
    final SuggestionEngine.WordSource main = main_source();
    final UserDictionary user = PersonalData.dictionary();
    final Cdict emoji_dict = _config.emoji_dictionary;
    final String prev = _context_word;
    final SuggestionEngine.Options opt = options();
    final int level = opt.level;
    _executor.execute(new Runnable()
        {
          public void run()
          {
            if (seq != _seq)
              return;
            final SuggestionEngine.Analysis a =
              SuggestionEngine.analyze(main, user, word, prev, opt);
            final String emoji = (word.length() > 0)
              ? query_emoji(emoji_dict, apply_substitutions(word)) : null;
            if (seq != _seq)
              return;
            _main.post(new Runnable()
                {
                  public void run()
                  {
                    if (seq == _seq)
                      publish(a, emoji, level);
                  }
                });
          }
        });
  }

  SuggestionEngine.Options options()
  {
    SuggestionEngine.Options o = new SuggestionEngine.Options();
    o.max = MAX_CANDIDATES;
    o.level = autocorrect_active() ? _config.autocorrect_level : SuggestionEngine.LEVEL_OFF;
    o.predict_next = _config.next_word_prediction;
    o.user_boost = USER_BOOST[Math.max(0, Math.min(2, _config.learning_level))];
    return o;
  }

  /** Base score of the user's own words per learning level (low, medium,
      high): at the lowest level they follow the dictionary's words. */
  static final double[] USER_BOOST = { 560, 640, 700 };

  /** Turn an analysis into the strip's content. Main thread. */
  void publish(SuggestionEngine.Analysis a, String emoji, int level)
  {
    clear();
    _analysed_word = a.typed;
    _analysed_correction = a.correction;
    _analysed_level = level;
    emoji_suggestion = emoji;
    boolean is_prediction = a.typed.length() == 0;
    // The text as typed comes first (in quotes) while it is not a word.
    if (!is_prediction && !a.known && !a.words.isEmpty())
    {
      candidates.add(a.typed);
      literal_index = 0;
    }
    int first = candidates.size();
    for (String w : a.words)
    {
      if (candidates.size() >= MAX_CANDIDATES)
        break;
      if (!candidates.contains(w))
        candidates.add(w);
    }
    if (!is_prediction && candidates.size() > first)
      best_index = first;
    _callback.set_suggestions(this);
  }

  // --- Autocorrect, shortcuts and learning --------------------------------------------

  /** The correction to apply when [word] is completed, or [null]. Uses the
      analysis already done while the word was typed when it is for this
      very word, otherwise computes it now. */
  public String autocorrection_for(String word)
  {
    if (!autocorrect_active())
      return null;
    if (word.equals(_analysed_word) && _analysed_level == _config.autocorrect_level)
      return _analysed_correction;
    return SuggestionEngine.autocorrect(main_source(), PersonalData.dictionary(),
        word, _config.autocorrect_level);
  }

  /** The text that the shortcut [word] expands to, or [null]. */
  public String snippet_for(String word)
  {
    if (!_enabled || !_config.snippets_enabled || _config.snippets == null)
      return null;
    return _config.snippets.find(word);
  }

  /** [word] has been completed by the user. [prev] is the word before it,
      or [null]. */
  public void word_finished(String word, String prev)
  {
    if (!can_learn())
      return;
    UserDictionary u = PersonalData.dictionary();
    if (u == null)
      return;
    long now = System.currentTimeMillis();
    SuggestionEngine.WordSource m = main_source();
    // Words every dictionary knows are not worth storing: only the words
    // that are specific to this user are.
    if (m == null || !m.contains(word.toLowerCase(Locale.ROOT)))
      u.learn(word, now);
    if (prev != null)
      u.learn_pair(prev, word, now);
    PersonalData.flush_if_needed();
  }

  /** The user insisted on [word] (picked the literal chip or undid an
      autocorrect): trust it from now on. */
  public void keep_word(String word)
  {
    _analysed_word = null;
    if (!can_learn())
      return;
    SuggestionEngine.WordSource m = main_source();
    if (m != null && m.contains(word.toLowerCase(Locale.ROOT)))
      return; // Already a normal word, no need to store it.
    UserDictionary u = PersonalData.dictionary();
    if (u != null)
      u.add_explicit(word, System.currentTimeMillis());
  }

  // --- Word lists ---------------------------------------------------------------------

  /** The installed dictionary if there is one, else the word list bundled
      in the APK, so suggestions work out of the box. */
  SuggestionEngine.WordSource main_source()
  {
    Cdict d = _config.current_dictionary;
    if (d != null)
      return new CdictSource(d);
    return BundledWords.english();
  }

  static String query_emoji(Cdict dict, String word)
  {
    // Disable emoji suggestion for short words
    if (dict == null || word.length() < 3)
      return null;
    Cdict.Result r = dict.find(word);
    if (r.found)
      return dict.word(r.index);
    int[] s = dict.suffixes(r, 1);
    if (s.length > 0)
      return dict.word(s[0]);
    return null;
  }

  /** Apply the same substitutions that were used when building the
      dictionaries to find word aliases. This catches missing diacritics for
      example. */
  static String apply_substitutions(String w)
  {
    StringBuilder b = new StringBuilder(w);
    int len = w.length();
    for (int i = 0; i < len; i++)
    {
      char r =
        ComposeKey.transform_char(ComposeKeyData.substitutions, b.charAt(i));
      if (r != 0) b.setCharAt(i, r);
    }
    return b.toString();
  }

  /** Adapter between a [Cdict] and the engine. */
  static final class CdictSource implements SuggestionEngine.WordSource
  {
    final Cdict _d;

    CdictSource(Cdict d) { _d = d; }

    static String norm(String w)
    {
      return apply_substitutions(w.toLowerCase(Locale.ROOT));
    }

    String[] words(int[] indexes)
    {
      String[] out = new String[indexes.length];
      for (int i = 0; i < indexes.length; i++)
        out[i] = _d.word(indexes[i]);
      return out;
    }

    public boolean contains(String lower)
    {
      return _d.find(norm(lower)).found;
    }

    public String canonical(String lower)
    {
      Cdict.Result r = _d.find(norm(lower));
      return r.found ? _d.word(r.index) : null;
    }

    public int frequency(String lower)
    {
      Cdict.Result r = _d.find(norm(lower));
      return r.found ? _d.freq(r.index) : 0;
    }

    public String[] completions(String lower, int max)
    {
      return words(_d.suffixes(_d.find(norm(lower)), max));
    }

    public String[] near(String lower, int dist, int max)
    {
      return words(_d.distance(norm(lower), dist, max));
    }
  }

  public static interface Callback
  {
    public void set_suggestions(Suggestions suggestions);
  }
}
