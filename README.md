# E-Tutor

Subscription-based live one-on-one tutoring platform built with **Java 25 + Spring Boot 4.1** (`backend/`) and **React 19 + TypeScript + Vite** (`frontend/`).

## Quick Start (Backend)

### Prerequisites
- JDK 25 (Temurin)
- Maven 3.9+
- Docker Desktop (PostgreSQL 17 + Mailpit + Testcontainers)

### 1. Start Local Infrastructure
```powershell
cd d:\project\etutor-spring\backend
Copy-Item .env.example .env   # if not already created
docker compose up -d
```

### 2. Run the Backend
```powershell
mvn spring-boot:run
```
- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Mailpit UI: `http://localhost:8025`

### 3. Run All Tests
```powershell
mvn -B verify
```

## Documentation

Phase 6 adds student and tutor dashboards fed by bookings and the verified payment ledger. For the live classroom, configure [JaaS credentials and run the two-participant check](docs/JAAS_SETUP.md).

Phase 3 uses PostgreSQL's `btree_gist` extension for schedule window exclusion constraints. The migration role needs permission to install the extension, or a database administrator can install it before Flyway runs.

Phase 4 uses the same extension for reservation overlap constraints. Start locally with the default 10-minute hold and 30-second expiry scan, or set `BOOKING_HOLD_MINUTES` and `BOOKING_EXPIRY_SCAN_MS`. Both the local process and production replicas use PostgreSQL to track expires-at timestamps. See [booking API and lifecycle](docs/API.md).

### Profile photos

PostgreSQL is the default avatar provider and stores one normalized image per account. Set `AVATAR_STORAGE_PROVIDER=filesystem` and `AVATAR_STORAGE_DIRECTORY` to use a private, writable directory on a filesystem that supports atomic replacement. Mount and back up that directory for persistent deployments. Each replica needs a consistent view of the image files. Switching providers requires moving existing images separately. Start editing from **Dashboard → Edit profile**.
- [Architecture](docs/ARCHITECTURE.md)
- [Technical Decisions](docs/DECISIONS.md)
- [API Reference](docs/API.md)
- [Interview Notes](docs/INTERVIEW_NOTES.md)
- [Design Screens](docs/design/SCREENS.md) & [Design Tokens](docs/design/TOKENS.md)
