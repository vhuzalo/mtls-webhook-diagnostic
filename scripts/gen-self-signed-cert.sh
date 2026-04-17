#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CERT_DIR="$ROOT_DIR/nginx/certs"
COMMON_NAME="${1:-localhost}"
CERT_SAN="${CERT_SAN:-DNS:${COMMON_NAME},DNS:localhost,IP:127.0.0.1}"
TEMP_CONFIG="$(mktemp)"

mkdir -p "$CERT_DIR"

cat > "$TEMP_CONFIG" <<EOF
[req]
distinguished_name=req_distinguished_name
x509_extensions=v3_req
prompt=no

[req_distinguished_name]
CN=${COMMON_NAME}
O=mtls-webhook-diagnostic

[v3_req]
subjectAltName=${CERT_SAN}
keyUsage=digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
EOF

openssl req -x509 -nodes -newkey rsa:2048 \
    -keyout "$CERT_DIR/tls.key" \
    -out "$CERT_DIR/tls.crt" \
    -days 365 \
    -config "$TEMP_CONFIG" \
    -extensions v3_req

rm -f "$TEMP_CONFIG"

echo "Certificado self-signed criado em:"
echo "  $CERT_DIR/tls.crt"
echo "  $CERT_DIR/tls.key"
