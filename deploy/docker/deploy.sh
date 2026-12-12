#!/usr/bin/env bash
set -euo pipefail

ENV_NAME="${1:-dev}"
ACTION="${2:-up}"

if [[ ! "$ENV_NAME" =~ ^(dev|test|prod)$ ]]; then
  echo "Usage: $0 <dev|test|prod> [up|down|ps|logs]"
  exit 1
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
ENV_FILE="$SCRIPT_DIR/.env.$ENV_NAME"
EXAMPLE_FILE="$SCRIPT_DIR/.env.$ENV_NAME.example"

if [[ ! -f "$ENV_FILE" ]]; then
  cp "$EXAMPLE_FILE" "$ENV_FILE"
  echo "Created $ENV_FILE from template. Update secrets before production use."
fi

COMPOSE_CMD=(
  docker compose
  --project-name "ai-learning-${ENV_NAME}"
  --env-file "$ENV_FILE"
  -f "$ROOT_DIR/docker-compose.yml"
  -f "$ROOT_DIR/docker-compose.${ENV_NAME}.yml"
)

case "$ACTION" in
  up)   "${COMPOSE_CMD[@]}" up -d --build ;;
  down) "${COMPOSE_CMD[@]}" down ;;
  ps)   "${COMPOSE_CMD[@]}" ps ;;
  logs) "${COMPOSE_CMD[@]}" logs -f ;;
  *)
    echo "Unknown action: $ACTION (expected up|down|ps|logs)"
    exit 1
    ;;
esac
