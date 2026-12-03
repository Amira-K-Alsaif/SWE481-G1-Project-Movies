#!/usr/bin/env bash
# Generates the self-signed HTTPS certificate for local runs (see README, "Phase 6: HTTPS").
#
#   certs/fabflix.p12    keystore of the backend (Play), PKCS12
#   certs/localhost.crt  the certificate, for the frontend dev server (ng serve) and to trust it
#   certs/localhost.key  its private key, for ng serve
#
# The keystore password is read from HTTPS_KEYSTORE_PASSWORD (environment, or backend/.env).
# The certs/ folder is in .gitignore: never commit these files.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DIR="$ROOT/certs"

if [ -z "${HTTPS_KEYSTORE_PASSWORD:-}" ] && [ -f "$ROOT/backend/.env" ]; then
  HTTPS_KEYSTORE_PASSWORD="$(grep -E '^HTTPS_KEYSTORE_PASSWORD=' "$ROOT/backend/.env" | tail -1 | cut -d= -f2-)"
fi
if [ -z "${HTTPS_KEYSTORE_PASSWORD:-}" ]; then
  echo "Set HTTPS_KEYSTORE_PASSWORD in backend/.env first." >&2
  exit 1
fi
export HTTPS_KEYSTORE_PASSWORD

# macOS ships LibreSSL as "openssl", which cannot read the keystore of Java 21: use OpenSSL 3 when it is installed
OPENSSL=openssl
if openssl version | grep -q LibreSSL && [ -x /opt/homebrew/bin/openssl ]; then OPENSSL=/opt/homebrew/bin/openssl; fi

mkdir -p "$DIR"
rm -f "$DIR/fabflix.p12" "$DIR/localhost.crt" "$DIR/localhost.key"

# 1. Key pair and self-signed certificate for localhost, valid for 1 year
keytool -genkeypair -alias fabflix -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1" \
  -storetype PKCS12 -keystore "$DIR/fabflix.p12" \
  -storepass:env HTTPS_KEYSTORE_PASSWORD -keypass:env HTTPS_KEYSTORE_PASSWORD

# 2. The certificate and the key as PEM files for ng serve
keytool -exportcert -rfc -alias fabflix -keystore "$DIR/fabflix.p12" \
  -storepass:env HTTPS_KEYSTORE_PASSWORD -file "$DIR/localhost.crt"
"$OPENSSL" pkcs12 -in "$DIR/fabflix.p12" -nocerts -nodes -passin env:HTTPS_KEYSTORE_PASSWORD |
  "$OPENSSL" pkey -out "$DIR/localhost.key"
chmod 600 "$DIR/fabflix.p12" "$DIR/localhost.key"

echo "Created $DIR/fabflix.p12, $DIR/localhost.crt and $DIR/localhost.key"
