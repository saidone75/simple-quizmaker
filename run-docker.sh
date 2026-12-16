#!/bin/sh
set -eu

cd "$(dirname "$0")"

compose() {
    docker compose -f docker/docker-compose.postgres.yml "$@"
}

case "${1:-}" in
    '') compose up --build -d ;;
    noqm)
        compose stop quizmaker
        compose up -d --wait postgres
        ;;
    stop) compose down ;;
    logs) compose logs -f ;;
    *) echo "Usage: $0 [noqm|stop|logs]" >&2; exit 2 ;;
esac
