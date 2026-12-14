# Razorpay setup

Local tests can keep `RANKISA_PAYMENT_MODE=mock`. That records a payment in the database and does not contact Razorpay.

Live and test checkouts use Razorpay. In the Razorpay dashboard, copy the Key ID and Key Secret into `.env`:

```
RANKISA_PAYMENT_MODE=razorpay
RAZORPAY_KEY_ID=rzp_test_or_live_key_id
RAZORPAY_KEY_SECRET=your-key-secret
```

Use test keys while trying a payment, then replace them with live keys. Restart the application after changing `.env`. The Key Secret stays on the server. The checkout page only receives the Key ID.

A payment unlocks the exam after Razorpay's signature matches and Razorpay reports the same order, amount, and a captured payment.
