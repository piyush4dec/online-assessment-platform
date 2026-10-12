"""Executable oracle for docs/MVP1_Persona_Usage_Guide_and_Sample_Test.md.

Seeds the 10-question / 3-candidate sample test, replays each answer sheet (Bilal and Chen
deliberately leave questions blank), force-closes the exam, then asserts every value in the
document's sections 6.1-6.4. Validated against the running `oap` stack: 26 passed, 0 failed.

Run:  python3 docker/oap_sample_test.py
"""
import json
import time
import urllib.request
import urllib.error
from datetime import datetime, timedelta, timezone

BASE = "http://localhost:8080"
TENANT = "stxaviers"
ADMIN_EMAIL = "admin@stxaviers.edu"
ADMIN_PASSWORD = "changeme123"

PASS, FAIL = [], []


def call(method, path, body=None, token=None, expect=None, tenant=TENANT):
    url = BASE + path
    data = json.dumps(body).encode() if body is not None else None
    headers = {"Content-Type": "application/json"}
    if tenant:
        headers["X-Tenant-Subdomain"] = tenant
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            raw = resp.read().decode()
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        if expect is not None and e.code == expect:
            return e.code, raw
        raise RuntimeError(f"{method} {path} -> {e.code}: {raw}")


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(("  PASS  " if ok else "  FAIL  ") + name + (f"  {detail}" if detail else ""))


def num(x):
    return float(x) if x is not None else None


QUESTIONS = [
    ("What is 2 + 2?", "MCQ_SINGLE", ["3", "4", "5", "6"], ["B"], 60, 1),
    ("What is the capital of Germany?", "MCQ_SINGLE", ["Paris", "Rome", "Berlin", "Madrid"], ["C"], 60, 1),
    ("The sky is blue during a clear day.", "TRUE_FALSE", ["True", "False"], ["A"], 30, 1),
    ("Which of the following are even numbers?", "MCQ_MULTI", ["2", "3", "4", "5"], ["A", "C"], 90, 1),
    ("Which is a prime number?", "MCQ_SINGLE", ["4", "6", "8", "7"], ["D"], 60, 2),
    ("Which of the following are programming languages?", "MCQ_MULTI", ["Java", "Python", "HTML", "HTTP"], ["A", "B"], 120, 2),
    ("The Earth is the largest planet in the solar system.", "TRUE_FALSE", ["True", "False"], ["B"], 30, 1),
    ("Which is the smallest prime number?", "MCQ_SINGLE", ["2", "1", "0"], ["A"], 45, 1),
    ("Which of the following are prime numbers?", "MCQ_MULTI", ["4", "2", "3", "5"], ["B", "C", "D"], 120, 1),
    ("What is 3 x 3?", "MCQ_SINGLE", ["6", "9", "12", "15"], ["B"], 60, 1),
]
LABELS = "ABCDEF"

# candidate -> {question_index: selected_labels}; missing index = unanswered
SHEETS = {
    "asha@example.com": {0: ["B"], 1: ["C"], 2: ["A"], 3: ["A", "C"], 4: ["D"], 5: ["A", "B"],
                         6: ["B"], 7: ["A"], 8: ["B", "C", "D"], 9: ["B"]},
    "bilal@example.com": {0: ["B"], 1: ["A"], 2: ["A"], 3: ["A"], 4: ["D"], 5: ["A", "B"],
                          6: ["A"], 8: ["B", "D"], 9: ["C"]},
    "chen@example.com": {0: ["C"], 1: ["C"], 2: ["B"], 3: ["B", "D"], 4: ["A"], 5: ["C", "D"],
                         6: ["B"], 8: ["A"]},
}
CANDIDATES = [("Asha", "Rao", "asha@example.com", "CS-01", "A"),
              ("Bilal", "Khan", "bilal@example.com", "CS-02", "B"),
              ("Chen", "Wei", "chen@example.com", "CS-03", "A")]

EXPECT_RESULT = {
    "asha@example.com": dict(total=17, pct=100.00, correct=10, incorrect=0, unanswered=0, rank=1, pctl=66.67),
    "bilal@example.com": dict(total=11, pct=64.71, correct=6, incorrect=3, unanswered=1, rank=2, pctl=33.33),
    "chen@example.com": dict(total=2, pct=11.76, correct=2, incorrect=6, unanswered=2, rank=3, pctl=0.00),
}
EXPECT_ANALYSIS = [
    (2, 1, 0, 66.67), (2, 1, 0, 66.67), (2, 1, 0, 66.67), (2, 1, 0, 66.67), (2, 1, 0, 66.67),
    (2, 1, 0, 66.67), (2, 1, 0, 66.67), (1, 0, 2, 100.00), (2, 1, 0, 66.67), (1, 1, 1, 50.00),
]


def main():
    print("== login ==")
    _, login = call("POST", "/api/v1/auth/login", {"email": ADMIN_EMAIL, "password": ADMIN_PASSWORD})
    token = login["accessToken"]

    print("== create exam ==")
    now = datetime.now(timezone.utc)
    start = (now + timedelta(seconds=8)).isoformat().replace("+00:00", "Z")
    end = (now + timedelta(minutes=45)).isoformat().replace("+00:00", "Z")
    config = dict(umbrellaDurationSecs=1800, defaultQuestionSecs=120, marksPerCorrect=1,
                  showScoreToCandidate=True, showCorrectAnswers=True, randomizeQuestions=False,
                  randomizeOptions=False, allowRecovery=False, maxRecoveryAttempts=1,
                  graceWindowSecs=300, disconnectTimeoutSecs=120, sendReminder=False)
    _, exam = call("POST", "/api/v1/exams", {"name": "MVP1 Sample Assessment", "examType": "MOCK",
                   "instructions": "Sample validation test.", "config": config,
                   "window": {"startAt": start, "endAt": end}}, token)
    exam_id = exam["id"]

    print("== add 10 questions ==")
    qids = []
    for text, qtype, opts, correct, tls, marks in QUESTIONS:
        options = [{"label": LABELS[i], "text": opts[i], "correct": LABELS[i] in correct}
                   for i in range(len(opts))]
        body = {"text": text, "type": qtype, "options": options, "timeLimitSecs": tls,
                "marksOverride": (None if marks == 1 else marks)}
        _, q = call("POST", f"/api/v1/exams/{exam_id}/questions", body, token)
        qids.append(q["id"])
    check("10 questions added in order", len(qids) == 10)

    print("== add 3 candidates ==")
    for first, last, email, roll, sec in CANDIDATES:
        call("POST", f"/api/v1/exams/{exam_id}/candidates",
             {"firstName": first, "lastName": last, "email": email, "rollNumber": roll, "section": sec}, token)

    print("== publish ==")
    call("POST", f"/api/v1/exams/{exam_id}/publish", token=token, expect=200)

    print("== collect invite tokens ==")
    tokens = {}
    for _ in range(30):
        _, cands = call("GET", f"/api/v1/exams/{exam_id}/candidates", token=token)
        tokens = {c["email"]: c.get("inviteToken") for c in cands}
        if all(tokens.get(e) for _, _, e, _, _ in CANDIDATES):
            break
        time.sleep(1)

    print("== wait LIVE ==")
    for _ in range(30):
        _, e = call("GET", f"/api/v1/exams/{exam_id}", token=token)
        if e["status"] == "LIVE":
            break
        time.sleep(5)
    check("exam LIVE", e["status"] == "LIVE", e["status"])

    print("== run attempts ==")
    sessions = {}
    for _, _, email, _, _ in CANDIDATES:
        creds = {"inviteToken": tokens[email], "email": email, "examId": exam_id}
        call("POST", "/api/v1/sessions/verify", creds)
        _, started = call("POST", "/api/v1/sessions/start", creds)
        sid, ctok = started["sessionId"], started["token"]
        sessions[email] = (sid, ctok)
        for idx in sorted(SHEETS[email]):
            sel = SHEETS[email][idx]
            call("POST", f"/api/v1/sessions/{sid}/answers",
                 {"questionId": qids[idx], "selectedOptions": sel, "timeTakenMs": 1000}, ctok)

    print("== force-close ==")
    call("POST", f"/api/v1/exams/{exam_id}/force-close", token=token)

    print("== verify candidate results ==")
    for _, _, email, _, _ in CANDIDATES:
        sid, ctok = sessions[email]
        res = None
        for _ in range(30):
            try:
                st, res = call("GET", f"/api/v1/sessions/{sid}/result", token=ctok)
                if st == 200:
                    break
            except RuntimeError:
                pass
            time.sleep(1)
        exp = EXPECT_RESULT[email]
        label = email.split("@")[0]
        check(f"{label}: total {exp['total']}", num(res["totalScore"]) == exp["total"], f"got {res['totalScore']}")
        check(f"{label}: percentage {exp['pct']}", num(res["percentage"]) == exp["pct"], f"got {res['percentage']}")
        check(f"{label}: breakdown {exp['correct']}-{exp['incorrect']}-{exp['unanswered']}",
              (res["correctCount"], res["incorrectCount"], res["unansweredCount"])
              == (exp["correct"], exp["incorrect"], exp["unanswered"]),
              f"got {res['correctCount']}-{res['incorrectCount']}-{res['unansweredCount']}")
        check(f"{label}: rank {exp['rank']}", res["rank"] == exp["rank"], f"got {res['rank']}")
        check(f"{label}: percentile {exp['pctl']}", num(res["percentile"]) == exp["pctl"], f"got {res['percentile']}")

    print("== verify summary ==")
    _, s = call("GET", f"/api/v1/exams/{exam_id}/reports/summary", token=token)
    check("summary registered=3", s["totalRegistered"] == 3, s["totalRegistered"])
    check("summary started=3", s["totalStarted"] == 3, s["totalStarted"])
    check("summary completed=3", s["totalCompleted"] == 3, s["totalCompleted"])
    check("summary notStarted=0", s["totalNotStarted"] == 0, s["totalNotStarted"])
    check("summary avg=10.00", num(s["avgScore"]) == 10.00, s["avgScore"])
    check("summary highest=17", num(s["highestScore"]) == 17, s["highestScore"])
    check("summary lowest=2", num(s["lowestScore"]) == 2, s["lowestScore"])

    print("== verify ranklist ==")
    _, rl = call("GET", f"/api/v1/exams/{exam_id}/reports/ranklist?page=0&size=20", token=token)
    order = [(r["rank"], r["candidateName"], num(r["totalScore"]), num(r["percentage"]), num(r["percentile"]))
             for r in rl["items"]]
    expected_order = [(1, "Asha Rao", 17.0, 100.00, 66.67), (2, "Bilal Khan", 11.0, 64.71, 33.33),
                      (3, "Chen Wei", 2.0, 11.76, 0.00)]
    check("ranklist order/values", order == expected_order, f"got {order}")

    print("== verify question analysis ==")
    _, qa = call("GET", f"/api/v1/exams/{exam_id}/reports/questions", token=token)
    got = [(q["correctCount"], q["incorrectCount"], q["unansweredCount"], num(q["accuracy"])) for q in qa]
    check("question analysis matches", got == EXPECT_ANALYSIS, f"got {got}")

    print("\n=======================================")
    print(f"RESULT: {len(PASS)} passed, {len(FAIL)} failed")
    if FAIL:
        print("Failures: " + ", ".join(FAIL))
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
