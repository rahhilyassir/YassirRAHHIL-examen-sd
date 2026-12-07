# Banking Transfers POC

A locally runnable banking-transfers proof of concept built around real CQRS and Event
Sourcing with **Axon Framework 4.13.2** and **Axon Server 2024.2.24**.

Customers authenticate, manage beneficiaries, create transfers, inspect history, and
cancel pending transfers. A read-only chatbot accesses the same customer-scoped read APIs
through the **Model Context Protocol (MCP)**. A separate operator profile can inspect the
pending-transfer queue and reject requests.

## Stack

| Layer | Technology |
|---|---|
| Language | Java 21, TypeScript, Python 3.11 |
| Backend | Spring Boot 3.5.16, Spring Cloud 2025.0.3 |
| CQRS / ES | Axon Framework 4.13.2, Axon Server 2024.2.24 |
| Data | PostgreSQL 17 (one database per business service), Flyway |
| Edge | Spring Cloud Gateway (reactive), Eureka, Spring Cloud Config |
| Chatbot | FastAPI + official MCP Python SDK 1.30.0 |
| Frontend | React 19, TypeScript, Vite 8, Ant Design 6 |
| Runtime | Docker Compose; GitHub Actions CI |

> **Axon Server version note:** the newest 2026.x image requires a license and shuts
> down after a 12-hour unregistered trial in this environment. Axon Server 2024.2.24 is
> the newest community release that runs without that time limit; it is protocol
> compatible with the Axon Framework 4.13.2 client and was verified end-to-end.

## Services

| Service | Port (host) | Responsibility |
|---|---|---|
| `frontend` | 3000 | React banking UI, served by nginx (proxies `/api` and `/mcp`) |
| `gateway-service` | 8080 | JWT demo login, routing, CORS, edge errors |
| `beneficiary-service` | 8081 (dev) | Beneficiary aggregate, events, projection, read/write API |
| `transfer-service` | 8082 (dev) | Transfer aggregate, events, adapters, projection |
| `chat-bot-service` | 8000 (dev) | FastAPI chat + MCP server (read-only tools) |
| `config-service` | 8888 | Native file-backed Spring Cloud Config |
| `discovery-service` | 8761 | Eureka registry |
| `axonserver` | 8024 / 8124 | Event store + command/event bus |
| `postgres` | 5432 (dev only) | `beneficiary_db`, `transfer_db` |

## Roles and demo accounts

Passwords exist **only** in your local `.env` (never in Git):

| Username | Role | UI experience |
|---|---|---|
| `customer` | `CUSTOMER` | Full customer workspace (CUST-001) |
| `customer2` | `CUSTOMER` | Second isolated customer (CUST-002) for isolation demos |
| `operator` | `OPERATOR` | Pending-transfer queue and rejection only |

Set `DEMO_CUSTOMER_PASSWORD`, `DEMO_CUSTOMER2_PASSWORD`, and
`DEMO_OPERATOR_PASSWORD` in `.env`.

## Prerequisites

- Docker Desktop / Docker Engine with Compose v2, at least 6 GB memory
- JDK 21 + Maven 3.9 (backend development/tests)
- Node.js 22+ and npm (frontend development/tests)
- Python 3.11 (chatbot development/tests)

## Quick start (Docker Compose)

```bash
cp .env.example .env
# Edit .env: set a strong JWT_SECRET (32+ bytes) and the three demo passwords.
docker compose up --build -d
docker compose ps
```

Wait until every service is `healthy` (the first cold start takes about one minute).
Then open:

- UI: <http://localhost:3000>
- Gateway health: <http://localhost:8080/actuator/health>
- Eureka: <http://localhost:8761>
- Axon Server: <http://localhost:8024>
- Config Server: <http://localhost:8888/gateway-service/default>

Stop the stack:

```bash
docker compose down       # keep PostgreSQL/Axon data
docker compose down -v    # remove volumes and start the demo from scratch
```

The backend services are exposed on localhost only for development; production-style
deployments should not expose PostgreSQL, Axon Server, or internal service ports.

## Run checks locally

```bash
# Backend (Java 21)
mvn -B clean verify

# Frontend
cd frontend
npm ci
npm run typecheck
npm test
npm run build

# Chatbot
cd chat-bot-service
python -m venv .venv
. .venv/Scripts/activate      # Windows PowerShell: .venv\Scripts\Activate.ps1
pip install -r requirements-dev.txt
ruff check app tests
pytest

# Compose file
cp .env.example .env
docker compose config --quiet
```

### Latest verified results

- Backend: **69 tests passed**, 0 failed, 0 skipped
  (common-security 4, gateway 11, beneficiary 23, transfer 31).
- Frontend: **19 tests passed**, typecheck clean, production build successful.
- Chatbot: **33 tests passed**, 0 failed/skipped, Ruff clean.
- Clean Docker Compose start from fresh volumes: all 9 containers healthy.
- Real browser smoke (Edge/Playwright): login, dashboard, beneficiary creation,
  transfer creation/cancellation, MCP chat, operator queue, and operator rejection.
- PostgreSQL restart + Axon Server restart: projections and event-sourced aggregates
  survived; projection rebuild replayed 4 transfer events and 1 beneficiary event.
- GitHub Actions CI run `47803755889` for commit `3c9b48a`: **all 4 jobs passed**
  (backend, frontend, chatbot, Compose validation).

## Frontend development

```bash
cd frontend
npm ci
npm run dev          # http://localhost:5173, proxies /api to localhost:8080
npm test             # Vitest + React Testing Library
npm run build
```

The production nginx image serves the SPA on port 80 and proxies `/api` plus `/mcp`
to `gateway-service:8080`; the browser always calls the gateway, never internal
services.

## Chatbot / MCP

The chatbot is read-only by construction: it has four MCP tools and no write methods.

| Tool | Purpose |
|---|---|
| `list_beneficiaries` | List the authenticated customer's beneficiaries |
| `get_beneficiary` | Retrieve one owned beneficiary |
| `list_transfers` | List transfers with filters |
| `get_transfer` | Retrieve one owned transfer |

Every tool verifies the bearer JWT and forwards the **same** token to the business
read API. No tool accepts a customer ID. RIBs are masked in tool output, and the
dispatcher refuses create/execute/cancel/reject prompts.

Default mode is transparent deterministic routing (no external LLM). To use an
OpenAI-compatible provider, set in `.env`:

```dotenv
CHATBOT_LLM_PROVIDER=openai
CHATBOT_LLM_BASE_URL=https://api.openai.com/v1
CHATBOT_LLM_API_KEY=...
CHATBOT_LLM_MODEL=...
```

If the provider is enabled but credentials are missing, startup fails with a clear
configuration error. The LLM adapter was verified with deterministic fake-provider
tests; a real external provider call is optional and not required for demo mode.

The gateway exposes the MCP streamable-HTTP endpoint at
`http://localhost:8080/mcp`; the frontend nginx also proxies `/mcp` for completeness.
Both require a valid customer bearer token.

## API overview (through gateway)

| Method | Route | Notes |
|---|---|---|
| POST | `/api/auth/login` | Demo login, returns JWT |
| GET | `/api/auth/me` | Verified token principal |
| GET/POST | `/api/beneficiaries` | List / create; RIB validation; duplicate = 409 |
| GET | `/api/beneficiaries/{id}` | Customer-scoped detail |
| POST | `/api/beneficiaries/{id}/deactivate` | Deactivate; ownership enforced |
| GET/POST | `/api/transfers` | Customer list/create; operator list is cross-customer and read-only |
| GET | `/api/transfers/{id}` | Customer-scoped; operator may inspect for moderation |
| POST | `/api/transfers/{id}/execute` | Simulated execution; PENDING only; idempotent |
| POST | `/api/transfers/{id}/cancel` | PENDING only; idempotent |
| POST | `/api/transfers/{id}/reject` | OPERATOR role, PENDING only, required reason |
| GET | `/api/transfers/source-accounts` | Clearly-labelled simulated accounts |
| POST | `/api/chat` | Read-only MCP-backed assistant |
| `/mcp` | MCP streamable HTTP | Real tool discovery and invocation |
| POST | `/internal/projections/.../rebuild` | Operator-only maintenance, not routed by the gateway |

## Architecture notes

- **Axon Server is the source of truth** for aggregates (event store) and the
  command/event bus. PostgreSQL stores each service's projections, tracking tokens,
  idempotency records, and application data. Services never read another service's
  database.
- Beneficiary and transfer writes go through Axon aggregates and explicit commands and
  events. Read APIs use JPA projections updated by **tracking processors** whose tokens
  use an explicit JDBC token store with a Flyway-managed schema.
- Projection rebuilds read the event stream up to the current **head token first**, then
  replace projections atomically; failures cannot erase the read model.
- Beneficiaries use a deterministic UUID derived from `customerId + normalized RIB`, so
  duplicate concurrent creation converges on one aggregate. Transfer creation honors an
  `Idempotency-Key` with a stored request hash and replay semantics.
- Money uses `BigDecimal`/`NUMERIC(19,2)`; the strict rule is amount **> 100.00 MAD**.
- RIB validation is a deterministic POC adapter (24 digits + check key), not a real bank
  registry. Account balances and execution are simulated behind ports/adapters.
- The transfer service verifies beneficiary ownership/activity through the beneficiary
  read API with the caller's JWT; it does not share tables or entities.
- Read-after-write is explicit: create responses wait a bounded time for the projection
  and report `projectionAvailable` when the read model has not caught up yet.

## Security notes (demo-only)

- JWT authentication is a local demo issuer; it is **not** production identity management.
- Every service verifies the JWT and derives customer identity from the verified `sub`
  claim and roles. Customer IDs are never accepted from request bodies or query strings.
- Cross-customer access is denied for both services and covered by tests; the operator
  role has a narrow, explicit read/reject scope.
- HTTP is local development only. Use TLS and a real identity provider before deployment.
- Balance checks, RIB validation, transfer execution, and account data are deterministic
  POC simulations; no settlement or real customer balance is involved.
- Secrets live in environment variables; only `.env.example` is committed. Do not commit
  `.env`, model keys, or JWTs.

## Known limitations

- Single-instance local POC; no clustering, refresh tokens, password reset, or rate
  limiting beyond the gateway limits.
- Axon Server 2024.2.24 is pinned due to the 2026 licensing/trial behavior described
  above.
- The LLM adapter is configurable and unit-tested with a fake provider; deterministic mode
  is the default and requires no external service.
- CI run `47803755889` passed all backend, frontend, chatbot, and Compose-validation jobs.
- Screenshots, report, slides, and submission archives are intentionally not part of this
  implementation phase.

The working implementation ledger (`PROJECT_STATE.md`) and the task specifications are
git-ignored by design and remain local only.
