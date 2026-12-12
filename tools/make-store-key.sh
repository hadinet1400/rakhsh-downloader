#!/usr/bin/env bash
# Makes a private upload key for Myket / Bazaar and keeps it OUT of git.
#
#   ./tools/make-store-key.sh ~/rakhsh-upload.p12
#
# Then set the three GitHub secrets printed at the end. The workflow reads them
# before keystore.properties, so CI starts signing with this key and the
# committed demo key is ignored.
set -euo pipefail

OUT="${1:-$HOME/rakhsh-upload.p12}"
ALIAS="rakhsh"

if [[ -e "$OUT" ]]; then
  echo "Refusing to overwrite $OUT — move it away first." >&2
  exit 1
fi

PASS="$(openssl rand -base64 24 | tr -d '/+=' | cut -c1-24)"

openssl req -x509 -newkey rsa:4096 -sha256 -nodes -days 10950 \
  -keyout "${OUT%.p12}.key.pem" -out "${OUT%.p12}.cert.pem" \
  -subj "/C=IR/O=Rakhsh/CN=Rakhsh Download Manager" >/dev/null 2>&1

openssl pkcs12 -export \
  -in "${OUT%.p12}.cert.pem" -inkey "${OUT%.p12}.key.pem" \
  -name "$ALIAS" -out "$OUT" -passout "pass:$PASS"

chmod 600 "$OUT" "${OUT%.p12}.key.pem"

cat <<EOF

Upload key created: $OUT
Alias: $ALIAS

Keep this file and its password somewhere safe — losing them means you can
never update the app on Myket or Bazaar again.

GitHub → Settings → Secrets and variables → Actions:

  RAKHSH_STORE_PASSWORD = $PASS
  RAKHSH_KEY_PASSWORD   = $PASS
  RAKHSH_KEY_ALIAS      = $ALIAS

For a local release build, either export the same variables or copy the .p12
to signing/rakhsh-release.p12 and update keystore.properties (do not commit).
EOF
