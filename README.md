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
- [Architecture](docs/ARCHITECTURE.md)
- [Technical Decisions](docs/DECISIONS.md)
- [API Reference](docs/API.md)
- [Interview Notes](docs/INTERVIEW_NOTES.md)
- [Design Screens](docs/design/SCREENS.md) & [Design Tokens](docs/design/TOKENS.md)
