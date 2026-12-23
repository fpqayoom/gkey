# Bundled word lists

The APK ships a word list so that suggestions, completion and autocorrect work
immediately, before any dictionary has been downloaded.

| File | Content |
|------|---------|
| `assets/wordlists/en.txt` | About 50 000 English words, most frequent first. A leading `!` marks an offensive word: it is recognised (never "corrected") but never suggested. |
| `assets/wordlists/en_bigrams.txt` | A small seed of common word pairs for next-word prediction. Your own typing always ranks above it. |

The list is loaded on a background thread when the keyboard starts. When you
install and select a dictionary for a layout, that dictionary is used instead.

## How it is built

`scripts/gen_wordlist.py` generates `en.txt`:

1. Take the 120 000 most frequent English tokens from
   [wordfreq](https://github.com/rspeer/wordfreq).
2. Keep plain words and contractions (`don't`, `I'm`).
3. Drop forms typed without their apostrophe (`dont`, `im`) so they are
   corrected to the contraction.
4. Drop tokens that are not in a large spelling list, and rare words that sit
   one edit away from a far more common word: web text is full of misspellings
   (`wierd`, `recieve`) that would otherwise be protected from correction.
5. Mark a short list of offensive words with `!`.

## Licences and attribution

* Frequency data: **wordfreq** by Robyn Speer, data licensed
  [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), which is
  compatible with distribution under this project's GPLv3.
* Spelling validation: **dwyl/english-words** (`words_alpha.txt`), Unlicense.
  Used only at build time; it is not shipped.

To add a language, add `assets/wordlists/<code>.txt` in the same format and load
it in `BundledWords`.
