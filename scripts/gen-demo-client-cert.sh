#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUTPUT_DIR="$ROOT_DIR/examples/dev-client"
CLIENT_CA_DIR="$ROOT_DIR/nginx/client-ca"
TEMP_CONFIG="$(mktemp)"

mkdir -p "$OUTPUT_DIR" "$CLIENT_CA_DIR"

openssl req -x509 -newkey rsa:2048 -nodes \
    -keyout "$OUTPUT_DIR/ca.key" \
    -out "$OUTPUT_DIR/ca.crt" \
    -days 3650 \
    -subj "/CN=mtlsdiag-dev-client-ca/O=Local Test"

openssl req -newkey rsa:2048 -nodes \
    -keyout "$OUTPUT_DIR/client.key" \
    -out "$OUTPUT_DIR/client.csr" \
    -subj "/CN=local-test-client/O=Local Test"

cat > "$TEMP_CONFIG" <<EOF
basicConstraints=CA:FALSE
keyUsage=digitalSignature,keyEncipherment
extendedKeyUsage=clientAuth
subjectAltName=DNS:local-test-client
EOF

openssl x509 -req \
    -in "$OUTPUT_DIR/client.csr" \
    -CA "$OUTPUT_DIR/ca.crt" \
    -CAkey "$OUTPUT_DIR/ca.key" \
    -CAcreateserial \
    -out "$OUTPUT_DIR/client.crt" \
    -days 365 \
    -extfile "$TEMP_CONFIG"

cp "$OUTPUT_DIR/ca.crt" "$CLIENT_CA_DIR/dev-local-client-ca.crt"
rm -f "$TEMP_CONFIG"

echo "Certificados de teste criados em $OUTPUT_DIR"
echo "CA copiada para $CLIENT_CA_DIR/dev-local-client-ca.crt"
echo "Para validar o cliente local, ajuste no .env:"
echo "  MTLS_CLIENT_CA_PATH=/etc/nginx/client-ca/dev-local-client-ca.crt"
echo "  MTLS_VERIFY_CLIENT=optional"
