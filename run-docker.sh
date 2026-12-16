#!/bin/sh
set -eu

usage() {
    echo "Usage: $0 {build|build_start|start|stop|purge|tail|on|off} [noqm]" >&2
}

if [ "$#" -eq 0 ]; then
    usage
    exit 0
fi

command=$1
mode=${2:-}
[ "$#" -le 2 ] || { usage; exit 2; }
case "$mode" in ''|noqm) ;; *) usage ;; esac
case "$command:$mode" in
    noqm:|logs:|build:|stop:|purge:|tail:|on:|off:|start:*|build_start:*) ;;
    *) usage; exit 2 ;;
esac

cd "$(dirname "$0")"

compose() {
    docker compose -f docker/docker-compose.postgres.yml "$@"
}

start() {
    if [ "$mode" = noqm ]; then
        compose stop quizmaker
        compose up -d --wait postgres
    else
        compose up --build -d
    fi
}

case "$command" in
    noqm) mode=noqm; start ;;
    build) compose build quizmaker ;;
    build_start) compose down; start; compose logs -f ;;
    start) start; compose logs -f ;;
    on) compose up --build -d --no-deps quizmaker ;;
    off) compose stop quizmaker ;;
    stop) compose down --remove-orphans ;;
    purge) compose down --volumes ;;
    tail|logs) compose logs -f ;;
esac
