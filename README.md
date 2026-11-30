# Gold Trading Manager

Track gold trades, daily profit/loss and risk, next to a real-time XAU/USD chart.

**Status:** planning complete, no application code yet. Progress is in [docs/TASKS.md](docs/TASKS.md).

## Stack
Next.js · Spring Boot 4 (Java 21) · PostgreSQL · Docker Compose

## Requirements
Java 21, Node.js (current LTS or newer), Docker with Compose

## Getting started
```bash
cp .env.example .env
# Set POSTGRES_PASSWORD and JWT_SECRET in .env (generate with: openssl rand -hex 32)
docker compose up -d postgres
```

After the Week 1 setup tasks are done:
```bash
cd backend && ./mvnw spring-boot:run     # http://localhost:8080
cd frontend && npm run dev               # http://localhost:3000
```

## Docs
| File | Content |
|---|---|
| [PRD](docs/PRD.md) | Scope and features |
| [ARCHITECTURE](docs/ARCHITECTURE.md) | Modules, real-time flow, calculation rules |
| [DATABASE](docs/DATABASE.md) | Schema and indexes |
| [API](docs/API.md) | Endpoint contract |
| [TASKS](docs/TASKS.md) | Roadmap checklist |
