#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"

if [[ ! -f "$ENV_FILE" ]]; then
    echo "Arquivo .env não encontrado em $ENV_FILE"
    echo "Copie .env.example para .env e ajuste as variáveis."
    exit 1
fi

compose() {
    docker compose --project-directory "$ROOT_DIR" --env-file "$ENV_FILE" "$@"
}

read_env() {
    local key="$1"
    grep -E "^${key}=" "$ENV_FILE" | tail -n 1 | cut -d'=' -f2-
}

ensure_directories() {
    mkdir -p \
        "$ROOT_DIR/nginx/logs" \
        "$ROOT_DIR/nginx/certs" \
        "$ROOT_DIR/nginx/client-ca" \
        "$ROOT_DIR/nginx/www" \
        "$ROOT_DIR/nginx/letsencrypt"
}

ensure_placeholder_client_ca() {
    local placeholder="$ROOT_DIR/nginx/client-ca/placeholder-client-ca.crt"
    if [[ -f "$placeholder" ]]; then
        return
    fi

    local temp_dir
    temp_dir="$(mktemp -d)"
    trap 'rm -rf "$temp_dir"' RETURN

    openssl req -x509 -newkey rsa:2048 -nodes \
        -keyout "$temp_dir/placeholder-ca.key" \
        -out "$placeholder" \
        -days 3650 \
        -subj "/CN=Placeholder Client CA/O=mtls-webhook-diagnostic" >/dev/null 2>&1
}

ensure_default_server_certificate() {
    local tls_cert_path
    tls_cert_path="$(read_env TLS_CERT_PATH)"
    local tls_key_path
    tls_key_path="$(read_env TLS_KEY_PATH)"

    if [[ "$tls_cert_path" == "/etc/nginx/certs/tls.crt" && "$tls_key_path" == "/etc/nginx/certs/tls.key" ]]; then
        if [[ ! -f "$ROOT_DIR/nginx/certs/tls.crt" || ! -f "$ROOT_DIR/nginx/certs/tls.key" ]]; then
            "$ROOT_DIR/scripts/gen-self-signed-cert.sh" "$(read_env SERVER_NAME)"
        fi
    fi
}

ensure_directories
ensure_placeholder_client_ca
ensure_default_server_certificate

compose up -d --build
compose ps
