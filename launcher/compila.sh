#!/usr/bin/env bash
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
# Compila il launcher senza Gradle: aapt2 -> javac -> d8 -> apk firmato (build/daemon-samurai-launcher.apk)
# Uso: compila.sh [installa]
set -euo pipefail
QUI="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
JAR="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)/android.jar"
B="$QUI/build"
CHIAVE="$QUI/../chiave-firma.jks"
PAROLA="${DAEMON_KS_PASS:-$(cat "$QUI/../chiave-firma.pass" 2>/dev/null || true)}"
[[ -n "$PAROLA" ]] || { echo "Manca la password della chiave / Missing key password: DAEMON_KS_PASS"; exit 1; }
rm -rf "$B"; mkdir -p "$B/gen" "$B/classi"

python3 "$QUI/prepara.py" >/dev/null
"$BT/aapt2" compile --dir "$QUI/res" -o "$B/res.zip"
"$BT/aapt2" link -o "$B/grezzo.apk" -I "$JAR" --manifest "$QUI/AndroidManifest.xml" \
  -A "$QUI/assets" --java "$B/gen" "$B/res.zip" -0 png -0 ttf
javac -nowarn -source 17 -target 17 -encoding UTF-8 -cp "$JAR" -d "$B/classi" \
  $(find "$QUI/src" "$B/gen" -name '*.java') 2> "$B/javac.txt" || { cat "$B/javac.txt"; exit 1; }
test -f "$B/classi/com/daemonsamurai/launcher/Main.class"
"$BT/d8" --min-api 31 --lib "$JAR" --output "$B" $(find "$B/classi" -name '*.class')
python3 -I -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a'); z.write(sys.argv[2],'classes.dex'); z.close()" \
  "$B/grezzo.apk" "$B/classes.dex"
"$BT/zipalign" -f -p 4 "$B/grezzo.apk" "$B/allineato.apk"
"$BT/apksigner" sign --ks "$CHIAVE" --ks-pass "pass:$PAROLA" --key-pass "pass:$PAROLA" \
  --out "$B/daemon-samurai-launcher.apk" "$B/allineato.apk"
ls -la "$B/daemon-samurai-launcher.apk"
if [[ "${1:-}" == installa ]]; then
  adb install -r "$B/daemon-samurai-launcher.apk" | tail -1
fi
