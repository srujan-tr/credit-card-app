#!/usr/bin/env bash
set -euo pipefail

python3 - <<'PY'
import json, time, urllib.request, urllib.error, uuid, random

CARD_URL = "http://localhost:8081"
CHECK_URL = "http://localhost:8082"
NOTIF_URL = "http://localhost:8083"
BUREAU_URL = "http://localhost:8084"

def req(method, url, body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    r = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(r, timeout=10) as resp:
            raw = resp.read().decode()
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, raw

def poll(fn, desc, timeout=30):
    deadline = time.time() + timeout
    last = None
    while time.time() < deadline:
        last = fn()
        if last:
            return last
        time.sleep(1)
    raise AssertionError(f"Timed out waiting for: {desc} (last={last})")

run_tag = str(random.randint(100000, 999999))

print("1) Verify JWT protection on main app...")
code, _ = req("POST", f"{CARD_URL}/api/v1/applications", {})
assert code == 401, f"Expected 401, got {code}"

print("2) Register user & obtain JWT token...")
username = f"e2e_user_{run_tag}"
code, auth = req("POST", f"{CARD_URL}/api/v1/auth/register", {"username": username, "password": "Password123!"})
assert code == 201 and auth["accessToken"], f"Register failed: {code} {auth}"
token = auth["accessToken"]

code, auth2 = req("POST", f"{CARD_URL}/api/v1/auth/token", {"username": username, "password": "Password123!"})
assert code == 200 and auth2["accessToken"], f"Token login failed: {code} {auth2}"

print("3) Verify spring-boot-starter-validation (400 with fieldErrors)...")
code, err = req("POST", f"{CARD_URL}/api/v1/applications", {
    "customer": {"firstName": "A", "lastName": "B", "email": "bad-email", "phoneNumber": "12", "dateOfBirth": "2099-01-01"},
    "employment": {"employerName": "", "employmentType": "SALARIED", "annualSalary": 0, "currency": "USD"},
    "identityDocument": {"documentType": "PASSPORT", "documentNumber": "12"},
    "existingCreditCardCount": -1
}, token=token)
assert code == 400 and err.get("fieldErrors"), f"Expected 400 validation errors, got {code} {err}"

print("4) Scenario 1: External Bureau REST hit (Score 500 -> PLATINUM $40,000 + First-Time Login)...")
bureau_doc = f"PBUR{run_tag}"
code, b_resp = req("POST", f"{BUREAU_URL}/api/v1/bureau/credit-scores", {
    "documentType": "PASSPORT",
    "documentNumber": bureau_doc,
    "email": f"alice.{run_tag}@example.com",
    "creditScore": 500
}, token=token)
assert code == 201 and b_resp["creditScore"] == 500, f"Bureau upsert failed: {code} {b_resp}"

code, app1 = req("POST", f"{CARD_URL}/api/v1/applications", {
    "customer": {
        "firstName": "Alice", "lastName": "Bureau",
        "email": f"alice.{run_tag}@example.com",
        "phoneNumber": f"9811{run_tag}",
        "dateOfBirth": "1992-04-15"
    },
    "employment": {"employerName": "Z Corp", "employmentType": "SALARIED", "annualSalary": 40000, "currency": "USD"},
    "identityDocument": {"documentType": "PASSPORT", "documentNumber": bureau_doc},
    "existingCreditCardCount": 0
}, token=token)
assert code == 201, f"App1 submit failed: {code} {app1}"
app1_id = app1["applicationId"]
cust1_id = app1["customerId"]

details1 = poll(lambda: (lambda s, d: d if s == 200 and d.get("creditScore") == 500 and d.get("card") else None)(*req("GET", f"{CARD_URL}/api/v1/applications/{app1_id}", token=token)),
                "App1 score=500 & PLATINUM card via Kafka")
assert details1["card"]["cardType"] == "PLATINUM"
assert float(details1["card"]["creditLimit"]) == 40000.0

code, check1 = req("GET", f"{CHECK_URL}/api/v1/credit-checks/{app1_id}", token=token)
assert code == 200 and check1["scoreSource"] == "EXTERNAL_BUREAU" and check1["creditScore"] == 500

code, cust1 = req("GET", f"{CARD_URL}/api/v2/customers/{cust1_id}", token=token)
assert code == 200 and cust1["identityDocument"]["documentNumberMasked"].endswith(bureau_doc[-4:])

code, apply1 = req("POST", f"{CARD_URL}/api/v1/applycard/", {"applicationId": app1_id}, token=token)
assert code == 200 and apply1["applicationStatus"] == "CARD_ISSUED"

notifs1 = poll(lambda: (lambda s, d: d if s == 200 and {n["eventType"] for n in d} >= {"CREDIT_SCORE_UPDATED", "CARD_ISSUED"} else None)(*req("GET", f"{NOTIF_URL}/api/v1/notifications/application/{app1_id}", token=token)),
               "App1 notifications via Kafka")
issued_msg = next(n["message"] for n in notifs1 if n["eventType"] == "CARD_ISSUED")
kv = dict(p.split("=", 1) for p in issued_msg.split("|"))
card_number, first_pin = kv["CardNumber"], kv["FirstTimePin"]
new_pin = "5678" if first_pin != "5678" else "9012"

code, ftl = req("POST", f"{CARD_URL}/auth/first-time-login", {
    "cardNumber": card_number,
    "firstTimePin": first_pin,
    "documentId": bureau_doc,
    "newPin": new_pin,
    "confirmNewPin": new_pin
})
assert code == 200 and ftl["status"] == "ACTIVE" and ftl["auditEvent"] == "PIN_GENERATED", f"FTL failed: {code} {ftl}"

code, cards1 = req("GET", f"{CARD_URL}/api/v1/customers/{cust1_id}/cards", token=token)
assert code == 200 and cards1["totalCards"] == 1 and cards1["cards"][0]["status"] == "ACTIVE"

code, audits1 = req("GET", f"{CARD_URL}/api/v1/customers/{cust1_id}/audit-logs", token=token)
assert code == 200 and any(a["eventType"] == "PIN_GENERATED" for a in audits1)

poll(lambda: (lambda s, d: d if s == 200 and any(n["eventType"] == "PIN_GENERATED" for n in d) else None)(*req("GET", f"{NOTIF_URL}/api/v1/notifications/application/{app1_id}", token=token)),
     "PIN_GENERATED notification via Kafka")

print("5) Scenario 2: Calculated Rule (2+ cards -> Score 300 -> GOLD $20,000)...")
code, app2 = req("POST", f"{CARD_URL}/api/v1/applications", {
    "customer": {
        "firstName": "Bob", "lastName": "Gold",
        "email": f"bob.{run_tag}@example.com",
        "phoneNumber": f"9822{run_tag}",
        "dateOfBirth": "1990-07-20"
    },
    "employment": {"employerName": "BigTech", "employmentType": "SALARIED", "annualSalary": 300000, "currency": "USD"},
    "identityDocument": {"documentType": "PASSPORT", "documentNumber": f"PGLD{run_tag}"},
    "existingCreditCardCount": 2
}, token=token)
assert code == 201
app2_id = app2["applicationId"]
details2 = poll(lambda: (lambda s, d: d if s == 200 and d.get("creditScore") == 300 and d.get("card") else None)(*req("GET", f"{CARD_URL}/api/v1/applications/{app2_id}", token=token)),
                "App2 score=300 & GOLD card")
assert details2["card"]["cardType"] == "GOLD" and float(details2["card"]["creditLimit"]) == 20000.0

print("6) Scenario 3: Calculated Rule (Salary $75k, 1 card -> Score 150 -> VISA $10,000)...")
code, app3 = req("POST", f"{CARD_URL}/api/v1/applications", {
    "customer": {
        "firstName": "Carol", "lastName": "Visa",
        "email": f"carol.{run_tag}@example.com",
        "phoneNumber": f"9833{run_tag}",
        "dateOfBirth": "1994-11-05"
    },
    "employment": {"employerName": "ABC Tech", "employmentType": "SALARIED", "annualSalary": 75000, "currency": "USD"},
    "identityDocument": {"documentType": "PASSPORT", "documentNumber": f"PVSA{run_tag}"},
    "existingCreditCardCount": 1
}, token=token)
assert code == 201
app3_id = app3["applicationId"]
details3 = poll(lambda: (lambda s, d: d if s == 200 and d.get("creditScore") == 150 and d.get("card") else None)(*req("GET", f"{CARD_URL}/api/v1/applications/{app3_id}", token=token)),
                "App3 score=150 & VISA card")
assert details3["card"]["cardType"] == "VISA" and float(details3["card"]["creditLimit"]) == 10000.0

print("7) Scenario 4: Calculated Rule (Salary $35k, 0 cards -> Score 50 -> ADDITIONAL_DOCUMENTS_REQUIRED)...")
code, app4 = req("POST", f"{CARD_URL}/api/v1/applications", {
    "customer": {
        "firstName": "Dan", "lastName": "Docs",
        "email": f"dan.{run_tag}@example.com",
        "phoneNumber": f"9844{run_tag}",
        "dateOfBirth": "1996-02-12"
    },
    "employment": {"employerName": "Starter LLC", "employmentType": "SALARIED", "annualSalary": 35000, "currency": "USD"},
    "identityDocument": {"documentType": "PASSPORT", "documentNumber": f"PDOC{run_tag}"},
    "existingCreditCardCount": 0
}, token=token)
assert code == 201
app4_id = app4["applicationId"]
status4 = poll(lambda: (lambda s, d: d if s == 200 and d.get("applicationStatus") == "ADDITIONAL_DOCUMENTS_REQUIRED" else None)(*req("GET", f"{CARD_URL}/api/v1/applications/{app4_id}/status", token=token)),
               "App4 ADDITIONAL_DOCUMENTS_REQUIRED")
assert status4["creditScore"] == 50

print("ALL LIVE E2E SCENARIOS PASSED SUCCESSFULLY!")
PY
