# AthleteLink Auth Service

The auth service owns user accounts and everything about signing in. It registers users, checks their email and password, and issues a short-lived JWT access token together with a refresh token, which it stores in its database and sends as the `jwtRefreshToken` cookie. It also manages sessions and sign-out, changes of email, password and role, email verification and password reset codes, and bans.

## Place in the architecture

See the [architecture diagram](https://gitlab.com/team-anonyms/athelete-link/documentation/-/blob/main/images/project-architecture.png), the [database scheme](https://gitlab.com/team-anonyms/athelete-link/documentation/-/blob/main/images/project-database-scheme.png) and the [documentation repository](https://gitlab.com/team-anonyms/athelete-link/documentation).

| Talks to | How | What for |
|---|---|---|
| API gateway | HTTP, incoming | The gateway forwards the auth routes listed below and passes the caller as the `X-User-Id` header (plus `X-User-Role` on moderator and admin routes) |
| Redis | shared with the gateway | Auth writes revoked access tokens (denylist) and bans there; the gateway checks them on every request |
| PostgreSQL | own database | Credentials, refresh tokens, verification and password reset codes, bans |
| Profile and request services | Kafka `users.to.create`, `users.to.update`, `users.to.delete` | Account changes, so that the other services keep their copies of the user |
| Notification service | Kafka `notification.messages` | Emails with verification and password reset codes |

The gateway validates access tokens itself with the same `JWT_SECRET`, so auth is called only for its own routes, not on every request.

## API

All paths start with `/api/v1`. The full contract is in Swagger UI (see below).

- `POST /user` signs up, `DELETE /user` deletes the account
- `POST /auth/login`, `POST /auth/refresh`, `DELETE /auth/logout`
- `GET /session`, `DELETE /session`, `DELETE /session/all` list and end sessions
- `PUT /user/password`, `PUT /user/email`, `PUT /user/role`
- `POST /verification/send-email-verification-code`, `POST /verification/email`, `POST /verification/send-password-reset-code`, `POST /verification/password-reset`
- `POST /ban` and `DELETE /ban` for moderators and admins, `GET /ban/{email}` for any signed-in user
- `GET /health`

## Run locally

You need JDK 25, Maven 3.9 or newer and Docker.

1. Start PostgreSQL (`localhost:1234`, user `admin`, password `admin`), Redis (`localhost:6379`, password `secret`) and Kafka (`localhost:9092`):

   ```sh
   docker compose up -d
   ```

   If another service's compose already runs Kafka on port 9092, start only what auth needs: `docker compose up -d db redis`.

2. Run the service. `JWT_SECRET` is required, must be at least 64 bytes long and must match the gateway's:

   ```sh
   export JWT_SECRET=$(openssl rand -hex 64)
   SERVER_PORT=8081 mvn spring-boot:run
   ```

   In PowerShell: `$env:JWT_SECRET = "<at least 64 characters>"; $env:SERVER_PORT = "8081"; mvn spring-boot:run`. In IntelliJ IDEA, put the variables into the run configuration of `Main`.

3. Open Swagger UI at http://localhost:8081/api/v1/swagger. The health check is http://localhost:8081/api/v1/health.

Flyway creates the tables on start from `src/main/resources/database/migrations`.

| Variable | Default | Meaning |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP port; the gateway and the compose of the whole application use `8081` |
| `POSTGRES_DB` | `jdbc:postgresql://localhost:1234/postgres` | JDBC URL of the database (despite its name) |
| `POSTGRES_USER`, `POSTGRES_PASSWORD` | `admin`, `admin` | Database credentials |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | `localhost`, `6379`, `secret` | Redis shared with the gateway |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka |
| `JWT_SECRET` | none, required | HS512 signing key, at least 64 bytes, the same as in the gateway |

Logs go to the console and to `/logs/athletelink-auth-service.log`; set `LOGGING_FILE_NAME` to write them elsewhere.

Without the notification service no email is sent, so read the codes from the database:

```sh
docker compose exec db psql -U admin -d postgres -c "select u.email, c.code from email_code c join user_credentials u using (user_id)"
```

Run the tests with `mvn test`.

## CI/CD

[.gitlab-ci.yml](.gitlab-ci.yml) runs `mvn test` in merge requests and in `main`. In `main` it then builds the image `kekishev/athlete-link-auth-service:latest` and pushes it to Docker Hub. Then `deploy-job` runs automatically: it pulls that image on the server and recreates only `auth-service`. The job needs the GitLab variables `DOCKERHUB_LOGIN`, `DOCKERHUB_PASSWORD`, `SSH_REMOTE_HOST` and `SSH_PRIVATE_KEY` (see the [documentation repository](https://gitlab.com/team-anonyms/athelete-link/documentation#gitlab-cicd-variables)).
