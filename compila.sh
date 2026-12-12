#!/usr/bin/env bash
# Daemon Samurai Launcher · Copyright © 2026 Bjørn (Santa Apps)
# SPDX-License-Identifier: GPL-3.0-only
# Compila build/pacchetto in un APK firmato: build/daemon-samurai-icone.apk
set -euo pipefail
QUI="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
PLAT="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)"
B="$QUI/build"
P="$B/pacchetto"
CHIAVE="$QUI/chiave-firma.jks"   # chiave privata di firma: NON pubblicarla
PAROLA="${DAEMON_KS_PASS:-$(cat "$QUI/chiave-firma.pass" 2>/dev/null || true)}"
[[ -n "$PAROLA" ]] || { echo "Manca la password della chiave / Missing key password: DAEMON_KS_PASS"; exit 1; }

if [[ ! -f "$CHIAVE" ]]; then
  keytool -genkeypair -keystore "$CHIAVE" -alias daemonsamurai -keyalg RSA -keysize 2048 \
    -validity 36500 -storepass "$PAROLA" -keypass "$PAROLA" \
    -dname "CN=Daemon Samurai" >/dev/null
fi

rm -rf "$B/res.zip" "$B/grezzo.apk" "$B/allineato.apk"
"$BT/aapt2" compile --dir "$P/res" -o "$B/res.zip"
"$BT/aapt2" link -o "$B/grezzo.apk" -I "$PLAT/android.jar" \
  --manifest "$P/AndroidManifest.xml" -A "$P/assets" "$B/res.zip" -0 png
"$BT/zipalign" -f -p 4 "$B/grezzo.apk" "$B/allineato.apk"
"$BT/apksigner" sign --ks "$CHIAVE" --ks-pass "pass:$PAROLA" --key-pass "pass:$PAROLA" \
  --out "$B/daemon-samurai-icone.apk" "$B/allineato.apk"
ls -la "$B/daemon-samurai-icone.apk"
