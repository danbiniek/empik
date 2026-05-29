# Coupon Service

A REST service for managing discount coupons. It supports creating coupons and redeeming them with country-based restrictions resolved from the caller's IP address.

---

## Getting Started

### Prerequisites

- Java 25
- Maven
- Docker and Docker Compose

### Running the application

The project uses Spring Boot Docker Compose integration, so starting the database and observability stack is automatic.

```bash
# Clone the repository and run:
mvn spring-boot:run
```

This starts PostgreSQL, Prometheus, and Grafana automatically alongside the application.

If you prefer to manage Docker manually:

```bash
docker compose up -d
mvn spring-boot:run
```

### Ports

| Service     | Port |
|-------------|------|
| Application | 8080 |
| PostgreSQL  | 5432 |
| Prometheus  | 9090 |
| Grafana     | 3000 |

### Running tests

```bash
mvn test
```

Integration and E2E tests use Testcontainers, so Docker must be available.

---

## API

Interactive API documentation is available at [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) after starting the application.

### Create a coupon

```
POST /v1/coupon
```

**Request body:**

```json
{
  "code": "SPRING2025",
  "maxUse": 100,
  "countryCode": "PL"
}
```

`countryCode` is optional. If not provided, the coupon can be redeemed from any country.

**Responses:**

| Status | Meaning |
|--------|---------|
| 201 | Coupon created |
| 400 | Invalid input (empty code, maxUse < 1, invalid country format) |
| 409 | Coupon with this code already exists |

---

### Redeem a coupon

```
PUT /v1/coupon/redeem
```

**Request body:**

```json
{
  "code": "SPRING2025"
}
```

The caller's country is resolved from their IP address automatically. The service reads `X-Forwarded-For` header when present (e.g. behind a load balancer), falling back to the remote address.

**Responses:**

| Status | Meaning |
|--------|---------|
| 200 | Coupon redeemed successfully |
| 403 | Country not allowed for this coupon |
| 404 | Coupon not found |
| 410 | Coupon exhausted (max uses reached) |
| 503 | Geolocation service unavailable |

---

## Architecture

The project follows a layered architecture that keeps business logic independent of frameworks and infrastructure details.

```
domain/
  coupon/
    Coupon.java               # Core domain entity (record)
    CouponRepository.java     # Repository interface (port)
    GeoLocationClient.java    # Geolocation interface (port)
    RedeemStatus.java         # Domain-level result type

application/
  coupon/
    CouponService.java        # Use cases: create and redeem
    CouponMetrics.java        # Business metrics
    dto/                      # Application-level DTOs and result types

infrastructure/
  clients/
    GeoLocationWithFallbackClient.java  # Geolocation with primary + fallback
  persistence/coupon/
    JpaCouponRepository.java  # Repository implementation
    SpringCouponRepository.java
    model/CouponModel.java    # JPA entity
  rest/coupon/
    CouponController.java     # HTTP layer
    GlobalExceptionHandler.java
```

### Key design choices

**Domain isolation.** The domain layer has no dependency on Spring, JPA, or any external library. `CouponRepository` and `GeoLocationClient` are interfaces defined in the domain, and infrastructure implements them. This makes the core logic easy to test in isolation and easy to swap implementations if needed.

**Result types instead of exceptions for business outcomes.** `RedeemStatus` and `RedeemResult` are sealed interfaces with exhaustive pattern matching in the service and controller. Using exceptions for expected business outcomes (coupon exhausted, country not allowed) is a common Spring pattern but it mixes control flow with error handling, which reduces readability. Sealed types make all possible outcomes explicit at the type level and force the caller to handle each case.

**Pessimistic locking for redemption.** The redeem operation uses a `SELECT FOR UPDATE` query. Under high concurrent load, optimistic locking would cause frequent conflicts and expensive retries. Pessimistic locking ensures that reads always reflect the latest state and eliminates the retry problem entirely. The trade-off is reduced throughput under extreme load, but for a coupon system this is the safer choice.

**Coupon creation: optimistic approach.** Creating a coupon does not use a lock. The service attempts to save and catches `DataIntegrityViolationException` as a safety net for the rare concurrent duplicate case. For the common case (coupon already exists from a previous day), a `findByCode` check is done first to avoid the cost of a failed transaction. This is a deliberate trade-off: the check-then-act sequence has a small race window, but the database `UNIQUE` constraint is the actual source of truth.

**Geolocation with fallback and circuit breaker.** Both free-tier providers (ipwho.is and ip-api.com) have request limits, so using two providers increases overall capacity. More importantly, relying on a single external service with no fallback is a reliability risk. Resilience4j circuit breakers are configured on both the primary and fallback paths. If the primary trips its circuit breaker, requests go directly to the fallback. If both fail, the service returns 503 rather than hanging.

**IP geolocation caching.** Country resolution results are cached in-memory using Caffeine (`@Cacheable` on both primary and fallback methods). The same IP address rarely changes its country, so hitting an external API on every redeem request is wasteful. An in-memory cache is a deliberate simplification — it avoids the operational overhead of a shared cache like Redis, at the cost of each application instance maintaining its own cache. In a multi-instance deployment this means the first request from a given IP on each instance will hit the external API, which is an acceptable trade-off given the low cost of that miss.

**Flyway for schema management.** Using `ddl-auto: create` or `update` is not suitable for production. Flyway gives explicit, versioned control over schema changes, works reliably across environments, and does not require any ORM-specific annotations on entities to manage the schema.

---

## Observability

The service exposes metrics via Micrometer with a Prometheus registry.

Business metrics tracked:

| Metric | Description |
|--------|-------------|
| `coupon.create.success` | Successful coupon creations |
| `coupon.create.already_exist` | Duplicate creation attempts |
| `coupon.redeem.success` | Successful redemptions |
| `coupon.redeem.failed{reason=country_not_allowed}` | Redemptions blocked by country |
| `coupon.redeem.failed{reason=exhausted}` | Redemptions blocked by max use |
| `coupon.redeem.failed{reason=not_exist}` | Redemptions for unknown coupons |
| `geolocation.success{flow=primary\|fallback}` | Successful geolocation lookups |
| `geolocation.failed{flow=primary\|fallback}` | Failed geolocation lookups |

Timing metrics (`@Timed`) are recorded for both `createCoupon` and `redeemCoupon` with p50, p95, and p99 percentiles.

Actuator endpoints available at `/actuator`: `health`, `info`, `metrics`, `prometheus`.

Grafana is available at [http://localhost:3000](http://localhost:3000). Add `http://prometheus:9090` as a Prometheus data source to start building dashboards.
---

## Scalability notes

The service is stateless, so horizontal scaling comes down to running multiple instances behind a load balancer. The main bottleneck under high load is the database, specifically the pessimistic lock on redemption.

**Redemption throughput** is limited by how fast Postgres can process `SELECT FOR UPDATE` on a single row. For a coupon with thousands of concurrent redemption attempts this becomes a queue. In practice, coupons with very high `maxUse` limits and viral traffic are the worst case. If this becomes a problem, the lock scope could be narrowed (e.g. partitioned counters), but for most real-world coupon scenarios pessimistic locking on a single row is sufficient and keeps the implementation simple.

**Geolocation** does not hit external APIs under load. Results are cached in-memory with Caffeine. The cache is local to each instance, so the first request per IP per instance goes to the external provider. This is acceptable given that free-tier rate limits are per-provider and two providers are configured.

**Database connections** are managed by HikariCP (Spring Boot default). The pool size should be tuned based on the number of instances and expected concurrency. The default of 10 connections per instance is a reasonable starting point for moderate load.

**What would change at serious scale:** a shared cache (Redis) for geolocation instead of per-instance Caffeine, read replicas for non-locking queries, and potentially moving the redemption counter to Redis with atomic `INCR` to avoid database locking entirely.