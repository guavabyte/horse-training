# Horse Training Management API

!\[CI](https://github.com/guavabyte/horse-training/actions/workflows/ci.yml/badge.svg)

A REST API for running a horse training business: tracking clients, the horses in training, each training stay (with its billing terms), and the daily training sessions logged during a stay.

I built it for my dad's horse training business. Today, keeping track of which horses are in training, who owns them, what each client is paying, and what's been worked on means juggling notes and memory. This app puts all of that in one place, and it's being developed with his direct input, which has shaped several of its rules, like allowing training sessions to be logged after a horse has gone home.

## Tech stack

* **Java 21**, **Spring Boot 4** (Spring Web, Spring Data JPA, Validation)
* **PostgreSQL 17**, with schema migrations managed by **Flyway**
* **Hibernate** (JPA) for persistence
* **Docker Compose** for the local database
* **JUnit**, **Mockito**, **Testcontainers**, and **MockMvc** for testing
* **GitHub Actions** for continuous integration

## Features

* **Horses and clients:** create, view, edit, and archive.
* **Training stays:** start a stay when a horse arrives, with the client responsible and the agreed monthly rate (with or without feed). Edit or correct a stay, and end it when the horse goes home.
* **Active stays view:** every horse currently in training, with its client, in a single request.
* **Training sessions:** log what was worked on each day, with optional duration, focus, and notes. Edit or delete entries logged by mistake.

### Business rules

* A horse can only be in **one active stay at a time**.
* Training sessions must fall **within their stay's dates**. Sessions can still be logged after a stay ends, as long as the date is within the stay.
* A stay's arrival and departure dates can't be changed in a way that would leave existing sessions outside the stay.
* A stay can't be ended twice, and departure dates can't be in the future or before arrival.
* Archived horses and clients can't start new stays.
* Blank optional text is stored as `null`, and names are trimmed, so data stays consistent.

## Design decisions

* **Layered architecture, organized by feature.** Each feature (`horse`, `client`, `stay`, `session`) has its own entity, repository, service, controller, and DTOs. Controllers handle HTTP, services hold business rules, and repositories handle data access.
* **DTOs at the API boundary.** Entities never leave the service layer. Request DTOs carry validation rules; response DTOs expose only what callers need.
* **Rules enforced at more than one layer.** Validation annotations reject bad input early, services return clear error messages, and the database guarantees the most important rules. For example, a **partial unique index** (`WHERE departure\_date IS NULL`) makes a second active stay for the same horse impossible, even if two requests arrive at the same moment.
* **Flyway owns the schema.** All schema changes are versioned SQL migrations; Hibernate only validates that entities match (`ddl-auto: validate`).
* **Soft deletes for horses and clients.** Archiving keeps history intact, since past stays and sessions still reference them.
* **Billing terms stored per stay.** Each stay records its own monthly rate, so a future price change doesn't rewrite what past clients agreed to.
* **No N+1 queries on the main screen.** The active stays query uses a fetch join to load stays, horses, and clients in one query. Relationships are lazy by default, and Open Session in View is disabled, so every query runs deliberately inside the service layer.
* **Consistent error responses.** A global exception handler returns errors in the standard `ProblemDetail` format, including a clean `409 Conflict` when the database rejects a change.

## Running locally

**Prerequisites:** Java 21 and Docker.

1. Clone the repository:

```bash
   git clone https://github.com/guavabyte/horse-training.git
   cd horse-training
   ```

2. Start the PostgreSQL database:

```bash
   docker compose up -d
   ```

3. Start the app (on Windows PowerShell, use `.\\mvnw.cmd` instead of `./mvnw`):

```bash
   ./mvnw spring-boot:run
   ```

   Flyway creates the schema automatically on first start. The API runs at `http://localhost:8080`.

4. Try it:

```bash
   curl -X POST http://localhost:8080/api/horses -H "Content-Type: application/json" -d '{"name": "Gus", "breed": "Quarter Horse"}'
   curl http://localhost:8080/api/horses
   ```

> \*\*Note:\*\* Authentication isn't implemented yet, so the API is currently intended for local development only.

## Running the tests

```bash
./mvnw test
```

Docker must be running: the integration tests start a temporary PostgreSQL container with Testcontainers.

* **Unit tests** (JUnit + Mockito) cover the business rules in the services, such as the stay date rules and the one-active-stay check.
* **Integration tests** run against a real PostgreSQL database. They verify the database constraints directly (including the one-active-stay unique index) and send real HTTP requests with MockMvc to check validation, status codes, and error responses.

GitHub Actions runs the full test suite on every push and pull request.

## API endpoints

### Horses

|Method|Path|Description|
|-|-|-|
|`GET`|`/api/horses`|List active (non-archived) horses|
|`GET`|`/api/horses/{id}`|Get one horse|
|`POST`|`/api/horses`|Create a horse|
|`PUT`|`/api/horses/{id}`|Edit a horse|
|`DELETE`|`/api/horses/{id}`|Archive a horse|

### Clients

|Method|Path|Description|
|-|-|-|
|`GET`|`/api/clients`|List active (non-archived) clients|
|`GET`|`/api/clients/{id}`|Get one client|
|`POST`|`/api/clients`|Create a client|
|`PUT`|`/api/clients/{id}`|Edit a client|
|`DELETE`|`/api/clients/{id}`|Archive a client|

### Training stays

|Method|Path|Description|
|-|-|-|
|`GET`|`/api/stays/active`|Horses currently in training, with their clients|
|`GET`|`/api/stays/{id}`|Get one stay|
|`POST`|`/api/stays`|Start a stay|
|`PUT`|`/api/stays/{id}`|Edit or correct a stay|
|`POST`|`/api/stays/{id}/end`|End a stay|

### Training sessions

|Method|Path|Description|
|-|-|-|
|`GET`|`/api/stays/{stayId}/sessions`|List a stay's sessions, newest first|
|`POST`|`/api/stays/{stayId}/sessions`|Log a session|
|`GET`|`/api/sessions/{id}`|Get one session|
|`PUT`|`/api/sessions/{id}`|Edit a session|
|`DELETE`|`/api/sessions/{id}`|Delete a session|

## Roadmap

* User accounts and login (Spring Security), with clients eventually able to view their own horses' progress
* A mobile-friendly web frontend
* Deployment
* Expected departure dates for planning
* Monthly invoicing
* Interactive API documentation (OpenAPI / Swagger UI)

