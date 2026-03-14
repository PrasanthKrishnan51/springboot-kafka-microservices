# 🛒 E-Commerce Microservices Platform

A production-grade microservices system built with **Spring Boot 2.7**, **Spring Cloud Gateway**,
**Apache Kafka**, **MongoDB**, **Redis**, and **Docker Compose**.

---

## 📐 Architecture Overview

```
                          ┌─────────────────────────────────────────┐
                          │           CLIENT (Browser / Mobile)      │
                          └──────────────────┬──────────────────────┘
                                             │ HTTP
                          ┌──────────────────▼──────────────────────┐
                          │          API GATEWAY  :8080              │
                          │   • JWT Validation (GlobalFilter)        │
                          │   • Route → lb://service-name            │
                          │   • CORS + Header enrichment             │
                          │   • Redis (token blacklist/rate limit)   │
                          └──────┬────────────┬──────────┬──────────┘
                                 │            │          │
               ┌─────────────────▼──┐  ┌──────▼────┐  ┌─▼──────────────────┐
               │  USER SERVICE :8081 │  │  ORDER    │  │ NOTIFICATION :8083  │
               │  • Register/Login   │  │  SERVICE  │  │  • Kafka Consumer   │
               │  • JWT issuance     │  │  :8082    │  │  • Email via SMTP   │
               │  • MongoDB (users)  │  │  • CRUD   │  │  • Async @Async     │
               │  • Redis cache      │  │  • Status │  └────────────────────┘
               │  • Kafka producer   │  │  machine  │
               └─────────────────────┘  │  • MongoDB│
                                        │  • Redis  │
                                        │  • Kafka  │
                                        │  producer │
                                        └───────────┘

         ┌──────────────────────────────────────────────────────────┐
         │                     KAFKA TOPICS                         │
         │  user.registered  user.updated                           │
         │  order.created    order.status.updated  order.cancelled  │
         └──────────────────────────────────────────────────────────┘

         ┌──────────┐  ┌──────────────┐  ┌──────────────┐  ┌───────┐
         │ MongoDB  │  │  MongoDB     │  │    Redis     │  │Eureka │
         │ (users)  │  │  (orders)    │  │  Cache+BL    │  │:8761  │
         │ :27017   │  │  :27018      │  │  :6379       │  │       │
         └──────────┘  └──────────────┘  └──────────────┘  └───────┘
```

---

## 📦 Project Structure

```
ecommerce-microservices/
├── pom.xml                          ← Parent POM (Spring Boot 3.3.5)
├── docker-compose.yml               ← Full stack orchestration
├── .env.example                     ← Environment variables template
├── docker/
│   ├── mongo-init-users.js          ← MongoDB users DB init + indexes
│   └── mongo-init-orders.js         ← MongoDB orders DB init + indexes
│
├── api-gateway/                     ← Spring Cloud Gateway :8080
│   ├── Dockerfile
│   └── src/main/
│       ├── java/com/ecommerce/apigateway/
│       │   ├── ApiGatewayApplication.java
│       │   ├── filter/
│       │   │   └── JwtAuthenticationFilter.java   ← GlobalFilter (Ordered -1)
│       │   └── security/
│       │       └── JwtUtil.java
│       └── resources/application.yml
│
├── user-service/                    ← Auth + User management :8081
│   ├── Dockerfile
│   └── src/main/java/com/ecommerce/userservice/
│       ├── controller/
│       │   ├── AuthController.java              ← /api/v1/auth/**
│       │   └── UserController.java              ← /api/v1/users/**
│       ├── service/UserService.java
│       ├── entity/User.java                     ← MongoDB document
│       ├── repository/UserRepository.java
│       ├── security/
│       │   ├── JwtService.java                  ← Token generation
│       │   └── CustomUserDetailsService.java
│       ├── filter/JwtAuthFilter.java
│       ├── kafka/UserEventPublisher.java         ← Publishes to Kafka
│       ├── config/
│       │   ├── SecurityConfig.java
│       │   ├── RedisConfig.java                 ← Cache TTLs
│       │   └── KafkaConfig.java                 ← Idempotent producer
│       ├── dto/UserDto.java
│       └── exception/
│           ├── GlobalExceptionHandler.java
│           ├── ErrorResponse.java
│           ├── ResourceNotFoundException.java
│           └── UserAlreadyExistsException.java
│
├── order-service/                   ← Order lifecycle :8082
│   ├── Dockerfile
│   └── src/main/java/com/ecommerce/orderservice/
│       ├── controller/OrderController.java      ← /api/v1/orders/**
│       ├── service/OrderService.java            ← Status machine + pricing
│       ├── entity/Order.java                    ← Embedded OrderItem + Address
│       ├── repository/OrderRepository.java
│       ├── kafka/OrderEventPublisher.java        ← 3 topics
│       ├── filter/JwtAuthFilter.java            ← Header-first, JWT fallback
│       ├── config/
│       │   ├── SecurityConfig.java
│       │   ├── RedisConfig.java
│       │   └── KafkaConfig.java
│       ├── dto/OrderDto.java
│       └── exception/
│           ├── GlobalExceptionHandler.java
│           ├── OrderNotFoundException.java
│           └── OrderStatusException.java
│
└── notification-service/            ← Event-driven notifications :8083
    ├── Dockerfile
    └── src/main/java/com/ecommerce/notificationservice/
        ├── NotificationServiceApplication.java
        ├── kafka/
        │   ├── OrderEventConsumer.java          ← Manual ACK, 3 partitions
        │   └── UserEventConsumer.java
        ├── service/EmailService.java            ← @Async HTML emails
        ├── config/KafkaConsumerConfig.java      ← Manual ACK mode
        └── dto/NotificationEvent.java
```

---

## 🚀 Quick Start

### Prerequisites
- Java 11+
- Maven 3.8+
- Docker & Docker Compose

### 1. Clone & Configure

```bash
git clone <repo-url>
cd ecommerce-microservices
```

### 2. Run Everything with Docker Compose

```bash
docker-compose up -d
```

Services start in dependency order. Wait ~60 seconds for all health checks to pass.

### 3. Verify All Services

```bash
# Check all containers are healthy
docker-compose ps

# Eureka dashboard
open http://localhost:8761

# Kafka UI
open http://localhost:9090

# Gateway health
curl http://localhost:8080/actuator/health
```

---

## 🔑 API Reference

All requests go through the **API Gateway on port 8080**.

### Auth Endpoints (Public)

#### Register
```http
POST /api/v1/auth/register
Content-Type: application/json

{
  "username": "john.doe",
  "email": "john@example.com",
  "password": "SecurePass123!",
  "firstName": "John",
  "lastName": "Doe",
  "phone": "+1234567890"
}
```

#### Login
```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "username": "john.doe",
  "password": "SecurePass123!"
}
```
**Response:**
```json
{
  "accessToken": "eyJhbGci...",
  "refreshToken": "eyJhbGci...",
  "tokenType": "Bearer",
  "expiresIn": 3600000,
  "user": { "id": "...", "username": "john.doe", ... }
}
```

#### Refresh Token
```http
POST /api/v1/auth/refresh
Content-Type: application/json

{ "refreshToken": "eyJhbGci..." }
```

---

### User Endpoints (Authenticated)

```http
GET    /api/v1/users/{userId}            → Get user by ID
GET    /api/v1/users/username/{username} → Get user by username
PUT    /api/v1/users/{userId}/profile    → Update profile
PUT    /api/v1/users/{userId}/password   → Change password
GET    /api/v1/users                     → List all users (ADMIN only)
```

---

### Order Endpoints (Authenticated)

#### Create Order
```http
POST /api/v1/orders
Authorization: Bearer <token>
Content-Type: application/json

{
  "userId": "user-id-here",
  "items": [
    {
      "productId": "prod-001",
      "productName": "Wireless Headphones",
      "sku": "WH-001-BLK",
      "quantity": 2,
      "unitPrice": 29.99
    }
  ],
  "shippingAddress": {
    "fullName": "John Doe",
    "addressLine1": "123 Main St",
    "city": "New York",
    "state": "NY",
    "zipCode": "10001",
    "country": "US",
    "phone": "+1234567890"
  },
  "paymentMethod": "CREDIT_CARD"
}
```

```http
GET    /api/v1/orders/{orderId}          → Get order by ID
GET    /api/v1/orders/number/{number}    → Get by order number
GET    /api/v1/orders/user/{userId}      → User's orders (paginated)
GET    /api/v1/orders                    → All orders (ADMIN)
GET    /api/v1/orders/status/{status}    → Filter by status (ADMIN)
PUT    /api/v1/orders/{orderId}/status   → Update status (ADMIN)
POST   /api/v1/orders/{orderId}/cancel   → Cancel order (USER)
```

---

## 🔄 Order Status Machine

```
  PENDING ──────────► CONFIRMED ──────────► PROCESSING ──────────► SHIPPED ──────────► DELIVERED
     │                    │
     └────────────────────┴──────────────────────────────────────────────────────────► CANCELLED
```

---

## 📨 Kafka Topics & Event Flow

| Topic | Producer | Consumer | Trigger |
|---|---|---|---|
| `user.registered` | user-service | notification-service | New user signup |
| `user.updated` | user-service | notification-service | Profile update |
| `order.created` | order-service | notification-service | New order placed |
| `order.status.updated` | order-service | notification-service | Status change |
| `order.cancelled` | order-service | notification-service | Order cancelled |

**Guarantees:**
- Producers: idempotent (`enable.idempotence=true`), `acks=all`, 3 retries
- Consumers: manual ACK (`MANUAL_IMMEDIATE`), `earliest` offset reset
- 3 concurrent consumer threads per notification-service instance

---

## 🗄️ MongoDB Schema

### Users Collection (`ecommerce_users`)
```json
{
  "_id": "ObjectId",
  "username": "john.doe",
  "email": "john@example.com",
  "password": "$2a$12$...",
  "firstName": "John",
  "lastName": "Doe",
  "phone": "+1234567890",
  "roles": ["USER"],
  "enabled": true,
  "accountNonLocked": true,
  "createdAt": "ISODate",
  "updatedAt": "ISODate",
  "lastLoginAt": "ISODate"
}
```
**Indexes:** `username` (unique), `email` (unique), `createdAt`

### Orders Collection (`ecommerce_orders`)
```json
{
  "_id": "ObjectId",
  "userId": "string",
  "orderNumber": "ORD-A1B2C3D4",
  "status": "PENDING | CONFIRMED | PROCESSING | SHIPPED | DELIVERED | CANCELLED",
  "items": [
    {
      "productId": "prod-001",
      "productName": "Wireless Headphones",
      "sku": "WH-001-BLK",
      "quantity": 2,
      "unitPrice": 29.99,
      "totalPrice": 59.98
    }
  ],
  "subtotal": 59.98,
  "tax": 4.80,
  "shippingCost": 0.00,
  "totalAmount": 64.78,
  "shippingAddress": { ... },
  "paymentMethod": "CREDIT_CARD",
  "paymentStatus": "PENDING",
  "createdAt": "ISODate",
  "updatedAt": "ISODate"
}
```
**Indexes:** `userId`, `orderNumber` (unique), `status`, `createdAt` (desc), `userId+status` (compound)

---

## 🔐 Security Design

```
Client ──► [Gateway: JWT Validation] ──► [Service: X-User-Name / X-User-Role headers]

Token types:
  ACCESS  token → 1 hour  (HS256, carries role claim)
  REFRESH token → 7 days  (HS256, type=REFRESH claim)

Services trust Gateway-injected headers first,
fallback to direct JWT validation for service-to-service calls.
```

**BCrypt cost factor:** 12 (balances security vs. performance)

---

## 🔴 Redis Cache Strategy

| Cache | TTL | Eviction |
|---|---|---|
| `users` | 30 min | On update/password change |
| `orders` | 15 min | On status update |
| `order-lists` | 5 min | More volatile, shorter TTL |
| `blacklisted-tokens` | 24 hours | Automatic expiry |

Policy: `allkeys-lru`, max memory: 256MB

---

## 🛠️ Tech Stack Summary

| Layer | Technology |
|---|---|
| Framework | Spring Boot 2.7.14 |
| Gateway | Spring Cloud Gateway (Reactive) |
| Service Discovery | Netflix Eureka |
| Messaging | Apache Kafka 7.4 (Confluent) |
| Databases | MongoDB 6.0 (per-service) |
| Cache | Redis 7.2 (Lettuce client) |
| Security | Spring Security + JWT (jjwt 0.11.5) |
| Containers | Docker + Docker Compose |
| Java | OpenJDK 11 (Eclipse Temurin) |

---

## 🔧 Development Tips

### Build a single service
```bash
cd user-service
mvn clean package -DskipTests
```

### Run infra only (develop services locally)
```bash
docker-compose up -d zookeeper kafka mongodb-users mongodb-orders redis eureka-server
```

### View Kafka messages
```bash
# Open Kafka UI
open http://localhost:9090
```

### Generate a JWT secret
```bash
openssl rand -base64 64
```

### Connect to MongoDB
```bash
mongosh "mongodb://admin:StrongPassword123!@localhost:27017/ecommerce_users?authSource=admin"
```

### Flush Redis cache
```bash
redis-cli FLUSHDB
```
