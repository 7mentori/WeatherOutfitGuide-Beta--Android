#!/bin/sh
# values-b+zh+Hant/strings.xml is the single source of truth for Traditional Chinese.
# Android only matches a script qualifier on newer resolution paths, so the region-specific folders are kept
# as exact copies (zh-TW, zh-HK, zh-MO). Run this after editing the Traditional Chinese strings.
set -e
cd "$(dirname "$0")/../app/src/main/res"
for r in zh-rTW zh-rHK zh-rMO; do
  mkdir -p "values-$r"
  cp "values-b+zh+Hant/strings.xml" "values-$r/strings.xml"
done
echo "synced Traditional Chinese strings to zh-TW / zh-HK / zh-MO"
