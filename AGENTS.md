# Repository Guidelines

## Project Structure & Module Organization

```
hmdp/
├── src/main/java/com/hmdp/
│   ├── controller/     # REST API endpoints
│   ├── service/        # Business logic interfaces + impl/
│   ├── mapper/         # MyBatis-Plus data mappers
│   ├── entity/         # JPA entity classes (Shop, Blog, Voucher, etc.)
│   ├── dto/            # Data transfer objects (Result, ScrollResult, etc.)
│   ├── config/         # Spring configuration (Redis, Redisson, MCP, MyBatis, etc.)
│   ├── utils/          # Utilities (RedisIDWorker, CacheClient, SimpleRedisLock, etc.)
│   ├── annotation/     # Custom annotations (e.g., @FlowControl)
│   ├── aichat/         # LangChain4j AI chat integration (DashScope/Qwen)
│   └── kafka/          # Kafka message producers & consumers
├── src/main/resources/ # application.yaml, Lua scripts, MyBatis XML mappers
├── src/test/java/      # Unit tests (JUnit 5)
├── frontend/           # Nginx-served static HTML/JS/CSS frontend
└── hmdp.sql            # Database schema & seed data
```

## Build, Test, and Development Commands

| Command | Description |
|---------|-------------|
| `mvn clean compile` | Compile the project |
| `mvn test` | Run all unit tests |
| `mvn spring-boot:run` | Start the application locally |
| `mvn clean package -DskipTests` | Build a deployable JAR |

The application requires a running **MySQL** and **Redis** instance. Configure credentials in `src/main/resources/application.yaml`.

## Coding Style & Naming Conventions

- **Java 17** with Maven, indented with 4 spaces.
- Classes follow **PascalCase**; methods and variables follow **camelCase**.
- Constants use `UPPER_SNAKE_CASE` (see `RedisConstants.java`, `SystemConstants.java`).
- SQL XML mappers are placed in `src/main/resources/mapper/` matching the Mapper interface name.
- API endpoints in `controller/` use `@RestController` and `@RequestMapping("/api/...")`.

## Testing Guidelines

- Framework: **JUnit 5** (Spring Boot Starter Test).
- Test files reside in `src/test/java/` under the same package structure as the source.
- Tests are named with a `Test` suffix (e.g., `GEOTest.java`, `AIChatServiceTest.java`).
- Run all tests with `mvn test`.

## Commit & Pull Request Guidelines

- Commit messages are written in **Chinese**, describing the feature or fix concisely (e.g., `已实现jwt登录与更新`, `延迟双删、并发重建缓存已完成`).
- PR descriptions should summarize the changes, link related issues, and note any configuration or database migrations required.
- Keep commits atomic: one logical change per commit.

## Architecture Overview

This is a **social/local discovery platform** ("同城优选"). Key features:

- **Shop & Voucher management** with Redis-backed caching (cache-aside + logical expiry + double-delete for consistency).
- **Flash sale (秒杀)** with Lua scripts + Kafka + local message table for reliability.
- **AI Chat** powered by LangChain4j + DashScope (Qwen), with Redis-based chat memory and custom MCP tools.
- **Flow control** via custom `@FlowControl` annotation and AOP.
- **JWT-based authentication** with refresh token rotation.
- **Redisson distributed locks** for concurrency control.
