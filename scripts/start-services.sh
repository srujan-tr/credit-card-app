#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

mkdir -p "$ROOT_DIR/logs"

start_service() {
  local name="$1"
  local jar="$ROOT_DIR/$name/target/$name-1.0.0-SNAPSHOT.jar"
  local log="$ROOT_DIR/logs/$name.log"
  local pid_file="$ROOT_DIR/logs/$name.pid"

  if [[ -f "$pid_file" ]] && kill -0 "$(cat "$pid_file")" 2>/dev/null; then
    echo "$name already running (PID $(cat "$pid_file"))"
    return
  fi

  echo "Starting $name..."
  nohup java -jar "$jar" >"$log" 2>&1 &
  echo $! >"$pid_file"
}

wait_healthy() {
  local name="$1"
  local port="$2"
  for _ in $(seq 1 45); do
    if curl -sf "http://localhost:$port/actuator/health" | grep -q '"status":"UP"'; then
      echo "$name is UP on port $port"
      return 0
    fi
    sleep 1
  done
  echo "ERROR: $name failed to become healthy on port $port. Tail of logs/$name.log:"
  tail -n 40 "$ROOT_DIR/logs/$name.log" || true
  return 1
}

start_service credit-bureau-service
start_service credit-check-service
start_service notification-service
start_service credit-card-service

wait_healthy credit-bureau-service 8084
wait_healthy credit-check-service 8082
wait_healthy notification-service 8083
wait_healthy credit-card-service 8081
