#!/usr/bin/env python3
"""Generate assets/wordlists/en.txt, the English word list bundled in the APK
so that suggestions and autocorrect work before any dictionary is downloaded.

Sources (build time only, nothing is downloaded by the app):
  * wordfreq (https://github.com/rspeer/wordfreq), data under CC BY-SA 4.0,
    for the frequency ranking.
  * dwyl/english-words (Unlicense), `words_alpha.txt`, to throw away the
    typos that are frequent enough on the web to appear in a frequency list.

Usage:  pip install wordfreq
        python3 scripts/gen_wordlist.py /path/to/words_alpha.txt

Output format: one word per line, most frequent first. A leading "!" marks a
word the keyboard must recognise (so it is never "corrected") but must never
suggest or correct to.
"""
import re
import sys

from wordfreq import top_n_list, zipf_frequency

OUT = "assets/wordlists/en.txt"
LIMIT = 50000

# Forms typed without their apostrophe: these must NOT be in the list so that
# autocorrect turns them into the contraction ("dont" -> "don't").
NO_APOSTROPHE = set("""dont cant didnt doesnt isnt wasnt arent werent hasnt havent
hadnt couldnt wouldnt shouldnt wont im ive youre youve youll theyre theyve theyll
thats whats hes shes theres heres lets wheres whos hows weve wed ain'ts""".split())
# ...except those that are also ordinary words.
REAL_WORDS = {"wont", "lets", "hes", "shes", "wed", "were", "well", "ill", "its",
              "id", "hell", "shell", "weve"}
NO_APOSTROPHE -= REAL_WORDS - {"wont"}  # "wont" is far more often a typo

OFFENSIVE = set("""fuck fucking fucked fucker shit shitty bitch bitches bastard asshole
dick dicks pussy cunt slut whore nigger nigga fag faggot retard retarded cock
cocks tits boobs porn porno sex sexy rape raped rapist nazi""".split())

# Everyday words that are missing from the sources above (brands, slang,
# tech, and names of places and phrases common among the app's users).
EXTRA = """whatsapp instagram youtube tiktok snapchat telegram wifi bluetooth smartphone
emoji emojis selfie email emails online offline login logout username password
download upload pakistan karachi lahore islamabad urdu inshallah mashallah alhamdulillah
assalamualaikum okay ok lol omg btw thx ty np fyi asap""".split()

WORD = re.compile(r"^[a-z]+('(s|t|re|ve|ll|d|m))?$")


ALPHA = "abcdefghijklmnopqrstuvwxyz"


def edits1(w):
    n = len(w)
    for i in range(n):
        yield w[:i] + w[i + 1:]
    for i in range(n - 1):
        yield w[:i] + w[i + 1] + w[i] + w[i + 2:]
    for i in range(n):
        for c in ALPHA:
            if c != w[i]:
                yield w[:i] + c + w[i + 1:]
    for i in range(n + 1):
        for c in ALPHA:
            yield w[:i] + c + w[i:]


def main():
    valid = {w.strip().lower() for w in open(sys.argv[1], encoding="utf8")}
    out, seen = [], set()
    candidates = top_n_list("en", 120000)
    zipf = {w: zipf_frequency(w, "en") for w in candidates}

    def likely_typo(w):
        # Web text contains plenty of misspellings ("wierd", "recieve").
        # A rare word that is one edit away from a far more common one is
        # almost certainly such a slip.
        z = zipf[w]
        if z >= 4.2:
            return False
        for v in edits1(w):
            if zipf.get(v, 0) >= z + 1.3 and v in valid:
                return True
        return False

    for w in candidates:
        if len(out) >= LIMIT:
            break
        if not WORD.match(w) or w in seen:
            continue
        if len(w) == 1 and w not in ("a", "i"):
            continue
        z = zipf_frequency(w, "en")
        base = w.split("'")[0]
        if "'" in w:
            if z < 3.2:
                continue
        elif w in NO_APOSTROPHE:
            continue
        elif w not in valid and z < 4.4:
            continue          # a typo, or an unusual proper noun
        elif likely_typo(w):
            continue
        elif len(w) > 18:
            continue
        seen.add(w)
        out.append(("!" if w in OFFENSIVE or base in OFFENSIVE else "") + w)
    for w in EXTRA:
        if w not in seen:
            seen.add(w)
            out.append(w)
    with open(OUT, "w", encoding="utf8") as f:
        f.write("\n".join(out) + "\n")
    print(len(out), "words written to", OUT)


if __name__ == "__main__":
    main()
