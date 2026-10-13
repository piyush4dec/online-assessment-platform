import json
import time
import urllib.request
import urllib.error
from datetime import datetime, timedelta, timezone

BASE = "http://localhost:8080"
TENANT = "stxaviers"
ADMIN_EMAIL = "admin@stxaviers.edu"
ADMIN_PASSWORD = "changeme123"

PASS = []
FAIL = []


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
        with urllib.request.urlopen(req, timeout=15) as resp:
            raw = resp.read().decode()
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            parsed = json.loads(raw)
        except Exception:
            parsed = raw
        if expect is not None and e.code == expect:
            return e.code, parsed
        raise RuntimeError(f"{method} {path} -> {e.code}: {raw}")


def check(name, condition, detail=""):
    if condition:
        PASS.append(name)
        print(f"  PASS  {name} {detail}")
    else:
        FAIL.append(name)
        print(f"  FAIL  {name} {detail}")


def main():
    print("== 1. Admin login ==")
    status, login = call("POST", "/api/v1/auth/login",
                         {"email": ADMIN_EMAIL, "password": ADMIN_PASSWORD})
    token = login["accessToken"]
    check("admin login returns token", bool(token))

    print("== 2. Create exam (window opens in ~8s) ==")
    now = datetime.now(timezone.utc)
    start = (now + timedelta(seconds=8)).isoformat().replace("+00:00", "Z")
    end = (now + timedelta(minutes=30)).isoformat().replace("+00:00", "Z")
    config = {
        "umbrellaDurationSecs": 600,
        "defaultQuestionSecs": 120,
        "marksPerCorrect": 1,
        "showScoreToCandidate": True,
        "showCorrectAnswers": True,
        "randomizeQuestions": False,
        "randomizeOptions": False,
        "allowRecovery": False,
        "maxRecoveryAttempts": 1,
        "graceWindowSecs": 60,
        "disconnectTimeoutSecs": 30,
        "sendReminder": False,
    }
    status, exam = call("POST", "/api/v1/exams",
                        {"name": "Smoke Test Exam", "examType": "MOCK",
                         "instructions": "Answer all questions.", "config": config,
                         "window": {"startAt": start, "endAt": end}}, token)
    exam_id = exam["id"]
    check("create exam", status == 201 and exam["status"] == "DRAFT", f"id={exam_id}")

    print("== 3. Add question ==")
    q_body = {"text": "What is 2 + 2?", "type": "MCQ_SINGLE",
              "options": [{"label": "A", "text": "3", "correct": False},
                          {"label": "B", "text": "4", "correct": True},
                          {"label": "C", "text": "5", "correct": False}],
              "timeLimitSecs": 120, "marksOverride": None}
    status, question = call("POST", f"/api/v1/exams/{exam_id}/questions", q_body, token)
    check("add question", status == 201 and question["id"], f"qid={question['id']}")

    print("== 4. Add candidate ==")
    cand_body = {"firstName": "Test", "lastName": "Candidate", "email": "candidate@example.com",
                 "rollNumber": "R001", "section": "A"}
    status, candidate = call("POST", f"/api/v1/exams/{exam_id}/candidates", cand_body, token)
    check("add candidate", status == 201 and candidate["id"], f"cid={candidate['id']}")

    print("== 5. Publish exam ==")
    status, _ = call("POST", f"/api/v1/exams/{exam_id}/publish", token=token, expect=200)
    _, exam = call("GET", f"/api/v1/exams/{exam_id}", token=token)
    check("publish exam", exam["status"] == "PUBLISHED", f"status={exam['status']}")

    print("== 6. Wait for invite token assignment ==")
    invite_token = None
    for _ in range(30):
        _, cands = call("GET", f"/api/v1/exams/{exam_id}/candidates", token=token)
        if cands and cands[0].get("inviteToken"):
            invite_token = cands[0]["inviteToken"]
            break
        time.sleep(1)
    check("invite token assigned on publish", bool(invite_token), f"token={invite_token}")

    print("== 7. Wait for exam to go LIVE (scheduler every 30s) ==")
    live = False
    for _ in range(24):
        _, exam = call("GET", f"/api/v1/exams/{exam_id}", token=token)
        if exam["status"] == "LIVE":
            live = True
            break
        time.sleep(5)
    check("exam transitions to LIVE", live, f"status={exam['status']}")

    print("== 8. Candidate verify + start ==")
    creds = {"inviteToken": invite_token, "email": "candidate@example.com", "examId": exam_id}
    status, verified = call("POST", "/api/v1/sessions/verify", creds, tenant=TENANT)
    check("candidate verify", status == 200 and verified["examId"] == exam_id)

    status, started = call("POST", "/api/v1/sessions/start", creds, tenant=TENANT)
    session_id = started["sessionId"]
    cand_token = started["token"]
    current_q = started["question"]
    check("candidate start session", status == 200 and current_q is not None,
          f"session={session_id} q={current_q['index'] + 1}/{current_q['total']}")

    print("== 9. Status endpoint ==")
    status, st = call("GET", f"/api/v1/sessions/{session_id}/status", token=cand_token)
    check("session status", status == 200 and st["status"] == "IN_PROGRESS",
          f"remaining={st['remainingMs']}ms")

    print("== 10. Submit answer ==")
    submit = {"questionId": current_q["id"], "selectedOptions": ["B"], "timeTakenMs": 4200}
    status, res = call("POST", f"/api/v1/sessions/{session_id}/answers", submit, cand_token)
    check("submit final answer completes attempt", res["submitted"] is True and res.get("question") is None,
          f"remaining={res['remainingMs']}ms")

    print("== 11. Result not yet computed before exam close ==")
    try:
        call("GET", f"/api/v1/sessions/{session_id}/result", token=cand_token)
        check("result withheld until exam closes", False, "unexpectedly returned a result")
    except RuntimeError as e:
        check("result withheld until exam closes", "RESULT_NOT_YET_COMPUTED" in str(e), str(e)[:120])

    print("== 12. Force-close exam -> computes results ==")
    call("POST", f"/api/v1/exams/{exam_id}/force-close", token=token)
    result = None
    for _ in range(30):
        try:
            status, result = call("GET", f"/api/v1/sessions/{session_id}/result", token=cand_token)
            if status == 200:
                break
        except RuntimeError:
            pass
        time.sleep(1)
    check("result computed after close", result is not None,
          f"score={result['totalScore'] if result else None}/{result['maxPossibleScore'] if result else None} "
          f"correct={result['correctCount'] if result else None} showCorrect={result['showCorrectAnswers'] if result else None}")

    print("== 13. Admin reports ==")
    _, summary = call("GET", f"/api/v1/exams/{exam_id}/reports/summary", token=token)
    check("report summary", summary["totalCompleted"] == 1 and summary["totalRegistered"] == 1,
          f"completed={summary['totalCompleted']} avg={summary['avgScore']}")
    _, rank = call("GET", f"/api/v1/exams/{exam_id}/reports/ranklist?page=0&size=20", token=token)
    check("ranklist", len(rank["items"]) == 1 and rank["items"][0]["rank"] == 1,
          f"name={rank['items'][0]['candidateName'] if rank['items'] else None} score={rank['items'][0]['totalScore'] if rank['items'] else None}")
    _, analysis = call("GET", f"/api/v1/exams/{exam_id}/reports/questions", token=token)
    check("question analysis", len(analysis) == 1 and analysis[0]["correctCount"] == 1,
          f"accuracy={analysis[0]['accuracy'] if analysis else None}")

    print("\n=======================================")
    print(f"RESULT: {len(PASS)} passed, {len(FAIL)} failed")
    if FAIL:
        print("Failures: " + ", ".join(FAIL))
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
