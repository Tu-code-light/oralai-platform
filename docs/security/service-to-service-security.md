# Service-to-Service Security

Identity Service supports short-lived client-credentials tokens for trusted
service calls. A client presents HTTP Basic credentials to
`POST /api/v1/auth/service-token`; Identity Service verifies the configured
client secret using a constant-time comparison and issues a signed RS256 token
with a fixed client subject, one configured audience, and only configured
permissions.

Each resource service validates service tokens with the same signature,
issuer, expiration, required-claim, audience, and permission checks as user
tokens. A token issued to one audience is rejected by a service that does not
accept that audience. Client secrets are read from environment variables and
must be unique, high-entropy values held in a secret manager outside local
development.

## Local client configuration

The Identity Service's `oralai.service-clients.clients` configuration maps
client IDs to a secret, a single audience, and a fixed permission set. The
checked-in development configuration contains no usable secrets. Configure
these variables before requesting service tokens:

- `API_GATEWAY_CLIENT_SECRET`
- `ACADEMIC_SERVICE_CLIENT_SECRET`
- `EXAM_SERVICE_CLIENT_SECRET`
- `SUBMISSION_SERVICE_CLIENT_SECRET`
- `SCORING_SERVICE_CLIENT_SECRET`

Send HTTP Basic credentials over TLS to the endpoint; do not put real secrets
in shell command history, process arguments, or logs. The response contains a
short-lived Bearer token. Configure the target
service's accepted audience and permissions according to an explicitly
approved call flow before using it. Default grants are narrow and do not
establish broad service access.

## User context versus service identity

Never use a service token to represent a human, and never treat a forwarded
user token as a service credential. User tokens preserve the user's subject and
permissions for user-initiated operations; client-credentials tokens identify
the calling service and carry only that client's configured grants. Exam Service validates subject UUIDs by obtaining a client-credentials token
from Identity and calling Academic Service with the `academic-service`
audience and `SUBJECT_READ` permission. The token is cached only until shortly
before its expiry and is not the user's token. No token exchange or
on-behalf-of protocol is implemented; add an explicit, reviewed mechanism if a
future flow must preserve both identities across services.

Use TLS for every non-local connection, rotate client secrets, scope service
audiences narrowly, and do not log Authorization headers or token values.
