# SplitSmart

A portfolio-ready, Splitwise-inspired expense sharing application. This first milestone implements a Spring Boot API for groups, members, equal expense splits, balances, and debt-simplification suggestions.

## Stack

- Java 21, Spring Boot 3, Spring Data JPA
- MySQL 8 (H2 profile for quick local development)
- React + Vite frontend scaffold
- Docker Compose for MySQL

## Run the backend

1. For MySQL: install Docker Desktop, start it, then run `docker compose up -d mysql`.
2. Until Docker is installed, the API automatically uses a file-backed H2 database in `data/`, so it can still run locally and data persists across restarts.
3. Run: `mvn spring-boot:run` after Maven is installed.

The API is available at `http://localhost:8080/api`. Swagger UI is at `/swagger-ui/index.html`.

## Core endpoints

- `POST /api/auth/register` — create an account and email a 6-digit code
- `POST /api/auth/verify-email` — confirm the code and receive a JWT (`POST /api/auth/resend-code` sends a new one)
- `POST /api/auth/login` — receive a JWT
- `POST /api/groups` — create a group
- `POST /api/groups/{groupId}/members` — invite/add a registered user by email
- `POST /api/groups/{groupId}/expenses` — record an equal split expense
- `GET /api/groups/{groupId}/balances` — view net balances
- `GET /api/groups/{groupId}/settlement-suggestions` — minimum debt transfers

## Authentication and invitations

All `/api/groups/**` routes require `Authorization: Bearer <accessToken>`, and only members can use a group's routes; everyone else gets a 404. If an invited email belongs to a verified user, they join immediately. Otherwise a pending invitation is stored for 7 days, and the person joins once they sign up and verify that email. Login and code attempts are rate limited in memory, per server instance.

Set `MAIL_PROVIDER` to `resend` (`RESEND_API_KEY`, `RESEND_FROM`) or `gmail` (`SPRING_MAIL_*`, `MAIL_FROM`) to send real emails. The production profile always uses Resend, and **nobody can sign up there unless it can deliver the verification code**. Locally, emails, including codes, are printed to the backend console.

`JWT_SECRET` must be a private random value of at least 32 characters and is required in production. Without it, local development uses a random key and logs everyone out on restart.

## Intentional first-milestone boundary

Notifications, separate settlement records, and payment-gateway webhooks are planned next.
