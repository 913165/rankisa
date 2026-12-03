# RANKISA

## Database

The application uses PostgreSQL and UTC for consistent database connections and date/time handling. Create a PostgreSQL database named `rankisa` and a user with access to it; the default connection is `jdbc:postgresql://localhost:5432/rankisa` with username and password `rankisa`. Override the connection with `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` environment variables. Database tables are initialized from `src/main/resources/schema.sql` at startup.

## Spring profiles

The base settings are in `src/main/resources/application.yml`. Use the `dev` profile (`src/main/resources/application-dev.yml`) for port `8080`, or the `prod` profile (`src/main/resources/application-prod.yml`) for port `80`:

```sh
# Development
SPRING_PROFILES_ACTIVE=dev java -jar target/RANKISA-0.0.1-SNAPSHOT.jar

# Production
SPRING_PROFILES_ACTIVE=prod java -jar target/RANKISA-0.0.1-SNAPSHOT.jar
```

Set `SPRING_PROFILES_ACTIVE` in the environment to choose a profile. Without an explicit profile, Spring Boot uses its default port `8080`.

## Docker

### PostgreSQL with Docker Compose

This Compose file runs PostgreSQL 19 only; it does not start the RANKISA application. Data is persisted in the `rankisa_pgdata` volume, and UTC is configured. The database port is bound to the Ubuntu host's loopback interface (`127.0.0.1:5432` by default), so the application running on that host and local tools can connect without exposing PostgreSQL externally. Set `POSTGRES_PORT` in `.env` to choose another host port.

```sh
cp .env.example .env
chmod 600 .env
# Edit .env and replace the example database password.
docker compose config
docker compose up -d
```

Keep `.env` private and never commit it. The app should connect to this database using `jdbc:postgresql://localhost:${POSTGRES_PORT:-5432}/${POSTGRES_DB}` and the `POSTGRES_USER`/`POSTGRES_PASSWORD` values. Connect to psql inside the container with `docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'`.

## Outgoing email

Outgoing email uses Gmail SMTP (`smtp.gmail.com`, port `587`, STARTTLS) with `rankisaadmin@gmail.com` as the default sender. Welcome messages are sent on registration, and admins can email passed simulation certificates using a secure view/download link. Set `RANKISA_PUBLIC_BASE_URL` to the public site URL (for example, `https://rankisa.example`) so emailed links work outside the local machine. Add the Gmail App Password to the project-root `.env` file:

```properties
RANKISA_MAIL_USERNAME=rankisaadmin@gmail.com
RANKISA_MAIL_APP_PASSWORD=your-google-app-password
RANKISA_PUBLIC_BASE_URL=https://your-public-site.example
```

Create an App Password in the Google Account security settings after enabling 2-Step Verification. Do not use the account's normal password. `.env` is ignored by Git; the application imports it on startup. You can override the sender with `RANKISA_MAIL_FROM` and the SMTP username with `RANKISA_MAIL_USERNAME` environment variables. Application code can send plain-text mail through `EmailService.send(recipient, subject, body)`.
