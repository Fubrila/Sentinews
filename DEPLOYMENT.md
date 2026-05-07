# Deploying Sentinews

This project is now set up for container-based deployment. The most direct path is Render or Railway with a managed PostgreSQL database.

## What changed

- The app now reads runtime configuration from environment variables.
- A production profile is available through `SPRING_PROFILES_ACTIVE=prod`.
- A `Dockerfile` is included for container deploys.
- A `render.yaml` blueprint is included for Render.

## Required environment variables

Set these for any production deployment:

- `SPRING_PROFILES_ACTIVE=prod`
- `APP_BASE_URL=https://your-domain`
- `APP_JWT_SECRET=<base64 secret, 32+ decoded bytes>`

Database values can be provided in either of these forms:

1. Full JDBC URL:
   - `SPRING_DATASOURCE_URL`
   - `SPRING_DATASOURCE_USERNAME`
   - `SPRING_DATASOURCE_PASSWORD`
2. Discrete Postgres variables:
   - `PGHOST`
   - `PGPORT`
   - `PGDATABASE`
   - `PGUSER`
   - `PGPASSWORD`

Optional integrations:

- CAPTCHA:
  - `APP_CAPTCHA_ENABLED=true`
  - `APP_CAPTCHA_PROVIDER=hcaptcha`
  - `APP_CAPTCHA_SITE_KEY`
  - `APP_CAPTCHA_SECRET_KEY`
- Google sign-in:
  - `APP_GOOGLE_CLIENT_ID`
- SMTP:
  - `SPRING_MAIL_HOST`
  - `SPRING_MAIL_PORT`
  - `SPRING_MAIL_USERNAME`
  - `SPRING_MAIL_PASSWORD`
  - `SPRING_MAIL_SMTP_AUTH`
  - `SPRING_MAIL_SMTP_STARTTLS_ENABLE`

## Render

The repo includes `render.yaml`. To use it:

1. Push this repository to GitHub.
2. In Render, create a new Blueprint from the repo.
3. Render will create:
   - one Docker web service named `sentinews`
   - one managed Postgres database named `sentinews-db`
4. When prompted, set `APP_BASE_URL`.
5. After the first deploy, update `APP_BASE_URL` to the actual public URL if you used the temporary `onrender.com` domain.
6. Add SMTP, CAPTCHA, and Google variables only if you want those features live immediately.

Notes:

- `APP_CAPTCHA_ENABLED` defaults to `false` in production so login and registration do not fail before CAPTCHA is configured.
- News import remains enabled by default.

## Railway

Railway can deploy directly from the included `Dockerfile`.

1. Create a new project from this repo.
2. Add a PostgreSQL service.
3. Set these variables on the app service:
   - `SPRING_PROFILES_ACTIVE=prod`
   - `APP_BASE_URL=https://your-domain`
   - `APP_JWT_SECRET=<base64 secret>`
4. Either:
   - set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, or
   - map Railway's `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER`, `PGPASSWORD` into the app service
5. Redeploy after variables are saved.

## Local container run

Build:

```bash
docker build -t sentinews .
```

Run:

```bash
docker run --rm -p 8080:8080 ^
  -e SPRING_PROFILES_ACTIVE=prod ^
  -e APP_BASE_URL=http://localhost:8080 ^
  -e APP_JWT_SECRET=YOUR_BASE64_SECRET ^
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/sentinews ^
  -e SPRING_DATASOURCE_USERNAME=postgres ^
  -e SPRING_DATASOURCE_PASSWORD=postgres ^
  sentinews
```

## Production checklist

- Replace the default JWT secret.
- Set the real public `APP_BASE_URL`.
- Use a managed PostgreSQL instance.
- Configure SMTP before relying on email verification or password reset.
- Configure CAPTCHA before exposing public auth endpoints at scale.
- Keep `SPRING_PROFILES_ACTIVE=prod`.
