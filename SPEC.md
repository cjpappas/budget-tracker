# Budget Tracker Spec

Dec 7, 2026 · @John

A self-hosted budget tracker for one household: import bank CSVs, categorise transactions with reviewed rules and AI suggestions, and track spending against monthly budgets. Built with Spring Boot, Angular and PostgreSQL.

## Goals and non-goals

**Goals**

- Import transactions from Australian bank CSV exports without duplicates.
- Categorise transactions automatically with reviewed rules, using AI only to suggest.
- Track spending against monthly budgets per category.
- Answer "where did my money go?" with clear reports.
- Run on a home server with one `docker compose up`.
- Serve as a portfolio project for Spring Boot, Angular and AI-with-guardrails.

**Non-goals (for now)**

- Live bank connections (Open Banking / Consumer Data Right).
- Multiple users, shared household budgets, or public sign-up (shared budgets are planned follow-up work).
- Investments, tax or multi-currency conversion.
- Event streaming (Kafka) — not justified at this scale.

## Core features

**1. Accounts**

- Create accounts (everyday, savings, credit card) with an opening balance.
- Balance is derived from transactions, never stored as a running total.

**2. CSV import**

- Upload a bank CSV against an account.
- **Import profiles** per bank: column mapping (date, description, amount or debit/credit columns), date format, sign convention, header rows. Saved and reused.
- **Preview** the first rows with the mapping applied before confirming.
- **Deduplication:** each transaction gets a fingerprint (account + date + amount + normalised description + occurrence index within the file). Re-importing the same or an overlapping file skips existing rows.
- Each import is an **import batch** with a result: imported, skipped as duplicate, failed to parse, uncategorised.
- An import batch can be undone as a whole.

**3. Categories and rules**

- Categories with optional parent (e.g. Food → Groceries, Eating out), flagged as income, expense or transfer.
- **Rules:** a condition (description contains / matches regex / amount range / account) → a category. Evaluated in priority order; first match wins.
- Unmatched transactions land in an **Uncategorised queue** for review.
- Manual category edits on a transaction override rules and are never overwritten by a later rule run.
- Re-run rules over existing transactions on demand.

**4. Budgets**

- A monthly limit per category.
- Spent vs remaining for the current month, with an over-budget warning.
- Optional rollover of unspent amounts to the next month.

**5. Transfers**

- Mark matching pairs (e.g. everyday → credit card payment) as transfers so they don't count as spending.

**6. Reports**

- Spending by category for a month or date range.
- Income vs expenses by month.
- Category trend over the last 12 months.

**7. Recurring payments**

- Mark a merchant as recurring with expected amount and frequency.
- Show upcoming payments and flag missed or changed amounts.

## AI features and guardrails

Principle: **keep the deterministic things deterministic.** AI suggests, explains or writes words; rules, SQL and code decide. Every AI feature is optional and the app works fully without a model configured.

| Feature | What the AI does | Guardrail |
| --- | --- | --- |
| Category suggestions | Suggests a category for uncategorised transactions, with a short reason | You approve or reject; an approval can become a new rule, so the AI is needed less over time |
| Merchant clean-up | Turns raw descriptions (`SQ *BLUEBOTTLE CAF 0412`) into a clean merchant name | Stored as a suggestion alongside the raw text; raw description is never altered |
| Recurring detection | Proposes likely subscriptions and bills | Date and amount pattern logic finds candidates first; AI only names and groups them; you confirm |
| Ask in plain English | Turns a question into a structured report request | Output must match an allowlisted query schema (report type, category, date range); no raw SQL; numbers come from the API |
| Monthly summary | Writes a short summary of the month | Figures are computed in SQL and passed in; the AI only writes the wording |
| Unusual transactions | Explains why a flagged transaction looks odd | Detection is statistical (duplicates, outliers vs category history); AI only explains |

**Shared requirements**

- A single `AiProvider` interface, backed by a configurable endpoint: base URL, API key and model name in settings, using the common OpenAI-compatible API so it works with a hosted provider or anything the user runs themselves. Hosting the model is out of scope.
- Structured JSON output validated against a schema; invalid output is discarded, not repaired.
- Send only what's needed: descriptions and amounts, never account numbers or names.
- Log every suggestion and whether it was accepted, so **acceptance rate** can be measured per feature.
- Timeouts and a per-month call budget; failures degrade to "no suggestion".

## Architecture and import pipeline

**Components** (all in `docker-compose`)

- **frontend** — Angular app, built into the api image and served by Spring Boot from the same address as `/api` (no separate web server, no CORS). Non-API paths forward to index.html so Angular routes survive a page refresh.
- **api** — Spring Boot (a modular monolith: accounts, imports, categorisation, budgets, reports, ai).
- **worker** — a separate Spring Boot app with its own image, consuming RabbitMQ jobs.
- **postgres** — PostgreSQL with Flyway migrations.
- **rabbitmq** — background jobs: imports, rule re-runs, AI suggestions.

**Code structure:** a multi-module Maven project.

- `core` — entities, repositories, Flyway migrations, categorisation, AI provider; shared by both apps.
- `api` — REST controllers, security, outbox writes; bundles the Angular build. Produces the **api image**.
- `worker` — RabbitMQ consumers for imports, rule runs and AI jobs. Produces the **worker image**.
- Both images are built from the same commit and always released with the same version, because they share one database schema.

**Import pipeline**

1. Upload: the API stores the file and creates an import batch in `PENDING`, plus an outbox row, in one transaction; returns the batch id immediately.
2. An outbox relay publishes `import.requested` to RabbitMQ.
3. The worker parses rows with the bank's import profile, fingerprints each, and inserts new transactions (duplicates skipped by a unique constraint).
4. Rules run over the new transactions; unmatched ones are queued for AI suggestion.
5. The batch moves to `COMPLETED` (or `FAILED`) with counts; the UI polls the batch status.

**Reliability**

- Jobs are idempotent: re-running a batch never creates duplicates.
- Failed messages retry with backoff, then go to a dead-letter queue visible in an admin screen.
- RabbitMQ is at-least-once, so consumers tolerate duplicate messages.

## Data model

Money is stored as `amount_cents BIGINT` (signed: negative = outflow) plus a `currency` code, never floating point.

| Entity | Key fields | Notes |
| --- | --- | --- |
| account | id, name, type, currency, opening\_balance\_cents | Balance derived from transactions |
| import\_profile | id, bank\_name, column\_mapping (JSON), date\_format, sign\_convention | Reused per bank |
| import\_batch | id, account\_id, profile\_id, file\_name, status, counts, created\_at | Undo deletes its transactions |
| transaction | id, account\_id, batch\_id, date, amount\_cents, raw\_description, merchant, category\_id, category\_source, fingerprint, transfer\_pair\_id | Unique (account\_id, fingerprint); category\_source = RULE / MANUAL / AI\_ACCEPTED |
| category | id, name, parent\_id, kind (income / expense / transfer) | Two levels deep |
| rule | id, priority, condition\_type, pattern, amount\_min, amount\_max, account\_id, category\_id, enabled, created\_from | created\_from = MANUAL or AI\_SUGGESTION |
| budget | id, category\_id, month, limit\_cents, rollover | Unique (category\_id, month) |
| recurring\_payment | id, merchant, expected\_amount\_cents, frequency, next\_due, confirmed |  |
| ai\_suggestion | id, feature, target\_id, payload (JSON), status, created\_at, decided\_at | Source of acceptance-rate metrics |
| outbox\_event | id, type, payload (JSON), created\_at, published\_at | Transactional outbox |

**Indexes:** transaction (account\_id, date), transaction (category\_id, date), transaction (category\_id) where null for the uncategorised queue.

## API endpoints

All under `/api/v1`, JSON, documented with OpenAPI. List endpoints are paginated.

| Area | Endpoints |
| --- | --- |
| Accounts | `GET/POST /accounts`, `GET/PUT/DELETE /accounts/{id}` |
| Import profiles | `GET/POST /import-profiles`, `PUT /import-profiles/{id}` |
| Imports | `POST /imports/preview` (file + profile → first rows), `POST /imports` (→ batch id), `GET /imports/{id}`, `DELETE /imports/{id}` (undo) |
| Transactions | `GET /transactions?account=&category=&from=&to=&q=&uncategorised=`, `PATCH /transactions/{id}` (category, merchant, transfer pair) |
| Categories | `GET/POST /categories`, `PUT/DELETE /categories/{id}` |
| Rules | `GET/POST /rules`, `PUT/DELETE /rules/{id}`, `POST /rules/reorder`, `POST /rules/run` |
| Budgets | `GET /budgets?month=`, `PUT /budgets/{categoryId}/{month}` |
| Reports | `GET /reports/spending-by-category`, `/reports/income-vs-expense`, `/reports/category-trend` |
| Recurring | `GET /recurring`, `POST /recurring/{id}/confirm`, `DELETE /recurring/{id}` |
| AI | `GET /ai/suggestions?feature=&status=`, `POST /ai/suggestions/{id}/accept` (optional `createRule`), `POST /ai/suggestions/{id}/reject`, `POST /ai/ask`, `GET /ai/summary?month=` |
| Admin | `GET /admin/dead-letters`, `POST /admin/dead-letters/{id}/retry` |

## Frontend screens

| Screen | Contents |
| --- | --- |
| Dashboard | This month's budgets (spent vs limit), recent transactions, uncategorised count, upcoming recurring payments, monthly AI summary |
| Transactions | Filterable, searchable, paginated table; inline category edit; bulk categorise; mark as transfer |
| Review queue | Uncategorised transactions with AI suggestions; accept, accept-and-create-rule, or pick manually |
| Import | Upload → choose profile → preview mapping → confirm → live batch status and results |
| Rules | Ordered list with drag-to-reorder, test a rule against existing transactions, re-run all |
| Budgets | Monthly grid per category with spent, limit and remaining |
| Reports | Spending by category, income vs expense, category trend, plus a plain-English question box |
| Settings | Accounts, categories, import profiles, AI provider and budget |

Angular specifics: standalone components, routing with lazy-loaded feature areas, services wrapping `HttpClient`, reactive forms with validation, an HTTP interceptor for errors, and a chart library (ngx-charts or Chart.js).

## Non-functional requirements

**Money correctness**

- Integer cents everywhere; `BigDecimal` only at parsing and display boundaries.
- Aggregations done in SQL, not by summing in Java.

**Security**

- Login via OpenID Connect (Google) or a local admin account; Spring Security on every endpoint.
- Secrets (DB password, AI key) from environment variables, never committed.
- Validate uploads: size limit, CSV only, parse errors reported per row.
- No account numbers or personal names sent to the AI provider.

**Testing**

- Unit tests: CSV parsing per profile, fingerprinting, rule matching, budget maths.
- Integration tests with Testcontainers (Postgres, RabbitMQ): full import of a sample file, re-import producing zero new rows, report totals.
- A query-count test on the transactions list to catch N+1 queries.
- AI features tested with a fake `AiProvider`.
- Angular: component tests for the import flow and review queue.

**Self-hosting and delivery**

- `docker compose up` brings up everything; sensible defaults in `.env.example`.
- Documented backup and restore (`pg_dump` on a schedule).
- GitHub Actions: build, test and publish images on every push.
- Actuator health endpoints; structured logs.

## Distribution and installation

**What gets published**

- Two images on GitHub Container Registry: `ghcr.io/<you>/budget-tracker-api` and `ghcr.io/<you>/budget-tracker-worker`.
- A GitHub Actions workflow on each release tag (`v1.2.0`): run all tests, build both images, tag both with the same version plus `latest`, push.
- Postgres and RabbitMQ use the official images; nothing to publish.
- Each release attaches `docker-compose.yml` and `.env.example`.

**How users install**

1. Download `docker-compose.yml` and `.env.example` (rename to `.env`).
2. Fill in `.env`: database password, AI endpoint URL, API key and model.
3. Run `docker compose up -d` and open `http://localhost:8080`.

**Upgrades and data**

- `docker compose pull && docker compose up -d`; Flyway migrates the schema when the new api starts, and the worker waits for the api to be healthy.
- The compose file pins both images to the same version tag, so api and worker never drift apart.
- All data lives in the `pgdata` volume; the README explains backing it up and restoring it.

## Milestones

Each milestone ends usable and deployable; stop after any of them and you still have a project to show.

### 1. Foundations

- [x] Repo with `backend/` and `frontend/`, README skeleton
- [x] Docker Compose: api (serving the Angular build), worker, postgres, rabbitmq; `.env.example`
- [x] Multi-module Maven project (core, api, worker); layered structure, DTOs, global error handling, OpenAPI
- [x] Flyway baseline migration (local runs: `.env` holds only credentials; Compose sets `DB_HOST`/`DB_PORT` on api and worker; postgres published on `127.0.0.1:5434`, which `application.properties` defaults to; worker sets `spring.flyway.enabled=false` so only the api migrates)
- [x] Accounts CRUD (balance derived from transactions; until the transaction table exists, `AccountService.balanceOf` returns the opening balance — swap it for an opening balance + `SUM(amount_cents)` query, grouped by account for the list endpoint, when transactions land)
- [ ] Categories CRUD with parent and kind (income / expense / transfer)
- [ ] Angular shell: routing, layout, API service (generated from `/v3/api-docs`; then switch springdoc to `springdoc-openapi-starter-webmvc-api` to drop Swagger UI and remove the `/swagger-ui/**` and `/swagger-ui.html` matchers from `SecurityConfig`), error interceptor
- [ ] Accounts and categories screens
- [ ] Testcontainers integration test setup
- [ ] GitHub Actions: build and test both apps

### 2. Import

- [ ] Import profiles: column mapping, date format, sign convention, header rows
- [ ] Preview endpoint and screen (first rows with mapping applied)
- [ ] Upload creates a PENDING import batch plus outbox row in one transaction
- [ ] Outbox relay publishing to RabbitMQ
- [ ] Worker: parse, fingerprint, insert transactions
- [ ] Deduplication via unique (account, fingerprint); duplicates counted as skipped
- [ ] Batch results: imported, skipped, failed rows, uncategorised
- [ ] Undo an import batch
- [ ] Retries with backoff and dead-letter queue; admin screen to view and retry
- [ ] Import screen with live batch status
- [ ] Tests: parsing per profile, fingerprinting, re-import produces zero new rows

### 3. Categorisation

- [ ] Rules CRUD: contains / regex / amount range / account conditions
- [ ] Rule priority and drag-to-reorder
- [ ] Rules run automatically after each import
- [ ] Uncategorised review queue (backend filter and screen)
- [ ] Manual category edits, never overwritten by rules
- [ ] Re-run rules on demand
- [ ] Test a rule against existing transactions before saving
- [ ] Transactions screen: filter, search, paginate, inline and bulk categorise
- [ ] Query-count test on the transactions list (N+1 guard)

### 4. Budgets and reports

- [ ] Monthly budget per category, optional rollover
- [ ] Spent vs remaining, over-budget warning
- [ ] Transfer pairing so transfers don't count as spending
- [ ] Reports in SQL: spending by category, income vs expense, 12-month category trend
- [ ] Budgets screen and reports screen with charts
- [ ] Dashboard: budgets, recent transactions, uncategorised count
- [ ] Tests: budget maths and report totals

### 5. AI, part 1

- [ ] `AiProvider` interface with a configurable OpenAI-compatible endpoint (URL, key, model)
- [ ] AI settings screen, plus a fake provider for tests
- [ ] Structured JSON output validated against a schema; invalid output discarded
- [ ] Timeouts and a monthly call budget; failures fall back to no suggestion
- [ ] Category suggestions with reasons, generated as a background job
- [ ] Review queue: accept, reject, or accept and create a rule
- [ ] Merchant name clean-up, stored alongside the raw description
- [ ] Suggestion log and acceptance rate per feature

### 6. AI, part 2

- [ ] Recurring payments: pattern detection on dates and amounts, AI naming, user confirmation
- [ ] Upcoming payments on the dashboard; flag missed or changed amounts
- [ ] Ask in plain English: question → allowlisted report request, answered from the API
- [ ] Monthly summary: SQL-computed figures, AI-written wording
- [ ] Unusual transactions: statistical detection, AI explanation

### 7. Polish

- [ ] Login with OpenID Connect (Google) or local admin; Spring Security on all endpoints
- [ ] Upload validation (size, type, per-row errors)
- [ ] Scheduled `pg_dump` backups and documented restore
- [ ] Actuator health endpoints and structured logs
- [ ] Publish Docker images from CI
- [ ] README: setup, architecture, design decisions, screenshots

Milestones 1–4 cover what a Spring Boot + Angular CV line needs; 5 is the standout feature.

## Open questions

- [ ] Which banks to support first? (Get a sample CSV export from each of your own accounts.)
- [ ] Hosted AI model or a local one (e.g. via Ollama) for full self-hosting?
- [ ] Kotlin or Java for the backend? Kotlin would also build skills for roles like Megaport.
- [ ] Should budgets be shared between two people in the household from the start?
- [ ] Where will it run: a home server, a NAS, or a small cloud VM?

**Decided**

- AI: a configurable endpoint (URL, key, model); the app doesn't host or manage the model.
- Backend language: Java.
- Shared household budgets: out of scope for the first version; follow-up work.
- Hosting: anywhere Docker runs. The only host-specific concern is where database backups are stored.

Background jobs use **RabbitMQ**. A Postgres job queue would also work at this scale; RabbitMQ is a deliberate choice to learn it (retries, dead-lettering, at-least-once delivery, the outbox pattern).

**Still open:** which banks to support first — get a sample CSV export from each of your own accounts.
