# Email function

Dedicated transactional email delivery, based on the image optimizer's Java 25
Gradle wrapper, staged dependency JARs, Lambda container and shared release CI.
This function has no database, S3, HTTP endpoint or SQS trigger. The backend and
image optimizer invoke its `live` alias directly with `InvocationType=Event`.

## Messages and templates

| `type` | Caller | Fields in addition to common fields |
| --- | --- | --- |
| `verification` | backend after signup/resend commit | `pin`, `expiresAt` |
| `welcome` | backend after account confirmation commit | `firstName` (optional) |
| `password-reset` | backend after PIN transaction commit | `pin`, `expiresAt` |
| `password-changed` | backend after password change commit | none |
| `listing-published` | optimizer after AVAILABLE transaction commit | `listingId`, `listingTitle` |

Template classes and shared rendering/routing code live in `com.vestio.email.templates`.
Each message has its own Java template class (`WelcomeTemplate`,
`VerificationTemplate`, `PasswordResetTemplate`, `PasswordChangedTemplate`,
`ListingPublishedTemplate`) and a nested typed `Arguments` record. `EmailTemplateRouter`
maps the invocation's `type` to the correct class and converts only its required
fields (including UUIDs and expiry instants). Its generic bindings ensure each
template receives its own argument type. `EmailLayout` handles shared rendering
and escaping; `EmailDelivery` handles recipient metadata, idempotency and Resend.
The flat invocation payload remains compatible with both callers.

Common fields: `type`, `deliveryId` (UUID), `recipient`. PINs are six digits;
`expiresAt` is the original database expiry as an ISO-8601 instant. Expired PIN
requests are skipped. Listing links are built from the configured site URL and a
validated UUID, never from a caller-supplied URL or HTML. Templates under
`src/main/resources/templates/email` share `layout.html`, escape dynamic values
in one pass, and include plain-text alternatives.

```json
{
  "type": "listing-published",
  "deliveryId": "79d4c422-164e-4abf-bb55-63ba9697ec46",
  "recipient": "seller@example.com",
  "listingId": "a1480b6a-ffda-4fc8-8044-8efb174bbab6",
  "listingTitle": "Chemise en lin"
}
```

The delivery ID is stable across retries: user UUID for welcome, PIN/reset UUID
for auth messages, and the saved publication notification UUID for listing mail.
The latter allows a later republication to send its own email. Resend receives
`type/deliveryId` as its idempotency key. Provider failures propagate as sanitized
errors so AWS can retry without logging recipients, PINs or provider response bodies.
Resend idempotency is time-limited; manual replay outside its retention window can
send another copy. The failure destination contains original request data (including
PINs for auth mail); restrict queue access and retain it only for incident recovery.

## Configuration

| Variable | Value |
| --- | --- |
| `RESEND_API_KEY_SECRET_ARN` | Secrets Manager ARN containing the raw Resend API key |
| `EMAIL_FROM` | Verified sender, default `Vestio <onboarding@vestyy.com>` |
| `EMAIL_SITE_URL` | Absolute HTTPS URL, default `https://vestyy.com` |
| `AWS_REGION` | Standard Lambda runtime region |

The Lambda role reads only this secret (and its KMS key when needed), writes logs,
and sends failed events to its failure destination. Caller roles can invoke only
the environment's `live` alias; they have no Resend credentials.

## Build and test

```sh
./gradlew test stageLambda spotlessCheck
# Run from this repository; produces Java 25 Lambda image.
docker build -f docker/Dockerfile -t vestyy/email-function:0.1.0 .
```

The handler is `com.vestio.email.EmailLambdaHandler`. CI reuses
`vestyy-app/shared-workflows` for checks, ECR releases, tagging and an infra version
bump using `email_function_image_tag`. Configure the same AWS/ECR and `INFRA_GITHUB_TOKEN`
secrets/variables as the optimizer repository. This project has no GitHub remote
yet; choose/create its repository before enabling CI. Existing ECR repositories
are managed manually in this infrastructure: create `vestyy/email-function` and publish the
first image before applying a Lambda resource referencing it. Match `email_function_image_tag`
to the actual published release (the scaffold starts at `0.1.0`).

## Rollout

1. Ensure `DEV/RESEND_API_KEY` and `PROD/RESEND_API_KEY` exist as raw-string secrets,
   and verify the sender domain in Resend.
2. Publish the email container to the configured ECR repository.
3. Plan/review the aws-infra changes for the target environment. Terraform adds the
   email Lambda, `live` alias, failure SQS destination and CloudWatch queue alarm;
   grants both callers scoped invoke permission; and injects the alias ARN.
4. Apply only after explicit environment/plan approval, then deploy the backend
   and image optimizer changes. Refresh local Parameter Store configuration or
   export `EMAIL_LAMBDA_FUNCTION_NAME` explicitly for local backend runs.
5. Verify confirmation, welcome, reset/change and a listing whose assets all finish
   processing. Monitor errors and the failure queue. `EMAIL_ENABLED=false` on a
   caller disables requests from that caller; no real messages are sent by tests.

Accepted asynchronous requests have two function-error retries and a maximum queue
age of ten minutes, then go to the encrypted failure destination (14-day retention).
The CloudWatch alarm is visible in the console; configure notification actions for
operational paging. Initial caller invocation failures are logged without undoing
account activation/listing publication. There is no transactional outbox, so a
process crash or initial invocation failure after commit may lose a request.
Secret rotation requires recycling warm email Lambda environments (publish/update
its configuration), since the SDK client and credential are cached per environment.

## Store invitations

`store-invitation` opens `/stores/invitations` for a registered recipient to accept or decline. `store-invitation-signup` instead opens the registration form and instructs the recipient to create and verify an account with the invited email address, then sign in. Both variants require `invitationId`, `storeName`, `inviterName`, `role` (`MANAGER` or `EDITOR`), and the normal `recipient` and `deliveryId` envelope fields. Dynamic text is escaped. The email does not grant access; the authenticated backend response endpoint does. No invitation expiry is imposed.
