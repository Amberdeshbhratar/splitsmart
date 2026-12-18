# SplitSmart

A portfolio-ready, Splitwise-inspired expense sharing application. Enabling users to create groups, invite members via email, track expenses, and simplify
debts to minimize settlement transactions.

## Website link
https://splitsmart-amber.vercel.app/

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

## Authentication and invitations

All `/api/groups/**` routes require `Authorization: Bearer <accessToken>`, and only members can use a group's routes; everyone else gets a 404. If an invited email belongs to a verified user, they join immediately. Otherwise a pending invitation is stored for 7 days, and the person joins once they sign up and verify that email. Login and code attempts are rate limited in memory, per server instance.

Set `MAIL_PROVIDER` to `resend` (`RESEND_API_KEY`, `RESEND_FROM`; needs your own domain to reach other people), `brevo` (`BREVO_API_KEY`, and `MAIL_FROM` set to a sender verified in Brevo) or `gmail` (`SPRING_MAIL_*`, `MAIL_FROM`) to send real emails. The production profile uses Resend unless `MAIL_PROVIDER` says otherwise, and **nobody can sign up there unless it can deliver the verification code**. Locally, emails, including codes, are printed to the backend console.

`JWT_SECRET` must be a private random value of at least 32 characters and is required in production. Without it, local development uses a random key and logs everyone out on restart.

## Payments and leaving a group

A payment recorded by the person who paid changes balances only after the person who was paid confirms it. One recorded by the person who was paid counts at once. Nobody can record more than is owed.

People can leave, be removed or delete their account only with a zero balance and no unconfirmed payments. Expenses that include someone who left are then locked. The group admin starts as its creator and must hand over before leaving. Archived groups are read-only. Deleted expenses are hidden, not erased.

## Intentional first-milestone boundary

Notifications and payment-gateway webhooks are planned next.

## Web app

- Every page has its own address. The host must serve `index.html` for unknown paths: `frontend/vercel.json` and `frontend/Caddyfile` do this.
- The app can be installed on a phone or computer from the browser menu (HTTPS only). It opens offline, but balances and expenses need a connection: account data is never cached.
- `frontend/src/split.js` previews a split and must follow the same rounding rules as `ExpenseService`. Run `npm test` in `frontend` after changing either.
- Colours, spacing and breakpoints are in `frontend/src/app.css`.
