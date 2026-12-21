# Microservices-1

A simple microservices project built with Spring Boot. It has four services — **UserService**, **OrderService**, **PaymentService**, and an **ApiGateway** — where the gateway is the single entry point for all client requests.

---

## What's going on here?

Instead of building one big application, this project splits responsibilities into smaller services:

- **UserService** manages users (create, read, update, delete) and their balance.
- **OrderService** manages orders. Before creating an order, it checks the user exists, then triggers a payment.
- **PaymentService** handles payments. It deducts the amount from the user's balance and records the result.
- **ApiGateway** sits in front of all services. The client talks only to the gateway — it routes the request to the right service internally.

Each service has its own database tables but both UserService and OrderService connect to the same PostgreSQL database (`microservices`).

---

## Services

### UserService
- Runs on **port 8081**
- Handles everything related to users and their balance

| Method | Endpoint | What it does |
|--------|----------|--------------|
| GET | `/api/users` | Get all users |
| GET | `/api/users/{id}` | Get a user by ID |
| GET | `/api/users/{id}/exists` | Check if a user exists (used by OrderService) |
| POST | `/api/users` | Create a new user |
| PUT | `/api/users/{id}` | Update a user |
| DELETE | `/api/users/{id}` | Delete a user |
| PATCH | `/api/users/{id}/deduct` | Deduct amount from balance (used by PaymentService) |
| POST | `/api/users/{id}/balance/add` | Add amount to balance |

**User fields:** `name`, `phoneNo`, `address`, `balance`

---

### OrderService
- Runs on **port 8082**
- Handles everything related to orders
- Checks user exists via UserService, then triggers payment via PaymentService
- Tracks order status: `PENDING` → `CONFIRMED` or `FAILED`

| Method | Endpoint | What it does |
|--------|----------|--------------|
| GET | `/api/orders` | Get all orders |
| GET | `/api/orders/{id}` | Get an order by ID |
| GET | `/api/orders/users/{id}` | Get all orders for a user |
| POST | `/api/orders` | Create a new order |
| DELETE | `/api/orders/{id}` | Delete an order |

**Order fields:** `userId`, `productName`, `quantity`, `amount`, `orderStatus`

---

### PaymentService
- Runs on **port 8083**
- Handles payment processing
- Calls UserService to deduct the amount from the user's balance
- Tracks payment status: `PENDING` → `SUCCESS` or `FAILED`

| Method | Endpoint | What it does |
|--------|----------|--------------|
| POST | `/api/payments` | Process a payment |
| GET | `/api/payments/{id}` | Get a payment by ID |
| GET | `/api/payments/order/{orderId}` | Get all payments for an order |

**Payment fields:** `orderId`, `amount`, `status`

---

### ApiGateway
- Runs on **port 8080**
- The only port the client ever calls
- Routes requests to the correct service based on the URL path

| Path | Routes to |
|------|-----------|
| `/api/users/**` | UserService on port 8081 |
| `/api/orders/**` | OrderService on port 8082 |
| `/api/payments/**` | PaymentService on port 8083 |

So instead of calling `localhost:8081/api/users`, the client just calls `localhost:8080/api/users` and the gateway handles the rest.

---

## Service Communication Flow

```
[ Client ]
    |
    | Any request (e.g. POST /api/orders)
    |
[ ApiGateway :8080 ]
    |
    |-- /api/users/**    --> [ UserService :8081 ]
    |
    |-- /api/payments/** --> [ PaymentService :8083 ]
    |
    |-- /api/orders/**   --> [ OrderService :8082 ]
                               |
                               | 1. GET /api/users/{userId}/exists
                               |         |
                               |     [ UserService :8081 ]
                               |         |-- EXISTS? NO --> 400 Bad Request
                               |
                               | 2. POST /api/payments
                               |         |
                               |     [ PaymentService :8083 ]
                               |         |
                               |         | PATCH /api/users/{userId}/deduct
                               |         |         |
                               |         |     [ UserService :8081 ]
                               |         |         |-- balance OK? --> SUCCESS
                               |         |         |-- balance low? --> FAILED
                               |         |
                               |     PaymentService returns SUCCESS or FAILED
                               |
                               |-- Payment SUCCESS --> Order = CONFIRMED
                               |-- Payment FAILED  --> Order = FAILED
                               |-- Service DOWN    --> 503 Service Unavailable
```

---

## How the services talk to each other

When you create an order, the flow is:

1. OrderService calls UserService — `GET /api/users/{userId}/exists` — to confirm the user exists
2. Order is saved as `PENDING`
3. OrderService calls PaymentService — `POST /api/payments` — with the order ID, user ID, and amount
4. PaymentService calls UserService — `PATCH /api/users/{userId}/deduct` — to deduct the balance
5. PaymentService returns `SUCCESS` or `FAILED` based on whether the deduction went through
6. OrderService updates the order to `CONFIRMED` or `FAILED`

---

## RestClient Setup (OrderService & PaymentService)

Both OrderService and PaymentService previously used `WebClient` (Spring WebFlux) for inter-service HTTP calls. This step migrates them to `RestClient` — Spring's modern synchronous HTTP client introduced in Spring 6.1, built into `spring-boot-starter-web` with no extra dependency needed.

**Why RestClient over WebClient here?**

Neither OrderService nor PaymentService uses reactive programming end-to-end. Using `WebClient` with `.block()` to make it synchronous was unnecessary complexity. `RestClient` gives the same fluent API with cleaner synchronous code and no reactor overhead.

| | RestTemplate | WebClient | RestClient |
|---|---|---|---|
| Introduced | Spring 3 | Spring 5 (WebFlux) | Spring 6.1 |
| Style | Synchronous | Reactive (async) | Synchronous |
| API style | Verbose, method-based | Fluent, builder-based | Fluent, builder-based |
| Dependency | `spring-web` | `spring-webflux` | `spring-web` |
| Status | Maintenance mode | Active | Active (recommended) |
| Best for | Legacy code | Reactive/non-blocking apps | New synchronous apps |

**1. No new dependency needed**

`RestClient` is part of `spring-boot-starter-web` — already present. `spring-boot-starter-webflux` was removed from both services since nothing else used it.

**2. Config — `WebConfig.java`**
```java
@Configuration
public class WebConfig {
    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
```
Same pattern as before — registers a shared builder bean. The only change is `RestClient.Builder` instead of `WebClient.Builder`.

**3. Base URL — `application.yaml`** (unchanged)
```yaml
user-service:
  base-url: http://localhost:8081

payment-service:
  base-url: http://localhost:8083
```

**4. UserServiceClient (OrderService) — checks user exists**
```java
@Component
public class UserServiceClient {

    private final RestClient restClient;

    public UserServiceClient(RestClient.Builder restClientBuilder,
                             @Value("${user-service.base-url}") String userServiceBaseUrl) {
        this.restClient = restClientBuilder.baseUrl(userServiceBaseUrl).build();
    }

    public boolean userExists(Long userId) {
        Boolean exists = restClient.get()
                .uri("/api/users/{id}/exists", userId)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> {
                    throw new UserServiceErrorException("User Service returned a client error: " + res.getStatusCode());
                })
                .onStatus(HttpStatusCode::is5xxServerError, (req, res) -> {
                    throw new UserServiceErrorException("User Service returned a server error: " + res.getStatusCode());
                })
                .body(Boolean.class);
        return Boolean.TRUE.equals(exists);
    }
}
```
- No `.block()` needed — `RestClient` is synchronous by design.
- `.onStatus()` replaces the manual exception catching for HTTP error codes.
- `ResourceAccessException` is thrown automatically by `RestClient` on connection failures (replaces `WebClientRequestException`).

**5. PaymentServiceClient (OrderService) — triggers payment**
```java
public boolean processPayment(Long orderId, Long userId, BigDecimal amount) {
    PaymentRequest request = new PaymentRequest(orderId, userId, amount);
    PaymentResponse response = restClient.post()
            .uri("/api/payments")
            .body(request)
            .retrieve()
            .body(PaymentResponse.class);
    return response != null && "SUCCESS".equals(response.getStatus());
}
```

**6. UserServiceClient (PaymentService) — deducts balance**
```java
public boolean deductBalance(Long userId, BigDecimal amount) {
    Boolean success = restClient.patch()
            .uri("/api/users/{id}/deduct?amount={amount}", userId, amount)
            .retrieve()
            .body(Boolean.class);
    return Boolean.TRUE.equals(success);
}
```

---

## WebClient Setup (OrderService & PaymentService)

> This was the original approach used in steps 1–4, before migrating to RestClient in step 5.

OrderService uses Spring WebFlux's `WebClient` to call both UserService and PaymentService.

**1. Dependency — `pom.xml`**
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webflux</artifactId>
</dependency>
```

**2. Config — `WebConfig.java`**
```java
@Configuration
public class WebConfig {
    @Bean
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
```

**3. Base URLs — `application.yaml`**
```yaml
user-service:
  base-url: http://localhost:8081

payment-service:
  base-url: http://localhost:8083
```

**4. UserServiceClient — checks user exists**
```java
public boolean userExists(Long userId) {
    Boolean exists = webClient.get()
            .uri("/api/users/{id}/exists", userId)
            .retrieve()
            .bodyToMono(Boolean.class)
            .timeout(Duration.ofSeconds(5))
            .block();
    return Boolean.TRUE.equals(exists);
}
```

**5. PaymentServiceClient — triggers payment**
```java
public boolean processPayment(Long orderId, Long userId, BigDecimal amount) {
    PaymentRequest request = new PaymentRequest(orderId, userId, amount);
    PaymentResponse response = webClient.post()
            .uri("/api/payments")
            .bodyValue(request)
            .retrieve()
            .bodyToMono(PaymentResponse.class)
            .timeout(Duration.ofSeconds(5))
            .block();
    return response != null && "SUCCESS".equals(response.getStatus());
}
```
If PaymentService is unreachable or slow, it returns `false` and the order is set to `FAILED`.

**6. Used in — `OrderServiceImplementation.java`**
```java
public OrderResponse createOrder(OrderRequest requestOrder) {
    if (!userServiceClient.userExists(requestOrder.getUserId())) {
        throw new UserNotFoundException("User with id " + requestOrder.getUserId() + " does not exist");
    }
    Order order = mapToEntity(requestOrder);        // status = PENDING
    Order savedOrder = orderRepository.save(order);

    boolean paymentSuccess = paymentServiceClient.processPayment(
            savedOrder.getId(), savedOrder.getUserId(), savedOrder.getAmount()
    );
    savedOrder.setOrderStatus(paymentSuccess ? OrderStatus.CONFIRMED : OrderStatus.FAILED);
    return mapToResponse(orderRepository.save(savedOrder));
}
```

---

## Balance Deduction Flow (UserService)

UserService now tracks a `balance` field on each user. PaymentService calls the deduct endpoint to reduce it.

**New endpoints added:**

`PATCH /api/users/{id}/deduct?amount=100` — deducts the amount if balance is sufficient, returns `true` or `false`

`POST /api/users/{id}/balance/add` — adds balance, request body: `{ "amount": 500 }`

**Deduction logic:**
```java
@Transactional
public boolean deductBalanceIfSufficient(Long userId, BigDecimal amount) {
    User user = getUserById(userId);
    if (user.getBalance().compareTo(amount) >= 0) {
        user.setBalance(user.getBalance().subtract(amount));
        userRepository.save(user);
        return true;
    }
    return false;  // insufficient balance
}
```
Returns `false` instead of throwing — PaymentService treats `false` as a failed payment.

**New user is created with `balance = 0`** — use the add-balance endpoint to top it up before placing orders.

---

## ApiGateway Setup

ApiGateway uses Spring Cloud Gateway (WebFlux-based) to route incoming requests.

**1. Dependency — `pom.xml`**
```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-gateway-server-webflux</artifactId>
</dependency>
```

**2. Routes — `application.yaml`**
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: user-service-route
              uri: http://localhost:8081
              predicates:
                - Path=/api/users/**
            - id: order-service-route
              uri: http://localhost:8082
              predicates:
                - Path=/api/orders/**
server:
  port: 8080
```
No Java code needed — routing is fully config-driven. Each route has an `id`, a target `uri`, and a `predicate` that matches the URL path.

---

## Resilience4j Setup (ApiGateway)

When a downstream service (UserService or OrderService) is down or too slow, the gateway doesn't just hang or throw a raw error — it trips a circuit breaker and returns a clean fallback response immediately.

**1. Dependency — `ApiGateway/pom.xml`**
```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-circuitbreaker-reactor-resilience4j</artifactId>
</dependency>
```
This wires Resilience4j into the gateway's reactive pipeline.

**2. Circuit Breaker filters + fallback routes — `application.yaml`**
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: user-service-route
              uri: http://localhost:8081
              predicates:
                - Path=/api/users/**
              filters:
                - name: CircuitBreaker
                  args:
                    name: userServiceCB
                    fallbackUri: forward:/fallback/user-service

            - id: order-service-route
              uri: http://localhost:8082
              predicates:
                - Path=/api/orders/**
              filters:
                - name: CircuitBreaker
                  args:
                    name: orderServiceCB
                    fallbackUri: forward:/fallback/order-service

            # Catch-all — must be last, routes are matched in order
            - id: catch-all-fallback-route
              uri: forward:/fallback/service-not-found
              predicates:
                - Path=/api/**
```
Each route has its own named circuit breaker. When it trips, the gateway forwards the request internally to the matching `/fallback/...` endpoint instead of the real service.

**3. Resilience4j config — `application.yaml`**
```yaml
resilience4j:
  timelimiter:
    configs:
      default:
        timeout-duration: 10s
  circuitbreaker:
    configs:
      default:
        sliding-window-size: 10
        minimum-number-of-calls: 5
        failure-rate-threshold: 50
        wait-duration-in-open-state: 10s
```
- **timeout-duration** — if a service takes more than 10s, it counts as a failure.
- **sliding-window-size** — looks at the last 10 calls to decide health.
- **minimum-number-of-calls** — won't trip until at least 5 calls have been made.
- **failure-rate-threshold** — if 50% or more of calls fail, the circuit opens.
- **wait-duration-in-open-state** — stays open for 10s before trying again (half-open state).

**4. ErrorResponse DTO — `ErrorResponse.java`**
```java
public class ErrorResponse {
    private int status;
    private String error;
    private String message;
    private String path;
    private LocalDateTime timestamp;
}
```
A consistent response shape for all fallback responses, same pattern used in UserService and OrderService.

**5. FallbackController — `FallbackController.java`**
```java
@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @RequestMapping("/user-service")
    public ResponseEntity<ErrorResponse> userServiceFallback(ServerWebExchange exchange) {
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "User Service is currently unavailable. Please try again later.", exchange);
    }

    @RequestMapping("/order-service")
    public ResponseEntity<ErrorResponse> orderServiceFallback(ServerWebExchange exchange) {
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Order Service is currently unavailable. Please try again later.", exchange);
    }

    @RequestMapping("/service-not-found")
    public ResponseEntity<ErrorResponse> serviceNotFoundFallback(ServerWebExchange exchange) {
        return build(HttpStatus.NOT_FOUND,
                "No service is available for this request path.", exchange);
    }
}
```
- Uses `@RequestMapping` (not `@GetMapping`) so it handles GET, POST, PUT, DELETE — whatever the original request method was.
- Reads the original client path from `GATEWAY_ORIGINAL_REQUEST_URL_ATTR` so the `path` field in the response shows what the client actually called, not `/fallback/...`.

---

## Tech Stack

- Java 21
- Spring Boot 4.1.2 / 4.2.0
- Spring Cloud 2025.1.4
- Spring Data JPA
- Spring Cloud Gateway (WebFlux)
- Resilience4j (Circuit Breaker + Time Limiter)
- Spring RestClient (inter-service HTTP calls)
- PostgreSQL

---

## Running the project

**Prerequisites:** Java 21, Maven, PostgreSQL running locally

1. Create a database named `microservices` in PostgreSQL.

2. Both services use these default credentials — update `application.yaml` in each service if yours differ:
   ```
   username: postgres
   password: Hello@123
   ```

3. Start all four services (order matters):
   ```bash
   cd UserService && ./mvnw spring-boot:run
   cd PaymentService && ./mvnw spring-boot:run
   cd OrderService && ./mvnw spring-boot:run
   cd ApiGateway && ./mvnw spring-boot:run
   ```

4. All requests go through the gateway on port 8080:
   ```
   GET   http://localhost:8080/api/users
   POST  http://localhost:8080/api/orders
   POST  http://localhost:8080/api/payments
   ```

5. Before placing an order, add balance to the user:
   ```
   POST http://localhost:8080/api/users/{id}/balance/add
   Body: { "amount": 1000 }
   ```

---

## Error handling

Both services return a consistent error response:

```json
{
  "status": 404,
  "error": "Order Not Found",
  "message": "Order with id 5 not found",
  "path": "/api/orders/5"
}
```

| Scenario | HTTP Status |
|----------|-------------|
| User, order, or payment not found | 404 |
| Creating order with invalid userId | 400 |
| Insufficient balance | payment status = FAILED, order status = FAILED |
| UserService is down | 503 |
| UserService returned an error | 502 |
| Anything unexpected | 500 |

---

## Progress

| Step | What was added | Code at this step | What changed |
|------|---------------|-------------------|--------------|
| 1 | UserService, OrderService, WebClient call, error handling | [view](https://github.com/shyam0880/Microservices-1/tree/step-1-user-order-communication) | [first commit to step 1](https://github.com/shyam0880/Microservices-1/compare/6dff029...step-1-user-order-communication) |
| 2 | API Gateway — routes all client traffic to the right service | [view](https://github.com/shyam0880/Microservices-1/tree/step-2-api-gateway) | [step 1 to step 2](https://github.com/shyam0880/Microservices-1/compare/step-1-user-order-communication...step-2-api-gateway) |
| 3 | Resilience4j — circuit breaker, time limiter, and fallback responses in the gateway | [view](https://github.com/shyam0880/Microservices-1/tree/step-3-gateway-resilience) | [step 2 to step 3](https://github.com/shyam0880/Microservices-1/compare/step-2-api-gateway...step-3-gateway-resilience) |
| 4 | PaymentService, balance deduction on UserService, order-payment-user integration | [view](https://github.com/shyam0880/Microservices-1/tree/step-4-payment-service) | [step 3 to step 4](https://github.com/shyam0880/Microservices-1/compare/step-3-gateway-resilience...step-4-payment-service) |
| 5 | Migrated WebClient to RestClient in OrderService and PaymentService | [view](https://github.com/shyam0880/Microservices-1/tree/step-5-restclient-migration) | [step 4 to step 5](https://github.com/shyam0880/Microservices-1/compare/step-4-payment-service...step-5-restclient-migration) |
