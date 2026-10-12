#!/usr/bin/env python3
"""Create a client-demo exam/assessment and register N candidates.

Dependency-free (stdlib only). Talks to the running chalknboard backend over /api/v1.

Two modes:
  * interactive (default) - create + publish the exam, register N candidates, print the
    candidate invite links and leave the exam LIVE so a client can attempt it in the browser.
  * --simulate            - additionally auto-answer every candidate with varied skill, then
    force-close so the rank list / reports are populated for a results demo.

Examples:
  python3 create_demo_exam.py --candidates 20
  python3 create_demo_exam.py --candidates 50 --simulate --name "Client Demo - Algebra"
  python3 create_demo_exam.py --candidates 5 --questions my_bank.json --umbrella-secs 900
"""
import argparse
import json
import random
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

# The default question bank mirrors docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md §5.
DEFAULT_BANK = [
    {"text": "What is 2 + 2?", "type": "MCQ_SINGLE", "timeLimitSecs": 60, "marksOverride": None,
     "options": [("A", "3", False), ("B", "4", True), ("C", "5", False), ("D", "6", False)]},
    {"text": "What is the capital of Germany?", "type": "MCQ_SINGLE", "timeLimitSecs": 60, "marksOverride": None,
     "options": [("A", "Paris", False), ("B", "Rome", False), ("C", "Berlin", True), ("D", "Madrid", False)]},
    {"text": "The sky is blue during a clear day.", "type": "TRUE_FALSE", "timeLimitSecs": 30, "marksOverride": None,
     "options": [("A", "True", True), ("B", "False", False)]},
    {"text": "Which of the following are even numbers?", "type": "MCQ_MULTI", "timeLimitSecs": 90, "marksOverride": None,
     "options": [("A", "2", True), ("B", "3", False), ("C", "4", True), ("D", "5", False)]},
    {"text": "Which is a prime number?", "type": "MCQ_SINGLE", "timeLimitSecs": 60, "marksOverride": 2,
     "options": [("A", "4", False), ("B", "6", False), ("C", "8", False), ("D", "7", True)]},
    {"text": "Which of the following are programming languages?", "type": "MCQ_MULTI", "timeLimitSecs": 120, "marksOverride": 2,
     "options": [("A", "Java", True), ("B", "Python", True), ("C", "HTML", False), ("D", "HTTP", False)]},
    {"text": "The Earth is the largest planet in the solar system.", "type": "TRUE_FALSE", "timeLimitSecs": 30, "marksOverride": None,
     "options": [("A", "True", False), ("B", "False", True)]},
    {"text": "Which is the smallest prime number?", "type": "MCQ_SINGLE", "timeLimitSecs": 45, "marksOverride": None,
     "options": [("A", "2", True), ("B", "1", False), ("C", "0", False)]},
    {"text": "Which of the following are prime numbers?", "type": "MCQ_MULTI", "timeLimitSecs": 120, "marksOverride": None,
     "options": [("A", "4", False), ("B", "2", True), ("C", "3", True), ("D", "5", True)]},
    {"text": "What is 3 x 3?", "type": "MCQ_SINGLE", "timeLimitSecs": 60, "marksOverride": None,
     "options": [("A", "6", False), ("B", "9", True), ("C", "12", False), ("D", "15", False)]},
]

FIRST_NAMES = ["Asha", "Bilal", "Chen", "Dia", "Ethan", "Fatima", "Gita", "Hassan", "Ira", "Jae",
               "Karan", "Lina", "Maya", "Noor", "Omar", "Priya", "Quinn", "Ravi", "Sara", "Tara",
               "Uma", "Vikram", "Wendy", "Xin", "Yara", "Zane"]
LAST_NAMES = ["Rao", "Khan", "Wei", "Patel", "Singh", "Nair", "Mehta", "Shah", "Iyer", "Das",
              "Kaur", "Roy", "Bose", "Gupta", "Reddy", "Menon", "Joshi", "Chopra", "Verma", "Kapoor"]


class Api:
    def __init__(self, base_url, tenant, timeout=20):
        self.base_url = base_url.rstrip("/")
        self.tenant = tenant
        self.timeout = timeout
        self.token = None

    def call(self, method, path, body=None, token=None):
        data = json.dumps(body).encode() if body is not None else None
        headers = {"Content-Type": "application/json"}
        if self.tenant:
            headers["X-Tenant-Subdomain"] = self.tenant
        if token or self.token:
            headers["Authorization"] = "Bearer " + (token or self.token)
        req = urllib.request.Request(self.base_url + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                raw = resp.read().decode()
                return resp.status, (json.loads(raw) if raw else None)
        except urllib.error.HTTPError as exc:
            raise RuntimeError(f"{method} {path} -> {exc.code}: {exc.read().decode()}") from None

    def login(self, email, password):
        _, body = self.call("POST", "/api/v1/auth/login", {"email": email, "password": password})
        self.token = body["accessToken"]

    def reachable(self):
        """True if the backend answers at all (any HTTP status means it is up)."""
        req = urllib.request.Request(self.base_url + "/actuator/health")
        try:
            with urllib.request.urlopen(req, timeout=5) as resp:
                return resp.status == 200
        except urllib.error.HTTPError:
            return True
        except urllib.error.URLError:
            return False


def load_bank(path):
    if not path:
        return DEFAULT_BANK
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    bank = []
    for item in data:
        options = [(o["label"], o["text"], bool(o["correct"])) for o in item["options"]]
        bank.append({"text": item["text"], "type": item["type"], "timeLimitSecs": item["timeLimitSecs"],
                     "marksOverride": item.get("marksOverride"), "options": options})
    return bank


def candidate_name(index):
    first = FIRST_NAMES[index % len(FIRST_NAMES)]
    last = LAST_NAMES[(index // len(FIRST_NAMES)) % len(LAST_NAMES)]
    return first, last


def simulate_answer(question, accuracy, rng):
    """Return selected labels for one question. Multi-select may get partial credit."""
    correct = [label for label, _, ok in question["options"] if ok]
    wrong = [label for label, _, ok in question["options"] if not ok]
    if question["type"] == "MCQ_MULTI":
        if rng.random() < accuracy:
            if rng.random() < 0.25 and len(correct) > 2:  # occasional partial (some correct missed)
                return sorted(rng.sample(correct, len(correct) - 1))
            return sorted(correct)
        if wrong and rng.random() < 0.5:  # mix a wrong pick in
            subset = rng.sample(correct, max(1, len(correct) - 1)) if len(correct) > 1 else []
            return sorted(subset + [rng.choice(wrong)])
        return sorted(rng.sample([label for label, _, _ in question["options"]],
                                 rng.randint(1, len(question["options"])))) or [correct[0]]
    if rng.random() < accuracy and correct:
        return [correct[0]]
    return [rng.choice(wrong)] if wrong else [correct[0]]


def wait_for_exam(api, exam_id, predicate, timeout_s):
    deadline = time.time() + timeout_s
    last = None
    while time.time() < deadline:
        _, last = api.call("GET", f"/api/v1/exams/{exam_id}")
        if predicate(last):
            return last
        time.sleep(2)
    return last


def wait_for_results(api, exam_id, timeout_s=60):
    """Results are computed asynchronously after the exam closes; poll until available."""
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        try:
            _, summary = api.call("GET", f"/api/v1/exams/{exam_id}/reports/summary")
            return summary
        except RuntimeError as exc:
            if "RESULTS_NOT_COMPUTED" not in str(exc):
                raise
            time.sleep(2)
    raise RuntimeError(f"Results for {exam_id} were not computed within {timeout_s}s")


def build_parser():
    parser = argparse.ArgumentParser(description="Create a demo exam with N candidates for a client demo.")
    parser.add_argument("--candidates", type=int, default=10, help="number of candidates to register (default 10)")
    parser.add_argument("--name", default=None, help="exam name (default: auto-generated with a timestamp)")
    parser.add_argument("--questions", default=None, help="optional JSON question bank (see script docstring)")
    parser.add_argument("--simulate", action="store_true", help="auto-answer every candidate, then force-close")
    parser.add_argument("--keep-live", action="store_true", help="with --simulate, do not force-close at the end")
    parser.add_argument("--accuracy-min", type=float, default=0.35, help="simulated low accuracy (default 0.35)")
    parser.add_argument("--accuracy-max", type=float, default=0.95, help="simulated high accuracy (default 0.95)")
    parser.add_argument("--seed", type=int, default=None, help="seed the simulator for reproducible scores")
    parser.add_argument("--window-minutes", type=int, default=120, help="exam window length (default 120)")
    parser.add_argument("--umbrella-secs", type=int, default=1800, help="per-candidate umbrella timer (default 1800)")
    parser.add_argument("--start-in-secs", type=int, default=8, help="delay before the window opens (default 8)")
    parser.add_argument("--base-url", default="http://localhost:8080", help="backend base url")
    parser.add_argument("--tenant", default="stxaviers", help="institution subdomain")
    parser.add_argument("--admin-email", default="admin@stxaviers.edu")
    parser.add_argument("--admin-password", default="changeme123")
    parser.add_argument("--exam-base-url", default="http://localhost:3000", help="frontend url used in invite links")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    rng = random.Random(args.seed)
    bank = load_bank(args.questions)
    api = Api(args.base_url, args.tenant)

    if not api.reachable():
        print(
            f"Backend not reachable at {api.base_url}.\n"
            "Start the stack first, from the repository root:\n\n"
            "  docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build\n\n"
            "Wait until 'docker compose --env-file docker/.env -f docker-compose.oap.yml ps'\n"
            "shows oap-backend as healthy (curl http://localhost:8080/actuator/health -> UP).\n"
            "If docker/.env is missing, create it from docker/.env.example (base64-encoded RSA keys).",
            file=sys.stderr,
        )
        return 2

    name = args.name or f"Client Demo {datetime.now(timezone.utc):%Y-%m-%d %H:%M}"
    api.login(args.admin_email, args.admin_password)

    now = datetime.now(timezone.utc)
    start = (now + timedelta(seconds=args.start_in_secs)).isoformat().replace("+00:00", "Z")
    end = (now + timedelta(minutes=args.window_minutes)).isoformat().replace("+00:00", "Z")
    config = {"umbrellaDurationSecs": args.umbrella_secs, "defaultQuestionSecs": 120, "marksPerCorrect": 1,
              "showScoreToCandidate": True, "showCorrectAnswers": True, "randomizeQuestions": False,
              "randomizeOptions": False, "allowRecovery": False, "maxRecoveryAttempts": 1,
              "graceWindowSecs": 300, "disconnectTimeoutSecs": 120, "sendReminder": False}
    _, exam = api.call("POST", "/api/v1/exams", {"name": name, "examType": "MOCK",
                       "instructions": "Demo assessment. Answer every question, then submit.",
                       "config": config, "window": {"startAt": start, "endAt": end}})
    exam_id = exam["id"]

    for question in bank:
        payload = {"text": question["text"], "type": question["type"],
                   "options": [{"label": label, "text": text, "correct": correct}
                               for label, text, correct in question["options"]],
                   "timeLimitSecs": question["timeLimitSecs"], "marksOverride": question["marksOverride"]}
        _, created = api.call("POST", f"/api/v1/exams/{exam_id}/questions", payload)
        question["id"] = created["id"]

    candidates = []
    for index in range(args.candidates):
        first, last = candidate_name(index)
        email = f"demo{index + 1:03d}@example.com"
        _, created = api.call("POST", f"/api/v1/exams/{exam_id}/candidates",
                              {"firstName": first, "lastName": last, "email": email,
                               "rollNumber": f"DEMO-{index + 1:03d}", "section": chr(ord('A') + index % 4)})
        candidates.append({"email": email, "name": f"{first} {last}", "id": created["id"]})

    api.call("POST", f"/api/v1/exams/{exam_id}/publish")
    print(f"Created exam {exam_id} '{name}' with {len(bank)} questions and {args.candidates} candidates.")

    tokens = {}
    deadline = time.time() + 60
    while time.time() < deadline:
        _, rows = api.call("GET", f"/api/v1/exams/{exam_id}/candidates")
        tokens = {row["email"]: row.get("inviteToken") for row in rows}
        if all(tokens.get(c["email"]) for c in candidates):
            break
        time.sleep(1)

    wait_for_exam(api, exam_id, lambda e: e["status"] == "LIVE", 120)
    print(f"Exam is LIVE. Window ends {end}.\n")

    print("ADMIN  " + f"{args.exam_base_url}/admin/login  ({args.tenant} / {args.admin_email} / ******)")
    print("CANDIDATES (open the link, then type the matching email):")
    for candidate in candidates:
        token = tokens.get(candidate["email"])
        link = f"{args.exam_base_url}/invite?token={token}&examId={exam_id}"
        print(f"  {candidate['name']:16} {candidate['email']:20} {link}")

    if not args.simulate:
        print("\nLeave the exam LIVE for the client to attempt, then force-close to publish results:")
        print(f"  POST {args.base_url}/api/v1/exams/{exam_id}/force-close   (as admin)")
        return 0

    print("\nSimulating attempts...")
    for candidate in candidates:
        accuracy = rng.uniform(args.accuracy_min, args.accuracy_max)
        creds = {"inviteToken": tokens[candidate["email"]], "email": candidate["email"], "examId": exam_id}
        api.call("POST", "/api/v1/sessions/verify", creds)
        _, started = api.call("POST", "/api/v1/sessions/start", creds)
        session_id, cand_token = started["sessionId"], started["token"]
        for question in bank:
            selected = simulate_answer(question, accuracy, rng)
            api.call("POST", f"/api/v1/sessions/{session_id}/answers",
                     {"questionId": question["id"], "selectedOptions": selected, "timeTakenMs": rng.randint(1500, 20000)},
                     token=cand_token)

    if not args.keep_live:
        api.call("POST", f"/api/v1/exams/{exam_id}/force-close")
        wait_for_exam(api, exam_id, lambda e: e["status"] == "COMPLETED", 60)
        summary = wait_for_results(api, exam_id)
        _, ranklist = api.call("GET", f"/api/v1/exams/{exam_id}/reports/ranklist?page=0&size={max(10, len(candidates))}")
        print(f"\nResults computed: {summary['totalCompleted']} completed, "
              f"avg {summary['avgScore']}, high {summary['highestScore']}, low {summary['lowestScore']}.")
        print("Top ranks:")
        for row in ranklist["items"][:10]:
            print(f"  {row['rank']:>3}. {row['candidateName']:16} {row['totalScore']:>6}  ({row['percentage']}%)")

    print(f"\nExam {exam_id}: open {args.exam_base_url}/admin (Reports tab) to present the dashboard.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
