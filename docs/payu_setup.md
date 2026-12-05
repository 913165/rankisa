# PayU setup

Local development uses the mock checkout by default. It records test transactions in the local database and never contacts PayU.

The production Docker Compose profile is configured to use PayU. When PayU provides the merchant credentials, add them to the server's `.env` file:

```dotenv
RANKISA_PAYMENT_MODE=payu
PAYU_ENVIRONMENT=test
PAYU_MERCHANT_KEY=your-merchant-key
PAYU_MERCHANT_SALT=your-merchant-salt
```

Set `PAYU_ENVIRONMENT=production` only after PayU enables the live account. Keep the existing public HTTPS URL in `RANKISA_PUBLIC_BASE_URL` so PayU can reach the success and failure callbacks. Restart the application after updating `.env`; no source-code changes are needed.

To explicitly run mock checkout in a deployment, set `RANKISA_PAYMENT_MODE=mock`. Do not use mock mode to collect real payments.
