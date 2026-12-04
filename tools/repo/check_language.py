#!/usr/bin/env python3
"""Find non-English text (Roman Urdu, Urdu/Arabic script, Devanagari) in tracked text files.

Usage:
    python3 tools/repo/check_language.py                 # scan all tracked files, exit 1 on findings
    python3 tools/repo/check_language.py --summary       # one line per file with a hit count
    python3 tools/repo/check_language.py PATH [PATH ...] # scan only these files
    python3 tools/repo/check_language.py --no-exceptions # ignore the exception list (full inventory)
    python3 tools/repo/check_language.py --include-fences # also scan fenced code blocks in Markdown

Re-check a deferred file (e.g. after its open PR merges):
    python3 tools/repo/check_language.py --no-exceptions docs/validation/protocols.md

Exceptions (raw machine evidence, third-party captures, files owned by an open PR) are listed
in tools/repo/language_exceptions.txt, one glob per line, with a reason after "#".

How it works (heuristic, not a translator):
- A line is flagged if it contains Arabic-script or Devanagari characters, or
- if it contains at least 2 distinct "strong" Roman Urdu words, or 1 strong word plus
  at least 2 distinct "weak" words. Strong words are rare in English (hai, nahi, karein ...).
  Weak words are short tokens that also occur in English or code (ke, ka, ki, se, par ...).
- URLs, inline code (`...`) and fenced code blocks in Markdown are ignored
  (use --include-fences to scan fenced blocks too, e.g. pasted chat or logs).

Limitations: it is a word-list heuristic. A single Roman Urdu word inside an English
sentence is not flagged on purpose (too many false positives). Do a manual pass as well.

Exit code: 0 = no findings, 1 = findings, 2 = usage error.
"""
from __future__ import annotations

import argparse
import fnmatch
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EXCEPTIONS_FILE = Path(__file__).resolve().parent / "language_exceptions.txt"

TEXT_SUFFIXES = {
    ".md", ".txt", ".py", ".sh", ".kt", ".kts", ".yml", ".yaml", ".toml", ".xml",
    ".json", ".jsonl", ".html", ".js", ".css", ".properties", ".pro", ".gradle",
    ".cfg", ".ini", ".csv", ".bat", ".gitignore", ".gitattributes",
}
TEXT_NAMES = {".gitignore", ".gitattributes", "gradlew", "README", "LICENSE"}

STRONG = {
    "hai", "hain", "hay", "nahi", "nahin", "nai", "aur", "kya", "kyun", "kyunke", "kyunki",
    "karein", "karen", "kijiye", "karna", "karni", "karne", "karte", "karta", "karti", "kiya",
    "kiye", "kiyа", "sirf", "bhi", "lekin", "chahiye", "chahie", "hoga", "hogi", "honge",
    "hota", "hoti", "hote", "wala", "wali", "wale", "waala", "jaye", "jayega", "jayegi",
    "jayenge", "jata", "jati", "jate", "sakta", "sakti", "sakte", "mein", "yahan", "wahan",
    "abhi", "pehle", "pehla", "baad", "saath", "liye", "agar", "warna", "kaafi", "zaroori",
    "zarurat", "lazmi", "hamara", "hamari", "hamare", "apna", "apni", "apne", "iska", "uska",
    "iski", "uski", "isay", "usay", "isse", "usse", "kuch", "bilkul", "matlab", "faisla",
    "masla", "theek", "acha", "achha", "baghair", "bina", "dono", "yeh", "woh", "kab",
    "kahan", "kaise", "kaun", "kaunsa", "kitna", "kitni", "raha", "rahi", "rahe", "gaya",
    "gayi", "gaye", "diya", "diye", "dena", "lena", "milta", "milti", "milte", "chalta",
    "chalti", "chale", "khulta", "khulti", "dekhein", "likhein", "rakhein", "banegi",
    "banega", "hataya", "hata", "badla", "badal", "badli", "tarah", "taur", "zyada",
    "bohat", "bahut", "ziada", "humein", "aapko", "aap", "mujhe", "tumhe", "jaise", "waisa",
    "jitna", "ahem", "mushkil", "asaan", "shuru", "khatam", "hafte", "hafta", "din",
    "saal", "chhota", "chhoti", "bara", "bari", "sasta", "naya", "nayi", "purana", "purani",
    "wajah", "liya", "hue", "hui", "huye", "hua", "kiyaa", "hogaya", "chuka", "chuki",
    "chuke", "sakein", "paas", "upar", "neeche", "andar", "bahar", "beech", "taraf",
    "ziyada", "kam", "aaj", "kal", "phir", "tab", "jab", "jo", "jis", "jin", "jise",
    "usi", "isi", "wohi", "yehi", "unhe", "inhe", "unka", "inka", "mere", "meri", "mera",
    "tera", "teri", "hamein", "karo", "karun", "karunga", "dein", "lein", "aye", "aaye",
    "aata", "aati", "milega", "milegi", "chahte", "chahta", "samajh", "pata", "dafa",
    "baar", "waqt", "jagah", "cheez", "cheezein", "tamam", "sabse", "zaroorat", "kiun",
    # chat spellings seen in founder messages
    "kro", "krna", "krein", "bnao", "hwa", "hwi", "hori", "hora", "mujhy", "mujh", "mily",
    "wesy", "choty", "moty", "masly", "agr", "rakho", "karke", "usko", "isko", "phans", "apki",
    "apka", "gya", "gyi", "hee", "sy", "mene", "maine", "poora", "poori", "chhor", "zinda",
    "badhe", "purane", "bachein", "poochein", "bechta", "bharein", "bache", "hatayein",
}
# Short tokens that are common in Roman Urdu but also exist in English, code or names.
WEAK = {"ke", "ka", "ki", "ko", "se", "par", "pe", "ab", "sab", "hum", "me", "to", "na",
        "ye", "wo", "ya", "tak", "do", "jo", "kar", "ho", "hi", "koi", "is", "us", "un", "in"}
# Strong words that are also frequent English/technical tokens; treat them as weak.
AMBIGUOUS = {"din", "kam", "tab", "jab", "jo", "kal", "bara", "aap", "pata", "hata", "hay",
             "nai", "bina", "aye", "baar", "rahe", "diya", "hua", "badal", "jis", "jin",
             "dafa", "upar", "taur", "saal", "jaise", "beech", "bari", "kiun", "hee", "sy", "zinda"}
STRONG -= AMBIGUOUS
WEAK |= AMBIGUOUS

NON_LATIN = re.compile(r"[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF\u0900-\u097F]")
URL = re.compile(r"https?://\S+|www\.\S+")
INLINE_CODE = re.compile(r"`[^`]*`")
WORD = re.compile(r"[A-Za-z]+")


def tracked_files() -> list[str]:
    out = subprocess.run(["git", "ls-files"], cwd=ROOT, capture_output=True, text=True, check=True)
    return [p for p in out.stdout.splitlines() if p]


def is_text(path: str) -> bool:
    p = Path(path)
    return p.suffix.lower() in TEXT_SUFFIXES or p.name in TEXT_NAMES


def load_exceptions() -> list[str]:
    if not EXCEPTIONS_FILE.exists():
        return []
    globs = []
    for raw in EXCEPTIONS_FILE.read_text(encoding="utf-8").splitlines():
        line = raw.split("#", 1)[0].strip()
        if line:
            globs.append(line)
    return globs


def excepted(path: str, globs: list[str]) -> bool:
    return any(fnmatch.fnmatchcase(path, g) for g in globs)


def line_hits(line: str) -> tuple[bool, str]:
    if NON_LATIN.search(line):
        return True, "non-Latin script"
    text = INLINE_CODE.sub(" ", URL.sub(" ", line))
    words = {w.lower() for w in WORD.findall(text)}
    strong = words & STRONG
    weak = words & WEAK
    if len(strong) >= 2 or (len(strong) >= 1 and len(weak) >= 2):
        return True, "roman-urdu: " + ",".join(sorted(strong | weak))
    return False, ""


def scan_file(path: str, include_fences: bool = False) -> list[tuple[int, str, str]]:
    full = ROOT / path
    try:
        content = full.read_text(encoding="utf-8")
    except (UnicodeDecodeError, FileNotFoundError, IsADirectoryError):
        return []
    hits = []
    in_fence = False
    is_md = path.lower().endswith(".md")
    for n, line in enumerate(content.splitlines(), 1):
        if is_md and line.lstrip().startswith("```"):
            in_fence = not in_fence
            continue
        if in_fence and not include_fences:
            continue
        flagged, why = line_hits(line)
        if flagged:
            hits.append((n, why, line.strip()))
    return hits


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("paths", nargs="*", help="files to scan (default: all tracked text files)")
    ap.add_argument("--summary", action="store_true", help="print one line per file with a hit count")
    ap.add_argument("--no-exceptions", action="store_true", help="ignore language_exceptions.txt")
    ap.add_argument("--include-fences", action="store_true", help="also scan fenced code blocks in Markdown")
    args = ap.parse_args(argv)

    globs = [] if args.no_exceptions else load_exceptions()
    paths = args.paths or [p for p in tracked_files() if is_text(p)]
    total = 0
    files_with_hits = 0
    for path in sorted(paths):
        if excepted(path, globs):
            continue
        hits = scan_file(path, args.include_fences)
        if not hits:
            continue
        files_with_hits += 1
        total += len(hits)
        if args.summary:
            print(f"{len(hits):5d}  {path}")
        else:
            for n, why, text in hits:
                print(f"{path}:{n}: [{why}] {text[:160]}")
    print(f"check_language: {total} flagged line(s) in {files_with_hits} file(s)", file=sys.stderr)
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
