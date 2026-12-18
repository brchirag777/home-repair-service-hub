# Home Repair Service Hub (Lab 02)

**Application Name:** `Home Repair Service Hub`  
**Base Package:** `edu.sst.homerepairservicehub`  
**Stack:** Spring Boot 4.1.2, Java 17+, Spring Web MVC, Spring Data JPA (Hibernate ORM), PostgreSQL, Jakarta Bean Validation

---

## 1. Setup & Database Instructions

### Prerequisites
- Java 17+ (tested on JDK 17 / JDK 24)
- PostgreSQL 15+ (tested on PostgreSQL 17.11)

### Create PostgreSQL Database
Create a local PostgreSQL database (never commit database credentials to Git):

```sql
CREATE DATABASE homerepairhub;
-- Optional dedicated database user:
CREATE USER homerepair_user WITH PASSWORD 'your_local_password';
GRANT ALL PRIVILEGES ON DATABASE homerepairhub TO homerepair_user;
```

### Configure Environment Variables
`src/main/resources/application.properties` reads connection settings from environment variables with local defaults:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/homerepairhub
export DB_USERNAME=homerepair_user
export DB_PASSWORD=your_local_password
```

### Run the Application
```bash
./mvnw spring-boot:run
```
The REST API starts on `http://localhost:8080`, and Hibernate (`spring.jpa.hibernate.ddl-auto=update`) automatically creates/updates the `customer_profiles`, `customer_profile_tags`, `repair_requests`, and `repair_request_tags` tables while preserving records across restarts.

### Run Automated Tests
```bash
./mvnw test
```
Automated tests run against an isolated in-memory H2 database in PostgreSQL compatibility mode (`src/test/resources/application.properties`).

---

## 2. Architecture & Entity Relationships

- **`CustomerProfile`** (`edu.sst.homerepairservicehub.entity.CustomerProfile`):
  - `id` (`Long`, auto-generated primary key)
  - `name` (`String`, required)
  - `email` (`String`, required, unique constraint `uk_customer_profiles_email`)
  - `description` (`String`, required, general service area description)
  - `tags` (`List<String>`, persisted via `@ElementCollection` in `customer_profile_tags`)
  - `repairRequests` (`List<RepairRequest>`, `@OneToMany(mappedBy = "owner")`)
  - `createdAt`, `updatedAt` (`LocalDateTime`, server-managed via `@PrePersist` / `@PreUpdate`)
- **`RepairRequest`** (`edu.sst.homerepairservicehub.entity.RepairRequest`):
  - `id` (`Long`, auto-generated primary key)
  - `title` (`String`, required)
  - `description` (`String`, required)
  - `tags` (`List<String>`, persisted via `@ElementCollection` in `repair_request_tags`)
  - `owner` (`CustomerProfile`, required `@ManyToOne` foreign key `owner_id`)
  - `createdAt`, `updatedAt` (`LocalDateTime`, server-managed via `@PrePersist` / `@PreUpdate`)

---

## 3. REST API Endpoints

### `CustomerProfileController` (`/api/profiles`)
| HTTP | Endpoint Path | Java Method | Success Status | Error Statuses |
|---|---|---|---|---|
| `POST` | `/api/profiles` | `create` | `201 Created` | `400 Bad Request`, `409 Conflict` |
| `GET` | `/api/profiles` | `findAll` | `200 OK` | — |
| `GET` | `/api/profiles/{id}` | `findById` | `200 OK` | `400 Bad Request`, `404 Not Found` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200 OK` | `400 Bad Request`, `404 Not Found`, `409 Conflict` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200 OK` (`[]` if none) | `400 Bad Request` (missing/blank `tag`) |

### `RepairRequestController` (`/api/listings`)
| HTTP | Endpoint Path | Java Method | Success Status | Error Statuses |
|---|---|---|---|---|
| `POST` | `/api/listings` | `create` | `201 Created` | `400 Bad Request`, `404 Not Found` (missing owner) |
| `GET` | `/api/listings` | `findAll` | `200 OK` | — |
| `GET` | `/api/listings/{id}` | `findById` | `200 OK` | `400 Bad Request`, `404 Not Found` |
| `PUT` | `/api/listings/{id}` | `replace` | `200 OK` | `400 Bad Request`, `404 Not Found` (missing listing or owner) |
| `PATCH` | `/api/listings/{id}` | `patch` | `200 OK` | `400 Bad Request`, `404 Not Found` (missing listing or owner) |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200 OK` (`[]` if none) | `400 Bad Request` (missing/blank `tag`) |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200 OK` (`[]` if none) | `400 Bad Request`, `404 Not Found` (unknown owner) |

---

## 4. DTO Design Decisions & Update Semantics (`PUT` vs `PATCH`)

All DTOs live in `edu.sst.homerepairservicehub.dto`, keeping JPA entities strictly inside the persistence and service layers:

### CustomerProfile DTOs
- **`CustomerProfileCreateRequest`** (`POST`) & **`CustomerProfileReplaceRequest`** (`PUT`):
  - `name` (required, `@NotBlank`, max 100 chars)
  - `email` (required, `@NotBlank`, `@Email`, max 255 chars; checked case-insensitively for uniqueness -> `409 Conflict`)
  - `description` (required, `@NotBlank`, max 2000 chars)
  - `tags` (optional `List<String>` of non-blank tags up to 50 chars each; trimmed and deduplicated case-insensitively. On `POST`, omitted/`null` initializes an empty tag list `[]`; on `PUT`, omitted/`null` or `[]` replaces existing tags with `[]`).
- **`CustomerProfilePatchRequest`** (`PATCH`):
  - `name`, `email`, `description`, `tags` — all optional.
  - If a string field is supplied (non-null), it must not be blank and must satisfy length/email format rules (`400 Bad Request` otherwise).
- **`CustomerProfileResponse`**:
  - `id`, `name`, `email`, `description`, `tags`, `createdAt`, `updatedAt`.
  - Server-managed fields (`id`, `createdAt`, `updatedAt`) are never accepted in write DTOs and cannot be overwritten by clients.

### RepairRequest DTOs
- **`RepairRequestCreateRequest`** (`POST`) & **`RepairRequestReplaceRequest`** (`PUT`):
  - `title` (required, `@NotBlank`, max 200 chars)
  - `description` (required, `@NotBlank`, max 2000 chars)
  - `tags` (optional `List<String>` of non-blank category tags up to 50 chars each; on `PUT`, omitted/`null` or `[]` replaces existing tags with `[]`)
  - `ownerId` (required `@NotNull Long` referencing an existing `CustomerProfile`; also accepts `customerId` via `@JsonAlias("customerId")`. Returns `404 Not Found` if the referenced customer profile does not exist).
- **`RepairRequestPatchRequest`** (`PATCH`):
  - `title`, `description`, `tags`, `ownerId` — all optional.
  - Supplied fields are validated (non-blank text, valid existing `ownerId`).
- **`RepairRequestResponse`**:
  - `id`, `title`, `description`, `tags`, `ownerId`, `ownerName`, `createdAt`, `updatedAt`.

### Explicit `null` & Omitted Field Handling on `PATCH`
- **`PUT` (Full Replace):** Client supplies the full editable state. Every editable field on the entity is replaced, while generated `id` and `createdAt` are preserved.
- **`PATCH` (Partial Update):** Both **omitted fields** and **explicit `null` values** (e.g., `{"description": "Updated", "name": null, "tags": null}`) deserialize to `null` in the `*PatchRequest` DTO and **leave the existing persisted values unchanged**. To explicitly clear a tag collection during `PATCH`, pass an empty array (`"tags": []`).

---

## 5. Sample Walkthrough Examples (`curl`)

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

### 2. Create "Leaking kitchen tap" under Sam Patel (`201 Created`)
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

### 3. Search Each Record by Tag (Case-Insensitive, Complete Tag, Distinct)
```bash
curl -i "http://localhost:8080/api/profiles/search?tag=NORTH-DISTRICT"
curl -i "http://localhost:8080/api/listings/search?tag=PlUmBiNg"
```

### 4. Retrieve Listings Through Owner (`200 OK`)
```bash
curl -i http://localhost:8080/api/listings/by-owner/1
```

### 5. Full Replace (`PUT`) vs Partial Update (`PATCH`)
```bash
# Full replace (PUT)
curl -i -X PUT http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Sam Patel",
    "email": "sam@example.test",
    "description": "Customer in North & Central District",
    "tags": ["north-district", "central-district"]
  }'

# Partial update (PATCH) — updates description while preserving name, email, and tags
curl -i -X PATCH http://localhost:8080/api/profiles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "description": "Customer in North District",
    "name": null
  }'
```

---

## 6. Verification Results & Postman Collection

- **Postman Collection:** Included at [HomeRepairServiceHub-Lab02.postman_collection.json](HomeRepairServiceHub-Lab02.postman_collection.json) (23 requests covering both modules, `POST`, `GET`, `PUT`, `PATCH`, mixed-case tag search, empty results, owner lookups, and `400`/`404`/`409` errors).
- **Automated Integration Tests (`./mvnw test`):**
  - `HomeRepairServiceHubApplicationTests`: Verifies Spring Boot context & JPA configuration load cleanly.
  - `HomeRepairServiceHubApiIntegrationTests`: End-to-end `MockMvc` suite verifying:
    - Sample walkthrough (`Sam Patel` + `Leaking kitchen tap` + tag searches + `by-owner` retrieval)
    - Complete-tag case-insensitive matching (`NORTH-DISTRICT` matches `north-district`, partial `north` returns `[]`) and `DISTINCT` results
    - `PUT` full state replacement preserving generated IDs
    - `PATCH` single-field updates and explicit `null` handling preserving untouched fields
    - DTO-only JSON payloads (no leaked JPA entity graphs)
    - `409 Conflict` on exact and mixed-case duplicate emails (`POST`, `PUT`, `PATCH`)
    - `404 Not Found` on missing profile/listing IDs and unknown `ownerId` references (while existing owners with zero listings return `200 OK` with `[]`)
    - `400 Bad Request` on missing required fields, invalid emails, blank patched fields, and blank/missing search tags
- **Live PostgreSQL 17.11 & Server Restart Verification:**
  - Started the application against local PostgreSQL (`homerepairhub`) via `./mvnw spring-boot:run`.
  - Executed all 19 live HTTP checks across `/api/profiles` and `/api/listings` (`201`, `200`, `400`, `404`, `409`).
  - Stopped and restarted the Spring Boot process and re-queried `/api/profiles`, `/api/listings`, and `/api/listings/search?tag=PLUMBING`, confirming all records and `PUT`/`PATCH` updates persisted across restarts in PostgreSQL.
