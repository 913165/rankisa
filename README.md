# RANKISA

## Database

The application uses PostgreSQL and UTC for consistent database connections and date/time handling. Create a PostgreSQL database named `rankisa` and a user with access to it; the default connection is `jdbc:postgresql://localhost:5432/rankisa` with username and password `rankisa`. Override the connection with `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` environment variables. Database tables are initialized from `src/main/resources/schema.sql` at startup.

## Docker

Build the application image from the project root:

```sh
docker build -t rankisa .
```

Run it with your PostgreSQL database reachable from the container. For a database running on the same host, use `host.docker.internal` instead of `localhost` in the JDBC URL. A named Docker volume stores the application log at `/app/logs/rankisa.log` across container restarts:

```sh
docker volume create rankisa-logs
docker run --name rankisa -p 8080:8080 --env-file .env \
  -v rankisa-logs:/app/logs \
  -e DATABASE_URL=jdbc:postgresql://host.docker.internal:5432/rankisa \
  rankisa
```

The `.env` file is not included in the image. Configure `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` there, along with any mail and admin settings required by your deployment. The container listens on port `8080`; PostgreSQL must be provided separately. On Ubuntu, inspect the file inside the container with `docker exec rankisa tail -f /app/logs/rankisa.log`; it is also stored in the `rankisa-logs` Docker volume. The Logback size-based rolling policy rotates at 10 MB and retains at most five log files total: the active file and four numbered backups. For non-Docker runs, the default path is `logs/rankisa.log` relative to the application working directory. Override the active log path with `LOGGING_FILE_NAME`.

## Outgoing email

Outgoing email uses Gmail SMTP (`smtp.gmail.com`, port `587`, STARTTLS) with `rankisaadmin@gmail.com` as the default sender. Welcome messages are sent on registration, and admins can email passed simulation certificates using a secure view/download link. Set `RANKISA_PUBLIC_BASE_URL` to the public site URL (for example, `https://rankisa.example`) so emailed links work outside the local machine. Add the Gmail App Password to the project-root `.env` file:

```properties
RANKISA_MAIL_USERNAME=rankisaadmin@gmail.com
RANKISA_MAIL_APP_PASSWORD=your-google-app-password
RANKISA_PUBLIC_BASE_URL=https://your-public-site.example
```

Create an App Password in the Google Account security settings after enabling 2-Step Verification. Do not use the account's normal password. `.env` is ignored by Git; the application imports it on startup. You can override the sender with `RANKISA_MAIL_FROM` and the SMTP username with `RANKISA_MAIL_USERNAME` environment variables. Application code can send plain-text mail through `EmailService.send(recipient, subject, body)`.
