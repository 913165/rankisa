# PayU setup

Local development uses the mock checkout by default. It records test transactions in the local database and never contacts PayU.

The production Docker Compose profile is configured to use PayU. When PayU provides the merchant credentials, add them to the server's `.env` file:

```dotenv
RANKISA_PAYMENT_MODE=payu
PAYU_ENVIRONMENT=production
PAYU_MERCHANT_KEY=your-merchant-key
PAYU_MERCHANT_SALT=your-merchant-salt
```

The application defaults to PayU production mode. The local mock checkout is only enabled when `RANKISA_PAYMENT_MODE=mock` is explicitly set. Keep the public HTTPS URL in `RANKISA_PUBLIC_BASE_URL` so PayU can reach the success and failure callbacks. Restart the application after updating `.env`.

To explicitly run mock checkout in a deployment, set `RANKISA_PAYMENT_MODE=mock`. Do not use mock mode to collect real payments.
