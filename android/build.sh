#!/bin/bash
# Bina APK. Perlu: SDK (build-tools 35.0.0, platforms/android-35), JDK, dan kunci tandatangan di luar repo.
# Guna: SDK=/path/sdk KEY=/path/kunci.p12 PASS=/path/kunci.pass ./build.sh keluar.apk
set -e
cd "$(dirname "$0")"
BT="$SDK/build-tools/35.0.0"; JAR="$SDK/platforms/android-35/android.jar"; W=$(mktemp -d); OUT=$(realpath -m "$1")
mkdir -p "$W/assets" "$W/c"
cp *.woff2 "$W/assets/"
# Nama ahli pasukan (tiada dalam repo). Tanpa fail ini, nama diisi dalam app
# TANPA_NAMA=1 untuk APK yang dimuat naik ke tempat awam
if [ -f ../pasukan.js ] && [ -z "$TANPA_NAMA" ]; then cp ../pasukan.js "$W/assets/"; fi
# Fon dibawa dalam app supaya jalan tanpa internet
# TERUS=fail: nama dan kunci team dibawa bersama app (fail itu tiada dalam repo)
python3 - ../index.html "$W/assets/index.html" "${TERUS:-}" <<'P'
import re,sys
s=open(sys.argv[1]).read()
s,n=re.subn(r'<link rel="stylesheet" href="https://fonts[^>]*>','<style>@font-face{font-family:Outfit;src:url(outfit.woff2);font-weight:100 900}</style>',s)
assert n==1
if sys.argv[3]:
    assert s.count("const TERUS='';")==1
    s=s.replace("const TERUS='';","const TERUS='%s';"%open(sys.argv[3]).read().strip())
open(sys.argv[2],'w').write(s)
P
"$BT/aapt2" compile --dir res -o "$W/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -A "$W/assets" -o "$W/a.apk" "$W/res.zip"
javac --release 11 -Xlint:-options -cp "$JAR" -d "$W/c" $(find src -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output "$W" $(find "$W/c" -name '*.class')
(cd "$W" && zip -q a.apk classes.dex)
"$BT/zipalign" -f 4 "$W/a.apk" "$W/b.apk"
"$BT/apksigner" sign --ks "$KEY" --ks-pass "file:$PASS" --out "$OUT" "$W/b.apk"
rm -rf "$W" "$OUT.idsig"
