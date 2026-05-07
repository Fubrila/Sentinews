# SENTI-NEWS

Sentinews is a Spring Boot backend with a lightweight web UI for a personalized news experience. It provides user registration/login, JWT-based API access, email verification and password reset flows, Google sign-in, and an admin dashboard with role-based management.

## Tech Stack
- Java 17
- Spring Boot 3.3.x (Web, Security, JPA, Validation, Mail)
- PostgreSQL
- JWT (jjwt)

## Architecture

### High-Level Components
- Static web UI served by Spring Boot (`src/main/resources/static`)
- REST API (`/api/**`) with JWT authentication
- Admin web UI (`/admin/**`) with session-based form login
- PostgreSQL persistence via Spring Data JPA
- Email service for verification and password resets

### Request Flow (simplified)
```
Browser
  |-- Static UI (HTML/CSS/JS) ------------------> Spring Boot
  |-- API calls (/api/auth, /api/admin, ...) ---> Controllers -> Services -> Repositories -> PostgreSQL
  |-- Admin pages (/admin/...) -----------------> Spring MVC -> Templates/Static -> Security (session)
  |
  +-- Email verification/reset links -----------+--> Mail provider (SMTP)
```

## Getting Started

### Prerequisites
- Java 17
- Maven
- PostgreSQL

### Configure
Update `src/main/resources/application.properties` as needed:
- `spring.datasource.*` for database connection
- `app.base-url` for email verification and reset links
- `spring.mail.*` for SMTP (optional)
- `app.google.client-id` for Google login (optional)
- `app.jwt.secret` (Base64, at least 32 bytes when decoded)

### Run (dev profile)
The project defaults to the `dev` profile and runs on port `8082`.

```bash
mvn spring-boot:run
```

Open the UI at `http://localhost:8082`.

### Build
```bash
mvn test
mvn -DskipTests package
```

## Deployment

The repo now includes a production profile, `Dockerfile`, Render blueprint, and deployment runbook.

- Deployment guide: [DEPLOYMENT.md](DEPLOYMENT.md)
- Render blueprint: `render.yaml`
- Container entrypoint: `Dockerfile`

## Default Admin (dev profile)
When `spring.profiles.active=dev`, the app bootstraps a SUPER_ADMIN account based on these properties:

- `app.admin.bootstrap.enabled`
- `app.admin.bootstrap.email`
- `app.admin.bootstrap.password`
- `app.admin.bootstrap.first-name`
- `app.admin.bootstrap.last-name`
- `app.admin.bootstrap.reset-password`

Defaults in `application.properties`:
- Email: `admin@sentinews.local`
- Password: `Admin@12345`

You should change these for any shared or production environment.

## API Overview

### Auth
- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/google`
- `GET  /api/auth/verify/{token}`
- `POST /api/auth/forgot-password`
- `POST /api/auth/reset-password`
- `POST /api/auth/logout`

### Admin (requires ADMIN or SUPER_ADMIN)
- `POST   /api/admin/users/create-admin` (SUPER_ADMIN only)
- `GET    /api/admin/users`
- `PUT    /api/admin/users/{id}/role`
- `PUT    /api/admin/users/{id}/disable`
- `DELETE /api/admin/users/{id}`
- `GET    /api/admin/stats`

### Pages
- `GET /` (landing)
- `GET /login.html`
- `GET /register.html`
- `GET /dashboard.html`
- `GET /admin/login`
- `GET /admin/dashboard`
- `GET /admin/users`

## Notes
- If SMTP credentials are not configured, registration still succeeds and the account is auto-verified for local usage.
- Admin routes use form-login sessions; API routes use JWT.
