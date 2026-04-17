#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"
TAIL_LINES="${TAIL_LINES:-200}"

if [[ ! -f "$ENV_FILE" ]]; then
    echo "Arquivo .env não encontrado em $ENV_FILE"
    exit 1
fi

if [[ $# -gt 0 ]]; then
    docker compose --project-directory "$ROOT_DIR" --env-file "$ENV_FILE" logs -f --tail "$TAIL_LINES" "$@"
else
    docker compose --project-directory "$ROOT_DIR" --env-file "$ENV_FILE" logs -f --tail "$TAIL_LINES" nginx backend
fi
