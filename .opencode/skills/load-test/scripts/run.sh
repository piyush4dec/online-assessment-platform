#!/usr/bin/env bash
# One-shot load test: stack up + override -> seed exam+candidates -> smoke -> full run -> restore.
# The generator runs INSIDE the compose network (oap-net) to bypass the host's 16k-port ceiling.
# Usage: VUS=20000 CANDIDATES=20000 ./run.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SKILL_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ROOT="$(cd "$SCRIPT_DIR/../../../.." && pwd)"

COMPOSE=(docker compose --env-file docker/.env -f docker-compose.oap.yml)
OVERRIDE=(-f "$SCRIPT_DIR/docker-compose.loadtest.yml")
NET="${NET:-oap-net}"
K6_IMAGE="${K6_IMAGE:-grafana/k6:latest}"

VUS="${VUS:-20000}"
CANDIDATES="${CANDIDATES:-$VUS}"
MAXDURATION="${MAXDURATION:-15m}"
# Colima does NOT export /tmp -> keep the mount under $HOME.
WORKDIR="${WORKDIR:-$HOME/oap-loadtest}"
TOKENS="${TOKENS:-$WORKDIR/candidates.json}"
STATS="${STATS:-$WORKDIR/stats.log}"
SETUP_LOG="${SETUP_LOG:-$WORKDIR/setup.log}"

cd "$ROOT"
mkdir -p "$WORKDIR"
cp "$SCRIPT_DIR/exam.js" "$WORKDIR/exam.js"

echo "== 1/5 stack up + load-test override (rate limits + concurrency tuning) =="
"${COMPOSE[@]}" "${OVERRIDE[@]}" up -d db backend
"${COMPOSE[@]}" ps
for _ in $(seq 1 120); do
  code=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/actuator/health || true)
  [ "$code" = "200" ] && break
  sleep 2
done

echo "== 2/5 seed exam + $CANDIDATES candidates =="
python3 "$SKILL_DIR/scripts/setup_exam.py" --candidates "$CANDIDATES" --out "$TOKENS" | tee "$SETUP_LOG"
EXAM_ID="$(grep -o 'EXAM_ID=.*' "$SETUP_LOG" | tail -1 | cut -d= -f2)"

run_k6 () { # $1 = VUs, $2 = max duration; extra docker flags via K6_DOCKER
  local vus="$1" dur="$2"
  docker run --rm --network "$NET" -v "$WORKDIR":/scripts ${K6_DOCKER:-} \
    -e BASE=http://backend:8080 -e EXAM_ID="$EXAM_ID" -e CANDIDATES_FILE=/scripts/candidates.json \
    -e VUS="$vus" -e MAXDURATION="$dur" --ulimit nofile=1048576:1048576 \
    "$K6_IMAGE" run --summary-export=/scripts/summary.json /scripts/exam.js
}

echo "== 3/5 smoke (100 VUs, in-network) =="
run_k6 100 3m

echo "== 4/5 full run ($VUS VUs, in-network) + resource sampling =="
"$SCRIPT_DIR/sample_resources.sh" "$STATS" "${STATS_SECS:-900}" 5 &
SAMPLER=$!
# Cap the generator so it doesn't monopolise the VM (tune to the host).
K6_DOCKER="${K6_DOCKER:---cpus 4 --memory 8g}" run_k6 "$VUS" "$MAXDURATION" || true

echo "== 5/5 restore normal backend config =="
kill "$SAMPLER" 2>/dev/null || true
"${COMPOSE[@]}" up -d db backend
echo "done. tokens=$TOKENS stats=$STATS summary=$WORKDIR/summary.json"
