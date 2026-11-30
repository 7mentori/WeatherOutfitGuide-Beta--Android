#!/usr/bin/env python3
"""Static sanity checks that need no Android SDK. This is NOT a compiler and does not replace Gradle."""
import re, sys, glob, os
import xml.etree.ElementTree as ET
ROOT = os.path.join(os.path.dirname(__file__), "..")
os.chdir(ROOT)
errors, notes = [], []
def err(m): errors.append(m)

# 1. XML well-formedness
xml_files = glob.glob("app/src/main/**/*.xml", recursive=True)
for f in xml_files:
    try: ET.parse(f)
    except Exception as e: err(f"XML not well-formed: {f}: {e}")
notes.append(f"XML files parsed: {len(xml_files)}")

# 2. String resources
def load(path):
    t = ET.parse(path).getroot()
    return {s.get("name"): (s.text or "") for s in t.findall("string")}
en = load("app/src/main/res/values/strings.xml")
zh = load("app/src/main/res/values-b+zh+Hant/strings.xml")
for r in ("zh-rTW", "zh-rHK", "zh-rMO"):
    if load(f"app/src/main/res/values-{r}/strings.xml") != zh: err(f"values-{r} differs from values-b+zh+Hant")
if set(en) != set(zh): err(f"en/zh key mismatch: {sorted(set(en) ^ set(zh))}")
ph = lambda s: sorted(re.findall(r"%\d\$[sd]", s))
for k in en:
    if k in zh and ph(en[k]) != ph(zh[k]): err(f"placeholder mismatch in {k}")
kt_files = glob.glob("app/src/**/*.kt", recursive=True)
src = {f: open(f, encoding="utf-8").read() for f in kt_files}
used = set()
for f, s in src.items(): used |= set(re.findall(r"R\.string\.([a-z0-9_]+)", s))
missing = sorted(used - set(en))
if missing: err(f"R.string keys used but not defined: {missing}")
seed = src["app/src/main/java/app/weatheroutfit/data/local/seed/SeedData.kt"]
items = re.findall(r'item\("([a-z_]+)", "([A-Z_]+)"', seed)
item_ids = {i for i, _ in items}
for i in item_ids:
    if f"clothing_{i}" not in en: err(f"missing clothing string for {i}")
notes.append(f"strings en={len(en)} zh={len(zh)}; R.string keys used={len(used)}; clothing items={len(item_ids)}")

# 3. Seed data integrity
bands = ["B30_PLUS", "B27_29", "B24_26", "B21_23", "B18_20", "B15_17", "B12_14", "B09_11"]
tmpl = re.findall(r't\(TempBand\.(\w+), ([CNH]), ([MF]), "([^"]*)"(?:, "([^"]*)")?\)', seed)
combos = {(b, p, g) for b, p, g, _, _ in tmpl}
expected = {(b, p, g) for b in bands for p in "CNH" for g in "MF"}
if combos != expected or len(tmpl) != len(expected): err(f"template coverage wrong: missing={sorted(expected-combos)} total={len(tmpl)}")
for b, p, g, main, opt in tmpl:
    for i in (main + " " + (opt or "")).split():
        if i not in item_ids: err(f"template {b}/{p}/{g} references unknown item {i}")
for b in bands:
    for g in "MF":
        sig = {p: (tuple(m.split()), tuple((o or "").split())) for bb, p, gg, m, o in tmpl if bb == b and gg == g}
        if len(set(sig.values())) != 3: err(f"profiles not all different for {b}/{g}")
mods = re.findall(r'm\("([A-Z]+)", "([A-Z_]+)", "([^"]*)", "([A-Z_]+)"\)', seed)
adv = set(re.findall(r"^\s+([A-Z_]+)[,\n]", re.search(r"enum class AdviceKey \{(.*?)\n\}", src["app/src/main/java/app/weatheroutfit/domain/outfit/OutfitModels.kt"], re.S).group(1), re.M))
adv |= set(re.findall(r"\b([A-Z][A-Z_]{3,})\b", re.search(r"enum class AdviceKey \{(.*?)\n\}", src["app/src/main/java/app/weatheroutfit/domain/outfit/OutfitModels.kt"], re.S).group(1)))
for k, lvl, add, tip in mods:
    for i in add.split():
        if i not in item_ids: err(f"modifier {k}/{lvl} unknown item {i}")
    if tip not in adv: err(f"modifier {k}/{lvl} unknown AdviceKey {tip}")
ui = src["app/src/main/java/app/weatheroutfit/ui/UiText.kt"]
for t in adv:
    if f"AdviceKey.{t} ->" not in ui: err(f"AdviceKey {t} has no string mapping")
notes.append(f"templates={len(tmpl)} (8 bands x 3 profiles x 2 styles) modifiers={len(mods)}")

# 4. Illustration covers every drawable item
ill = src["app/src/main/java/app/weatheroutfit/ui/components/OutfitIllustration.kt"]
layers = re.findall(r'item\("([a-z_]+)", "[A-Z_]+", \d+, \d+, -?\d+, -?\d+(?:, [a-z]+ = (?:true|false))*(?:, layer = "([a-z]+)")?\)', seed)
for i, layer in layers:
    if layer in ("none", "snowman"): continue
    if f'"{i}"' not in ill: err(f"item {i} has no illustration layer")
notes.append("illustration layers cover all drawable items")

# 5. Brace balance per Kotlin file (strings/comments stripped)
def strip(s):
    s = re.sub(r'/\*.*?\*/', '', s, flags=re.S); s = re.sub(r'(?<!:)//[^\n]*', '', s)
    s = re.sub(r'"""(.*?)"""', '""', s, flags=re.S); s = re.sub(r'"(\\.|[^"\\\n])*"', '""', s)
    return re.sub(r"'(\\.|[^'\\\n])'", "''", s)
for f, s in src.items():
    t = strip(s)
    for a, b in ("()", "{}", "[]"):
        if t.count(a) != t.count(b): err(f"unbalanced {a}{b} in {f}: {t.count(a)} vs {t.count(b)}")
notes.append(f"Kotlin files balance-checked: {len(kt_files)}")

# 6. No hard-coded UI text: CJK only allowed in the CWA parser/geography tables
allowed = {"CwaMapper.kt", "CwaGeography.kt", "CwaMapperTest.kt", "CwaGeographyTest.kt"}
for f, s in src.items():
    nocomment = re.sub(r'(?<!:)//[^\n]*', '', re.sub(r'/\*.*?\*/', '', s, flags=re.S))
    if re.search(r"[\u4e00-\u9fff]", nocomment) is None: continue
    if "/test/" in f.replace(os.sep, "/") or "/androidTest/" in f.replace(os.sep, "/"): continue  # tests assert expected Chinese output
    if os.path.basename(f) not in allowed: err(f"CJK literal outside provider parsing code: {f}")
    else: notes.append(f"CJK literals (provider text matching only): {os.path.basename(f)}")

print("\n".join("NOTE  " + n for n in notes))
print("\n".join("ERROR " + e for e in errors))
print("RESULT:", "FAIL" if errors else "PASS", f"({len(errors)} problems)")
sys.exit(1 if errors else 0)
