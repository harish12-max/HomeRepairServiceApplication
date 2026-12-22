# Home Repair Service Hub — Lab 02

Spring Boot foundation for the **Home Repair Service Hub** project (`edu.sst.homerepairservicehub`).

This submission implements the **Lab 02** requirements with two persisted modules—`CustomerProfile` and `RepairRequest`—connected to a relational database with DTO-based REST APIs, input validation, case-insensitive tag search, owner lookups, and verified restart persistence.

---

## Alignment with Final Project Brief

The full **Home Repair Service Hub** brief defines a marketplace connecting homeowners' repair requests to provider quotes and tracked bookings.

| Included in Lab 02 | Deferred to Later Labs (per Lab 02 brief) |
| --- | --- |
| `CustomerProfile` entity, repository, service, DTOs, controller | Provider accounts |
| `RepairRequest` entity linked to `CustomerProfile`, repository, service, DTOs, controller | Quotes & single-active-quote rules |
| Relational persistence (file-backed H2 default, PostgreSQL profile included) | Bookings, concurrency locking, & agreed price/date |
| CRUD (`POST`, `GET`, `PUT`, `PATCH`), case-insensitive tag search, owner lookup | Private exact address visibility |
| Validation & HTTP status codes (`201`, `200`, `400`, `404`, `409`) | Job tracking & notifications |
| Postman collection & automated integration/restart tests | Authentication (JWT), pagination, and global error handler (`@RestControllerAdvice`) |

---

## Project Structure

- Entry point: `edu.sst.homerepairservicehub.HomeRepairServiceHubApplication`
- Application name: `Home Repair Service Hub` (`spring.application.name`)
- Packages:
  - `entity`: `CustomerProfile`, `RepairRequest`
  - `dto`:
    - `CustomerProfileCreateRequest`, `CustomerProfileReplaceRequest`, `CustomerProfilePatchRequest`, `CustomerProfileResponse`
    - `RepairRequestCreateRequest`, `RepairRequestReplaceRequest`, `RepairRequestPatchRequest`, `RepairRequestResponse`
  - `repository`: `CustomerProfileRepository`, `RepairRequestRepository`
  - `service`: `CustomerProfileService`, `RepairRequestService`
  - `controller`: `CustomerProfileController`, `RepairRequestController`
- Postman collection: `postman/HomeRepairServiceHub-Lab02.postman_collection.json`

---

## Setup & Database Instructions

### Prerequisites
- Java 21 or newer (compiled with `--release 21`, verified on JDK 25.0.1)
- Maven Wrapper (`./mvnw` / `.\mvnw.cmd`) is included — no global Maven install required

### Default Database (File-Backed H2)
By default (`src/main/resources/application.properties`), the app connects to a **file-backed H2 relational database** at:

```properties
spring.datasource.url=jdbc:h2:file:./data/homerepairdb
spring.datasource.username=sa
spring.datasource.password=
```

Because it is file-backed rather than in-memory, **all created profiles and repair requests survive application restarts**.
- H2 Web Console: `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/homerepairdb`, user: `sa`, blank password)
- `data/` is ignored in `.gitignore`.

### Optional PostgreSQL Profile
`src/main/resources/application-postgres.properties` is preconfigured for PostgreSQL (`org.postgresql:postgresql:42.7.14`). Activate it with:

```bash
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=postgres   # Windows PowerShell
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres       # macOS / Linux
```

Environment variable overrides (with defaults):
- `DB_URL` (`jdbc:postgresql://localhost:5432/homerepairservicehub`)
- `DB_USERNAME` (`postgres`)
- `DB_PASSWORD` (`postgres`)

### Run the Application & Tests

```bash
# Windows PowerShell
.\mvnw.cmd spring-boot:run
.\mvnw.cmd clean test

# macOS / Linux
./mvnw spring-boot:run
./mvnw clean test
```

*(If running on JDK 25 where Mockito warns about inline agent self-attachment, pass `-DargLine=-javaagent:<path-to-mockito-core.jar>` to `mvn test`.)*

---

## API Endpoints

### `CustomerProfileController` (`/api/profiles`)

| Method | Path | Controller/Service Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/profiles` | `create` | `201 Created` (+ `Location` header) |
| `GET` | `/api/profiles` | `findAll` | `200 OK` |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` |
| `GET` | `/api/profiles/search?tag=...` | `searchByTag` | `200 OK` |

### `RepairRequestController` (`/api/listings`)

| Method | Path | Controller/Service Method | Success Status |
| --- | --- | --- | --- |
| `POST` | `/api/listings` | `create` | `201 Created` (+ `Location` header) |
| `GET` | `/api/listings` | `findAll` | `200 OK` |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` |
| `GET` | `/api/listings/search?tag=...` | `searchByTag` | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` |

### Error Status Codes
No global `@RestControllerAdvice` error handler is used (per Lab 02 scope). Errors use Jakarta Bean Validation and `ResponseStatusException` with `server.error.include-message=always`:
- `400 Bad Request` — blank/missing required fields, invalid email format, blank tag search parameter, blank/null tag elements, or missing `tags` on `PUT`.
- `404 Not Found` — missing profile, missing listing, or unknown `ownerId` on create/replace/patch/`by-owner/{ownerId}`.
- `409 Conflict` — duplicate contact email (case-insensitive) on create, replace, or patch.

List and search endpoints with no matches return `200 OK` with `[]`.

---

## Repository Queries

- `CustomerProfileRepository`
  - `findByEmailIgnoreCase(String email)` — case-insensitive email uniqueness check.
  - `findDistinctByTag(@Param("tag") String tag)` — custom JPQL using bound parameter `:tag`:
    `SELECT DISTINCT p FROM CustomerProfile p JOIN p.tags t WHERE LOWER(t) = LOWER(:tag)`
- `RepairRequestRepository`
  - `findDistinctByTag(@Param("tag") String tag)` — custom JPQL using bound parameter `:tag`:
    `SELECT DISTINCT r FROM RepairRequest r JOIN r.tags t WHERE LOWER(t) = LOWER(:tag)`
  - `findByOwner_Id(Long ownerId)` — retrieves listings belonging to `owner` (the service first verifies the profile exists via `existsById(ownerId)` and returns `404` otherwise).

---

## DTO Design & PATCH Explicit `null` Handling

Entities stay inside the persistence and service layers; controllers only accept request DTOs and return response DTOs (implemented as Java `record`s).

- **`CustomerProfileResponse`**: `{ id, name, email, description, tags }`
- **`RepairRequestResponse`**: `{ id, title, description, tags, ownerId }`
- **Tags**: stored in `@ElementCollection` `LinkedHashSet` tables (`customer_profile_tags`, `repair_request_tags`). Input tags are trimmed, rejected with `400` if null/blank, and deduplicated case-insensitively while preserving order.
- **`POST` (Create)**: requires core fields (`name`, `email`, `description` or `title`, `description`, `ownerId`). Omitted `tags` defaults to `[]`.
- **`PUT` (Replace)**: requires the **full editable state**, including non-null `tags` (use `[]` if empty). Generated `id` is always preserved. Updating a profile with its own email (even in different casing) succeeds without conflict.
- **`PATCH` (Partial Update) & explicit `null`**:
  - Both **omitted fields** and **explicit JSON `null` values** deserialize to `null` in the patch DTO and are treated as **no-op** (the existing persisted value is preserved).
  - Any supplied **non-null** value is validated before saving: blank strings (`""`, `"   "`), invalid emails, or blank tag items return `400 Bad Request`; conflicting emails return `409 Conflict`; unknown `ownerId` returns `404 Not Found`.

---

## Sample Walkthrough (`curl`)

### 1. Create Sam Patel (`201 Created`)
```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Sam Patel",
    "email": "sam@example.test",
    "description": "Customer in North District",
    "tags": ["north-district"]
  }'
```

### 2. Create Leaking kitchen tap under Sam Patel (`201 Created`)
```bash
curl -i -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Leaking kitchen tap",
    "description": "Kitchen tap leaks at the base",
    "tags": ["plumbing"],
    "ownerId": 1
  }'
```

### 3. Case-insensitive complete-tag search (`200 OK`)
```bash
curl "http://localhost:8080/api/profiles/search?tag=North-District"
curl "http://localhost:8080/api/listings/search?tag=PLUMBING"
```

### 4. Retrieve listings through owner (`200 OK`)
```bash
curl http://localhost:8080/api/listings/by-owner/1
```

### 5. Partial update with explicit `null` preserving other fields (`200 OK`)
```bash
curl -i -X PATCH http://localhost:8080/api/listings/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Urgent leaking kitchen tap",
    "description": null
  }'
```

---

## Verification Results

Automated test suite executed with Maven (`mvn test` on Spring Boot 3.5.8 / Java 25.0.1, compiling for Java 21):

- **`Lab02ApiIntegrationTest`** (4/4 passed):
  - `sampleWalkthroughAndFullCrudWork` — `POST`/`GET` list/`GET` by ID, mixed-case exact tag search, partial tag returns `[]`, and owner lookup for **Sam Patel** and **Leaking kitchen tap**.
  - `profilePutReplacesFullStateAndPatchPreservesOmittedAndExplicitNullFields` — `PUT` replaces full state (case-insensitive dedup + own email allowed), `PATCH` preserves explicit `null` and omitted fields, `PUT` missing `tags` returns `400`.
  - `listingPutAndPatchPreserveIdAndValidateOwner` — `PATCH` preserves omitted and explicit `null` fields, `PUT` replaces full state and reassigns owner, existing owner with 0 listings returns `200 []`, unknown owner on `PATCH` returns `404`.
  - `errorStatusesForValidationNotFoundAndConflict` — `409` duplicate email (create & patch, case-insensitive), `400` invalid email / blank tag search / blank patch name / blank tag item, `404` missing profile/listing/owner.
- **`PersistenceAcrossRestartTest`** (1/1 passed):
  - Boots a live Spring Boot HTTP server against a file-backed H2 database, creates **Sam Patel** and **Leaking kitchen tap** via `POST`, shuts down the context completely, starts a fresh server context on the same H2 file, and confirms both records, tags, and owner link survive via `GET`.

Total: **`Tests run: 5, Failures: 0, Errors: 0, Skipped: 0` — `BUILD SUCCESS`**.

### Postman Collection Checklist
Import `postman/HomeRepairServiceHub-Lab02.postman_collection.json` to run the same walkthrough interactively:
- Create/list/get/replace/patch/search for both `/api/profiles` and `/api/listings`
- Verify explicit `null` in `PATCH` preserves existing field values
- Verify mixed-case tag search matches and partial tag returns `[]`
- Verify `/api/listings/by-owner/{ownerId}` returns `200` for an existing owner and `404` for an unknown owner (`9999`)
- Verify `400` (invalid input / blank tag), `404` (missing record / unknown owner), and `409` (duplicate email)

---

## Submission Checklist
- [ ] Initialize/push to your GitHub repository (confirm instructor access)
- [ ] Copy the full commit hash of the pushed commit
- [ ] Submit name, SST email, SST roll number, repository URL, and commit hash on the Lab 02 form
