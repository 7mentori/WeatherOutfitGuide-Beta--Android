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

# 3. Seed data integrity (gender clothing database + modifiers)
engine = src["app/src/main/java/app/weatheroutfit/domain/outfit/OutfitEngine.kt"]
models = src["app/src/main/java/app/weatheroutfit/domain/outfit/OutfitModels.kt"]
bands = ["EXTREME_COLD", "COLD", "CHILLY", "COOL", "COMFORT", "WARM", "HOT", "SCORCHING"]
tb = src["app/src/main/java/app/weatheroutfit/domain/outfit/TempBand.kt"]
if re.search(r"enum class TempBand \{\s*([A-Z_, ]+);", tb).group(1).replace(" ", "").split(",") != bands: err("TempBand enum order differs from the expected 8 bands")
expected = {
    "TOP": bands,
    "BOTTOM": ["FLEECE", "THICK", "REGULAR", "LIGHT", "SHORTS"],
    "ALT_BOTTOM": ["FLEECE", "THICK", "REGULAR", "LIGHT", "LIGHT_HOT", "SHORTS"],
    "OUTER": ["EXTREME", "HEAVY", "MEDIUM", "LIGHT", "WINDPROOF"],
    "SHOES": ["DEFAULT", "EXTREME"],
    "EXTRA": ["EXTREME"],
}
rows = re.findall(r'o\(OptionSlot\.(\w+), "(\w+)", "([^"]*)", "([^"]*)"\)', seed)
have = {(sl, lv) for sl, lv, _, _ in rows}
want = {(sl, lv) for sl, lvls in expected.items() for lv in lvls}
if have != want: err(f"option rows differ: missing={sorted(want-have)} extra={sorted(have-want)}")
for sl, lv, m, f in rows:
    for i in (m + " " + f).split():
        if i not in item_ids: err(f"option {sl}/{lv} references unknown item {i}")
        if sl != "ALT_BOTTOM" and ("skirt" in i or i.startswith("legwear_")): err(f"skirt/tights outside ALT_BOTTOM: {sl}/{lv}")
# every literal level used by the engine exists in the database
for sl, lv in re.findall(r'opt\(OptionSlot\.(\w+), "(\w+)"\)', engine):
    if (sl, lv) not in want: err(f"engine uses unknown option {sl}/{lv}")
for lv in re.findall(r'-> "(FLEECE|THICK|REGULAR|LIGHT|SHORTS)"', engine):
    if ("BOTTOM", lv) not in want: err(f"engine bottom level {lv} missing")
mods = re.findall(r'm\("([A-Z]+)", "([A-Z_]+)", "([^"]*)", "([A-Z_]+)"\)', seed)
mod_keys = {(k, lv) for k, lv, _, _ in mods}
adv = set(re.findall(r"\b([A-Z][A-Z_]{3,})\b", re.search(r"enum class AdviceKey \{(.*?)\n\}", models, re.S).group(1)))
for k, lvl, add, tip in mods:
    for i in add.split():
        if i not in item_ids: err(f"modifier {k}/{lvl} unknown item {i}")
    if tip not in adv: err(f"modifier {k}/{lvl} unknown AdviceKey {tip}")
for k, lv in re.findall(r'mod\(ModifierKind\.(\w+), "(\w+)"\)', engine):
    if (k, lv) not in mod_keys: err(f"engine uses unknown modifier {k}/{lv}")
for lv in re.findall(r'"(POP_[A-Z]+|LIGHT|MODERATE|HEAVY)"', engine):
    if lv.startswith("POP_") and ("RAIN", lv) not in mod_keys: err(f"rain modifier {lv} missing")
ui = src["app/src/main/java/app/weatheroutfit/ui/UiText.kt"]
for t in adv:
    if f"AdviceKey.{t} ->" not in ui: err(f"AdviceKey {t} has no string mapping")
gaps = re.search(r"enum class DataGap \{(.*?)\}", models, re.S).group(1).replace(" ", "").replace("\n", "").split(",")
for g in gaps:
    if f"DataGap.{g} ->" not in ui: err(f"DataGap {g} has no string mapping")
notes.append(f"gender database rows={len(rows)*2} ({len(rows)} slot/level pairs x male+female); modifiers={len(mods)}; advice keys={len(adv)}")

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
