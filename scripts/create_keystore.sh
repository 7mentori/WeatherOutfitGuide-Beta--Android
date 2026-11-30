#!/bin/sh
# Creates a LOCAL release keystore + keystore.properties (both git-ignored).
# Usage:  KEYSTORE_PASSWORD=... KEY_PASSWORD=... ./scripts/create_keystore.sh   (or run it and type the passwords)
# KEEP release.jks AND ITS PASSWORDS: every later update of the app must be signed with the same key.
set -e
cd "$(dirname "$0")/.."
if [ -f release.jks ] || [ -f keystore.properties ]; then echo "release.jks / keystore.properties already exist - refusing to overwrite." >&2; exit 1; fi
if [ -z "$KEYSTORE_PASSWORD" ]; then printf "Keystore password: "; stty -echo; read KEYSTORE_PASSWORD; stty echo; echo; fi
if [ -z "$KEY_PASSWORD" ]; then KEY_PASSWORD="$KEYSTORE_PASSWORD"; fi
keytool -genkeypair -v -keystore release.jks -alias weatheroutfit -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$KEYSTORE_PASSWORD" -keypass "$KEY_PASSWORD" -dname "CN=What to Wear, O=Local, C=TW"
cat > keystore.properties <<EOP
storeFile=release.jks
storePassword=$KEYSTORE_PASSWORD
keyAlias=weatheroutfit
keyPassword=$KEY_PASSWORD
EOP
chmod 600 keystore.properties release.jks
echo "Created release.jks and keystore.properties (not tracked by git)."
