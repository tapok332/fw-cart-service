# fw-cart-service

[← FoodWise platform overview](https://github.com/tapok332/foodwise-platform)

Server-side shopping cart for the FoodWise food-rescue marketplace. Manages per-user cart state with single-store integrity enforcement, server-side price resolution, and event-driven lifecycle management.

![Java](https://img.shields.io/badge/Java-25-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.5-brightgreen?logo=springboot)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue?logo=postgresql)
![Kafka](https://img.shields.io/badge/Kafka-3.9-black?logo=apachekafka)
![Port](https://img.shields.io/badge/port-8085-lightgrey)

---

## Overview

`fw-cart-service` owns the `carts` and `cart_items` tables in `foodwise_cart` (PostgreSQL 16). It exposes a REST API under `/cart/**` reachable via Spring Cloud Gateway on port `8080`. All cart operations are user-scoped: the gateway injects `X-User-Id` and `X-User-Roles` headers; the service reads those headers through the shared `XUserHeadersAuthFilter` from `fw-common` and enforces authentication via `@PreAuthorize("isAuthenticated()")` on every endpoint.

---

## Architecture

The service follows **hexagonal architecture (ports & adapters)** with a separate, framework-free domain model — see [ADR 0014](https://github.com/tapok332/foodwise-platform) for the platform-wide decision.

```
kh.karazin.foodwise.cart/
├── domain/              # pure Java: Cart aggregate, CartItem, VO ids, MenuItemSnapshot
├── application/
│   ├── port/in/         # ManageCartUseCase, SyncCartItemsUseCase
│   ├── port/out/        # CartRepository, StoreCatalogGateway
│   └── usecase/         # CartService — orchestration + @Transactional boundaries
├── adapter/
│   ├── in/rest/         # CartController, wire DTOs, explicit REST mapper
│   ├── in/kafka/        # CartEventConsumer (idempotent, manual ack)
│   └── out/
│       ├── persistence/ # JPA entities, Spring Data repo, CartPersistenceAdapter
│       └── client/      # StoreServiceClient (circuit breaker) + StoreCatalogAdapter
└── config/              # Spring wiring: security, Kafka, RestClient
```

Layer rules are enforced by [`HexagonalArchitectureTest`](src/test/java/kh/karazin/foodwise/cart/architecture/HexagonalArchitectureTest.java) (ArchUnit, runs in `gradlew test` and CI):

- `domain` depends on no framework (Spring / JPA / Jackson) and no outer layer; the only sanctioned exception is the shared `Money` value object from `fw-common`.
- `application` talks to the outside world only through ports — never to adapters.
- `@RestController`, `@KafkaListener` and `@Entity` types exist only inside their adapter packages.

Business invariants live in the [`Cart`](src/main/java/kh/karazin/foodwise/cart/domain/Cart.java) aggregate: line merging, single-currency totals, and the rule that items enter the cart only through a server-resolved `MenuItemSnapshot`. Use cases load the aggregate, invoke its behavior, and persist it through the `CartRepository` port; the persistence adapter reconciles the aggregate onto managed JPA entities and maps generated ids back.

---

## Engineering Highlights

### Single-Store Invariant

A cart item's `storeId` is **never accepted from the client**. On `POST /cart/items`, the `addToCart` use case resolves the authoritative `MenuItemSnapshot` from `store-service` through the `StoreCatalogGateway` port, and [`Cart.addItem`](src/main/java/kh/karazin/foodwise/cart/domain/Cart.java) accepts item data only from that snapshot. This prevents a client from constructing a cart that mixes items from different stores, which would break order-service's store-scoped validation downstream.

The `AddToCartRequest` record ([`AddToCartRequest.java`](src/main/java/kh/karazin/foodwise/cart/adapter/in/rest/AddToCartRequest.java)) accepts only `itemId` and `quantity`. The invariant is tested in [`CartServiceTest`](src/test/java/kh/karazin/foodwise/cart/application/usecase/CartServiceTest.java) and [`CartTest`](src/test/java/kh/karazin/foodwise/cart/domain/CartTest.java).

### Server-Side Price Resolution

Prices are never trusted from the client. Every `addToCart` call fetches the current `Money price` from `store-service` via the internal endpoint `GET /internal/items/{itemId}`. The `Money` value object carries amount as minor units and ISO-4217 currency code, stored as `price_amount_minor` + `price_currency` columns in `cart_items`. The cart total is recomputed from item prices on every write, making client-supplied totals irrelevant.

Relevant classes:
- [`CartService.addToCart`](src/main/java/kh/karazin/foodwise/cart/application/usecase/CartService.java) — use-case orchestration
- [`Cart.totalPrice`](src/main/java/kh/karazin/foodwise/cart/domain/Cart.java) — domain-computed total via `Money::plus`
- [`CartMoneyPersistenceIT`](src/test/java/kh/karazin/foodwise/cart/adapter/out/persistence/CartMoneyPersistenceIT.java) — round-trip test against a real PostgreSQL 16 Testcontainer

### Resilience4j Circuit Breaker

`StoreServiceClient` ([`StoreServiceClient.java`](src/main/java/kh/karazin/foodwise/cart/adapter/out/client/StoreServiceClient.java)) is annotated with `@CircuitBreaker(name = "storeServiceCircuitBreaker", fallbackMethod = "getMenuItemFallback")`. The breaker uses a 10-call sliding window, 50% failure threshold, and a 10-second open-state wait. On circuit open or HTTP error, the fallback throws a typed `FoodWiseException` with error code `SERVICE_UNAVAILABLE`, which the global exception handler maps to a structured RFC 9457 problem detail response. 4xx responses from store-service are not retried.

### Security Filter Chain

Two filters from `fw-common` run in sequence (configured in [`SecurityConfig.java`](src/main/java/kh/karazin/foodwise/cart/config/SecurityConfig.java)):

1. `InternalAuthFilter` — rejects any request that does not carry the shared `X-Internal-Token` header, preventing direct external access that bypasses the gateway.
2. `XUserHeadersAuthFilter` — populates the Spring `SecurityContext` from the gateway-injected `X-User-Id` / `X-User-Roles` headers, enabling method-level `@PreAuthorize` expressions.

### Kafka Reliability

`KafkaConfig` imports `KafkaErrorHandlerConfig` from `fw-common`, which applies exponential-backoff retry and routes unrecoverable records to a Dead Letter Topic (`<topic>.DLT`) instead of silently acknowledging them. The `IdempotentConsumer` deduplicates events by `eventId` using the `processed_events` table, making all three listeners safe to replay.

### Money Value Object

`Money` is an `@Embeddable` carrying `amountMinor` (long) and `currency` (ISO-4217). All monetary fields in `carts` and `cart_items` are stored as two columns: `*_amount_minor` and `*_currency`. Mixed-currency addition throws `IllegalArgumentException`, enforcing currency consistency at the domain level.

---

## API

All endpoints require `X-User-Id: <UUID>` header (injected by gateway) and an authenticated principal.

| Method   | Path                  | Description                                         |
|----------|-----------------------|-----------------------------------------------------|
| `GET`    | `/cart`               | Get or lazily create the caller's cart              |
| `POST`   | `/cart/items`         | Add an item; price and storeId resolved server-side |
| `PUT`    | `/cart/items/{itemId}`| Update item quantity (`?quantity=<int>`, min 1)     |
| `DELETE` | `/cart/items/{itemId}`| Remove a specific item                              |
| `DELETE` | `/cart`               | Clear all items                                     |

Request body for `POST /cart/items`:

```json
{
  "itemId": "menu-item-42",
  "quantity": 2
}
```

Response envelope for all endpoints: `{"success": true, "data": { ... }}`.

---

## Events

The service consumes three Kafka topics (group id: `cart-service`):

| Topic                      | Trigger                                           | Action                                                    |
|----------------------------|---------------------------------------------------|-----------------------------------------------------------|
| `menu-item.updated`        | Store-service updates a menu item's name or price | Syncs `name`, `price`, and `imageUrl` on all cart items holding that `itemId` |
| `surprise-box.stock-updated` | A surprise box stock count changes              | Removes the box from all carts when `newStock == 0`       |
| `order.created`            | Order service confirms a new order                | Clears the buyer's cart (idempotent, missing cart is a no-op) |

All listeners use `AckMode.MANUAL_IMMEDIATE`. Failures bubble to `KafkaErrorHandlerConfig` for retry and DLT routing.

---

## Data Model

**`carts`**

| Column                    | Type           | Notes                              |
|---------------------------|----------------|------------------------------------|
| `id`                      | UUID PK        | `uuid_generate_v4()`               |
| `profile_id`              | UUID NOT NULL  | Indexed; one cart per user         |
| `total_price_amount_minor`| BIGINT         | Computed and persisted on each write |
| `total_price_currency`    | VARCHAR(3)     | ISO-4217, default `UAH`            |
| `created_at` / `updated_at` | TIMESTAMPTZ  | Auto-updated via trigger           |

**`cart_items`**

| Column                | Type           | Notes                                     |
|-----------------------|----------------|-------------------------------------------|
| `id`                  | UUID PK        |                                           |
| `cart_id`             | UUID FK        | Cascades delete from `carts`              |
| `item_id`             | VARCHAR(255)   | External menu item identifier             |
| `name`                | VARCHAR(255)   | Denormalized; synced via `menu-item.updated` |
| `price_amount_minor`  | BIGINT         | Fetched from store-service, never from client |
| `price_currency`      | VARCHAR(3)     |                                           |
| `quantity`            | INT            | Min 1                                     |
| `store_id`            | UUID NOT NULL  | Authoritative from store-service |
| `image_url`           | VARCHAR(1024)  | Nullable; synced via events               |

Auxiliary tables: `outbox_events`, `processed_events` (idempotency).

---

## Configuration

| Variable                      | Default (local dev)                              | Description                               |
|-------------------------------|--------------------------------------------------|-------------------------------------------|
| `SPRING_DATASOURCE_URL`       | `jdbc:postgresql://localhost:5432/foodwise_cart` | PostgreSQL JDBC URL                       |
| `SPRING_DATASOURCE_USERNAME`  | `tapok332`                                       | DB username                               |
| `SPRING_DATASOURCE_PASSWORD`  | `admin`                                          | DB password                               |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092`                              | Kafka broker address                      |
| `INTERNAL_SERVICE_SECRET`     | *(required)*                                     | Shared token for inter-service calls      |
| `services.store-service.url`  | `http://store-service:8083`                      | Base URL for store-service client         |
| `SWAGGER_ENABLED`             | `false`                                          | Expose `/swagger-ui.html` and `/v3/api-docs` |

See `.env.example` in the repository root for a full list.

---

## Running

### Full Stack (Docker Compose)

```bash
# From repository root
docker compose up -d
# Gateway:  http://localhost:8080
# Cart:     http://localhost:8085 (internal only)
```

### Standalone

```bash
# Prerequisites: PostgreSQL 16 + Kafka running locally
export INTERNAL_SERVICE_SECRET=dev-secret
./mvnw spring-boot:run -pl fw-cart-service
```

Flyway runs automatically on startup and applies `V1__create_cart_tables.sql`.

---

## Testing

```bash
# Unit tests (no infrastructure required)
./mvnw test -pl fw-cart-service

# Integration test (starts PostgreSQL 16 via Testcontainers)
./mvnw verify -pl fw-cart-service
```

Test coverage:

- [`CartTest`](src/test/java/kh/karazin/foodwise/cart/domain/CartTest.java) — pure domain tests: line merging, single-currency totals, catalog sync (no Spring context, no mocks)
- [`CartServiceTest`](src/test/java/kh/karazin/foodwise/cart/application/usecase/CartServiceTest.java) — use-case tests for single-store invariant and the error-contract translation (Mockito, no Spring context)
- [`CartMoneyPersistenceIT`](src/test/java/kh/karazin/foodwise/cart/adapter/out/persistence/CartMoneyPersistenceIT.java) — `Money` round-trip through the persistence adapter against real PostgreSQL 16 via `@ServiceConnection`
- [`StoreServiceClientTest`](src/test/java/kh/karazin/foodwise/cart/adapter/out/client/StoreServiceClientTest.java) — typed deserialization and empty-body guard
- [`StoreCatalogAdapterTest`](src/test/java/kh/karazin/foodwise/cart/adapter/out/client/StoreCatalogAdapterTest.java) — snapshot mapping and incomplete-payload guard
- [`HexagonalArchitectureTest`](src/test/java/kh/karazin/foodwise/cart/architecture/HexagonalArchitectureTest.java) — ArchUnit layer rules
- [`SecurityConfigTest`](src/test/java/kh/karazin/foodwise/cart/config/SecurityConfigTest.java) — filter chain configuration

