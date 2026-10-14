#!/usr/bin/env python3
"""Stand up one LIVE exam with N candidates for a k6 load test (stdlib only).

Creates an exam with a small MCQ bank, bulk-inserts N candidates directly into Postgres
(invite_token = gen_random_uuid()::text, matching the app's format), publishes it, waits for LIVE,
and writes a candidate token file ({token,email}) for scripts/exam.js.

Usage:
  python3 setup_exam.py --candidates 20000
  python3 setup_exam.py --candidates 500 --out /tmp/cands.json --base-url http://backend:8080
"""
import argparse
import json
import subprocess
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

BANK = [
    {"text": "What is 2 + 2?", "type": "MCQ_SINGLE", "timeLimitSecs": 300, "marksOverride": None,
     "options": [("A", "3", False), ("B", "4", True), ("C", "5", False), ("D", "6", False)]},
    {"text": "What is the capital of Germany?", "type": "MCQ_SINGLE", "timeLimitSecs": 300, "marksOverride": None,
     "options": [("A", "Paris", False), ("B", "Rome", False), ("C", "Berlin", True), ("D", "Madrid", False)]},
    {"text": "The sky is blue during a clear day.", "type": "TRUE_FALSE", "timeLimitSecs": 300, "marksOverride": None,
     "options": [("A", "True", True), ("B", "False", False)]},
    {"text": "Which of the following are even numbers?", "type": "MCQ_MULTI", "timeLimitSecs": 300, "marksOverride": None,
     "options": [("A", "2", True), ("B", "3", False), ("C", "4", True), ("D", "5", False)]},
    {"text": "Which is a prime number?", "type": "MCQ_SINGLE", "timeLimitSecs": 300, "marksOverride": 2,
     "options": [("A", "4", False), ("B", "6", False), ("C", "8", False), ("D", "7", True)]},
]


def build_parser():
    p = argparse.ArgumentParser(description="Create a LIVE exam with N candidates for a k6 load test.")
    p.add_argument("--candidates", type=int, default=20000)
    p.add_argument("--out", default="loadtest-candidates.json", help="where to write {token,email} rows")
    p.add_argument("--base-url", default="http://localhost:8080")
    p.add_argument("--tenant", default="stxaviers")
    p.add_argument("--admin-email", default="admin@stxaviers.edu")
    p.add_argument("--admin-password", default="changeme123")
    p.add_argument("--db-container", default="oap-db")
    p.add_argument("--db-user", default="chalknboard")
    p.add_argument("--db-name", default="chalknboard")
    p.add_argument("--start-in-secs", type=int, default=30, help="window opens this many seconds out")
    p.add_argument("--window-minutes", type=int, default=180)
    p.add_argument("--umbrella-secs", type=int, default=3600)
    p.add_argument("--questions", default=None,
                   help="JSON bank file overriding BANK "
                        "(list of {text,type,timeLimitSecs,marksOverride,"
                        "options:[{label,text,correct}]})")
    return p


def main(argv=None):
    args = build_parser().parse_args(argv)
    bank = BANK
    if args.questions:
        with open(args.questions) as fh:
            raw = json.load(fh)
        bank = [{"text": q["text"], "type": q["type"],
                 "timeLimitSecs": q.get("timeLimitSecs", 300),
                 "marksOverride": q.get("marksOverride"),
                 "options": [(o["label"], o["text"], o["correct"]) for o in q["options"]]}
                for q in raw]
        print(f"custom bank: {len(bank)} questions from {args.questions}")
    db = ["docker", "exec", "-i", args.db_container, "psql", "-U", args.db_user, "-d", args.db_name]

    def call(method, path, body=None, token=None, timeout=30):
        data = json.dumps(body).encode() if body is not None else None
        headers = {"Content-Type": "application/json", "X-Tenant-Subdomain": args.tenant}
        if token:
            headers["Authorization"] = "Bearer " + token
        req = urllib.request.Request(args.base_url.rstrip("/") + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                raw = resp.read().decode()
                return resp.status, (json.loads(raw) if raw else None)
        except urllib.error.HTTPError as exc:
            raise RuntimeError(f"{method} {path} -> {exc.code}: {exc.read().decode()}") from None

    def psql(sql):
        out = subprocess.run(db + ["-t", "-A", "-F", ",", "-v", "ON_ERROR_STOP=1", "-c", sql],
                             capture_output=True, text=True)
        if out.returncode != 0:
            raise RuntimeError(out.stderr.strip())
        return out.stdout.strip()

    _, login = call("POST", "/api/v1/auth/login", {"email": args.admin_email, "password": args.admin_password})
    admin = login["accessToken"]
    print("admin login OK")

    now = datetime.now(timezone.utc)
    start = (now + timedelta(seconds=args.start_in_secs)).isoformat().replace("+00:00", "Z")
    end = (now + timedelta(minutes=args.window_minutes)).isoformat().replace("+00:00", "Z")
    config = {"umbrellaDurationSecs": args.umbrella_secs, "defaultQuestionSecs": 300, "marksPerCorrect": 1,
              "showScoreToCandidate": True, "showCorrectAnswers": True, "randomizeQuestions": False,
              "randomizeOptions": False, "allowRecovery": False, "maxRecoveryAttempts": 1,
              "graceWindowSecs": 300, "disconnectTimeoutSecs": 300, "sendReminder": False}
    _, exam = call("POST", "/api/v1/exams", {"name": f"Load Test {args.candidates}",
                   "examType": "MOCK", "instructions": "k6 load test", "config": config,
                   "window": {"startAt": start, "endAt": end}}, token=admin)
    exam_id = exam["id"]
    print("exam:", exam_id)

    for q in bank:
        payload = {"text": q["text"], "type": q["type"],
                   "options": [{"label": l, "text": t, "correct": c} for l, t, c in q["options"]],
                   "timeLimitSecs": q["timeLimitSecs"], "marksOverride": q["marksOverride"]}
        call("POST", f"/api/v1/exams/{exam_id}/questions", payload, token=admin)
    print(f"{len(bank)} questions added")

    inst = psql(f"SELECT institution_id FROM exams WHERE id='{exam_id}'")
    print(f"bulk-inserting {args.candidates} candidates...")
    psql(f"""
    INSERT INTO exam_candidates
      (institution_id, exam_id, first_name, last_name, email, roll_number, section, status, invite_token, created_at)
    SELECT '{inst}', '{exam_id}', 'Load', 'User',
           'loadtest' || lpad(g::text, 6, '0') || '@example.com',
           'LT-' || lpad(g::text, 6, '0'), 'A', 'REGISTERED', gen_random_uuid()::text, NOW()
    FROM generate_series(1, {args.candidates}) AS g
    ON CONFLICT (exam_id, email) DO NOTHING
    """)
    print("candidates in DB:", psql(f"SELECT count(*) FROM exam_candidates WHERE exam_id='{exam_id}'"))

    call("POST", f"/api/v1/exams/{exam_id}/publish", token=admin)
    print("published; waiting for LIVE...")
    deadline, status = time.time() + 300, None
    while time.time() < deadline:
        _, e = call("GET", f"/api/v1/exams/{exam_id}", token=admin)
        status = e["status"]
        if status == "LIVE":
            break
        time.sleep(3)
    print("exam status:", status)

    rows = psql(f"SELECT invite_token, email FROM exam_candidates WHERE exam_id='{exam_id}' "
                f"AND invite_token IS NOT NULL ORDER BY roll_number")
    cands = [{"token": line.split(",", 1)[0], "email": line.split(",", 1)[1]} for line in rows.splitlines()]
    with open(args.out, "w") as fh:
        json.dump(cands, fh)
    print(f"wrote {len(cands)} candidates -> {args.out}")
    print("EXAM_ID=" + exam_id)
    return 0


if __name__ == "__main__":
    sys.exit(main())
