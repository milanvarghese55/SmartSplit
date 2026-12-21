# SmartSplit

SmartSplit is a production-style **group expense and split-bill ledger** REST API. Friends, roommates, or trip groups can record shared costs, split them exactly in integer cents, inspect net balances, generate a simplified settlement plan, record repayments, and export the ledger as CSV.

Built by **Milan Varghese** as a summer software engineering internship portfolio project.

- Java 21, Spring Boot 4.2.1, Spring Security, JWT, BCrypt
- Hand-written SQL schema with Flyway migrations
- H2 (PostgreSQL compatibility mode) by default; optional PostgreSQL via Docker
- JUnit 5, Mockito, and MockMvc integration tests
- Interactive OpenAPI docs at `/swagger-ui.html`

## Architecture

```
Client / Swagger UI
        |
        v
 REST controllers  -->  Bean Validation + @RestControllerAdvice
        |
        v
 Service layer (@Transactional)
   AuthService, GroupService, ExpenseService,
   BalanceService, SettlementService, CsvExportService
        |
        +--> SplitCalculator (EQUAL / EXACT / PERCENTAGE)
        +--> DebtSimplifier (min-cash-flow plan)
        |
        v
 Spring Data JPA repositories
        |
        v
 SQL schema managed by Flyway
   users, expense_groups, group_members,
   expenses, expense_splits, settlements
```

Money is stored as `amountCents` (`long`). €10.00 is `1000`. That removes floating-point drift from every split, balance, and settlement.

Authorization is membership-based: a JWT identifies the caller, and only members of a group can read or change that group's expenses, balances, or settlements.

## Quickstart (terminal)

Requirements: **JDK 21**. Maven does not need to be installed; the Maven Wrapper is included.

```bash
# Linux / macOS
./mvnw test
./mvnw spring-boot:run

# Windows
mvnw.cmd test
mvnw.cmd spring-boot:run
```

The default profile starts an in-memory H2 database and applies Flyway migrations automatically.

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- H2 console: http://localhost:8080/h2-console  
  JDBC URL: `jdbc:h2:mem:smartsplit` · user `sa` · empty password

### Eclipse IDE import

1. Install **Eclipse IDE for Enterprise Java and Web Developers** and a **JDK 21**.
2. **File → Import → Maven → Existing Maven Projects**.
3. Select this repository folder and finish. Eclipse uses the bundled Maven Wrapper / project `pom.xml`.
4. Right-click the project → **Run As → Spring Boot App**, or run `SmartSplitApplication`.
5. Right-click the project → **Run As → Maven test** to execute the JUnit suite.

No local PostgreSQL install is required for the default profile.

### PostgreSQL profile

```bash
docker compose up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Override connection settings with `SMARTSPLIT_DB_URL`, `SMARTSPLIT_DB_USER`, and `SMARTSPLIT_DB_PASSWORD`. Set `SMARTSPLIT_JWT_SECRET` to a 32+ byte secret outside local demos.

## API summary

| Method | Path | Auth | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | Create an account and return a JWT |
| POST | `/api/auth/login` | Public | Login and return a JWT |
| GET | `/api/auth/me` | JWT | Current user |
| POST | `/api/groups` | JWT | Create a group |
| GET | `/api/groups` | JWT | List my groups |
| GET | `/api/groups/{groupId}` | JWT + member | Group details |
| POST | `/api/groups/{groupId}/members` | JWT + member | Add a member by email |
| GET | `/api/groups/{groupId}/members` | JWT + member | List members |
| POST | `/api/groups/{groupId}/expenses` | JWT + member | Create an expense (`EQUAL`, `EXACT`, `PERCENTAGE`) |
| GET | `/api/groups/{groupId}/expenses` | JWT + member | List expenses |
| GET | `/api/groups/{groupId}/expenses/{expenseId}` | JWT + member | Inspect one expense |
| DELETE | `/api/groups/{groupId}/expenses/{expenseId}` | JWT + member | Delete an expense |
| GET | `/api/groups/{groupId}/expenses/export.csv` | JWT + member | RFC 4180 CSV export |
| GET | `/api/groups/{groupId}/balances` | JWT + member | Net balances in cents |
| GET | `/api/groups/{groupId}/settlements/plan` | JWT + member | Simplified settlement plan |
| POST | `/api/groups/{groupId}/settlements` | JWT + member | Record a repayment |
| GET | `/api/groups/{groupId}/settlements` | JWT + member | List recorded settlements |

Unauthenticated calls to protected routes return **401**. A signed-in user who is not a group member receives **403**. Unknown groups return **404**. Validation failures return **400** with a structured JSON body.

## Copy-paste curl demo

Start the API, then run:

```bash
# 1. Register three friends
ALICE=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"password1","displayName":"Alice"}')
BOB=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"bob@example.com","password":"password1","displayName":"Bob"}')
CAROL=$(curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"carol@example.com","password":"password1","displayName":"Carol"}')

ALICE_TOKEN=$(printf '%s' "$ALICE" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')

# 2. Alice creates a group and adds Bob and Carol
GROUP=$(curl -s -X POST http://localhost:8080/api/groups \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Lisbon Trip","currency":"EUR"}')
GROUP_ID=$(printf '%s' "$GROUP" | sed -n 's/.*"id":\([0-9]*\).*/\1/p')

curl -s -X POST http://localhost:8080/api/groups/$GROUP_ID/members \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"email":"bob@example.com"}'

curl -s -X POST http://localhost:8080/api/groups/$GROUP_ID/members \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"email":"carol@example.com"}'

MEMBERS=$(curl -s http://localhost:8080/api/groups/$GROUP_ID/members \
  -H "Authorization: Bearer $ALICE_TOKEN")
echo "$MEMBERS"

# Replace the IDs below with the userId values printed above if they are not 1, 2, 3.
ALICE_ID=1
BOB_ID=2
CAROL_ID=3

# 3. Record a €10.00 equal dinner paid by Alice
curl -s -X POST http://localhost:8080/api/groups/$GROUP_ID/expenses \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d "{
    \"description\":\"Dinner\",
    \"amountCents\":1000,
    \"paidByUserId\":$ALICE_ID,
    \"splitType\":\"EQUAL\",
    \"participantUserIds\":[$ALICE_ID,$BOB_ID,$CAROL_ID]
  }"

# 4. Inspect balances and the simplified settlement plan
curl -s http://localhost:8080/api/groups/$GROUP_ID/balances \
  -H "Authorization: Bearer $ALICE_TOKEN"

curl -s http://localhost:8080/api/groups/$GROUP_ID/settlements/plan \
  -H "Authorization: Bearer $ALICE_TOKEN"

# 5. Record Bob paying Alice 333 cents, then export CSV
curl -s -X POST http://localhost:8080/api/groups/$GROUP_ID/settlements \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H 'Content-Type: application/json' \
  -d "{\"fromUserId\":$BOB_ID,\"toUserId\":$ALICE_ID,\"amountCents\":333,\"note\":\"Dinner share\"}"

curl -s http://localhost:8080/api/groups/$GROUP_ID/expenses/export.csv \
  -H "Authorization: Bearer $ALICE_TOKEN"
```

On Windows PowerShell, use `curl.exe` and extract the token from the JSON response, or run the same flow from Swagger UI with the **Authorize** button.

## Testing and CI

```bash
./mvnw test
```

The suite covers split edge cases, debt simplification invariants, Mockito service tests, and MockMvc flows against the real Flyway schema. GitHub Actions runs the same command on every push and pull request (`.github/workflows/ci.yml`).

## Further reading

- [HOW_IT_WORKS.md](HOW_IT_WORKS.md) — schema, transactions, split math, debt simplification, testing strategy, and interview Q&A
- [LICENSE](LICENSE) — MIT
