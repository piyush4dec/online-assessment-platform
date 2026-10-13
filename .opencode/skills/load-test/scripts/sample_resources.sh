#!/usr/bin/env bash
# Sample per-container memory/CPU to a log for the duration of a load test.
# Usage: sample_resources.sh [logfile] [duration_seconds] [interval_seconds]
set -euo pipefail

LOG="${1:-/tmp/loadtest-stats.log}"
DUR="${2:-900}"
INT="${3:-5}"
CONTAINERS=(oap-backend oap-frontend oap-db oap-redis)

: > "$LOG"
end=$((SECONDS + DUR))
while [ "$SECONDS" -lt "$end" ]; do
  printf 't=%ss ' "$SECONDS" >> "$LOG"
  docker stats --no-stream --format '{{.Name}} mem={{.MemUsage}} cpu={{.CPUPerc}}' "${CONTAINERS[@]}" 2>/dev/null \
    | tr '\n' '|' >> "$LOG"
  echo >> "$LOG"
  sleep "$INT"
done
echo "wrote $LOG"
