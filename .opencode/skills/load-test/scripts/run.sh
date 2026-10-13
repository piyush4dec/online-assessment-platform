#!/usr/bin/env bash
# One-shot load test: stack up -> raise limits -> seed exam+candidates -> smoke -> full run -> restore.
# Usage: VUS=20000 CANDIDATES=20000 ./run.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SKILL_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd)"

COMPOSE=(docker compose --env-file docker/.env -f docker-compose.oap.yml)
OVERRIDE=(-f "$SCRIPT_DIR/docker-compose.loadtest.yml")

VUS="${VUS:-20000}"
CANDIDATES="${CANDIDATES:-$VUS}"
MAXDURATION="${MAXDURATION:-15m}"
TOKENS="${TOKENS:-/tmp/loadtest-candidates.json}"
STATS="${STATS:-/tmp/loadtest-stats.log}"
SETUP_LOG="${SETUP_LOG:-/tmp/loadtest-setup.log}"

cd "$ROOT"

echo "== 1/5 stack up =="
"${COMPOSE[@]}" up -d
"${COMPOSE[@]}" ps

echo "== 2/5 raise rate limits =="
"${COMPOSE[@]}" "${OVERRIDE[@]}" up -d backend
for _ in $(seq 1 60); do
  code=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/actuator/health || true)
  [ "$code" = "200" ] && break
  sleep 2
done

echo "== 3/5 seed exam + $CANDIDATES candidates =="
python3 "$SKILL_DIR/scripts/setup_exam.py" --candidates "$CANDIDATES" --out "$TOKENS" | tee "$SETUP_LOG"
EXAM_ID="$(grep -o 'EXAM_ID=.*' "$SETUP_LOG" | cut -d= -f2)"

echo "== 4/5 smoke (100 VUs) =="
EXAM_ID="$EXAM_ID" CANDIDATES_FILE="$TOKENS" VUS=100 MAXDURATION=3m k6 run "$SKILL_DIR/scripts/exam.js"

echo "== 5/5 full run ($VUS VUs) + resource sampling =="
"$SCRIPT_DIR/sample_resources.sh" "$STATS" "${STATS_SECS:-600}" 5 &
SAMPLER=$!
EXAM_ID="$EXAM_ID" CANDIDATES_FILE="$TOKENS" VUS="$VUS" MAXDURATION="$MAXDURATION" \
  k6 run --summary-export=/tmp/loadtest-summary.json "$SKILL_DIR/scripts/exam.js" || true

echo "== restore normal backend config =="
kill "$SAMPLER" 2>/dev/null || true
"${COMPOSE[@]}" up -d backend
echo "done. tokens=$TOKENS stats=$STATS summary=/tmp/loadtest-summary.json"
