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

### Ubuntu app deployment with Docker Compose

The Compose file starts the RANKISA application in the `prod` profile (port `80` inside the container) and connects it to the PostgreSQL 19 container you already run separately with `docker run`. It does not create, stop, replace, or migrate your database container. The app binds to `127.0.0.1:8080` on the Ubuntu host by default for use behind Nginx or another TLS reverse proxy, and the `rankisa_logs` volume persists the rolling log files.

```sh
cp .env.example .env
chmod 600 .env
# Set values to match your existing PostgreSQL container and replace all example secrets/settings.
docker compose config
docker compose up -d
```

`HOST_DATABASE_HOST` defaults to `host.docker.internal`; Compose maps that name to the Ubuntu host so the app container can reach PostgreSQL published on host port `5432`. Set `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_PORT` to match the existing database container. Keep `.env` private and never commit it. Ensure port `5432` is blocked in your cloud firewall/security group; Docker-published ports may bypass Ubuntu UFW rules. The existing PostgreSQL run command has no data volume, so do not remove its container unless you have backed up its database. Follow app startup with `docker compose logs -f app`; read the persisted file with `docker compose exec app tail -f /app/logs/rankisa.log`. To update the app after code changes, run `docker compose up -d --build`.

## Outgoing email

Outgoing email uses Gmail SMTP (`smtp.gmail.com`, port `587`, STARTTLS) with `rankisaadmin@gmail.com` as the default sender. Welcome messages are sent on registration, paid exam invoices are emailed as PDF attachments, and admins can email passed simulation certificates using a secure view/download link. Invoices show the 18% GST-inclusive base price, GST amount, and total; learners can also download or resend an invoice from the dashboard. Set `RANKISA_PUBLIC_BASE_URL` to the public site URL (for example, `https://rankisa.example`) so emailed links work outside the local machine. If registered for GST, set the seller GSTIN using `RANKISA_GSTIN`. Add the Gmail App Password to the project-root `.env` file:

```properties
RANKISA_MAIL_USERNAME=rankisaadmin@gmail.com
RANKISA_MAIL_APP_PASSWORD=your-google-app-password
RANKISA_PUBLIC_BASE_URL=https://your-public-site.example
RANKISA_GSTIN=your-gstin-if-applicable
```

Create an App Password in the Google Account security settings after enabling 2-Step Verification. Do not use the account's normal password. `.env` is ignored by Git; the application imports it on startup. You can override the sender with `RANKISA_MAIL_FROM` and the SMTP username with `RANKISA_MAIL_USERNAME` environment variables. Application code can send plain-text mail through `EmailService.send(recipient, subject, body)`.
