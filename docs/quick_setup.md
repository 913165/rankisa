# RANKISA — Ubuntu Quick Setup

These steps run the Spring Boot app directly on Ubuntu (not with Docker Compose).
Run commands from the project root.

## 1. Configure the environment

Create or edit `.env` with the database, mail, admin, and payment settings. Use
the exact variable names from `.env.example`; for PayU testing, use the test
merchant key and salt with `PAYU_ENVIRONMENT=test`. Never commit `.env`.

```bash
chmod 600 .env
```

## 2. Start PostgreSQL

This repository's Compose file does not define a `postgres` service. If the
existing database container is named `rankisa-postgres`, start it without
deleting or recreating it:

```bash
docker start rankisa-postgres
```

Confirm PostgreSQL is reachable on `localhost:5432` and that the database
credentials in `.env` match it. For a new database, use the project's
`postgres_setup.md` and configure persistent storage before storing real data.

## 3. Check HTTPS port and certificate

The `prod` profile listens on port `443` and expects a PKCS12 certificate at
`/etc/letsencrypt/keystores/rankisa.p12`. Make sure that file exists and is
readable by the app before starting it:

```bash
sudo ss -ltnp '( sport = :443 )'
sudo test -r /etc/letsencrypt/keystores/rankisa.p12
```

Do not kill an unidentified process or use `kill -9` to free the port. Identify
the owning service first and stop it through its service manager only if it is
safe to do so. Port `80` is not used by this profile.

## 4. Build and start RANKISA

```bash
chmod +x mvnw
./mvnw -B -DskipTests package
mkdir -p logs
SPRING_PROFILES_ACTIVE=prod nohup java -jar target/RANKISA-0.0.1-SNAPSHOT.jar \
  >> logs/console.log 2>&1 &
echo $! > rankisa.pid
```

The `prod` profile already enables HTTPS; there is no separate `ssl` profile.
The process must be allowed to bind to port `443`. Prefer a managed service
account and a TLS reverse proxy if you do not want the Java process to run with
privileged port access.

## 5. Check logs

```bash
tail -f logs/console.log
```

The application log is also written to `logs/rankisa.log`. To stop the process
started above, use its recorded PID:

```bash
kill "$(cat rankisa.pid)"
```

Do not use `chmod -R 777`; it makes project files and secrets writable by every
local user. Use narrowly scoped permissions such as `chmod 600 .env` instead.
