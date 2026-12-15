# Teleprompter — Peer-to-Peer Parcel Delivery Backend API
![CI](https://github.com/AjimTamboli-Web/Teleprompter/actions/workflows/ci.yml/badge.svg)

A production-oriented RESTful backend built with **Java 17** and **Spring Boot 4.1.1** that connects intercity travelers with spare luggage capacity to senders needing reliable parcel delivery. The system enforces strict finite-state lifecycles, optimistic concurrency control, stateless HS256 JWT authentication, and service-layer ownership checks (IDOR protection) across multi-party delivery workflows.

> **Profile Note:** The default profile is `dev` so you can run the project locally, seed 8 sample Indian cities automatically on first start, and explore Swagger UI right away. Always set `SPRING_PROFILES_ACTIVE=prod` for any real deployment.

## Key Features

- **Stateless JWT Authentication & RBAC:** HS256 token issuance and verification via Spring OAuth2 Resource Server (`NimbusJwtEncoder` / `NimbusJwtDecoder`), `USER` and `ADMIN` role separation, and a BCrypt comparison against a dummy hash when the email is unknown to equalize response time.
- **IDOR & Ownership Enforcement:** Caller identity is extracted exclusively from `@AuthenticationPrincipal Jwt` (`sub` claim) rather than request payloads, enforcing `Find -> Owner -> State` validation order across journeys, parcels, and delivery requests.
- **Finite-State Machines & Cascade Lifecycles:** Explicit transition tables for `JourneyStatus` and `DeliveryRequestStatus` (while `ParcelStatus` is set directly in services behind checks), with safe entity-loop cascade cancellations that reopen matched parcels when a journey is cancelled.
- **Route Search with Stable Pagination:** Date-windowed journey search using half-open intervals (`[startOfDay, nextDayStart)`), `@EntityGraph` fetch plans on list endpoints (journey search, request list, parcel list) to reduce N+1 selects, and deterministic `ORDER BY id` tie-breakers across paginated endpoints.
- **Optimistic Concurrency Control:** `@Version` locking on mutable entities (`Journey`, `Parcel`, `DeliveryRequest`) to prevent concurrent overbooking without holding pessimistic database locks.
- **Consistent API Error Contract:** Unified 5-field `ErrorResponse` JSON (`timestamp`, `status`, `error`, `message`, `path`) across domain exceptions, framework HTTP errors (`404` unknown routes, `405` method not allowed, `415` unsupported media type), and Spring Security filter-chain `401`/`403` handlers.
- **Profile-Gated OpenAPI / Swagger UI:** Interactive Swagger UI documentation enabled only in the `dev` profile with Bearer JWT authorization support (`@SecurityRequirements` marks public auth endpoints open).

## Tech Stack

- **Language & Runtime:** Java 17
- **Framework:** Spring Boot 4.1.1 (Spring Web, Spring Data JPA, Spring Security, OAuth2 Resource Server, Jakarta Bean Validation)
- **Database:** PostgreSQL
- **JSON Serialization:** Jackson 3 (`tools.jackson.databind`)
- **API Documentation:** Springdoc OpenAPI 3 (`springdoc-openapi-starter-webmvc-ui`)
- **Testing:** JUnit 5, Mockito, Spring Boot `@WebMvcTest` + `MockMvc`
- **Build & Tooling:** Maven (`mvnw`), Lombok, `springboot4-dotenv`

## Architecture & Request Lifecycle

The application follows a strict layered architecture (`Controller -> Service -> Repository -> PostgreSQL`) where controllers handle HTTP and JWT principal extraction, services enforce ownership and state transitions inside `@Transactional` boundaries, and repositories execute optimized JPA queries.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Filter as Security Filter Chain (NimbusJwtDecoder)
    participant ErrHandler as SecurityErrorHandler (401 / 403 JSON)
    participant Controller as REST Controller (@AuthenticationPrincipal)
    participant Service as Service Layer (@Transactional)
    participant DB as PostgreSQL (@Version + @EntityGraph)

    Client->>Filter: HTTP Request + Authorization: Bearer token
    alt Missing, Expired, or Tampered JWT
        Filter->>ErrHandler: AuthenticationException
        ErrHandler-->>Client: 401 Unauthorized (ErrorResponse JSON)
    else Insufficient Role (USER on /api/admin/**)
        Filter->>ErrHandler: AccessDeniedException
        ErrHandler-->>Client: 403 Forbidden (ErrorResponse JSON)
    else Valid JWT & Authorized Route
        Filter->>Controller: Forward Authenticated Jwt Principal
        Controller->>Controller: Extract UUID from sub claim and validate @Valid DTO
        Controller->>Service: Execute business operation(id, currentUserId)
        Service->>DB: 1. Find Entity (404 if missing)
        Service->>Service: 2. Verify Ownership (403 if non-owner)
        Service->>Service: 3. Validate State Machine (422 if invalid transition)
        Service->>DB: Flush and Commit (@Version optimistic lock check)
        DB-->>Service: Updated Entity
        Service-->>Controller: Mapped "Entity to DTO"
        Controller-->>Client: 200 OK / 201 Created (JSON)
    end
```

## How to Run Locally


### Prerequisites
- Tested with **Java 17** and **PostgreSQL 18** running locally on port `5432`

### 1. Create the Database
Create an empty PostgreSQL database named `teleprompter_db`:

```sql
CREATE DATABASE teleprompter_db;
```

### 2. Configure Environment Variables
Copy `.env.example` to `.env` in the project root and set your local database credentials and a Base64-encoded 256-bit (32+ byte) JWT secret:

```bash
cp .env.example .env
```

Generate a 32-byte Base64 `JWT_SECRET` in PowerShell:

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

### 3. Run the Application
By default, `spring.profiles.default=dev` is active, which auto-creates tables, enables Swagger UI, and runs `DevDataSeeder` so **on first start in `dev`, sample cities are created** automatically if the `city` table is empty:

```bash
# Windows (cmd / PowerShell)
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

> **Production Warning:** Never deploy with the default `dev` profile. Always set `SPRING_PROFILES_ACTIVE=prod` (or pass `-Dspring-boot.run.profiles=prod`) in production to switch Hibernate to `ddl-auto=validate`, disable SQL logging, skip dev seeders, and disable public Swagger endpoints.

### 4. Explore via Swagger UI
1. Open `http://localhost:8080/swagger-ui.html` in your browser.
2. Register a user via `POST /api/users` and log in via `POST /api/auth/login` to obtain an `accessToken`.
3. Click **Authorize** at the top right, paste the token, and test protected endpoints using the seeded city IDs.


** Once the app is running in `dev` mode (which seeds 8 Indian cities on startup), open `http://localhost:8080/swagger-ui.html` and run this complete lifecycle:

### 5. Try It in Two Minutes (Swagger UI Flow)  (End-to-End Flow)
1. **Register two users** via `POST /api/users` (e.g., a traveler `alice@example.com` and a sender `bob@example.com`).
2. **Log in as Traveler (Alice)** via `POST /api/auth/login`, copy `accessToken`, click **Authorize** at the top right, and paste the token.
3. **Publish a Journey** via `POST /api/journeys` using seeded city IDs (e.g., `sourceCityId: 1`, `destinationCityId: 2`) and a future departure window.
4. **Switch to Sender (Bob):** Log in as Bob, click **Authorize** -> **Logout**, paste Bob's token, and **Create a Parcel** via `POST /api/parcels` on the same route (`1 -> 2`).
5. **Send a Delivery Request** as Bob via `POST /api/delivery-requests` linking Bob's `parcelId` and Alice's `journeyId`.
6. **Accept & Fulfill as Traveler (Alice):** Re-authorize with Alice's token and call `POST /api/delivery-requests/{id}/accept` — observe the journey's `availableWeightCapacity` decrease and the parcel transition to `MATCHED`.

## How to Run Tests

The automated test suite is self-contained and requires no running PostgreSQL instance, Docker, or `.env` file:

- **Service Unit Tests (`JourneyServiceTest`):** JUnit 5 + Mockito tests covering ownership guards, check ordering, state machine rejections, active-request completion blocks, and multi-entity cascade cancellations.
- **Security Slice Tests (`JourneyControllerSecurityTest`):** `@WebMvcTest` + `MockMvc` tests verifying `401` JSON responses, `WWW-Authenticate: Bearer` headers, `403` vs `ADMIN` role routing, principal extraction, and HS256 payload-tampering rejection using real signed tokens from `JwtService`.

```bash
# Windows (cmd / PowerShell)
.\mvnw.cmd test

# macOS / Linux
./mvnw test
```

## Design Decisions & Trade-Offs

- **Capacity Reserved at Acceptance, Not Creation:** Creating a delivery request leaves `availableWeightCapacity` untouched; capacity is deducted only when the traveler accepts the request (`422` if insufficient capacity remains). This prevents senders from locking up a traveler's capacity with unaccepted spam requests.
- **One Request per `(parcel_id, journey_id)` Forever & Leaving Other `PENDING` Requests Open:** A composite database unique constraint prevents duplicate requests for the same parcel-journey pair (`409 Conflict`). When one request is accepted, competing `PENDING` requests on that parcel remain `PENDING` rather than auto-cancelling—if the accepted traveler later cancels, the sender retains active backup options without re-applying.
- **Optimistic Locking (`@Version`):** Accepting or cancelling an accepted request mutates three rows (`DeliveryRequest`, `Journey`, `Parcel`). `@Version` prevents lost updates under concurrent modifications without holding pessimistic database row locks.
- **Primary Key Strategy (`SEQUENCE`, `IDENTITY`, and `UUID`):** `Parcel` and `DeliveryRequest` use database `SEQUENCE` IDs (keeping the option open for Hibernate JDBC batching if `hibernate.jdbc.batch_size` is enabled later), `Journey` and `City` use `IDENTITY`, and `User` uses `UUID` primary keys to prevent account enumeration in URLs and JWT `sub` claims.
- **Authorization Order & `403` vs `404` Choice:** Service methods strictly execute `Find (404) -> Owner (403) -> State (422)`. Non-owners receive `403 Forbidden` (accepting the trade-off that sequential IDs reveal record existence) so unauthorized callers never learn the internal workflow state of someone else's resource.
- **Stateless JWT Role Claims & `ACTIVE` Account Checks:** Because `role` lives inside the signed JWT, a role demotion or ban takes effect at token expiry (at most 60 minutes). To mitigate stale account status on high-impact actions, `publishJourney` and `createParcel` also verify `UserStatus.ACTIVE` against the database.
- **Dummy BCrypt Login Check & `WWW-Authenticate` Header:** When an email is not found during login, `UserService` still runs a BCrypt comparison against a dummy hash to equalize response time. Unauthenticated `401` responses send a `WWW-Authenticate: Bearer` header alongside the JSON `ErrorResponse`.
- **HS256 Signing & Entity-Loop Cascades:** Uses symmetric HS256 with a single `SecretKey` bean and a startup fail-fast guard (`< 32` decoded bytes) for simplicity in a single-service deployment (`RS256` would be preferred for multi-service verification). Cascade cancellations loop over managed entities rather than using bulk JPQL updates so Hibernate dirty checking, `@UpdateTimestamp`, and `@Version` increments remain intact.

## Known Limitations & Roadmap

- **Database Migrations:** Currently uses `ddl-auto=update` in `dev` and `validate` in `prod`; introducing Flyway for version-controlled schema migrations is the next step.
- **No Automatic Journey Expiration:** Journeys do not transition to an expired state automatically via a background scheduler; departure time validity is enforced when creating or accepting requests.
- **Stale `PENDING` Requests After Journey Departure:** `PENDING` requests attached to a journey that has already moved to `IN_PROGRESS` remain `PENDING` rather than auto-expiring.
- **Missing User Lookup & Token Revocation:** There is currently no user profile lookup endpoint (`GET /api/users/me`), and short-lived stateless tokens cannot be revoked immediately before expiry (refresh token rotation and a token blocklist are planned).
- **Notifications, Payments & Rate Limiting:** Email/push notifications, escrow payments, handover OTP verification, and endpoint rate limiting are out of scope for V1.

## API Preview (Swagger UI)

![Swagger UI](docs/swagger-ui.png)

## About

Built by **Ajim Tamboli** — Backend Java / Spring Boot Developer.  
GitHub: [github.com/AjimTamboli-Web](https://github.com/AjimTamboli-Web)