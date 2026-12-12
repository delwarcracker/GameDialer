#!/data/user/0/com.agy/files/usr/bin/bash
# Helper to generate/rotate Android release signing keystore outside Git and update git-ignored keystore.properties.
# WARNING: Rotating the signing certificate requires uninstalling existing builds on devices before reinstalling
# (Android blocks APK updates when the signing certificate changes).
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
NEW_KEYSTORE="${1:-$ROOT_DIR/gamedialer-release-rotated.jks}"
ALIAS="${2:-gamedialer}"

read -r -s -p "Enter new keystore & key password (min 12 chars): " PASS
echo ""
if [ "${#PASS}" -lt 12 ]; then
  echo "Error: Password must be at least 12 characters." >&2
  exit 1
fi

keytool -genkeypair -v \
  -keystore "$NEW_KEYSTORE" \
  -alias "$ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -storepass "$PASS" \
  -keypass "$PASS" \
  -dname "CN=GameDialer, O=GameDialer, C=IN"

cat > "$ROOT_DIR/keystore.properties" <<EOF
storeFile=$NEW_KEYSTORE
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
EOF

echo "Updated $ROOT_DIR/keystore.properties (git-ignored)."
echo "New certificate fingerprints (add SHA-1 / SHA-256 to Firebase & Google Cloud API Key restrictions):"
keytool -list -v -keystore "$NEW_KEYSTORE" -storepass "$PASS" -alias "$ALIAS" | grep -E "SHA1:|SHA256:"
