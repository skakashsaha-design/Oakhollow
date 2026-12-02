#!/usr/bin/env bash
set -euo pipefail

KEYSTORE_PATH="app/oakhollow-release.jks"
PROPS_PATH="keystore.properties"
STORE_PASS="${KEYSTORE_PASSWORD:-oakhollow123}"
KEY_PASS="${KEY_PASSWORD:-oakhollow123}"
ALIAS_NAME="${KEY_ALIAS:-oakhollow}"

if [ ! -f "$KEYSTORE_PATH" ]; then
  keytool -genkeypair \
    -v \
    -keystore "$KEYSTORE_PATH" \
    -storetype JKS \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -alias "$ALIAS_NAME" \
    -storepass "$STORE_PASS" \
    -keypass "$KEY_PASS" \
    -dname "CN=Oakhollow RPG, OU=Mobile, O=Oakhollow, L=Village, S=Woods, C=US"
  echo "Generated keystore at $KEYSTORE_PATH"
else
  echo "Keystore already exists at $KEYSTORE_PATH"
fi

cat > "$PROPS_PATH" <<EOF
storeFile=oakhollow-release.jks
storePassword=$STORE_PASS
keyAlias=$ALIAS_NAME
keyPassword=$KEY_PASS
EOF

echo "Wrote $PROPS_PATH"
