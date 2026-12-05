# Z Bank Credit Card Platform — API Testing (`curl`)

## Services & Ports

| Service | Port | Postgres DB |
|---|---|---|
| `credit-card-service` (Main App) | `8081` | `credit_card_db` (`:5432`) |
| `credit-check-service` | `8082` | `credit_check_db` (`:5433`) |
| `notification-service` | `8083` | `notification_db` (`:5434`) |
| `credit-bureau-service` (External) | `8084` | `credit_bureau_db` (`:5435`) |

Start / stop all services:

```bash
docker compose up -d --wait
./scripts/start-services.sh
# ./scripts/stop-services.sh
```

---

## 1. Register & Get JWT Token

```bash
TOKEN=$(curl -s -X POST http://localhost:8081/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"demo_user","password":"Password123!"}' | jq -r '.accessToken')

# Login later with an existing user:
# TOKEN=$(curl -s -X POST http://localhost:8081/api/v1/auth/token \
#   -H "Content-Type: application/json" \
#   -d '{"username":"demo_user","password":"Password123!"}' | jq -r '.accessToken')

echo "TOKEN=$TOKEN"
```

---

## 2. Verify Input Validation (`400 Bad Request` with `fieldErrors`)

```bash
curl -i -X POST http://localhost:8081/api/v1/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "customer": {"firstName":"A","lastName":"B","email":"bad-email","phoneNumber":"12","dateOfBirth":"2099-01-01"},
    "employment": {"employerName":"","employmentType":"SALARIED","annualSalary":0,"currency":"USD"},
    "identityDocument": {"documentType":"PASSPORT","documentNumber":"12"},
    "existingCreditCardCount": -1
  }'
```

---

## 3. (Optional) Seed External Credit Bureau Score (`:8084`)

```bash
curl -s -X POST http://localhost:8084/api/v1/bureau/credit-scores \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "documentType": "PASSPORT",
    "documentNumber": "PDEMO500",
    "email": "john.demo@example.com",
    "creditScore": 500
  }' | jq

# Direct lookup
curl -s "http://localhost:8084/api/v1/bureau/credit-scores/lookup?documentType=PASSPORT&documentNumber=PDEMO500" \
  -H "Authorization: Bearer $TOKEN" | jq
```

---

## 4. Submit Credit Card Application (Triggers Kafka Pipeline)

```bash
APP_JSON=$(curl -s -X POST http://localhost:8081/api/v1/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "customer": {
      "firstName": "John",
      "lastName": "Doe",
      "email": "john.demo@example.com",
      "phoneNumber": "9876543210",
      "dateOfBirth": "1995-05-10"
    },
    "employment": {
      "employerName": "ABC Technologies",
      "employmentType": "SALARIED",
      "annualSalary": 75000,
      "currency": "USD"
    },
    "identityDocument": {
      "documentType": "PASSPORT",
      "documentNumber": "PDEMO500"
    },
    "existingCreditCardCount": 1
  }')

echo "$APP_JSON" | jq
APP_ID=$(echo "$APP_JSON" | jq -r '.applicationId')
CUSTOMER_ID=$(echo "$APP_JSON" | jq -r '.customerId')
```

Wait ~2–3 seconds for Kafka (`credit-card-service -> credit-check-service -> notification-service & credit-card-service`).

Rule fallback when `documentNumber` is not in the bureau:
- `existingCreditCardCount >= 2` → score `300` (`GOLD`, `$20,000`)
- `annualSalary > 200000` → score `500` (`PLATINUM`, `$40,000`)
- `50000 < annualSalary <= 200000` → score `150` (`VISA`, `$10,000`)
- `annualSalary <= 50000` → score `50` (`ADDITIONAL_DOCUMENTS_REQUIRED`)

---

## 5. Query Application, Credit Check, Customer & Notifications

```bash
# Application details + credit score + allocated card
curl -s "http://localhost:8081/api/v1/applications/$APP_ID" \
  -H "Authorization: Bearer $TOKEN" | jq

# Application status
curl -s "http://localhost:8081/api/v1/applications/$APP_ID/status" \
  -H "Authorization: Bearer $TOKEN" | jq

# Credit check record (:8082)
curl -s "http://localhost:8082/api/v1/credit-checks/$APP_ID" \
  -H "Authorization: Bearer $TOKEN" | jq

# Customer details with masked identity document (:8081)
curl -s "http://localhost:8081/api/v2/customers/$CUSTOMER_ID" \
  -H "Authorization: Bearer $TOKEN" | jq

# Notifications sent via Kafka (:8083)
curl -s "http://localhost:8083/api/v1/notifications/application/$APP_ID" \
  -H "Authorization: Bearer $TOKEN" | jq
```

---

## 6. Confirm / Issue Card (`POST /api/v1/applycard/`)

```bash
curl -s -X POST http://localhost:8081/api/v1/applycard/ \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"applicationId\":\"$APP_ID\"}" | jq
```

---

## 7. First-Time Login (Change Default PIN & Activate Card)

```bash
ISSUED_MSG=$(curl -s "http://localhost:8083/api/v1/notifications/application/$APP_ID" \
  -H "Authorization: Bearer $TOKEN" | jq -r '.[] | select(.eventType=="CARD_ISSUED") | .message')

CARD_NUMBER=$(echo "$ISSUED_MSG" | sed -n 's/.*CardNumber=\([0-9]*\).*/\1/p')
FIRST_PIN=$(echo "$ISSUED_MSG" | sed -n 's/.*FirstTimePin=\([0-9]*\).*/\1/p')

curl -s -X POST http://localhost:8081/auth/first-time-login \
  -H "Content-Type: application/json" \
  -d "{
    \"cardNumber\": \"$CARD_NUMBER\",
    \"firstTimePin\": \"$FIRST_PIN\",
    \"documentId\": \"PDEMO500\",
    \"newPin\": \"5678\",
    \"confirmNewPin\": \"5678\"
  }" | jq
```

---

## 8. Verify Active Card & `PIN_GENERATED` Audit Log

```bash
# Customer cards (status: ACTIVE, masked cardNumber)
curl -s "http://localhost:8081/api/v1/customers/$CUSTOMER_ID/cards" \
  -H "Authorization: Bearer $TOKEN" | jq

# Audit logs (includes PIN_GENERATED)
curl -s "http://localhost:8081/api/v1/customers/$CUSTOMER_ID/audit-logs" \
  -H "Authorization: Bearer $TOKEN" | jq
```

Automated full E2E run: `./scripts/e2e-test.sh`
