#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT_DIR/.env}"

if [[ ! -f "$ENV_FILE" ]]; then
    echo "Arquivo .env não encontrado em $ENV_FILE"
    exit 1
fi

docker compose --project-directory "$ROOT_DIR" --env-file "$ENV_FILE" up -d --build --force-recreate --remove-orphans
docker compose --project-directory "$ROOT_DIR" --env-file "$ENV_FILE" ps
