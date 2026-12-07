# Banking Transfers POC

A locally runnable banking-transfers proof of concept built around real CQRS and
Event Sourcing with **Axon Framework 4.13.2** and **Axon Server 2024.2.24**.

Customers can authenticate, manage beneficiaries, create transfers, inspect their
history, and cancel pending transfers. A read-only chatbot accesses the same
customer-scoped read APIs through the **Model Context Protocol (MCP)**.

## Stack

| Layer | Technology |
|---|---|
| Language | Java 21, TypeScript, Python 3.11 |
| Backend | Spring Boot 3.5.16, Spring Cloud 2025.0.3 |
| CQRS / ES | Axon Framework 4.13.2, Axon Server 2024.2.24 |
| Data | PostgreSQL 17 (one database per business service), Flyway |
| Edge | Spring Cloud Gateway (reactive), Eureka, Spring Cloud Config |
| Chatbot | FastAPI + official MCP Python SDK |
| Frontend | React 19, TypeScript, Vite, Ant Design 6 |
| Runtime | Docker Compose; GitHub Actions CI |

## Services

| Service | Port (host) | Responsibility |
|---|---|---|
| `frontend` | 3000 | React banking UI, served by nginx (proxies `/api`) |
| `gateway-service` | 8080 | JWT demo login, routing, CORS, edge errors |
| `beneficiary-service` | internal 8081 | Beneficiary aggregate, events, projection, read/write API |
| `transfer-service` | internal 8082 | Transfer aggregate, events, balance/eligibility adapters, projection |
| `chat-bot-service` | internal 8000 | FastAPI chat + MCP server (read-only tools) |
| `config-service` | 8888 | Native file-backed Spring Cloud Config |
| `discovery-service` | 8761 | Eureka |
| `axonserver` | 8024 (dashboard), 8124 (gRPC) | Event store + command/event bus |
| `postgres` | 5432 (dev only) | `beneficiary_db`, `transfer_db` |

## Prerequisites

- Docker Desktop (Compose v2) with at least 6 GB of memory available
- JDK 21 + Maven 3.9 (for backend development/tests)
- Node.js 22+ and npm (for frontend development/tests)
- Python 3.11 (for chatbot development/tests)

## Quick start (Docker Compose)

```bash
cp .env.example .env
# Edit .env and set strong local-only JWT_SECRET and demo passwords.
docker compose up --build -d
docker compose ps
```

Wait until every service is healthy (Axon Server and PostgreSQL first; the Spring
services take about one minute on a cold start). Then open:

- UI: <http://localhost:3000>
- Gateway health: <http://localhost:8080/actuator/health>
- Eureka dashboard: <http://localhost:8761>
- Axon Server dashboard: <http://localhost:8024>
- Config Server: <http://localhost:8888/gateway-service/default>

Demo logins are the usernames configured in `config-repo/gateway-service.yml`
(`customer`, `customer2`, `operator`). Passwords are **only** in your local `.env`
(`DEMO_CUSTOMER_PASSWORD`, `DEMO_CUSTOMER2_PASSWORD`, `DEMO_OPERATOR_PASSWORD`).

Stop the stack:

```bash
docker compose down          # keep data
docker compose down -v       # remove PostgreSQL/Axon volumes (fresh demo)
```

## Local development

Backend (from repository root):

```bash
mvn -B clean verify
# run one service, for example:
mvn -pl beneficiary-service spring-boot:run
```

The individual services expect PostgreSQL, Axon Server, Eureka, and Config Server;
the easiest local dependency set is `docker compose up postgres axonserver config-service discovery-service -d`.

Frontend:

```bash
cd frontend
npm ci
npm run dev          # http://localhost:5173, proxies /api to localhost:8080
npm run test -- --run
npm run build
```

Chatbot:

```bash
cd chat-bot-service
python -m venv .venv
. .venv/Scripts/activate       # Windows PowerShell: .venv\Scripts\Activate.ps1
pip install -r requirements-dev.txt
pytest
uvicorn app.main:app --reload --port 8000
```

## Security notes (demo-only)

- JWT authentication is a local demo issuer; it is **not** a production identity provider.
- All service APIs verify the JWT and derive the customer from the `sub` claim. Customer
  IDs are never accepted from request bodies or query strings.
- HTTP is used locally only. Use TLS and a real IdP before any real deployment.
- Balance checks, RIB validation, transfer execution, and account data are deterministic
  POC simulations. They are not connected to a bank and perform no settlement.
- Secrets live in environment variables, never in Git. Only `.env.example` is committed.

## API overview (through gateway)

| Method | Route | Notes |
|---|---|---|
| POST | `/api/auth/login` | Demo login, returns JWT |
| GET | `/api/auth/me` | Current token principal |
| GET/POST | `/api/beneficiaries` | List / create (create validates RIB; duplicate = 409) |
| GET | `/api/beneficiaries/{id}` | Customer-scoped detail |
| POST | `/api/beneficiaries/{id}/deactivate` | Deactivate (idempotency guarded) |
| GET/POST | `/api/transfers` | List / create (`Idempotency-Key` honored) |
| GET | `/api/transfers/{id}` | Customer-scoped detail |
| POST | `/api/transfers/{id}/execute` | Simulated execution; PENDING only |
| POST | `/api/transfers/{id}/cancel` | PENDING only |
| POST | `/api/transfers/{id}/reject` | Operator only, PENDING only |
| GET | `/api/transfers/source-accounts` | Clearly-labelled simulated accounts |
| POST | `/api/chat` | MCP-backed read-only assistant |
| GET | `/mcp` | Streamable-HTTP MCP endpoint |

## Architecture notes

- **Axon Server is the source of truth for aggregates** (event store) and the messaging
  fabric. PostgreSQL stores projections, tokens, idempotency records, and configuration
  owned by each service. Services never query another service's database.
- **Tracking processors** persist their tokens in each service's PostgreSQL database;
  projections are idempotent upserts. Rebuild endpoints replay the global event stream.
- A customer's beneficiary is identified by a deterministic UUID derived from
  `customerId + normalized RIB`, making duplicate concurrent creation race-safe at the
  aggregate level.
- Read-after-write is explicit: create endpoints wait a bounded time for the projection
  and report `projectionAvailable` when the read model has not caught up yet.

See `PROJECT_STATE.md` in the working copy for the live implementation ledger (it is
intentionally git-ignored).
