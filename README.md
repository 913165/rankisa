# RANKISA

## Database

The application uses PostgreSQL and UTC for consistent database connections and date/time handling. Create a PostgreSQL database named `rankisa` and a user with access to it; the default connection is `jdbc:postgresql://localhost:5432/rankisa` with username and password `rankisa`. Override the connection with `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` environment variables. Database tables are initialized from `src/main/resources/schema.sql` at startup.

## Outgoing email

Outgoing email uses Gmail SMTP (`smtp.gmail.com`, port `587`, STARTTLS) with `rankisaadmin@gmail.com` as the default sender. Welcome messages are sent on registration, and admins can email passed simulation certificates using a secure view/download link. Set `RANKISA_PUBLIC_BASE_URL` to the public site URL (for example, `https://rankisa.example`) so emailed links work outside the local machine. Add the Gmail App Password to the project-root `.env` file:

```properties
RANKISA_MAIL_USERNAME=rankisaadmin@gmail.com
RANKISA_MAIL_APP_PASSWORD=your-google-app-password
RANKISA_PUBLIC_BASE_URL=https://your-public-site.example
```

Create an App Password in the Google Account security settings after enabling 2-Step Verification. Do not use the account's normal password. `.env` is ignored by Git; the application imports it on startup. You can override the sender with `RANKISA_MAIL_FROM` and the SMTP username with `RANKISA_MAIL_USERNAME` environment variables. Application code can send plain-text mail through `EmailService.send(recipient, subject, body)`.
