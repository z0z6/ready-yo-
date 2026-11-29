#!/usr/bin/env bash
# Tworzy klucz do podpisywania i wypisuje wartości sekretów dla GitHub Actions.
set -euo pipefail
PASS="${1:-$(openssl rand -hex 12)}"
keytool -genkeypair -v -keystore radiola.jks -alias radiola -keyalg RSA -keysize 4096 \
  -validity 10000 -storepass "$PASS" -keypass "$PASS" -dname "CN=Radiola, O=Radiola, C=PL"
echo
echo "Dodaj w GitHub: Settings → Secrets and variables → Actions → New repository secret"
echo "KEYSTORE_BASE64 = (zawartość pliku radiola.jks.b64)"
base64 -w0 radiola.jks > radiola.jks.b64
echo "KEYSTORE_PASSWORD = $PASS"
echo "KEY_ALIAS = radiola"
echo "KEY_PASSWORD = $PASS"
echo
echo "Zachowaj radiola.jks w bezpiecznym miejscu (NIE commituj do repo)."
